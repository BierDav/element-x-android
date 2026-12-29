/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.root

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.preferences.api.AppUpdates.Status
import io.element.android.features.preferences.impl.R
import io.element.android.libraries.designsystem.components.list.ListItemContent
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.CircularProgressIndicator
import io.element.android.libraries.designsystem.theme.components.IconSource
import io.element.android.libraries.designsystem.theme.components.ListItem
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.ui.strings.CommonStrings

@Composable
internal fun AppUpdatesPreference(
    status: Status,
    onCheck: () -> Unit,
    onOpenAppInfo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val message = when (status) {
        Status.Checking -> R.string.screen_settings_overdub_checking
        Status.UpToDate -> R.string.screen_settings_overdub_current
        Status.Failed -> R.string.screen_settings_overdub_failed
        Status.RestartRequired -> R.string.screen_settings_overdub_ready
    }
    ListItem(
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        // The APK preview uses this resource ID for its differently named Overdub page.
        content = { Text(LocalContext.current.getString(R.string.screen_settings_overdub_title)) },
        supportingContent = { Text(stringResource(message)) },
        leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Download())),
        trailingContent = when (status) {
            Status.Checking -> ListItemContent.Custom { CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp) }
            Status.UpToDate -> ListItemContent.Text(stringResource(R.string.screen_settings_overdub_check))
            Status.Failed -> ListItemContent.Text(stringResource(CommonStrings.action_retry))
            Status.RestartRequired -> ListItemContent.Text(stringResource(R.string.screen_settings_overdub_app_info_android))
        },
        onClick = when (status) {
            Status.Checking -> null
            Status.RestartRequired -> onOpenAppInfo
            Status.UpToDate, Status.Failed -> onCheck
        },
    )
}

internal class AppUpdatesStatusPreviewParam : PreviewParameterProvider<Status> {
    override val values = Status.entries.asSequence()
}

@PreviewsDayNight
@Composable
internal fun AppUpdatesPreferencePreview(@PreviewParameter(AppUpdatesStatusPreviewParam::class) status: Status) = ElementPreview {
    AppUpdatesPreference(status = status, onCheck = {}, onOpenAppInfo = {})
}
