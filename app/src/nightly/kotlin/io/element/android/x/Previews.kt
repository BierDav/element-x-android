/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.x

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import at.quickme.overdub.Module
import at.quickme.overdub.Overdub
import at.quickme.overdub.OverdubHost
import at.quickme.overdub.dev.DevStatus
import at.quickme.overdub.dev.OverdubDev

/** The code that a computer has sent at one moment. It stays in memory, and never goes to the disk. */
internal class Snapshot(
    val number: Int,
    val name: String,
    val module: Module,
    val capturedAt: Long = System.currentTimeMillis(),
)

/** What is shown instead of the installed app, for as long as the process lives. */
internal class Previews {
    /** Of the connection to the computer whose code is shown. */
    var status by mutableStateOf(DevStatus.STOPPED)
    var snapshots by mutableStateOf(emptyList<Snapshot>())
        private set

    /** Null while the live code or the installed app is shown. */
    var snapshot by mutableStateOf<Snapshot?>(null)
    private var nextNumber = 1

    fun capture(name: String, module: Module?) {
        if (status != DevStatus.ACTIVE || module == null) return
        val captured = snapshots.find { it.module === module } ?: Snapshot(nextNumber++, name, module)
        snapshots = (listOf(captured) + (snapshots - captured)).take(MAX_SNAPSHOTS)
        snapshot = captured
    }

    fun forget(forgotten: Snapshot) {
        if (snapshot == forgotten) snapshot = null
        snapshots = snapshots - forgotten
    }
}

private const val MAX_SNAPSHOTS = 5

/** Ends the previous preview before the next one is drawn, even if its computer cannot be reached. */
@Composable
internal fun PreviewContent(
    host: OverdubHost,
    server: String?,
    snapshot: Module?,
    onStatus: (DevStatus) -> Unit,
    content: @Composable () -> Unit,
) {
    key(server, snapshot) {
        var ready by remember { mutableStateOf(Overdub.active == null && snapshot == null) }
        DisposableEffect(Unit) {
            // An update that was already on comes back afterwards.
            val installed = Overdub.active
            if (snapshot != null) Overdub.install(snapshot, live = true, force = true)
            ready = true
            onDispose {
                if (snapshot != null && Overdub.active === snapshot) {
                    Overdub.uninstall(force = true)
                    if (installed != null) Overdub.install(installed)
                }
            }
        }
        // The runtime changes its code only after the composition, so the frame has to be drawn again.
        key(ready) {
            if (ready && snapshot == null && server != null) OverdubDev(host, server, onStatus, content) else content()
        }
    }
}
