/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2024, 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.push.impl.notifications.channels

import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import com.google.common.truth.Truth.assertThat
import io.element.android.features.enterprise.api.EnterpriseService
import io.element.android.features.enterprise.test.FakeEnterpriseService
import io.element.android.libraries.core.coroutine.CoroutineDispatchers
import io.element.android.libraries.matrix.test.A_SESSION_ID
import io.element.android.libraries.preferences.api.store.AppPreferencesStore
import io.element.android.libraries.preferences.api.store.NotificationSound
import io.element.android.libraries.preferences.test.InMemoryAppPreferencesStore
import io.element.android.services.toolbox.test.strings.FakeStringProvider
import io.element.android.tests.testutils.robolectric.RobolectricTest
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

class NotificationChannelsTest : RobolectricTest() {
    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `init - creates notification channels and migrates old ones`() {
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
        }

        createNotificationChannels(notificationManager = notificationManager)

        verify { notificationManager.createNotificationChannel(any<NotificationChannelCompat>()) }
        verify { notificationManager.deleteNotificationChannel(any<String>()) }
    }

    @Test
    fun `getChannelForIncomingCall - returns the right channel`() {
        val notificationChannels = createNotificationChannels()

        val ringingChannel = notificationChannels.getChannelForIncomingCall(ring = true)
        assertThat(ringingChannel).isEqualTo(RINGING_CALL_NOTIFICATION_CHANNEL_ID_BASE)

        val normalChannel = notificationChannels.getChannelForIncomingCall(ring = false)
        assertThat(normalChannel).isEqualTo(CALL_NOTIFICATION_CHANNEL_ID)
    }

    @Test
    fun `getChannelIdForMessage - returns the right channel`() {
        val notificationChannels = createNotificationChannels(
            enterpriseService = FakeEnterpriseService(
                getNoisyNotificationChannelIdResult = { null }
            ),
        )
        assertThat(notificationChannels.getChannelIdForMessage(sessionId = A_SESSION_ID, noisy = true))
            .isEqualTo(NOISY_NOTIFICATION_CHANNEL_ID_BASE)
        assertThat(notificationChannels.getChannelIdForMessage(sessionId = A_SESSION_ID, noisy = false))
            .isEqualTo(SILENT_NOTIFICATION_CHANNEL_ID)
    }

    @Test
    fun `getChannelIdForMessage - returns the right channel when enterprise service override the result`() {
        val notificationChannels = createNotificationChannels(
            enterpriseService = FakeEnterpriseService(
                getNoisyNotificationChannelIdResult = { "A_CHANNEL_ID" }
            ),
        )
        assertThat(notificationChannels.getChannelIdForMessage(sessionId = A_SESSION_ID, noisy = true))
            .isEqualTo("A_CHANNEL_ID")
        assertThat(notificationChannels.getChannelIdForMessage(sessionId = A_SESSION_ID, noisy = false))
            .isEqualTo(SILENT_NOTIFICATION_CHANNEL_ID)
    }

    @Test
    fun `getChannelIdForTest - returns the right channel`() {
        val notificationChannels = createNotificationChannels()

        assertThat(notificationChannels.getChannelIdForTest()).isEqualTo(NOISY_NOTIFICATION_CHANNEL_ID_BASE)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `init - reads persisted message version and seeds versioned channel id`() {
        val notificationChannels = createNotificationChannels(
            appPreferencesStore = InMemoryAppPreferencesStore(messageSoundChannelVersion = 3),
            enterpriseService = FakeEnterpriseService(getNoisyNotificationChannelIdResult = { null }),
        )
        assertThat(notificationChannels.getChannelIdForTest()).isEqualTo("${NOISY_NOTIFICATION_CHANNEL_ID_BASE}_v3")
        assertThat(notificationChannels.getChannelIdForMessage(sessionId = A_SESSION_ID, noisy = true))
            .isEqualTo("${NOISY_NOTIFICATION_CHANNEL_ID_BASE}_v3")
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `init - reads persisted call ringtone version and seeds versioned channel id`() {
        val notificationChannels = createNotificationChannels(
            appPreferencesStore = InMemoryAppPreferencesStore(callRingtoneChannelVersion = 2),
        )
        assertThat(notificationChannels.getChannelForIncomingCall(ring = true))
            .isEqualTo("${RINGING_CALL_NOTIFICATION_CHANNEL_ID_BASE}_v2")
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `recreateNoisyChannel - creates new versioned channel and updates current id`() {
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
        }
        val channels = createNotificationChannels(notificationManager = notificationManager)

        channels.recreateNoisyChannel(sound = NotificationSound.Custom("content://media/internal/audio/media/42"), version = 7)

        val expectedId = "${NOISY_NOTIFICATION_CHANNEL_ID_BASE}_v7"
        assertThat(channels.getChannelIdForTest()).isEqualTo(expectedId)
        verify { notificationManager.createNotificationChannel(match<NotificationChannelCompat> { it.id == expectedId }) }
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `recreateNoisyChannel - Silent produces channel with no sound`() {
        val captured = slot<NotificationChannelCompat>()
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
            every { createNotificationChannel(capture(captured)) } returns Unit
        }
        val channels = createNotificationChannels(notificationManager = notificationManager)

        channels.recreateNoisyChannel(sound = NotificationSound.Silent, version = 1)

        // The last captured channel (the recreated one) should have a null sound and the new id.
        assertThat(captured.captured.id).isEqualTo("${NOISY_NOTIFICATION_CHANNEL_ID_BASE}_v1")
        assertThat(captured.captured.sound).isNull()
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `recreateNoisyChannel - SystemDefault uses Android system notification URI`() {
        val captured = slot<NotificationChannelCompat>()
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
            every { createNotificationChannel(capture(captured)) } returns Unit
        }
        val channels = createNotificationChannels(notificationManager = notificationManager)

        channels.recreateNoisyChannel(sound = NotificationSound.SystemDefault, version = 2)

        assertThat(captured.captured.sound).isEqualTo(Settings.System.DEFAULT_NOTIFICATION_URI)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `recreateNoisyChannel - ElementDefault uses stable bundled message URI`() {
        val captured = slot<NotificationChannelCompat>()
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
            every { createNotificationChannel(capture(captured)) } returns Unit
        }
        val channels = createNotificationChannels(notificationManager = notificationManager)

        channels.recreateNoisyChannel(sound = NotificationSound.ElementDefault, version = 1)

        val context = RuntimeEnvironment.getApplication()
        val expected = "android.resource://${context.packageName}/raw/message".toUri()
        assertThat(captured.captured.sound).isEqualTo(expected)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `recreateNoisyChannel - ElementFade uses stable bundled fade URI`() {
        val captured = slot<NotificationChannelCompat>()
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
            every { createNotificationChannel(capture(captured)) } returns Unit
        }
        val channels = createNotificationChannels(notificationManager = notificationManager)

        channels.recreateNoisyChannel(sound = NotificationSound.ElementFade, version = 1)

        val context = RuntimeEnvironment.getApplication()
        val expected = "android.resource://${context.packageName}/raw/element_fade".toUri()
        assertThat(captured.captured.sound).isEqualTo(expected)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `recreateNoisyChannel - deletes prior versioned channels`() {
        val priorChannel = mockk<android.app.NotificationChannel>(relaxed = true) {
            every { id } returns "${NOISY_NOTIFICATION_CHANNEL_ID_BASE}_v3"
        }
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns listOf(priorChannel)
        }
        val channels = createNotificationChannels(notificationManager = notificationManager)

        channels.recreateNoisyChannel(sound = NotificationSound.SystemDefault, version = 4)

        verify { notificationManager.deleteNotificationChannel("${NOISY_NOTIFICATION_CHANNEL_ID_BASE}_v3") }
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `recreateRingingCallChannel - creates new versioned channel and updates current id`() {
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
        }
        val channels = createNotificationChannels(notificationManager = notificationManager)

        channels.recreateRingingCallChannel(sound = NotificationSound.Custom("content://settings/system/ringtone"), version = 5)

        val expectedId = "${RINGING_CALL_NOTIFICATION_CHANNEL_ID_BASE}_v5"
        assertThat(channels.getChannelForIncomingCall(ring = true)).isEqualTo(expectedId)
        verify { notificationManager.createNotificationChannel(match<NotificationChannelCompat> { it.id == expectedId }) }
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `recreateRingingCallChannel - Silent produces channel with no sound`() {
        val captured = slot<NotificationChannelCompat>()
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
            every { createNotificationChannel(capture(captured)) } returns Unit
        }
        val channels = createNotificationChannels(notificationManager = notificationManager)

        channels.recreateRingingCallChannel(sound = NotificationSound.Silent, version = 1)

        assertThat(captured.captured.id).isEqualTo("${RINGING_CALL_NOTIFICATION_CHANNEL_ID_BASE}_v1")
        assertThat(captured.captured.sound).isNull()
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `recreate noisy then ringing produces both versioned channels with current ids`() {
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
        }
        val channels = createNotificationChannels(notificationManager = notificationManager)

        channels.recreateNoisyChannel(sound = NotificationSound.Custom("content://a"), version = 5)
        channels.recreateRingingCallChannel(sound = NotificationSound.Custom("content://b"), version = 7)

        // Each recreate updates the corresponding currentId independently — the lock guarding
        // recreate* against itself does not interfere across the two channel families.
        assertThat(channels.getChannelIdForTest()).isEqualTo("${NOISY_NOTIFICATION_CHANNEL_ID_BASE}_v5")
        assertThat(channels.getChannelForIncomingCall(ring = true)).isEqualTo("${RINGING_CALL_NOTIFICATION_CHANNEL_ID_BASE}_v7")
        verify { notificationManager.createNotificationChannel(match<NotificationChannelCompat> { it.id == "${NOISY_NOTIFICATION_CHANNEL_ID_BASE}_v5" }) }
        verify {
            notificationManager.createNotificationChannel(
            match<NotificationChannelCompat> { it.id == "${RINGING_CALL_NOTIFICATION_CHANNEL_ID_BASE}_v7" }
        )
        }
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `readNoisyChannelSound - returns Custom for non-default URI`() = runTest {
        val customUri = "content://media/internal/audio/media/42".toUri()
        val channel = mockk<android.app.NotificationChannel>(relaxed = true) {
            every { sound } returns customUri
        }
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
            every { getNotificationChannel(NOISY_NOTIFICATION_CHANNEL_ID_BASE) } returns channel
        }
        val channels = createNotificationChannels(notificationManager = notificationManager)

        val result = channels.readNoisyChannelSound()

        assertThat(result).isEqualTo(NotificationSound.Custom(customUri.toString()))
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `readNoisyChannelSound - classifies the bundled message URI as ElementDefault`() = runTest {
        val context = RuntimeEnvironment.getApplication()
        val ourBundled = "android.resource://${context.packageName}/raw/message".toUri()
        val channel = mockk<android.app.NotificationChannel>(relaxed = true) {
            every { sound } returns ourBundled
        }
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
            every { getNotificationChannel(NOISY_NOTIFICATION_CHANNEL_ID_BASE) } returns channel
        }
        val channels = createNotificationChannels(notificationManager = notificationManager)

        val result = channels.readNoisyChannelSound()

        assertThat(result).isEqualTo(NotificationSound.ElementDefault)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `readNoisyChannelSound - classifies the bundled fade URI as ElementFade`() = runTest {
        val context = RuntimeEnvironment.getApplication()
        val ourFade = "android.resource://${context.packageName}/raw/element_fade".toUri()
        val channel = mockk<android.app.NotificationChannel>(relaxed = true) {
            every { sound } returns ourFade
        }
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
            every { getNotificationChannel(NOISY_NOTIFICATION_CHANNEL_ID_BASE) } returns channel
        }
        val channels = createNotificationChannels(notificationManager = notificationManager)

        val result = channels.readNoisyChannelSound()

        assertThat(result).isEqualTo(NotificationSound.ElementFade)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `readNoisyChannelSound - still classifies legacy numeric bundled message URI as ElementDefault`() = runTest {
        val context = RuntimeEnvironment.getApplication()
        val legacyNumeric = "android.resource://${context.packageName}/${io.element.android.libraries.push.impl.R.raw.message}".toUri()
        val channel = mockk<android.app.NotificationChannel>(relaxed = true) {
            every { sound } returns legacyNumeric
        }
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
            every { getNotificationChannel("${NOISY_NOTIFICATION_CHANNEL_ID_BASE}_v2") } returns channel
        }
        val channels = createNotificationChannels(
            notificationManager = notificationManager,
            appPreferencesStore = InMemoryAppPreferencesStore(
                messageSound = NotificationSound.SystemDefault,
                messageSoundChannelVersion = 2,
            ),
        )

        val result = channels.readNoisyChannelSound()

        assertThat(result).isEqualTo(NotificationSound.ElementDefault)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `readNoisyChannelSound - classifies DEFAULT_NOTIFICATION_URI as SystemDefault`() = runTest {
        val channel = mockk<android.app.NotificationChannel>(relaxed = true) {
            every { sound } returns Settings.System.DEFAULT_NOTIFICATION_URI
        }
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
            every { getNotificationChannel(NOISY_NOTIFICATION_CHANNEL_ID_BASE) } returns channel
        }
        val channels = createNotificationChannels(notificationManager = notificationManager)

        val result = channels.readNoisyChannelSound()

        assertThat(result).isEqualTo(NotificationSound.SystemDefault)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `init - migrates legacy SystemDefault message sound to ElementDefault when version is 0`() = runTest {
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
        }
        val appPreferencesStore = InMemoryAppPreferencesStore(
            messageSound = NotificationSound.SystemDefault,
            messageSoundChannelVersion = 0,
        )

        createNotificationChannels(
            notificationManager = notificationManager,
            appPreferencesStore = appPreferencesStore,
        )

        val config = appPreferencesStore.getNotificationSoundChannelConfig()
        assertThat(config.messageSound).isEqualTo(NotificationSound.ElementDefault)
        assertThat(config.messageSoundVersion).isEqualTo(1)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `init - migration is idempotent across multiple instantiations`() = runTest {
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
        }
        val appPreferencesStore = InMemoryAppPreferencesStore(
            messageSound = NotificationSound.SystemDefault,
            messageSoundChannelVersion = 0,
        )

        // First boot: migrate.
        createNotificationChannels(notificationManager = notificationManager, appPreferencesStore = appPreferencesStore)
        val afterFirst = appPreferencesStore.getNotificationSoundChannelConfig()
        assertThat(afterFirst.messageSound).isEqualTo(NotificationSound.ElementDefault)
        assertThat(afterFirst.messageSoundVersion).isEqualTo(1)

        // Second boot: gate (version == 0) no longer matches, so the version must not bump again.
        createNotificationChannels(notificationManager = notificationManager, appPreferencesStore = appPreferencesStore)
        val afterSecond = appPreferencesStore.getNotificationSoundChannelConfig()
        assertThat(afterSecond.messageSound).isEqualTo(NotificationSound.ElementDefault)
        assertThat(afterSecond.messageSoundVersion).isEqualTo(1)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `init - does not re-migrate when message version is non-zero`() = runTest {
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
        }
        val appPreferencesStore = InMemoryAppPreferencesStore(
            messageSound = NotificationSound.SystemDefault,
            messageSoundChannelVersion = 5,
        )

        createNotificationChannels(
            notificationManager = notificationManager,
            appPreferencesStore = appPreferencesStore,
        )

        val config = appPreferencesStore.getNotificationSoundChannelConfig()
        assertThat(config.messageSound).isEqualTo(NotificationSound.SystemDefault)
        assertThat(config.messageSoundVersion).isEqualTo(5)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `init - does not migrate when persisted message sound is not SystemDefault`() = runTest {
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
        }
        val appPreferencesStore = InMemoryAppPreferencesStore(
            messageSound = NotificationSound.Silent,
            messageSoundChannelVersion = 0,
        )

        createNotificationChannels(
            notificationManager = notificationManager,
            appPreferencesStore = appPreferencesStore,
        )

        val config = appPreferencesStore.getNotificationSoundChannelConfig()
        assertThat(config.messageSound).isEqualTo(NotificationSound.Silent)
        assertThat(config.messageSoundVersion).isEqualTo(0)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `readNoisyChannelSound - returns Silent when channel sound is null`() = runTest {
        val channel = mockk<android.app.NotificationChannel>(relaxed = true) {
            every { sound } returns null
        }
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
            every { getNotificationChannel(NOISY_NOTIFICATION_CHANNEL_ID_BASE) } returns channel
        }
        val channels = createNotificationChannels(notificationManager = notificationManager)

        val result = channels.readNoisyChannelSound()

        assertThat(result).isEqualTo(NotificationSound.Silent)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `readNoisyChannelSound - returns null when channel does not exist`() = runTest {
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
            every { getNotificationChannel(NOISY_NOTIFICATION_CHANNEL_ID_BASE) } returns null
        }
        val channels = createNotificationChannels(notificationManager = notificationManager)

        val result = channels.readNoisyChannelSound()

        assertThat(result).isNull()
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `readRingingCallChannelSound - returns SystemDefault when channel sound matches DEFAULT_RINGTONE_URI`() = runTest {
        val channel = mockk<android.app.NotificationChannel>(relaxed = true) {
            every { sound } returns Settings.System.DEFAULT_RINGTONE_URI
        }
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
            every { getNotificationChannel(RINGING_CALL_NOTIFICATION_CHANNEL_ID_BASE) } returns channel
        }
        val channels = createNotificationChannels(notificationManager = notificationManager)

        val result = channels.readRingingCallChannelSound()

        assertThat(result).isEqualTo(NotificationSound.SystemDefault)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `readRingingCallChannelSound - returns Custom for non-default URI`() = runTest {
        val customUri = "content://media/external/audio/media/9001".toUri()
        val channel = mockk<android.app.NotificationChannel>(relaxed = true) {
            every { sound } returns customUri
        }
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
            every { getNotificationChannel(RINGING_CALL_NOTIFICATION_CHANNEL_ID_BASE) } returns channel
        }
        val channels = createNotificationChannels(notificationManager = notificationManager)

        val result = channels.readRingingCallChannelSound()

        assertThat(result).isEqualTo(NotificationSound.Custom(customUri.toString()))
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `init - repairs legacy numeric bundled message URI to stable URI and is idempotent`() = runTest {
        val context = RuntimeEnvironment.getApplication()
        val legacyNumericUri = "android.resource://${context.packageName}/2131886081".toUri()
        val stableUri = "android.resource://${context.packageName}/raw/message".toUri()
        val legacyChannel = mockk<android.app.NotificationChannel>(relaxed = true) {
            every { id } returns "${NOISY_NOTIFICATION_CHANNEL_ID_BASE}_v1"
            every { sound } returns legacyNumericUri
        }
        val repairedChannel = mockk<android.app.NotificationChannel>(relaxed = true) {
            every { id } returns "${NOISY_NOTIFICATION_CHANNEL_ID_BASE}_v2"
            every { sound } returns stableUri
        }
        val createdChannels = mutableListOf<NotificationChannelCompat>()
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns listOf(legacyChannel)
            every { getNotificationChannel("${NOISY_NOTIFICATION_CHANNEL_ID_BASE}_v1") } returns legacyChannel
            every { getNotificationChannel("${NOISY_NOTIFICATION_CHANNEL_ID_BASE}_v2") } returns repairedChannel
            every { createNotificationChannel(capture(createdChannels)) } returns Unit
        }
        val appPreferencesStore = InMemoryAppPreferencesStore(
            messageSound = NotificationSound.ElementDefault,
            messageSoundChannelVersion = 1,
        )

        val firstBoot = createNotificationChannels(
            notificationManager = notificationManager,
            appPreferencesStore = appPreferencesStore,
        )

        assertThat(firstBoot.getChannelIdForTest()).isEqualTo("${NOISY_NOTIFICATION_CHANNEL_ID_BASE}_v2")
        val afterFirst = appPreferencesStore.getNotificationSoundChannelConfig()
        assertThat(afterFirst.messageSound).isEqualTo(NotificationSound.ElementDefault)
        assertThat(afterFirst.messageSoundVersion).isEqualTo(2)
        val createdNoisy = createdChannels.first { it.id == "${NOISY_NOTIFICATION_CHANNEL_ID_BASE}_v2" }
        assertThat(createdNoisy.sound).isEqualTo(stableUri)
        verify { notificationManager.deleteNotificationChannel("${NOISY_NOTIFICATION_CHANNEL_ID_BASE}_v1") }

        // Second boot sees the stable /raw/message URI and does not bump the channel version again.
        createNotificationChannels(
            notificationManager = notificationManager,
            appPreferencesStore = appPreferencesStore,
        )
        assertThat(appPreferencesStore.getNotificationSoundChannelConfig().messageSoundVersion).isEqualTo(2)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `init - does not override user-customized silent or system tone channel`() = runTest {
        val customSystemUri = "content://media/internal/audio/media/42".toUri()
        val channel = mockk<android.app.NotificationChannel>(relaxed = true) {
            every { sound } returns customSystemUri
        }
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
            every { getNotificationChannel("${NOISY_NOTIFICATION_CHANNEL_ID_BASE}_v2") } returns channel
        }
        val appPreferencesStore = InMemoryAppPreferencesStore(
            messageSound = NotificationSound.ElementDefault,
            messageSoundChannelVersion = 2,
        )

        createNotificationChannels(
            notificationManager = notificationManager,
            appPreferencesStore = appPreferencesStore,
        )

        assertThat(appPreferencesStore.getNotificationSoundChannelConfig().messageSoundVersion).isEqualTo(2)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `init - repairs unreadable own FileProvider noisy channel back to ElementDefault`() = runTest {
        val context = RuntimeEnvironment.getApplication()
        val missingFileUri = "content://${context.packageName}.fileprovider/notification_sounds/message_sound.ogg".toUri()
        val staleFile = File(File(context.filesDir, "notification_sounds"), "message_sound.ogg")
        staleFile.delete()
        val brokenChannel = mockk<android.app.NotificationChannel>(relaxed = true) {
            every { sound } returns missingFileUri
        }
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
            every { getNotificationChannel("${NOISY_NOTIFICATION_CHANNEL_ID_BASE}_v3") } returns brokenChannel
        }
        val appPreferencesStore = InMemoryAppPreferencesStore(
            messageSound = NotificationSound.Custom(missingFileUri.toString()),
            messageSoundChannelVersion = 3,
        )

        val channels = createNotificationChannels(
            notificationManager = notificationManager,
            appPreferencesStore = appPreferencesStore,
        )

        val config = appPreferencesStore.getNotificationSoundChannelConfig()
        assertThat(config.messageSound).isEqualTo(NotificationSound.ElementDefault)
        assertThat(config.messageSoundVersion).isEqualTo(4)
        assertThat(channels.getChannelIdForTest()).isEqualTo("${NOISY_NOTIFICATION_CHANNEL_ID_BASE}_v4")
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `init - repairs unreadable own FileProvider ringing channel back to SystemDefault`() = runTest {
        val context = RuntimeEnvironment.getApplication()
        val missingFileUri = "content://${context.packageName}.fileprovider/notification_sounds/call_sound.ogg".toUri()
        val staleFile = File(File(context.filesDir, "notification_sounds"), "call_sound.ogg")
        staleFile.delete()
        val brokenChannel = mockk<android.app.NotificationChannel>(relaxed = true) {
            every { sound } returns missingFileUri
        }
        val notificationManager = mockk<NotificationManagerCompat>(relaxed = true) {
            every { notificationChannels } returns emptyList()
            every { getNotificationChannel("${RINGING_CALL_NOTIFICATION_CHANNEL_ID_BASE}_v2") } returns brokenChannel
        }
        val appPreferencesStore = InMemoryAppPreferencesStore(
            callRingtone = NotificationSound.Custom(missingFileUri.toString()),
            callRingtoneChannelVersion = 2,
        )

        val channels = createNotificationChannels(
            notificationManager = notificationManager,
            appPreferencesStore = appPreferencesStore,
        )

        val config = appPreferencesStore.getNotificationSoundChannelConfig()
        assertThat(config.callRingtone).isEqualTo(NotificationSound.SystemDefault)
        assertThat(config.callRingtoneVersion).isEqualTo(3)
        assertThat(channels.getChannelForIncomingCall(ring = true)).isEqualTo("${RINGING_CALL_NOTIFICATION_CHANNEL_ID_BASE}_v3")
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `getChannelIdForMessage and getChannelIdForTest - keep FileProvider read grants active`() {
        val context = RuntimeEnvironment.getApplication()
        val dir = File(context.filesDir, "notification_sounds").apply { mkdirs() }
        val soundFile = File(dir, "message_sound.ogg").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        try {
            val recordingContext = RecordingGrantContext(context)
            val fileProviderUri = "content://${context.packageName}.fileprovider/notification_sounds/message_sound.ogg".toUri()
            val channels = createNotificationChannels(
                appPreferencesStore = InMemoryAppPreferencesStore(
                    messageSound = NotificationSound.Custom(fileProviderUri.toString()),
                    messageSoundChannelVersion = 1,
                ),
                enterpriseService = FakeEnterpriseService(getNoisyNotificationChannelIdResult = { null }),
                context = recordingContext,
            )

            recordingContext.clearGrants()
            channels.getChannelIdForMessage(sessionId = A_SESSION_ID, noisy = true)
            assertThat(recordingContext.grants).containsExactly(
                "android" to fileProviderUri,
                "com.android.systemui" to fileProviderUri,
            )

            recordingContext.clearGrants()
            channels.getChannelIdForTest()
            assertThat(recordingContext.grants).containsExactly(
                "android" to fileProviderUri,
                "com.android.systemui" to fileProviderUri,
            )
        } finally {
            soundFile.delete()
        }
    }

    @Test
    fun `getChannelIdForMessage and getChannelIdForTest - do not grant non-FileProvider sound URIs`() {
        val context = RuntimeEnvironment.getApplication()
        val recordingContext = RecordingGrantContext(context)
        val channels = createNotificationChannels(
            appPreferencesStore = InMemoryAppPreferencesStore(
                messageSound = NotificationSound.SystemDefault,
                messageSoundChannelVersion = 1,
            ),
            enterpriseService = FakeEnterpriseService(getNoisyNotificationChannelIdResult = { null }),
            context = recordingContext,
        )

        recordingContext.clearGrants()
        channels.getChannelIdForMessage(sessionId = A_SESSION_ID, noisy = true)
        channels.getChannelIdForTest()

        assertThat(recordingContext.grants).isEmpty()
    }

    @Test
    fun `isLegacyNumericOwnResourceUri - matches only numeric android resource URIs for own package`() {
        assertThat(isLegacyNumericOwnResourceUri("android.resource://io.element.app/2131886081".toUri(), "io.element.app")).isTrue()
        assertThat(isLegacyNumericOwnResourceUri("android.resource://io.element.app/raw/message".toUri(), "io.element.app")).isFalse()
        assertThat(isLegacyNumericOwnResourceUri("android.resource://other.app/2131886081".toUri(), "io.element.app")).isFalse()
        assertThat(isLegacyNumericOwnResourceUri("content://media/internal/audio/media/42".toUri(), "io.element.app")).isFalse()
    }

    @Test
    fun `isOwnStoredSoundFileReadable - checks existence and non-zero file length`() {
        val context = RuntimeEnvironment.getApplication()
        val dir = File(context.filesDir, "notification_sounds").apply { mkdirs() }
        val validFile = File(dir, "valid_tone.ogg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val emptyFile = File(dir, "empty_tone.ogg").apply { writeBytes(ByteArray(0)) }
        try {
            val validUri = "content://${context.packageName}.fileprovider/notification_sounds/valid_tone.ogg".toUri()
            val emptyUri = "content://${context.packageName}.fileprovider/notification_sounds/empty_tone.ogg".toUri()
            val missingUri = "content://${context.packageName}.fileprovider/notification_sounds/missing_tone.ogg".toUri()
            val traversalUri = "content://${context.packageName}.fileprovider/notification_sounds/../secret".toUri()

            assertThat(isOwnStoredSoundFileReadable(validUri, context.filesDir)).isTrue()
            assertThat(isOwnStoredSoundFileReadable(emptyUri, context.filesDir)).isFalse()
            assertThat(isOwnStoredSoundFileReadable(missingUri, context.filesDir)).isFalse()
            assertThat(isOwnStoredSoundFileReadable(traversalUri, context.filesDir)).isFalse()
        } finally {
            validFile.delete()
            emptyFile.delete()
        }
    }

    private fun createNotificationChannels(
        notificationManager: NotificationManagerCompat = mockk(relaxed = true),
        enterpriseService: EnterpriseService = FakeEnterpriseService(),
        // Default to ElementDefault so the legacy `(SystemDefault, version=0)` migration gate
        // doesn't fire and silently rewrite the prefs store. Tests that exercise the migration
        // construct their own store explicitly.
        appPreferencesStore: AppPreferencesStore = InMemoryAppPreferencesStore(messageSound = NotificationSound.ElementDefault),
        context: Context = RuntimeEnvironment.getApplication(),
    ) = DefaultNotificationChannels(
        notificationManager = notificationManager,
        stringProvider = FakeStringProvider(),
        context = context,
        enterpriseService = enterpriseService,
        appPreferencesStore = appPreferencesStore,
        coroutineDispatchers = CoroutineDispatchers.Default,
    )

    private class RecordingGrantContext(context: Context) : ContextWrapper(context) {
        val grants = mutableListOf<Pair<String, Uri>>()

        override fun grantUriPermission(toPackage: String, uri: Uri, modeFlags: Int) {
            grants += toPackage to uri
        }

        fun clearGrants() {
            grants.clear()
        }
    }
}
