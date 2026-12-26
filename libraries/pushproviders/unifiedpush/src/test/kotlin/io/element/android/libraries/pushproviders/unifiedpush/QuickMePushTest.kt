/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2024, 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.pushproviders.unifiedpush

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.androidutils.json.DefaultJsonProvider
import io.element.android.libraries.matrix.test.AN_EVENT_ID
import io.element.android.libraries.matrix.test.AN_EXCEPTION
import io.element.android.libraries.matrix.test.A_ROOM_ID
import io.element.android.libraries.matrix.test.A_SECRET
import io.element.android.libraries.matrix.test.A_SESSION_ID
import io.element.android.libraries.matrix.test.FakeMatrixClient
import io.element.android.libraries.push.test.FakePusherSubscriber
import io.element.android.libraries.push.test.test.FakePushHandler
import io.element.android.libraries.pushproviders.api.PushData
import io.element.android.libraries.pushproviders.unifiedpush.registration.EndpointRegistrationHandler
import io.element.android.libraries.pushstore.test.userpushstore.FakeUserPushStore
import io.element.android.libraries.pushstore.test.userpushstore.FakeUserPushStoreFactory
import io.element.android.tests.testutils.robolectric.RobolectricTest
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

class QuickMePushTest : RobolectricTest() {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferences = context.getSharedPreferences("quickme-test", Context.MODE_PRIVATE)
    private val store = SharedPreferencesUnifiedPushStore(context, preferences)

    @Test
    fun `QuickMe is the first distributor without installing a companion app`() {
        val distributors = DefaultUnifiedPushDistributorProvider(context).getDistributors()
        assertThat(distributors.firstOrNull()?.value).isEqualTo("matrix-push.quickme.at")
    }

    @Test
    fun `register once per account and reuse the endpoint on a fresh launch`() = runTest {
        val keys = mutableListOf<String>()
        val handler = FakeUnifiedPushNewGatewayHandler { key, gateway, _ ->
            assertThat(gateway).isEqualTo("https://matrix-push.quickme.at/_matrix/push/v1/notify")
            assertThat(key).matches("https://matrix-push\\.quickme\\.at/up[0-9a-f]{32}\\?up=1")
            keys.add(key)
            Result.success(Unit)
        }
        for (secret in listOf(A_SECRET, A_SECRET, "second")) {
            register(handler, secret).getOrThrow()
        }
        assertThat(keys[1]).isEqualTo(keys[0])
        assertThat(keys[2]).isNotEqualTo(keys[0])
        assertThat(QuickMePush.subscriptions(preferences)).containsExactly(
            A_SECRET,
            QuickMePush.topic(keys[0]),
            "second",
            QuickMePush.topic(keys[2]),
        )
        val intent = shadowOf(RuntimeEnvironment.getApplication()).nextStartedService
        assertThat(intent.component?.className).isEqualTo(QuickMePushService::class.java.name)

        store.storeUpEndpoint(A_SECRET, null)
        store.storeUpEndpoint("external", "https://example.org/up123?up=1")
        assertThat(QuickMePush.subscriptions(preferences)).containsExactly("second", QuickMePush.topic(keys[2]))
    }

    @Test
    fun `failed registration does not subscribe or start a foreground service`() = runTest {
        val handler = FakeUnifiedPushNewGatewayHandler { _, _, _ -> Result.failure(AN_EXCEPTION) }
        assertThat(register(handler, A_SECRET).exceptionOrNull()).isEqualTo(AN_EXCEPTION)
        assertThat(QuickMePush.subscriptions(preferences)).isEmpty()
        assertThat(shadowOf(RuntimeEnvironment.getApplication()).nextStartedService).isNull()
    }

    @Test
    fun `saved subscription starts even if the homeserver refresh fails`() = runTest {
        val endpoint = QuickMePush.newEndpoint()
        store.storeUpEndpoint(A_SECRET, endpoint)
        store.storePushGateway(A_SECRET, QuickMePush.GATEWAY)
        val handler = FakeUnifiedPushNewGatewayHandler { key, _, _ ->
            assertThat(key).isEqualTo(endpoint)
            assertThat(shadowOf(RuntimeEnvironment.getApplication()).nextStartedService.component?.className)
                .isEqualTo(QuickMePushService::class.java.name)
            Result.failure(AN_EXCEPTION)
        }
        assertThat(register(handler, A_SECRET).exceptionOrNull()).isEqualTo(AN_EXCEPTION)
        assertThat(QuickMePush.subscriptions(preferences)).containsKey(A_SECRET)
    }

    @Test
    fun `disabling notifications offline stops local delivery and keeps the key for retry`() = runTest {
        val endpoint = QuickMePush.newEndpoint()
        store.storeUpEndpoint(A_SECRET, endpoint)
        store.storePushGateway(A_SECRET, QuickMePush.GATEWAY)
        val settings = FakeUserPushStore().apply { setNotificationEnabledForDevice(false) }
        val unregister = DefaultUnregisterUnifiedPushUseCase(
            context,
            store,
            FakePusherSubscriber(unregisterPusherResult = { _, _, _ ->
                assertThat(QuickMePush.subscriptions(preferences)).isEmpty()
                Result.failure(AN_EXCEPTION)
            }),
            FakeUserPushStoreFactory { settings },
        )
        assertThat(unregister.unregister(FakeMatrixClient(), A_SECRET).isFailure).isTrue()
        assertThat(QuickMePush.subscriptions(preferences)).isEmpty()
        assertThat(store.getEndpoint(A_SECRET)).isEqualTo(endpoint)
    }

    @Test
    fun `ntfy frames use the local session and resume from the last notification`() = runTest {
        val pushes = mutableListOf<PushData>()
        val listener = QuickMePushListener(
            preferences,
            DefaultJsonProvider(),
            createUnifiedPushParser(),
            FakePushHandler(handleResult = { data, _ -> pushes.add(data) }),
        )
        listener.handle("invalid", A_SECRET)
        listener.handle("""{"event":"open","id":"opening"}""", A_SECRET)
        val frame = buildJsonObject {
            put("id", "messageId")
            put("event", "message")
            put("topic", "topic")
            put("message", UnifiedPushParserTest.UNIFIED_PUSH_DATA)
        }
        listener.handle(frame.toString(), A_SECRET)
        listener.handle("""{"event":"keepalive","id":"ping"}""", A_SECRET)
        assertThat(pushes).containsExactly(PushData(AN_EVENT_ID, A_ROOM_ID, 1, A_SECRET))
        assertThat(preferences.getString(QuickMePushListener.cursorKey(A_SECRET), null)).isEqualTo("messageId")
        store.storeUpEndpoint(A_SECRET, null)
        assertThat(preferences.contains(QuickMePushListener.cursorKey(A_SECRET))).isFalse()
    }

    private suspend fun register(handler: UnifiedPushNewGatewayHandler, secret: String) = DefaultRegisterUnifiedPushUseCase(
        context = context,
        endpointRegistrationHandler = EndpointRegistrationHandler(),
        store = store,
        newGatewayHandler = handler,
    ).execute(QuickMePush.distributor, secret, A_SESSION_ID)
}
