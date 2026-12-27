/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.x

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import at.quickme.overdub.android.ApkUpdateState
import at.quickme.overdub.android.ApkUpdates
import at.quickme.overdub.android.OverdubUpdateDialog
import at.quickme.overdub.android.rememberApkUpdates
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.preferences.api.ApkUpdatesRenderer
import io.element.android.libraries.designsystem.components.list.ListItemContent
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.IconSource
import io.element.android.libraries.designsystem.theme.components.ListItem
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.services.appnavstate.api.AppForegroundStateService
import io.element.android.services.appnavstate.api.AppNavigationStateService
import io.element.android.services.appnavstate.api.NavigationState

@ContributesIntoSet(AppScope::class)
class DebugApkUpdates(
    private val navigation: AppNavigationStateService,
    private val foreground: AppForegroundStateService,
) : ApkUpdatesRenderer {
    @Composable
    override fun Observe() {
        val location by navigation.appNavigationState.collectAsState()
        val inCall by foreground.isInCall.collectAsState()
        val ringing by foreground.hasRingingCall.collectAsState()
        // Package replacement ends the process. Defer it during sign-in, calls and conversations.
        val safe = location.navigationState is NavigationState.Session && !inCall && !ringing
        val updates = rememberApkUpdates(safeToInstall = safe)
        val state by updates.state.collectAsState()
        if (safe && (state == ApkUpdateState.AwaitingApproval || state is ApkUpdateState.Available)) {
            OverdubUpdateDialog(updates)
        }
    }

    @Composable
    override fun Render(modifier: Modifier) {
        val context = LocalContext.current
        val updates = remember(context) { ApkUpdates.get(context) }
        val state by updates.state.collectAsState()
        // Returning to Idle after dismissing an offer or error is not an empty check.
        val checkingOrIdle = state == ApkUpdateState.Checking || state == ApkUpdateState.Idle
        var manualCheck by remember(checkingOrIdle) { mutableStateOf(false) }
        DebugApkUpdateRow(
            state = state,
            manualCheck = manualCheck,
            modifier = modifier,
            onCheck = {
                manualCheck = true
                updates.checkForUpdates(manual = true)
            },
        )
        // Offers and Android approval are already handled by Observe outside Settings.
        if (state != ApkUpdateState.AwaitingApproval && state !is ApkUpdateState.Available) {
            OverdubUpdateDialog(updates)
        }
    }
}

@Composable
internal fun DebugApkUpdateRow(
    state: ApkUpdateState,
    manualCheck: Boolean,
    onCheck: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val message = when (state) {
        ApkUpdateState.Idle -> if (manualCheck) R.string.screen_settings_overdub_apk_current else R.string.screen_settings_overdub_apk_check
        ApkUpdateState.Checking -> R.string.screen_settings_overdub_apk_checking
        is ApkUpdateState.Downloading -> R.string.screen_settings_overdub_apk_downloading
        ApkUpdateState.Verifying -> R.string.screen_settings_overdub_apk_verifying
        ApkUpdateState.Ready -> R.string.screen_settings_overdub_apk_ready
        ApkUpdateState.Installing -> R.string.screen_settings_overdub_apk_installing
        // Overdub handles offers, approval and errors in its dialog.
        is ApkUpdateState.Available, ApkUpdateState.AwaitingApproval, is ApkUpdateState.Failed -> null
    }
    ListItem(
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        content = { Text(stringResource(R.string.screen_settings_overdub_apk_title)) },
        leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Download())),
        supportingContent = message?.let { { Text(stringResource(it)) } },
        onClick = if (state == ApkUpdateState.Idle) onCheck else null,
    )
}

internal class ApkUpdateStatePreviewParam : PreviewParameterProvider<ApkUpdateState> {
    override val values = sequenceOf(
        ApkUpdateState.Idle,
        ApkUpdateState.Checking,
        ApkUpdateState.Downloading(0.5f),
        ApkUpdateState.Verifying,
        ApkUpdateState.Ready,
        ApkUpdateState.Installing,
        ApkUpdateState.AwaitingApproval,
    )
}

@PreviewsDayNight
@Composable
internal fun DebugApkUpdateRowPreview(@PreviewParameter(ApkUpdateStatePreviewParam::class) state: ApkUpdateState) = ElementPreview {
    Column {
        DebugApkUpdateRow(state, manualCheck = false, onCheck = {})
        if (state == ApkUpdateState.Idle) {
            DebugApkUpdateRow(state, manualCheck = true, onCheck = {})
        }
    }
}
