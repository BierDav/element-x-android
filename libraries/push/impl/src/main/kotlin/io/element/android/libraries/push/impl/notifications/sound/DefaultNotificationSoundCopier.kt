/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.push.impl.notifications.sound

import android.content.ContentResolver
import android.content.Context
import android.media.RingtoneManager
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import io.element.android.libraries.core.coroutine.CoroutineDispatchers
import io.element.android.libraries.core.extensions.runCatchingExceptions
import io.element.android.libraries.di.annotations.ApplicationContext
import io.element.android.libraries.push.api.notifications.sound.NotificationSoundCopier
import io.element.android.libraries.push.api.notifications.sound.NotificationSoundCopier.CopyResult
import io.element.android.libraries.push.api.notifications.sound.NotificationSoundCopier.SoundSlot
import io.element.android.libraries.push.impl.notifications.notificationSoundFileProviderAuthority
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.io.InputStream

private const val MAX_BYTES = 5L * 1024 * 1024
private const val DIRECTORY_NAME = "notification_sounds"
private const val FALLBACK_EXTENSION = "bin"
private const val COPY_BUFFER_SIZE = 8 * 1024
private const val MAX_DISPLAY_NAME_LENGTH = 256

// Defence-in-depth: we only ever expect URIs from the system ringtone picker (content://) or
// the bundled resource (android.resource://). Reject anything else before doing I/O so a future
// caller that constructs a NotificationSound.Custom from an untrusted intent can't trick the
// copier into reading file:// or unrelated providers.
private val ALLOWED_SOURCE_SCHEMES = setOf(
    ContentResolver.SCHEME_CONTENT,
    ContentResolver.SCHEME_ANDROID_RESOURCE,
)

