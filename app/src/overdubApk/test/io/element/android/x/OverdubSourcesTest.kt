/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalTestApi::class)

package io.element.android.x

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import at.quickme.overdub.Overdub
import at.quickme.overdub.OverdubHost
import at.quickme.overdub.android.ApkUpdateState
import at.quickme.overdub.app.OverdubApp
import at.quickme.overdub.dev.DevStatus
import com.google.common.truth.Truth.assertThat
import io.element.android.tests.testutils.robolectric.RobolectricTest
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@Config(application = Application::class)
class OverdubSourcesTest : RobolectricTest() {
    private val prefs get() = RuntimeEnvironment.getApplication().getSharedPreferences("test-sources", Context.MODE_PRIVATE)
    private val local = "a".repeat(64)

    @Test
    fun `a dev server permits immediate upgrades and Main honours Install now independently of idle updates`() {
        val sources = OverdubSources(prefs, local)
        sources.setAutomaticInstall(false)
        assertThat(sources.canInstall(idle = false, requested = false)).isTrue()
        sources.select(mainTrack)
        assertThat(sources.canInstall(idle = true, requested = false)).isFalse()
        assertThat(sources.canInstall(idle = false, requested = true)).isTrue()
        sources.setAutomaticInstall(true)
        assertThat(sources.canInstall(idle = false, requested = false)).isFalse()
        assertThat(sources.canInstall(idle = true, requested = false)).isTrue()
    }

    @Test
    fun `Main offers Install now separately from checking and live servers do not require it`() = runAndroidComposeUiTest<ComponentActivity> {
        val sources = OverdubSources(prefs, local)
        var requests = 0
        setContent {
            OverdubPage(sources, ApkUpdateState.Ready, false, {}, sources::select, { error("Unexpected check") }, { requests++ })
        }
        onNodeWithText("Install now").assertDoesNotExist()
        onNodeWithText("Main").performScrollTo().performClick()
        onNodeWithText("Install now").performScrollTo().performClick()
        assertThat(requests).isEqualTo(1)
        onNodeWithText("Enable Shizuku").performScrollTo().assertExists()
    }

    @Test
    fun `debug builds can link previews without needing a separate inventory download`() {
        val host: OverdubHost = OverdubApp
        assertThat(host.inventory.isNotEmpty()).isTrue()
        assertThat(host.inventoryHash).isNull()
        assertThat(host.devServer != null).isEqualTo(BuildConfig.OVERDUB_LOCAL_DEV)
    }

    @Test
    fun `a rollout group only changes the audience and main clears it across launches`() {
        val sources = OverdubSources(prefs, local)
        listOf("", "main", "Bad", "bad group", "a".repeat(41)).forEach(sources::saveTrack)
        assertThat(sources.tracks).containsExactly(mainTrack)
        sources.saveTrack("preview-2")
        sources.select(sources.tracks.last())
        assertThat(sources.groups).containsExactly("preview-2")
        sources.setAutomaticInstall(false)
        val restored = OverdubSources(prefs, local)
        assertThat(restored.groups).containsExactly("preview-2")
        assertThat(restored.automatic).isFalse()
        restored.select(mainTrack)
        restored.forget(restored.tracks.last())
        val restarted = OverdubSources(prefs, local)
        assertThat(restarted.selected).isEqualTo(mainTrack)
        assertThat(restarted.groups).isEmpty()
        assertThat(restarted.tracks).containsExactly(mainTrack)
    }

    @Test
    fun `pasted links never connect by themselves and invalid identities are rejected`() {
        val sources = OverdubSources(prefs, null)
        listOf("https://example.org", "overdub://dev/${local}x", "z".repeat(64), "overdub://dev/").forEach(sources::saveServer)
        assertThat(sources.servers).isEmpty()
        sources.saveServer("overdub://dev/$local")
        sources.saveServer(local)
        assertThat(sources.servers).hasSize(1)
        assertThat(sources.selected).isEqualTo(mainTrack)
        sources.select(sources.servers.single())
        assertThat(sources.status).isEqualTo(DevStatus.CONNECTING)
        val restarted = OverdubSources(prefs, null)
        assertThat(restarted.selected).isEqualTo(mainTrack)
        restarted.forget(restarted.servers.single())
        assertThat(OverdubSources(prefs, null).servers).isEmpty()
    }

    @Test
    fun `only active previews can be pinned and snapshots stay bounded to this session`() {
        val sources = OverdubSources(prefs, local)
        val host = OverdubApp
        val bytes = Overdub.nothing(host.hostId)
        sources.capture(Overdub.parse(bytes, host))
        assertThat(sources.snapshots).isEmpty()
        repeat(6) {
            sources.select(sources.servers.single())
            sources.status = DevStatus.ACTIVE
            sources.capture(Overdub.parse(bytes, host))
        }
        assertThat(sources.snapshots.map { it.number }).containsExactly(6, 5, 4, 3, 2).inOrder()
        assertThat(sources.selected).isSameInstanceAs(sources.snapshots.first())
        assertThat(OverdubSources(prefs, local).snapshots).isEmpty()
    }

    @Test
    fun `forgetting a computer drops its saved revisions after leaving the snapshot`() {
        val sources = OverdubSources(prefs, null)
        sources.saveServer(local)
        val server = sources.servers.single()
        sources.select(server)
        sources.status = DevStatus.ACTIVE
        sources.capture(Overdub.parse(Overdub.nothing(OverdubApp.hostId), OverdubApp))
        assertThat(sources.canForget(server)).isFalse()
        sources.select(mainTrack)
        sources.forget(server)
        assertThat(sources.snapshots).isEmpty()
        assertThat(sources.servers).isEmpty()
    }

    @Test
    fun `switching snapshots replaces the module and main restores the installed app`() = runAndroidComposeUiTest<ComponentActivity> {
        val host = OverdubApp
        val server = OverdubSource.Server(local)
        fun snapshot(index: Int) = OverdubSource.Snapshot(index, server, Overdub.parse(Overdub.nothing(host.hostId), host))
        val first = snapshot(1)
        val second = snapshot(2)
        val selected = mutableStateOf<OverdubSource>(first)
        var creations = 0
        setContent {
            val nativeHost = remember { movableContentOf { remember { ++creations } } }
            PreviewContent(host, selected.value, {}) {
                Text(
                    when {
                        Overdub.active === first.module -> "First"
                        Overdub.active === second.module -> "Second"
                        else -> "Installed"
                    }
                )
                nativeHost()
            }
        }
        runOnIdle { assertThat(Overdub.active).isSameInstanceAs(first.module) }
        onNodeWithText("First").assertExists()
        selected.value = second
        runOnIdle { assertThat(Overdub.active).isSameInstanceAs(second.module) }
        onNodeWithText("Second").assertExists()
        selected.value = mainTrack
        onNodeWithText("Installed").assertExists()
        runOnIdle {
            assertThat(Overdub.active).isNull()
            assertThat(creations).isEqualTo(1)
        }
    }

    @Test
    fun `selecting main from the page stops the preview`() = runAndroidComposeUiTest<ComponentActivity> {
        val sources = OverdubSources(prefs, local)
        setContent { OverdubPage(sources, ApkUpdateState.Idle, false, {}, sources::select, {}) }
        onNodeWithText("Main").performScrollTo().performClick()
        assertThat(sources.selected).isEqualTo(mainTrack)
        assertThat(sources.status).isEqualTo(DevStatus.STOPPED)
    }
}
