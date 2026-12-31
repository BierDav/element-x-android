/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.preferences.impl.store

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import io.element.android.libraries.core.meta.BuildMeta
import io.element.android.libraries.core.meta.BuildType
import io.element.android.libraries.matrix.api.media.MediaPreviewValue
import io.element.android.libraries.matrix.api.tracing.LogLevel
import io.element.android.libraries.matrix.api.tracing.TraceLogPack
import io.element.android.libraries.preferences.api.store.AppPreferencesStore
import io.element.android.libraries.preferences.api.store.ChatAppearance
import io.element.android.libraries.preferences.api.store.ChatListFilter
import io.element.android.libraries.preferences.api.store.LocallyPinnedMessage
import io.element.android.libraries.preferences.api.store.MessageTextSize
import io.element.android.libraries.preferences.api.store.NotificationSound
import io.element.android.libraries.preferences.api.store.NotificationSound.Companion.toStored
import io.element.android.libraries.preferences.api.store.NotificationSoundChannelConfig
import io.element.android.libraries.preferences.api.store.PreferenceDataStoreFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val developerModeKey = booleanPreferencesKey("developerMode")
private val customElementCallBaseUrlKey = stringPreferencesKey("elementCallBaseUrl")
private val themeKey = stringPreferencesKey("theme")
private val messageTextSizeKey = intPreferencesKey("messageTextSize")
private val hideInviteAvatarsKey = booleanPreferencesKey("hideInviteAvatars")
private val otherAccountsExpandedKey = booleanPreferencesKey("otherAccountsExpanded")
private val timelineMediaPreviewValueKey = stringPreferencesKey("timelineMediaPreviewValue")
private val liveLocationMinimumDistanceUpdateKey = intPreferencesKey("liveLocationMinimumDistanceUpdate")
private val logLevelKey = stringPreferencesKey("logLevel")
private val traceLogPacksKey = stringPreferencesKey("traceLogPacks")
private val homeserverHistoryKey = stringPreferencesKey("homeserverHistory")
private val messageSoundUriKey = stringPreferencesKey("notificationMessageSoundUri")
private val messageSoundChannelVersionKey = intPreferencesKey("notificationMessageSoundChannelVersion")
private val messageSoundDisplayNameKey = stringPreferencesKey("notificationMessageSoundDisplayName")
private val callRingtoneUriKey = stringPreferencesKey("notificationCallRingtoneUri")
private val callRingtoneChannelVersionKey = intPreferencesKey("notificationCallRingtoneChannelVersion")
private val callRingtoneDisplayNameKey = stringPreferencesKey("notificationCallRingtoneDisplayName")
private val defaultChatWallpaperKey = stringPreferencesKey("defaultChatWallpaper")
private val chatWallpaperDimmingKey = floatPreferencesKey("chatWallpaperDimming")

private val chatGlowRadiusKey = intPreferencesKey("chatGlowRadius")
private val chatGlowOpacityKey = floatPreferencesKey("chatGlowOpacity")
private val incomingBubbleColorKey = intPreferencesKey("incomingBubbleColor")
private val outgoingBubbleColorKey = intPreferencesKey("outgoingBubbleColor")
private val incomingTextColorKey = intPreferencesKey("incomingTextColor")
private val outgoingTextColorKey = intPreferencesKey("outgoingTextColor")
private val nameSuffixRegexKey = stringPreferencesKey("nameSuffixRegex")
private val hiddenChatListFiltersKey = stringSetPreferencesKey("hiddenChatListFilters")

private val spacesTabVisibleKey = booleanPreferencesKey("spacesTabVisible")

// Each entry is "<timestamp>|<event id>"
private fun locallyPinnedMessagesKey(roomId: String) = stringSetPreferencesKey("locallyPinnedMessages_$roomId")

private fun roomChatWallpaperKey(roomId: String) = stringPreferencesKey("roomChatWallpaper_$roomId")

