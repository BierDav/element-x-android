/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalTestApi::class)

package io.element.android.x

import android.app.Application
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import androidx.startup.InitializationProvider
import at.quickme.overdub.android.ApkUpdateState
import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.createGraphFactory
import io.element.android.tests.testutils.assertNodeWithTextIsDisplayed
import io.element.android.tests.testutils.clickOn
import io.element.android.tests.testutils.robolectric.RobolectricTest
import io.element.android.x.di.AppBindings
import io.element.android.x.di.AppGraph
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@Config(application = Application::class)
class DebugApkUpdatesTest : RobolectricTest() {
    @Test
    fun `debug builds with a feed expose APK updates and keep nightly patches disabled`() {
        Robolectric.setupContentProvider(InitializationProvider::class.java)
        val bindings = createGraphFactory<AppGraph.Factory>().create(RuntimeEnvironment.getApplication()) as AppBindings
        assertThat(bindings.apkUpdatesRenderers().single()).isInstanceOf(DebugApkUpdates::class.java)
        bindings.nightlyUpdates().checkForUpdates()
        assertThat(bindings.nightlyUpdates().status.value).isNull()
    }

    @Test
    fun `manual APK checks disable the row and show the result`() = runAndroidComposeUiTest {
        val state = mutableStateOf<ApkUpdateState>(ApkUpdateState.Idle)
        val manual = mutableStateOf(false)
        setContent {
            DebugApkUpdateRow(
                state = state.value,
                manualCheck = manual.value,
                onCheck = {
                    manual.value = true
                    state.value = ApkUpdateState.Checking
                },
            )
        }
        val context = checkNotNull(activity)
        clickOn(R.string.screen_settings_overdub_apk_check)
        onNodeWithText(context.getString(R.string.screen_settings_overdub_apk_checking)).assertHasNoClickAction()
        state.value = ApkUpdateState.Idle
        assertNodeWithTextIsDisplayed(R.string.screen_settings_overdub_apk_current)
        state.value = ApkUpdateState.Downloading(0.5f)
        onNodeWithText(context.getString(R.string.screen_settings_overdub_apk_downloading)).assertHasNoClickAction()
    }
}
