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
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import at.quickme.overdub.Module
import at.quickme.overdub.Overdub
import at.quickme.overdub.android.ApkUpdateState
import at.quickme.overdub.android.TrackState
import at.quickme.overdub.apk.OverdubLink
import at.quickme.overdub.apk.TrackInfo
import at.quickme.overdub.app.OverdubApp
import at.quickme.overdub.dev.DevStatus
import com.google.common.truth.Truth.assertThat
import io.element.android.tests.testutils.robolectric.RobolectricTest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@Config(application = Application::class)
class TrackPageTest : RobolectricTest() {
    private val main = TrackInfo("main")
    private val pull = TrackInfo("camera", "Open the camera", pull = 42)
    private val link = OverdubLink.Dev("a".repeat(64), "b".repeat(87), "", "feature/camera")

    private fun module(): Module = Overdub.parse(Overdub.nothing(OverdubApp.hostId), OverdubApp)

    @Before
    fun setUp() {
        // The debug build has this activity for tests. A nightly should not.
        val context = RuntimeEnvironment.getApplication()
        shadowOf(context.packageManager).addActivityIfNotPresent(ComponentName(context, ComponentActivity::class.java))
    }

    @After
    fun tearDown() = Overdub.uninstall(force = true)

    @Test
    fun `the installed track is the way out of a preview, and the others ask for a switch`() = runAndroidComposeUiTest<ComponentActivity> {
        val events = mutableListOf<TrackEvent>()
        val state = TrackState(main, listOf(main, pull), preview = link, previews = listOf(link))
        setContent { TrackPage(state, Previews(), ApkUpdateState.Idle, isUpToDate = false, onBack = {}, onEvent = events::add) }
        onNodeWithText("Main").performScrollTo().performClick()
        onNodeWithText("PR #42").performScrollTo().performClick()
        onNodeWithContentDescription("Remove feature/camera").performScrollTo().performClick()
        assertThat(events).containsExactly(TrackEvent.ShowInstalled, TrackEvent.Open("camera"), TrackEvent.ForgetPreview(link)).inOrder()
    }

    @Test
    fun `without the server there is still a way out of a preview`() = runAndroidComposeUiTest<ComponentActivity> {
        val events = mutableListOf<TrackEvent>()
        setContent { TrackPage(TrackState(pull, preview = link), Previews(), ApkUpdateState.Idle, isUpToDate = false, onBack = {}, onEvent = events::add) }
        onNodeWithText("PR #42").performScrollTo().performClick()
        assertThat(events).containsExactly(TrackEvent.ShowInstalled)
    }

    @Test
    fun `an installed branch that has ended is still the way out of a preview`() = runAndroidComposeUiTest<ComponentActivity> {
        val events = mutableListOf<TrackEvent>()
        val state = TrackState(pull, listOf(main), hasEnded = true, preview = link)
        setContent { TrackPage(state, Previews(), ApkUpdateState.Idle, isUpToDate = false, onBack = {}, onEvent = events::add) }
        onNodeWithText("PR #42").performScrollTo().performClick()
        assertThat(events).containsExactly(TrackEvent.ShowInstalled)
    }

    @Test
    fun `only a check that finds nothing says so, and only its failures can wait`() = runTest {
        val failed = ApkUpdateState.Failed("The server answered 500")
        val states = flowOf(ApkUpdateState.Checking, ApkUpdateState.Idle, ApkUpdateState.Checking, failed, ApkUpdateState.Idle, ApkUpdateState.Checking)
        val steps = states.history().toList().drop(1)
        assertThat(steps.map { it.foundNothing }).containsExactly(false, true, false, false, false, false).inOrder()
        assertThat(steps.map { it.checks }).containsExactly(1, 1, 2, 2, 2, 3).inOrder()
        assertThat(steps[3].isFromCheck).isTrue()
        val download = flowOf(ApkUpdateState.Checking, ApkUpdateState.Downloading(1f), failed)
        assertThat(download.history().toList().last().isFromCheck).isFalse()
    }

    @Test
    fun `only live code can be kept, and only the last five`() {
        val previews = Previews()
        previews.capture("camera", module())
        assertThat(previews.snapshots).isEmpty()
        previews.status = DevStatus.ACTIVE
        repeat(6) { previews.capture("camera", module()) }
        assertThat(previews.snapshots.map { it.number }).containsExactly(6, 5, 4, 3, 2).inOrder()
        val shown = previews.snapshots.first()
        assertThat(previews.snapshot).isSameInstanceAs(shown)
        previews.capture("camera", shown.module)
        assertThat(previews.snapshots).hasSize(5)
        // A snapshot stays on Main, after the connection to the computer has ended.
        assertThat(TrackState(main).isAwayFromMain(previews)).isTrue()
        previews.forget(shown)
        assertThat(previews.snapshot).isNull()
        assertThat(TrackState(main).isAwayFromMain(previews)).isFalse()
    }

    @Test
    fun `an update that was on comes back after a snapshot`() = runAndroidComposeUiTest<ComponentActivity> {
        val update = module()
        val snapshot = module()
        Overdub.install(update)
        var shown by mutableStateOf<Module?>(null)
        setContent { PreviewContent(OverdubApp, server = null, snapshot = shown, onStatus = {}) { Text("content") } }
        onNodeWithText("content").assertExists()
        assertThat(Overdub.active).isSameInstanceAs(update)
        shown = snapshot
        waitForIdle()
        assertThat(Overdub.active).isSameInstanceAs(snapshot)
        shown = null
        waitForIdle()
        assertThat(Overdub.active).isSameInstanceAs(update)
        onNodeWithText("content").assertExists()
    }
}
