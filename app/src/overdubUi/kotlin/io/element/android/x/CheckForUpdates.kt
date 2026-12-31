/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.x

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import at.quickme.overdub.android.ApkUpdateState
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.libraries.designsystem.components.list.ListItemContent
import io.element.android.libraries.designsystem.theme.components.IconSource
import io.element.android.libraries.designsystem.theme.components.ListItem
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.services.appnavstate.api.AppForegroundStateService

@Composable
internal fun isInCall(foreground: AppForegroundStateService): Boolean {
    val inCall by foreground.isInCall.collectAsState()
    val ringing by foreground.hasRingingCall.collectAsState()
    return inCall || ringing
}

/** Overdub shows what a check finds in its dialog, but not that there was nothing. */
@Composable
internal fun CheckForUpdates(state: ApkUpdateState, onCheck: () -> Unit) {
    // The app also checks by itself, and then says nothing if it is offline or somebody has put the update off.
    var hasAsked by remember { mutableStateOf(false) }
    var isNewest by remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        isNewest = hasAsked && state == ApkUpdateState.Idle
        if (state != ApkUpdateState.Checking) hasAsked = false
    }
    val result = when {
        state == ApkUpdateState.Checking -> R.string.screen_overdub_checking
        isNewest -> R.string.screen_overdub_current
        else -> null
    }
    ListItem(
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        content = { Text(stringResource(R.string.screen_overdub_check)) },
        leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Download())),
        supportingContent = result?.let { { Text(stringResource(it)) } },
        // An update that waits for a better moment goes on after a tap, without another check.
        onClick = {
            hasAsked = state == ApkUpdateState.Idle || state is ApkUpdateState.Failed
            onCheck()
        }.takeIf { state != ApkUpdateState.Checking },
    )
}
