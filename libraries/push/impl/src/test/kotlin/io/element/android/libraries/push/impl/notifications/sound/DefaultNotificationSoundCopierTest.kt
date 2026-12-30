/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.push.impl.notifications.sound

import android.content.Context
import androidx.core.net.toUri
import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.push.api.notifications.sound.NotificationSoundCopier
import io.element.android.tests.testutils.robolectric.RobolectricTest
import io.element.android.tests.testutils.testCoroutineDispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import java.io.File

class DefaultNotificationSoundCopierTest : RobolectricTest() {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Test
    fun `sanitizeDisplayName - trims surrounding whitespace`() {
        assertThat(sanitizeDisplayName("  Hello World  ")).isEqualTo("Hello World")
    }

    @Test
    fun `sanitizeDisplayName - DEL and control characters are dropped`() {
        // Build the raw string programmatically — embedding control chars as source-file bytes
        // doesn't survive editor / tool round-tripping reliably.
        val bel = 0x07.toChar()
        val tab = 0x09.toChar()
        val newline = 0x0A.toChar()
        val del = 0x7F.toChar()
        val raw = "${bel}Hello$tab${newline}World$del"
        assertThat(sanitizeDisplayName(raw)).isEqualTo("HelloWorld")
    }

    @Test
    fun `sanitizeDisplayName - truncates oversized input to 256 chars`() {
        val long = "x".repeat(500)
        val sanitized = sanitizeDisplayName(long)
        assertThat(sanitized).isNotNull()
        assertThat(sanitized!!.length).isEqualTo(256)
    }

    @Test
    fun `sanitizeDisplayName - returns null when nothing survives sanitization`() {
        assertThat(sanitizeDisplayName("")).isNull()
        assertThat(sanitizeDisplayName("    ")).isNull()
        val controls = (0..0x1F).joinToString(separator = "") { it.toChar().toString() } + 0x7F.toChar()
        assertThat(sanitizeDisplayName(controls)).isNull()
    }

    @Test
    fun `sanitizeDisplayName - preserves unicode beyond ASCII`() {
        val input = "Element Tone " + 0x266A.toChar()
        assertThat(sanitizeDisplayName(input)).isEqualTo(input)
    }

    @Test
    fun `copyToAppFiles - rejects file scheme`() = runTest {
        val copier = DefaultNotificationSoundCopier(context, testCoroutineDispatchers())
        val result = copier.copyToAppFiles("file:///tmp/evil.mp3", NotificationSoundCopier.SoundSlot.Message)
        assertThat(result).isEqualTo(NotificationSoundCopier.CopyResult.UnplayableSource)
    }

    @Test
    fun `copyToAppFiles - rejects http scheme`() = runTest {
        val copier = DefaultNotificationSoundCopier(context, testCoroutineDispatchers())
        val result = copier.copyToAppFiles("https://attacker.example.com/sound.mp3", NotificationSoundCopier.SoundSlot.Call)
        assertThat(result).isEqualTo(NotificationSoundCopier.CopyResult.UnplayableSource)
    }

    @Test
    fun `copyToAppFiles - rejects URI without a scheme`() = runTest {
        val copier = DefaultNotificationSoundCopier(context, testCoroutineDispatchers())
        val result = copier.copyToAppFiles("not-a-real-uri", NotificationSoundCopier.SoundSlot.Message)
        assertThat(result).isEqualTo(NotificationSoundCopier.CopyResult.UnplayableSource)
    }

    @Test
    fun `isSystemPersistentSoundUri - accepts internal media and system settings URIs`() {
        assertThat(isSystemPersistentSoundUri("content://media/internal/audio/media/42".toUri())).isTrue()
        assertThat(isSystemPersistentSoundUri("content://media/internal/audio/media/42?title=Spaceline&canonical=1".toUri())).isTrue()
        assertThat(isSystemPersistentSoundUri("content://0@media/internal/audio/media/42".toUri())).isTrue()
        assertThat(isSystemPersistentSoundUri("content://settings/system/notification_sound".toUri())).isTrue()
        assertThat(isSystemPersistentSoundUri("content://settings/system/ringtone".toUri())).isTrue()
    }

    @Test
    fun `isSystemPersistentSoundUri - rejects non-system URIs`() {
        assertThat(isSystemPersistentSoundUri("content://media/external/audio/media/99".toUri())).isFalse()
        assertThat(isSystemPersistentSoundUri("content://media/external_primary/audio/media/99".toUri())).isFalse()
        assertThat(isSystemPersistentSoundUri("content://com.android.providers.downloads.documents/document/12".toUri())).isFalse()
        assertThat(isSystemPersistentSoundUri("content://io.element.android.x.fileprovider/notification_sounds/message_sound.ogg".toUri())).isFalse()
        assertThat(isSystemPersistentSoundUri("android.resource://io.element.android.x/raw/message".toUri())).isFalse()
    }

    @Test
    fun `resolveAudioExtension - prefers canonical audio extensions over generic MIME or fallback`() {
        assertThat(resolveAudioExtension("audio/ogg", null, null)).isEqualTo("ogg")
        assertThat(resolveAudioExtension("audio/ogg; codecs=opus", null, null)).isEqualTo("ogg")
        assertThat(resolveAudioExtension("audio/mp4", null, null)).isEqualTo("m4a")
        assertThat(resolveAudioExtension("audio/x-m4a", null, null)).isEqualTo("m4a")
        assertThat(resolveAudioExtension("audio/mpeg", null, null)).isEqualTo("mp3")
        assertThat(resolveAudioExtension("audio/wav", null, null)).isEqualTo("wav")
        assertThat(resolveAudioExtension("audio/flac", null, null)).isEqualTo("flac")
    }

    @Test
    fun `resolveAudioExtension - falls back to validated audio extension from display name or URI path`() {
        assertThat(resolveAudioExtension(null, "My Tone.wav", null)).isEqualTo("wav")
        assertThat(resolveAudioExtension("application/octet-stream", "bell.mp3", null)).isEqualTo("mp3")
        assertThat(resolveAudioExtension(null, null, "audio/chime.ogg")).isEqualTo("ogg")
        assertThat(resolveAudioExtension(null, "notes.txt", null)).isEqualTo("bin")
        assertThat(resolveAudioExtension(null, "../evil.exe", null)).isEqualTo("bin")
    }

    @Test
    fun `copyToAppFiles - keeps system persistent URI directly and removes stale slot file`() = runTest {
        val dir = File(context.filesDir, "notification_sounds").apply { mkdirs() }
        val staleFile = File(dir, "message_sound.bin").apply { writeText("stale") }
        val systemUri = "content://media/internal/audio/media/42"
        val copier = DefaultNotificationSoundCopier(context, testCoroutineDispatchers())

        val result = copier.copyToAppFiles(systemUri, NotificationSoundCopier.SoundSlot.Message)

        assertThat(result).isInstanceOf(NotificationSoundCopier.CopyResult.Success::class.java)
        assertThat((result as NotificationSoundCopier.CopyResult.Success).fileProviderUriString).isEqualTo(systemUri)
        assertThat(staleFile.exists()).isFalse()
    }
}