@ContributesBinding(AppScope::class)
class DefaultNotificationSoundCopier(
    @ApplicationContext private val context: Context,
    private val coroutineDispatchers: CoroutineDispatchers,
) : NotificationSoundCopier {
    // Per-slot serialization: concurrent picks for the same slot would race on `<slot>.tmp`.
    private val slotMutexes = SoundSlot.entries.associateWith { Mutex() }

    override suspend fun copyToAppFiles(sourceUriString: String, slot: SoundSlot): CopyResult = withContext(coroutineDispatchers.io) {
        slotMutexes.getValue(slot).withLock {
            runCatchingExceptions { performCopy(sourceUriString, slot) }
                .getOrElse { ex ->
                    // Don't pass the throwable to Timber: SAF/MediaProvider exceptions sometimes
                    // embed the source URI (which can carry short-lived auth tokens).
                    Timber.w("Notification sound copy failed for slot=%s cause=%s", slot, ex::class.simpleName)
                    CopyResult.Failure(ex)
                }
        }
    }

    override suspend fun deleteStoredSoundFor(slot: SoundSlot) {
        withContext(coroutineDispatchers.io) {
            slotMutexes.getValue(slot).withLock {
                deleteStoredSoundFilesLocked(slot)
            }
        }
    }

    private fun deleteStoredSoundFilesLocked(slot: SoundSlot) {
        val dir = File(context.filesDir, DIRECTORY_NAME)
        if (!dir.exists()) return
        val slotBase = slotBaseFor(slot)
        dir.listFiles { f -> f.isFile && f.name.startsWith("$slotBase.") }
            ?.forEach { stale ->
                if (!stale.delete()) {
                    Timber.w("Could not remove stored slot file %s", stale.name)
                }
            }
    }

    private fun slotBaseFor(slot: SoundSlot): String = when (slot) {
        SoundSlot.Message -> "message_sound"
        SoundSlot.Call -> "call_sound"
    }

    private fun performCopy(sourceUriString: String, slot: SoundSlot): CopyResult {
        val source = sourceUriString.toUri()
        if (source.scheme !in ALLOWED_SOURCE_SCHEMES) return CopyResult.UnplayableSource
        val sourceRingtone = RingtoneManager.getRingtone(context, source)
        // Capture the source's display name before copy — once persisted, the row only sees the
        // FileProvider URI, where Ringtone.getTitle() would resolve to our internal filename
        // (e.g. "call_sound.ogg"). RingtoneManager → MediaStore TITLE → OpenableColumns covers
        // system tones, MediaStore-indexed audio, and SAF-picked files respectively. The value
        // crosses our security boundary (foreign provider → persisted state → UI), so cap and
        // sanitize it.
        val openableDisplayName = queryOpenableDisplayName(source)
        val displayName = (sourceRingtone?.getTitle(context)?.takeUnless { it.isBlank() }
            ?: openableDisplayName)
            ?.let(::sanitizeDisplayName)

        // Built-in system tones (content://media/internal/... and content://settings/system/...)
        // are permanently readable by system_server and SystemUI without FileProvider grants.
        // Keeping their native URI avoids ephemeral grant revocation across reboots/updates and
        // preserves pre-selection in the system ringtone picker.
        if (isSystemPersistentSoundUri(source)) {
            deleteStoredSoundFilesLocked(slot)
            return CopyResult.Success(sourceUriString, displayName)
        }

        // Reject unplayable sources up front instead of persisting a known-broken pick.
        if (sourceRingtone == null) return CopyResult.UnplayableSource

        // MIME comes from an arbitrary content provider; resolve a safe audio extension from the
        // MIME type or display name so FileProvider reports an audio MIME type instead of ".bin".
        val extension = resolveAudioExtension(
            mimeType = context.contentResolver.getType(source),
            displayName = openableDisplayName,
            sourceLastPathSegment = source.lastPathSegment,
        )

        val slotBase = slotBaseFor(slot)

        val dir = File(context.filesDir, DIRECTORY_NAME).apply { mkdirs() }
        val tmpFile = File(dir, "$slotBase.tmp").also { if (it.exists()) it.delete() }
        val finalFile = File(dir, "$slotBase.$extension")

        val inputStream = context.contentResolver.openInputStream(source)
            ?: return CopyResult.UnplayableSource
        val bytesCopied = try {
            inputStream.use { input -> tmpFile.outputStream().buffered().use { out -> input.copyToCapped(out, MAX_BYTES) } }
        } catch (_: SizeLimitExceeded) {
            tmpFile.delete()
            Timber.w("Notification sound copy aborted: source exceeds %d bytes (slot=%s)", MAX_BYTES, slot)
            return CopyResult.FileTooLarge
        }

        // The finally below guarantees the temp file doesn't outlive a thrown probe / rename.
        var committed = false
        try {
            if (bytesCopied == 0L) {
                return CopyResult.UnplayableCopy
            }
            // Probe through the FileProvider URI we'll actually persist (catches torn writes
            // and OEM codec quirks).
            val fileProviderUri = FileProvider.getUriForFile(
                context,
                context.notificationSoundFileProviderAuthority(),
                tmpFile,
            )
            if (RingtoneManager.getRingtone(context, fileProviderUri) == null) {
                return CopyResult.UnplayableCopy
            }

            // Sweep all `<slot>.*` so an extension change between picks doesn't leak orphans.
            dir.listFiles { f -> f.isFile && f.name.startsWith("$slotBase.") && f.name != tmpFile.name }
                ?.forEach { stale ->
                    if (!stale.delete()) {
                        Timber.w("Could not remove stale slot file %s", stale.name)
                    }
                }
            if (!tmpFile.renameTo(finalFile)) {
                return CopyResult.Failure(IOException("Could not rename temp file to ${finalFile.name}"))
            }
            committed = true

            val finalUri = FileProvider.getUriForFile(
                context,
                context.notificationSoundFileProviderAuthority(),
                finalFile,
            )
            Timber.d("Notification sound copied: slot=%s bytes=%d", slot, bytesCopied)
            return CopyResult.Success(finalUri.toString(), displayName)
        } finally {
            if (!committed) tmpFile.delete()
        }
    }

    private fun queryOpenableDisplayName(uri: Uri): String? {
        return runCatchingExceptions {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst() && cursor.columnCount > 0) {
                        cursor.getString(0)?.takeUnless { it.isBlank() }
                    } else {
                        null
                    }
                }
        }.getOrNull()
    }
}

private val ALLOWED_EXTENSION_PATTERN = Regex("^[a-z0-9]{1,8}$")