private const val DEFAULT_CHAT_WALLPAPER_DIMMING = 0.25f
private const val MAX_CHAT_WALLPAPER_DIMMING = 0.75f

// URLs never contain a newline, so it is a safe delimiter to persist an ordered list in a single String.
private const val HOMESERVER_HISTORY_DELIMITER = "\n"
private const val MAX_HOMESERVER_HISTORY_SIZE = 20

@ContributesBinding(AppScope::class)
class DefaultAppPreferencesStore(
    private val buildMeta: BuildMeta,
    preferenceDataStoreFactory: PreferenceDataStoreFactory,
) : AppPreferencesStore {
    private val store = preferenceDataStoreFactory.create("elementx_preferences")

    override suspend fun setDeveloperModeEnabled(enabled: Boolean) {
        store.edit { prefs ->
            prefs[developerModeKey] = enabled
        }
    }

    override fun isDeveloperModeEnabledFlow(): Flow<Boolean> {
        return store.data.map { prefs ->
            // disabled by default on release and nightly, enabled by default on debug
            prefs[developerModeKey] ?: (buildMeta.buildType == BuildType.DEBUG)
        }
    }

    override suspend fun setCustomElementCallBaseUrl(string: String?) {
        store.edit { prefs ->
            if (string != null) {
                prefs[customElementCallBaseUrlKey] = string
            } else {
                prefs.remove(customElementCallBaseUrlKey)
            }
        }
    }

    override fun getCustomElementCallBaseUrlFlow(): Flow<String?> {
        return store.data.map { prefs ->
            prefs[customElementCallBaseUrlKey]
        }
    }

    override suspend fun setTheme(theme: String) {
        store.edit { prefs ->
            prefs[themeKey] = theme
        }
    }

    override fun getThemeFlow(): Flow<String?> {
        return store.data.map { prefs ->
            prefs[themeKey]
        }
    }

    override suspend fun setMessageTextSize(sizeSp: Int) {
        store.edit { prefs ->
            prefs[messageTextSizeKey] = sizeSp.coerceIn(MessageTextSize.range)
        }
    }

    override fun getMessageTextSizeFlow(): Flow<Int> {
        return store.data.map { prefs ->
            // Coerce on read too, so a value written by another version still lands in a size we can render.
            prefs[messageTextSizeKey]?.coerceIn(MessageTextSize.range) ?: MessageTextSize.DEFAULT
        }
    }

    override suspend fun setOtherAccountsExpanded(expanded: Boolean) {
        store.edit { prefs ->
            prefs[otherAccountsExpandedKey] = expanded
        }
    }

    override fun isOtherAccountsExpandedFlow(): Flow<Boolean> {
        return store.data.map { prefs ->
            prefs[otherAccountsExpandedKey] ?: true
        }
    }

    override suspend fun setLiveLocationMinimumDistanceInMetersUpdate(value: Int) {
        store.edit { prefs ->
            prefs[liveLocationMinimumDistanceUpdateKey] = value
        }
    }

    override fun getLiveLocationMinimumDistanceInMetersUpdateFlow(): Flow<Int> {
        return store.data.map { prefs ->
            prefs[liveLocationMinimumDistanceUpdateKey] ?: 10
        }
    }

    @Deprecated("Use MediaPreviewService instead. Kept only for migration.")
    override fun getHideInviteAvatarsFlow(): Flow<Boolean?> {
        return store.data.map { prefs ->
            prefs[hideInviteAvatarsKey]
        }
    }

    @Deprecated("Use MediaPreviewService instead. Kept only for migration.")
    override suspend fun setHideInviteAvatars(hide: Boolean?) {
        store.edit { prefs ->
            if (hide != null) {
                prefs[hideInviteAvatarsKey] = hide
            } else {
                prefs.remove(hideInviteAvatarsKey)
            }
        }
    }

    @Deprecated("Use MediaPreviewService instead. Kept only for migration.")
    override suspend fun setTimelineMediaPreviewValue(mediaPreviewValue: MediaPreviewValue?) {
        store.edit { prefs ->
            if (mediaPreviewValue != null) {
                prefs[timelineMediaPreviewValueKey] = mediaPreviewValue.name
            } else {
                prefs.remove(timelineMediaPreviewValueKey)
            }
        }
    }

    @Deprecated("Use MediaPreviewService instead. Kept only for migration.")
    override fun getTimelineMediaPreviewValueFlow(): Flow<MediaPreviewValue?> {
        return store.data.map { prefs ->
            prefs[timelineMediaPreviewValueKey]?.let { MediaPreviewValue.valueOf(it) }
        }
    }

    override suspend fun setTracingLogLevel(logLevel: LogLevel) {
        store.edit { prefs ->
            prefs[logLevelKey] = logLevel.name
        }
    }

    override fun getTracingLogLevelFlow(): Flow<LogLevel> {
        return store.data.map { prefs ->
            prefs[logLevelKey]?.let { LogLevel.valueOf(it) } ?: buildMeta.defaultLogLevel()
        }
    }

    override suspend fun setTracingLogPacks(targets: Set<TraceLogPack>) {
        val value = targets.joinToString(",") { it.key }
        store.edit { prefs ->
            prefs[traceLogPacksKey] = value
        }
    }

    override fun getTracingLogPacksFlow(): Flow<Set<TraceLogPack>> {
        return store.data.map { prefs ->
            prefs[traceLogPacksKey]
                ?.split(",")
                ?.mapNotNull { value -> TraceLogPack.entries.find { it.key == value } }
                ?.toSet()
                .orEmpty()
        }
    }

    override fun getHomeserverHistoryFlow(): Flow<List<String>> {
        return store.data.map { prefs -> prefs.readHomeserverHistory() }
    }

    override suspend fun addHomeserverToHistory(url: String) {
        val normalized = url.trim().lowercase()
        if (normalized.isEmpty()) return
        store.edit { prefs ->
            val updated = (listOf(normalized) + prefs.readHomeserverHistory().filter { it != normalized })
                .take(MAX_HOMESERVER_HISTORY_SIZE)
            prefs[homeserverHistoryKey] = updated.joinToString(HOMESERVER_HISTORY_DELIMITER)
        }
    }

    override fun getMessageSoundFlow(): Flow<NotificationSound> {
        return store.data.map { prefs -> NotificationSound.fromStored(prefs[messageSoundUriKey]) }
    }

    override suspend fun setMessageSoundAndIncrementVersion(sound: NotificationSound, title: String?): Int {
        var newVersion = 0
        store.edit { prefs ->
            val stored = sound.toStored()
            if (stored != null) {
                prefs[messageSoundUriKey] = stored
            } else {
                prefs.remove(messageSoundUriKey)
            }
            // Clear title on non-Custom so the picker doesn't show a stale label after a revert.
            if (sound is NotificationSound.Custom && !title.isNullOrBlank()) {
                prefs[messageSoundDisplayNameKey] = title
            } else {
                prefs.remove(messageSoundDisplayNameKey)
            }
            newVersion = (prefs[messageSoundChannelVersionKey] ?: 0) + 1
            prefs[messageSoundChannelVersionKey] = newVersion
        }
        return newVersion
    }

    override fun getMessageSoundDisplayNameFlow(): Flow<String?> {
        return store.data.map { prefs -> prefs[messageSoundDisplayNameKey] }
    }

    override fun getCallRingtoneFlow(): Flow<NotificationSound> {
        return store.data.map { prefs -> NotificationSound.fromStored(prefs[callRingtoneUriKey]) }
    }

    override suspend fun setCallRingtoneAndIncrementVersion(sound: NotificationSound, title: String?): Int {
        var newVersion = 0
        store.edit { prefs ->
            val stored = sound.toStored()
            if (stored != null) {
                prefs[callRingtoneUriKey] = stored
            } else {
                prefs.remove(callRingtoneUriKey)
            }
            if (sound is NotificationSound.Custom && !title.isNullOrBlank()) {
                prefs[callRingtoneDisplayNameKey] = title
            } else {
                prefs.remove(callRingtoneDisplayNameKey)
            }
            newVersion = (prefs[callRingtoneChannelVersionKey] ?: 0) + 1
            prefs[callRingtoneChannelVersionKey] = newVersion
        }
        return newVersion
    }

    override fun getCallRingtoneDisplayNameFlow(): Flow<String?> {
        return store.data.map { prefs -> prefs[callRingtoneDisplayNameKey] }
    }

    override suspend fun getNotificationSoundChannelConfig(): NotificationSoundChannelConfig {
        val prefs = store.data.first()
        return NotificationSoundChannelConfig(
            messageSound = NotificationSound.fromStored(prefs[messageSoundUriKey]),
            messageSoundVersion = prefs[messageSoundChannelVersionKey] ?: 0,
            messageSoundDisplayName = prefs[messageSoundDisplayNameKey],
            callRingtone = NotificationSound.fromStored(prefs[callRingtoneUriKey]),
            callRingtoneVersion = prefs[callRingtoneChannelVersionKey] ?: 0,
            callRingtoneDisplayName = prefs[callRingtoneDisplayNameKey],
        )
    }

    override fun getDefaultChatWallpaperFlow(): Flow<String?> {
        return store.data.map { prefs -> prefs[defaultChatWallpaperKey] }
    }

    override suspend fun setDefaultChatWallpaper(value: String?) {
        store.edit { prefs ->
            if (value.isNullOrBlank()) {
                prefs.remove(defaultChatWallpaperKey)
            } else {
                prefs[defaultChatWallpaperKey] = value
            }
        }
    }

    override fun getRoomChatWallpaperFlow(roomId: String): Flow<String?> {
        val key = roomChatWallpaperKey(roomId)
        return store.data.map { prefs -> prefs[key] }
    }

    override suspend fun setRoomChatWallpaper(roomId: String, value: String?) {
        val key = roomChatWallpaperKey(roomId)
        store.edit { prefs ->
            if (value.isNullOrBlank()) {
                prefs.remove(key)
            } else {
                prefs[key] = value
            }
        }
    }

    override fun getChatWallpaperDimmingFlow(): Flow<Float> {
        return store.data.map { prefs ->
            (prefs[chatWallpaperDimmingKey] ?: DEFAULT_CHAT_WALLPAPER_DIMMING)
                .coerceIn(0f, MAX_CHAT_WALLPAPER_DIMMING)
        }
    }

    override suspend fun setChatWallpaperDimming(dimming: Float) {
        store.edit { prefs ->
            prefs[chatWallpaperDimmingKey] = dimming.coerceIn(0f, MAX_CHAT_WALLPAPER_DIMMING)
        }
    }

    override fun getChatAppearanceFlow(): Flow<ChatAppearance> {
        return store.data.map { prefs ->
            ChatAppearance(
                glowRadiusDp = (prefs[chatGlowRadiusKey] ?: ChatAppearance.DEFAULT_GLOW_RADIUS_DP).coerceIn(0, ChatAppearance.MAX_GLOW_RADIUS_DP),
                glowOpacity = (prefs[chatGlowOpacityKey] ?: ChatAppearance.DEFAULT_GLOW_OPACITY).coerceIn(0f, 1f),
                incomingBubbleColor = prefs[incomingBubbleColorKey],
                outgoingBubbleColor = prefs[outgoingBubbleColorKey],
                incomingTextColor = prefs[incomingTextColorKey],
                outgoingTextColor = prefs[outgoingTextColorKey],
            )
        }
    }

    override suspend fun setChatAppearance(appearance: ChatAppearance) {
        store.edit { prefs ->
            fun setOrRemove(key: Preferences.Key<Int>, value: Int?) {
                if (value == null) prefs.remove(key) else prefs[key] = value
            }
            prefs[chatGlowRadiusKey] = appearance.glowRadiusDp.coerceIn(0, ChatAppearance.MAX_GLOW_RADIUS_DP)
            prefs[chatGlowOpacityKey] = appearance.glowOpacity.coerceIn(0f, 1f)
            setOrRemove(incomingBubbleColorKey, appearance.incomingBubbleColor)
            setOrRemove(outgoingBubbleColorKey, appearance.outgoingBubbleColor)
            setOrRemove(incomingTextColorKey, appearance.incomingTextColor)
            setOrRemove(outgoingTextColorKey, appearance.outgoingTextColor)
        }
    }

    override fun getHiddenChatListFiltersFlow(): Flow<Set<ChatListFilter>> {
        return store.data.map { prefs ->
            val names = prefs[hiddenChatListFiltersKey].orEmpty()
            ChatListFilter.entries.filter { it.name in names }.toSet()
        }
    }

    override suspend fun setChatListFilterHidden(filter: ChatListFilter, hidden: Boolean) {
        store.edit { prefs ->
            val names = prefs[hiddenChatListFiltersKey].orEmpty()
            prefs[hiddenChatListFiltersKey] = if (hidden) names + filter.name else names - filter.name
        }
    }

    override fun getNameSuffixRegexFlow(): Flow<String?> = store.data.map { it[nameSuffixRegexKey] }.distinctUntilChanged()

    override suspend fun setNameSuffixRegex(expression: String?) {
        store.edit { prefs ->
            if (expression == null) prefs.remove(nameSuffixRegexKey) else prefs[nameSuffixRegexKey] = expression
        }
    }

    override fun isSpacesTabVisibleFlow(): Flow<Boolean> {
        return store.data.map { prefs -> prefs[spacesTabVisibleKey] ?: true }
    }

    override suspend fun setSpacesTabVisible(visible: Boolean) {
        store.edit { prefs -> prefs[spacesTabVisibleKey] = visible }
    }

    override fun getLocallyPinnedMessagesFlow(roomId: String): Flow<List<LocallyPinnedMessage>> {
        val key = locallyPinnedMessagesKey(roomId)
        return store.data
            .map { prefs -> prefs[key].orEmpty() }
            .distinctUntilChanged()
            .map { entries ->
                entries.mapNotNull { entry ->
                    val timestamp = entry.substringBefore('|').toLongOrNull() ?: return@mapNotNull null
                    LocallyPinnedMessage(eventId = entry.substringAfter('|'), timestamp = timestamp)
                }
            }
    }

    override suspend fun setMessageLocallyPinned(roomId: String, eventId: String, timestamp: Long, pinned: Boolean) {
        val key = locallyPinnedMessagesKey(roomId)
        store.edit { prefs ->
            val others = prefs[key].orEmpty().filterNot { it.substringAfter('|') == eventId }.toSet()
            prefs[key] = if (pinned) others + "$timestamp|$eventId" else others
        }
    }

    override suspend fun reset() {
        store.edit { it.clear() }
    }
}

private fun Preferences.readHomeserverHistory(): List<String> {
    return this[homeserverHistoryKey]
        ?.split(HOMESERVER_HISTORY_DELIMITER)
        ?.filter { it.isNotEmpty() }
        .orEmpty()
}

private fun BuildMeta.defaultLogLevel(): LogLevel {
    return when (buildType) {
        // People also use the development build every day, and tracing makes the SDK slow. It can be turned on in the settings.
        BuildType.DEBUG -> LogLevel.DEBUG
        BuildType.NIGHTLY -> LogLevel.DEBUG
        BuildType.RELEASE -> LogLevel.INFO
    }
}
