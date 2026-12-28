/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.x

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import at.quickme.overdub.Overdub
import at.quickme.overdub.android.ApkUpdateState
import at.quickme.overdub.app.OverdubApp
import at.quickme.overdub.dev.DevStatus
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.libraries.designsystem.components.dialogs.TextFieldDialog
import io.element.android.libraries.designsystem.components.list.ListItemContent
import io.element.android.libraries.designsystem.components.preferences.PreferenceCategory
import io.element.android.libraries.designsystem.components.preferences.PreferencePage
import io.element.android.libraries.designsystem.components.preferences.PreferenceSwitch
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.IconButton
import io.element.android.libraries.designsystem.theme.components.IconSource
import io.element.android.libraries.designsystem.theme.components.ListItem
import io.element.android.libraries.designsystem.theme.components.Text
import java.text.DateFormat
import java.util.Date

@Composable
@ReadOnlyComposable
private fun OverdubSources.label(source: OverdubSource): String = when (source) {
    mainTrack -> stringResource(R.string.screen_settings_overdub_main)
    is OverdubSource.Track -> stringResource(R.string.screen_settings_overdub_track, source.name)
    is OverdubSource.Snapshot -> stringResource(R.string.screen_settings_overdub_snapshot, source.number)
    local -> stringResource(R.string.screen_settings_overdub_checkout)
    is OverdubSource.Server -> source.fingerprint
}

@Composable
@ReadOnlyComposable
internal fun OverdubSources.summary(): String {
    val source = selected
    if (source !is OverdubSource.Server) return label(source)
    val message = when (status) {
        DevStatus.CONNECTING, DevStatus.STOPPED -> R.string.screen_settings_overdub_local_connecting
        DevStatus.ACTIVE -> R.string.screen_settings_overdub_local_active
        DevStatus.DISCONNECTED -> R.string.screen_settings_overdub_local_disconnected
        DevStatus.REQUIRES_NEW_BUILD -> R.string.screen_settings_overdub_local_rebuild
        DevStatus.REFUSED -> R.string.screen_settings_overdub_local_refused
    }
    return stringResource(R.string.screen_settings_overdub_status, label(source), stringResource(message))
}

@Composable
internal fun OverdubBar(sources: OverdubSources, onOpen: () -> Unit) {
    val accent = ElementTheme.colors.textActionAccent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onOpen)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .heightIn(min = 40.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = CompoundIcons.Code(), contentDescription = stringResource(R.string.screen_settings_overdub_title), tint = accent)
        Text(
            text = sources.summary(),
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            color = ElementTheme.colors.textPrimary,
            style = ElementTheme.typography.fontBodyMdMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(imageVector = CompoundIcons.ChevronRight(), contentDescription = null, tint = accent)
    }
}

