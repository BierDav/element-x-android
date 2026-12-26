/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2024, 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.pushproviders.unifiedpush

import android.app.Application
import android.app.Notification
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Looper
import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.di.DependencyInjectionGraphOwner
import io.element.android.libraries.matrix.test.A_SECRET
import io.element.android.tests.testutils.robolectric.RobolectricTest
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@Config(application = QuickMePushServiceTest.TestApplication::class)
class QuickMePushServiceTest : RobolectricTest() {
    class TestApplication : Application(), DependencyInjectionGraphOwner, QuickMePushBindings {
        override val graph: Any get() = this
        val listener = mockk<QuickMePushListener>(relaxed = true)

        override fun quickMePushPreferences(): SharedPreferences = getSharedPreferences("quickme", Context.MODE_PRIVATE)
        override fun quickMePushListener(): QuickMePushListener = listener
    }

    @Test
    fun `boot resumes saved subscriptions and the service stops when the last account unregisters`() {
        val app = RuntimeEnvironment.getApplication() as TestApplication
        val receiver = QuickMePushBootReceiver()
        val boot = Intent(Intent.ACTION_BOOT_COMPLETED)
        receiver.onReceive(app, boot)
        assertThat(shadowOf(app).nextStartedService).isNull()

        val store = SharedPreferencesUnifiedPushStore(app, app.quickMePushPreferences())
        val endpoint = QuickMePush.newEndpoint()
        store.storePushGateway(A_SECRET, QuickMePush.GATEWAY)
        store.storeUpEndpoint(A_SECRET, endpoint)
        receiver.onReceive(app, boot)
        val start = shadowOf(app).nextStartedService
        assertThat(start.component?.className).isEqualTo(QuickMePushService::class.java.name)

        val controller = Robolectric.buildService(QuickMePushService::class.java, start).create().startCommand(0, 1)
        val service = shadowOf(controller.get())
        val title = service.lastForegroundNotification.extras.getString(Notification.EXTRA_TITLE)
        assertThat(title).isEqualTo(app.getString(R.string.common_quickme_push_listening_android))
        shadowOf(Looper.getMainLooper()).idle()
        coVerify(exactly = 1) { app.listener.listen(requireNotNull(QuickMePush.topic(endpoint)), A_SECRET) }
        assertThat(service.isStoppedBySelf).isFalse()

        store.storeUpEndpoint(A_SECRET, null)
        shadowOf(Looper.getMainLooper()).idle()
        assertThat(service.isStoppedBySelf).isTrue()
        controller.destroy()
    }
}
