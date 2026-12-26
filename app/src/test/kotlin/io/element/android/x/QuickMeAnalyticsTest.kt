/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.x

import android.app.Application
import com.google.common.truth.Truth.assertThat
import io.element.android.tests.testutils.robolectric.RobolectricTest
import io.element.android.x.di.AppBindings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.robolectric.annotation.Config

@Config(application = Application::class)
class QuickMeAnalyticsTest : RobolectricTest() {
    @Test
    fun `the app skips analytics consent and keeps analytics disabled`() = runTest {
        val bindings = ElementXApplication().graph as AppBindings
        val analytics = bindings.analyticsService()
        assertThat(analytics.getAvailableAnalyticsProviders()).isEmpty()
        assertThat(analytics.didAskUserConsentFlow.first()).isTrue()
        assertThat(analytics.userConsentFlow.first()).isFalse()
        assertThat(bindings.sentrySdkDsn()).isNull()
    }
}