@Composable
internal fun OverdubPage(
    sources: OverdubSources,
    state: ApkUpdateState,
    manualCheck: Boolean,
    onBack: () -> Unit,
    onSelect: (OverdubSource) -> Unit,
    onCheck: () -> Unit,
    onInstall: () -> Unit = onCheck,
) {
    val previewing = sources.selected is OverdubSource.Snapshot
    val canSwitch = state == ApkUpdateState.Idle || state == ApkUpdateState.Ready || state is ApkUpdateState.Failed
    PreferencePage(title = stringResource(R.string.screen_settings_overdub_title), onBackClick = onBack) {
        PreferenceCategory(
            title = stringResource(R.string.screen_settings_overdub_build, BuildConfig.VERSION_CODE, BuildConfig.GIT_REVISION.take(8)),
            showTopDivider = false,
        ) {
            DebugApkUpdateRow(state, manualCheck, onCheck, previewing = previewing)
            if (sources.selected is OverdubSource.Track) InstallNowButton(state, onInstall)
            ShizukuPreference()
            PreferenceSwitch(
                title = stringResource(R.string.screen_settings_overdub_automatic),
                subtitle = stringResource(R.string.screen_settings_overdub_automatic_hint),
                isChecked = sources.automatic,
                onCheckedChange = sources::setAutomaticInstall,
            )
        }
        PreferenceCategory(title = stringResource(R.string.screen_settings_overdub_tracks)) {
            sources.tracks.forEach { SourceRow(sources, it, canSwitch, onSelect) }
            AddSource(server = false, sources)
        }
        PreferenceCategory(title = stringResource(R.string.screen_settings_overdub_servers)) {
            sources.servers.forEach { SourceRow(sources, it, canSwitch, onSelect) }
            AddSource(server = true, sources)
        }
        PreferenceCategory(title = stringResource(R.string.screen_settings_overdub_snapshots)) {
            val connected = sources.selected is OverdubSource.Server && sources.status == DevStatus.ACTIVE
            ListItem(
                leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Pin())),
                content = { Text(stringResource(R.string.screen_settings_overdub_capture)) },
                supportingContent = { Text(stringResource(R.string.screen_settings_overdub_capture_hint)) },
                enabled = connected,
                onClick = { sources.capture(Overdub.active) }.takeIf { connected },
            )
            sources.snapshots.forEach { SourceRow(sources, it, canSwitch, onSelect) }
        }
        PreferenceCategory(title = stringResource(R.string.screen_settings_overdub_diagnostics_title)) {
            SelectionContainer {
                Text(
                    text = stringResource(
                        R.string.screen_settings_overdub_diagnostics,
                        BuildConfig.VERSION_NAME,
                        BuildConfig.GIT_BRANCH_NAME,
                        OverdubApp.hostId,
                    ),
                    style = ElementTheme.typography.fontBodyMdRegular,
                    color = ElementTheme.colors.textSecondary,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
}

@Composable
private fun SourceRow(
    sources: OverdubSources,
    item: OverdubSource,
    canSwitch: Boolean,
    onSelect: (OverdubSource) -> Unit,
) {
    val title = sources.label(item)
    val active = item == sources.selected
    val details = when (item) {
        is OverdubSource.Snapshot -> {
            val time = remember(item) { DateFormat.getTimeInstance(DateFormat.MEDIUM).format(Date(item.capturedAt)) }
            stringResource(R.string.screen_settings_overdub_status, sources.label(item.server), time)
        }
        is OverdubSource.Server -> if (item == sources.local) item.fingerprint else null
        is OverdubSource.Track -> if (item == mainTrack) stringResource(R.string.screen_settings_overdub_main_hint) else null
    }
    ListItem(
        content = { Text(title) },
        supportingContent = details?.let { { Text(it) } },
        leadingContent = ListItemContent.RadioButton(active),
        enabled = canSwitch || active,
        onClick = { onSelect(item) }.takeIf { !active && canSwitch },
        trailingContent = if (!sources.canForget(item)) null else ListItemContent.Custom {
            IconButton(onClick = { sources.forget(item) }) {
                Icon(imageVector = CompoundIcons.Delete(), contentDescription = stringResource(R.string.screen_settings_overdub_forget, title))
            }
        },
    )
}

@Composable
private fun AddSource(server: Boolean, sources: OverdubSources) {
    var adding by remember { mutableStateOf(false) }
    val title = stringResource(if (server) R.string.screen_settings_overdub_add_server else R.string.screen_settings_overdub_add_track)
    ListItem(
        leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Plus())),
        content = { Text(title, color = ElementTheme.colors.textActionAccent) },
        onClick = { adding = true },
    )
    if (adding) {
        TextFieldDialog(
            title = title,
            content = stringResource(if (server) R.string.screen_settings_overdub_trust else R.string.screen_settings_overdub_rollout),
            value = null,
            placeholder = stringResource(if (server) R.string.screen_settings_overdub_link else R.string.screen_settings_overdub_group),
            validation = { input ->
                if (server) {
                    devKey(input)?.let { key -> sources.servers.none { it.key == key } } == true
                } else {
                    val name = input.orEmpty().trim()
                    validTrack(name) && sources.tracks.none { it.name == name }
                }
            },
            onSubmit = {
                if (server) sources.saveServer(it) else sources.saveTrack(it.trim())
                adding = false
            },
            onDismissRequest = { adding = false },
        )
    }
}

internal class DevStatusPreviewParam : PreviewParameterProvider<DevStatus> {
    override val values = DevStatus.entries.asSequence()
}

@PreviewsDayNight
@Composable
internal fun OverdubPreview(@PreviewParameter(DevStatusPreviewParam::class) status: DevStatus) = ElementPreview {
    val context = LocalContext.current
    val sources = remember(status) {
        OverdubSources(context.getSharedPreferences("preview", 0), if (status == DevStatus.STOPPED) null else "a".repeat(64)).also {
            it.status = status
        }
    }
    Column {
        if (sources.selected != mainTrack) OverdubBar(sources) {}
        OverdubPage(sources, ApkUpdateState.Idle, false, {}, {}, {})
    }
}