private val CANONICAL_AUDIO_EXTENSIONS = mapOf(
    "audio/ogg" to "ogg",
    "application/ogg" to "ogg",
    "audio/mpeg" to "mp3",
    "audio/mp3" to "mp3",
    "audio/mp4" to "m4a",
    "audio/x-m4a" to "m4a",
    "audio/m4a" to "m4a",
    "audio/wav" to "wav",
    "audio/x-wav" to "wav",
    "audio/flac" to "flac",
    "audio/x-flac" to "flac",
    "audio/aac" to "aac",
    "audio/opus" to "opus",
    "audio/amr" to "amr",
    "audio/midi" to "mid",
    "audio/x-midi" to "mid",
)

/**
 * Returns true for system-owned ringtone/notification URIs (`content://media/internal/...` and
 * `content://settings/system/...`) that system_server and SystemUI can always read natively
 * without copying into our app-private FileProvider.
 */
internal fun isSystemPersistentSoundUri(uri: Uri): Boolean {
    if (uri.scheme != ContentResolver.SCHEME_CONTENT) return false
    val firstSegment = uri.pathSegments.firstOrNull()
    return when (uri.host) {
        "media" -> firstSegment == "internal"
        "settings" -> firstSegment == "system"
        else -> false
    }
}

/**
 * Resolves a safe file extension for a copied notification sound so FileProvider reports a real
 * audio MIME type instead of `application/octet-stream` (`.bin`).
 */
internal fun resolveAudioExtension(
    mimeType: String?,
    displayName: String?,
    sourceLastPathSegment: String?,
): String {
    val mimeMap = MimeTypeMap.getSingleton()
    val normalizedMime = mimeType?.substringBefore(';')?.trim()?.lowercase()
    CANONICAL_AUDIO_EXTENSIONS[normalizedMime]?.let { return it }

    val fromMime = normalizedMime
        ?.takeIf { it.startsWith("audio/") || it == "application/ogg" }
        ?.let { mimeMap.getExtensionFromMimeType(it) }
        ?.lowercase()
        ?.takeIf { it.isNotBlank() && mimeMap.hasExtension(it) }
    if (fromMime != null) return fromMime

    val fromName = extractAudioExtension(displayName, mimeMap)
        ?: extractAudioExtension(sourceLastPathSegment, mimeMap)
    return fromName ?: FALLBACK_EXTENSION
}

private fun extractAudioExtension(candidate: String?, mimeMap: MimeTypeMap): String? {
    val name = candidate?.substringAfterLast('/') ?: return null
    val dotIndex = name.lastIndexOf('.')
    if (dotIndex <= 0 || dotIndex >= name.lastIndex) return null
    val ext = name.substring(dotIndex + 1).lowercase()
    if (!ALLOWED_EXTENSION_PATTERN.matches(ext)) return null
    if (ext in CANONICAL_AUDIO_EXTENSIONS.values) return ext
    val mappedMime = mimeMap.getMimeTypeFromExtension(ext) ?: return null
    return ext.takeIf { mappedMime.startsWith("audio/") || mappedMime == "application/ogg" }
}

internal fun sanitizeDisplayName(raw: String): String? {
    // Display name comes from a foreign content provider; strip C0 / DEL control characters and
    // cap length so a hostile or malformed value can't bloat persisted state or break UI rendering.
    val cleaned = buildString(raw.length.coerceAtMost(MAX_DISPLAY_NAME_LENGTH)) {
        for (ch in raw) {
            if (length >= MAX_DISPLAY_NAME_LENGTH) break
            if (ch.code >= 0x20 && ch.code != 0x7F) append(ch)
        }
    }.trim()
    return cleaned.takeUnless { it.isEmpty() }
}

private class SizeLimitExceeded : IOException("Sound source exceeds the configured size limit")

private fun InputStream.copyToCapped(out: java.io.OutputStream, maxBytes: Long): Long {
    val buffer = ByteArray(COPY_BUFFER_SIZE)
    var totalBytes = 0L
    while (true) {
        val read = read(buffer)
        if (read == -1) break
        totalBytes += read
        if (totalBytes > maxBytes) throw SizeLimitExceeded()
        out.write(buffer, 0, read)
    }
    out.flush()
    return totalBytes
}
