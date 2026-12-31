/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalTestApi::class)

package io.element.android.x

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import com.google.common.truth.Truth.assertThat
import io.element.android.compound.theme.ElementTheme
import io.element.android.tests.testutils.robolectric.RobolectricTest
import org.junit.Test
import org.robolectric.annotation.Config

@Config(application = Application::class)
class DevFrameTest : RobolectricTest() {
    @Test
    fun `the bar comes with the first look at the controls, and the app keeps its state`() = runAndroidComposeUiTest<ComponentActivity> {
        val controls = DevControls(isShown = false)
        var starts = 0
        setContent {
            // As in MainActivity.
            val app = remember {
                movableContentOf {
                    remember { ++starts }
                    Text("Chats", Modifier.fillMaxSize())
                }
            }
            ElementTheme { DevFrame(controls) { app() } }
        }
        onNodeWithText("Chats").assertExists()
        onNodeWithText("Hot reload off").assertDoesNotExist()

        runOnIdle { controls.open() }

        onNodeWithText("Hot reload off", useUnmergedTree = true).assertExists()
        waitUntil { !controls.isOpening }
        assertThat(starts).isEqualTo(1)
    }
}
