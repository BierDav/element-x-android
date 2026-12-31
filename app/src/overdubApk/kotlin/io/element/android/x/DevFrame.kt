/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.x

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import at.quickme.overdub.app.OverdubApp
import at.quickme.overdub.ui.LocalOpenOverdubControls
import at.quickme.overdub.ui.OverdubDevFrame
import io.element.android.compound.theme.ElementTheme

/** Lives as long as the process, like a preview. */
internal class DevControls(isShown: Boolean) {
    var isShown by mutableStateOf(isShown)
        private set
    var isOpening by mutableStateOf(false)

    fun open() {
        isShown = true
        isOpening = true
    }
}

/** Overdub's frame always has a bar at the top, so it is only there once somebody has asked for it. */
@Composable
internal fun DevFrame(controls: DevControls, content: @Composable () -> Unit) {
    if (!controls.isShown) return content()
    OverdubDevFrame(OverdubApp, darkTheme = !ElementTheme.isLightTheme) {
        val open = LocalOpenOverdubControls.current
        LaunchedEffect(controls.isOpening) {
            if (controls.isOpening) {
                controls.isOpening = false
                open?.invoke()
            }
        }
        content()
    }
}
