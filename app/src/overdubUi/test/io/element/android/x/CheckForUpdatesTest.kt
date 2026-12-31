/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalTestApi::class)

package io.element.android.x

import android.app.Application
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import at.quickme.overdub.android.ApkUpdateState
import com.google.common.truth.Truth.assertThat
import io.element.android.tests.testutils.robolectric.RobolectricTest
import org.junit.Before
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@Config(application = Application::class)
class CheckForUpdatesTest : RobolectricTest() {
    private val context = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        // The debug build has this activity for tests. A nightly should not.
        shadowOf(context.packageManager).addActivityIfNotPresent(ComponentName(context, ComponentActivity::class.java))
    }

    @Test
    fun `only a check that somebody asked for says that this is the newest build`() = runAndroidComposeUiTest<ComponentActivity> {
        var state by mutableStateOf<ApkUpdateState>(ApkUpdateState.Idle)
        var checks = 0
        setContent { CheckForUpdates(state) { checks++ } }
        val newest = onNodeWithText(context.getString(R.string.screen_overdub_current))

        newest.assertDoesNotExist()
        onNodeWithText(context.getString(R.string.screen_overdub_check)).performClick()
        assertThat(checks).isEqualTo(1)

        state = ApkUpdateState.Checking
        onNodeWithText(context.getString(R.string.screen_overdub_checking)).assertExists()
        state = ApkUpdateState.Idle
        newest.assertExists()

        // The app checks by itself, for example while it is offline.
        state = ApkUpdateState.Checking
        waitForIdle()
        state = ApkUpdateState.Idle
        newest.assertDoesNotExist()
    }

    @Test
    fun `a tap also reaches an update that waits, and putting it off does not make this the newest build`() = runAndroidComposeUiTest<ComponentActivity> {
        var state by mutableStateOf<ApkUpdateState>(ApkUpdateState.Ready)
        var checks = 0
        setContent { CheckForUpdates(state) { checks++ } }

        onNodeWithText(context.getString(R.string.screen_overdub_check)).performClick()
        assertThat(checks).isEqualTo(1)

        state = ApkUpdateState.Idle
        onNodeWithText(context.getString(R.string.screen_overdub_current)).assertDoesNotExist()
    }
}
