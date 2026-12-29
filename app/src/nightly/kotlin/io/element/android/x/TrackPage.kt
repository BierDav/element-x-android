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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import at.quickme.overdub.android.ApkUpdateState
import at.quickme.overdub.android.TrackState
import at.quickme.overdub.apk.OverdubLink
import at.quickme.overdub.apk.TrackInfo
import at.quickme.overdub.app.OverdubApp
import at.quickme.overdub.dev.DevStatus
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.libraries.designsystem.components.list.ListItemContent
import io.element.android.libraries.designsystem.components.preferences.PreferenceCategory
import io.element.android.libraries.designsystem.components.preferences.PreferencePage
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.IconButton
import io.element.android.libraries.designsystem.theme.components.IconSource
import io.element.android.libraries.designsystem.theme.components.ListItem
import io.element.android.libraries.designsystem.theme.components.Text
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.scan
import java.text.DateFormat
import java.util.Date

internal sealed interface TrackEvent {
    data object Check : TrackEvent
    data class Open(val name: String) : TrackEvent
    data object ShowInstalled : TrackEvent
    data class ShowPreview(val link: OverdubLink.Dev) : TrackEvent
    data class ForgetPreview(val link: OverdubLink.Dev) : TrackEvent
    data object ForgetComputers : TrackEvent
    data object Capture : TrackEvent
    data class ShowSnapshot(val snapshot: Snapshot) : TrackEvent
    data class ForgetSnapshot(val snapshot: Snapshot) : TrackEvent
}

internal val ApkUpdateState.isWorking
    get() = this is ApkUpdateState.Downloading || this == ApkUpdateState.Verifying || this == ApkUpdateState.Installing

/** Then the bar has to be there, or nobody would know what they are looking at. */
internal fun TrackState.isAwayFromMain(previews: Previews) = !current.isMain || preview != null || previews.snapshot != null

/**
 * What the updates do, and what they did before.
 *
 * @property checks how many there were, also those that start by themselves
 */
internal data class UpdateStep(
    val now: ApkUpdateState = ApkUpdateState.Idle,
    val before: ApkUpdateState = ApkUpdateState.Idle,
    val checks: Int = 0,
) {
    /** A check has led to this, and not a download that somebody wanted. */
    val isFromCheck get() = before == ApkUpdateState.Checking
    val foundNothing get() = isFromCheck && now == ApkUpdateState.Idle
}

internal fun Flow<ApkUpdateState>.history(): Flow<UpdateStep> = distinctUntilChanged()
    .scan(UpdateStep()) { last, now -> UpdateStep(now, last.now, if (now == ApkUpdateState.Checking) last.checks + 1 else last.checks) }

@Composable
@ReadOnlyComposable
private fun TrackInfo.name(): String = if (isMain) stringResource(R.string.screen_overdub_main) else label

@Composable
@ReadOnlyComposable
private fun Snapshot.title() = stringResource(R.string.screen_overdub_snapshot, number, name)

/** What the app runs right now. */
@Composable
@ReadOnlyComposable
internal fun TrackState.summary(previews: Previews): String {
    previews.snapshot?.let { return it.title() }
    preview?.let { return stringResource(R.string.screen_overdub_pair, it.name, stringResource(previews.status.text)) }
    if (hasEnded) return stringResource(R.string.screen_overdub_ended, current.name())
    val title = current.title.takeIf { it.isNotEmpty() && it != current.label && !current.isMain } ?: return current.name()
    return stringResource(R.string.screen_overdub_pair, current.name(), title)
}

private val DevStatus.text
    get() = when (this) {
        DevStatus.CONNECTING, DevStatus.STOPPED -> R.string.screen_overdub_connecting
        DevStatus.ACTIVE -> R.string.screen_overdub_live
        DevStatus.DISCONNECTED -> R.string.screen_overdub_disconnected
        DevStatus.REQUIRES_NEW_BUILD -> R.string.screen_overdub_rebuild
        DevStatus.REFUSED -> R.string.screen_overdub_refused
    }

/** Says that this is not the installed Main, or how far a download is. */
@Composable
internal fun TrackBar(state: TrackState, previews: Previews, updateState: ApkUpdateState, onOpen: () -> Unit) {
    val accent = ElementTheme.colors.textActionAccent
    val text = when (updateState) {
        is ApkUpdateState.Downloading -> stringResource(R.string.screen_overdub_downloading, (updateState.progress * 100).toInt())
        ApkUpdateState.Verifying, ApkUpdateState.Installing -> stringResource(R.string.screen_overdub_installing)
        else -> state.summary(previews)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onOpen)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = CompoundIcons.Code(), contentDescription = stringResource(R.string.screen_overdub_title), tint = accent)
        Text(
            text = text,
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
internal fun TrackPage(
    state: TrackState,
    previews: Previews,
    updateState: ApkUpdateState,
    isUpToDate: Boolean,
    onBack: () -> Unit,
    onEvent: (TrackEvent) -> Unit,
) {
    val isInstalled = state.preview == null && previews.snapshot == null
    PreferencePage(title = stringResource(R.string.screen_overdub_title), onBackClick = onBack) {
        CheckRow(updateState, isUpToDate, onCheck = { onEvent(TrackEvent.Check) })
        PreferenceCategory(title = stringResource(R.string.screen_overdub_tracks)) {
            // Without the server or after its end, the installed one is not in the list. It is the way out of a preview.
            val isListed = state.all.any { it.name == state.current.name }
            for (track in if (isListed) state.all else state.all + state.current) {
                val isCurrent = track.name == state.current.name
                ChoiceRow(
                    title = track.name(),
                    details = track.details(),
                    isSelected = isCurrent && isInstalled,
                    onSelect = { onEvent(if (isCurrent) TrackEvent.ShowInstalled else TrackEvent.Open(track.name)) },
                )
            }
            if (state.all.size <= 1) Hint(stringResource(R.string.screen_overdub_tracks_hint))
        }
        PreferenceCategory(title = stringResource(R.string.screen_overdub_previews)) {
            for (link in state.previews) {
                val isShown = link.key == state.devServer
                ChoiceRow(
                    title = link.name,
                    details = if (isShown) stringResource(previews.status.text) else link.fingerprint,
                    isSelected = isShown,
                    onSelect = { onEvent(TrackEvent.ShowPreview(link)) },
                    onForget = { onEvent(TrackEvent.ForgetPreview(link)) },
                )
            }
            for (snapshot in previews.snapshots) {
                val time = remember(snapshot) { DateFormat.getTimeInstance(DateFormat.MEDIUM).format(Date(snapshot.capturedAt)) }
                ChoiceRow(
                    title = snapshot.title(),
                    details = time,
                    isSelected = snapshot == previews.snapshot,
                    onSelect = { onEvent(TrackEvent.ShowSnapshot(snapshot)) },
                    onForget = { onEvent(TrackEvent.ForgetSnapshot(snapshot)) },
                )
            }
            if (state.preview != null && previews.status == DevStatus.ACTIVE) {
                ListItem(
                    leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Pin())),
                    content = { Text(stringResource(R.string.screen_overdub_capture)) },
                    supportingContent = { Text(stringResource(R.string.screen_overdub_capture_hint)) },
                    onClick = { onEvent(TrackEvent.Capture) },
                )
            }
            if (state.previews.isEmpty()) {
                Hint(stringResource(R.string.screen_overdub_previews_hint))
            } else {
                ListItem(
                    leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Delete())),
                    content = { Text(stringResource(R.string.screen_overdub_forget_computers)) },
                    supportingContent = { Text(stringResource(R.string.screen_overdub_forget_computers_hint)) },
                    onClick = { onEvent(TrackEvent.ForgetComputers) },
                )
            }
        }
        PreferenceCategory(title = stringResource(R.string.screen_overdub_build)) {
            SelectionContainer {
                Hint("${BuildConfig.VERSION_NAME}\n${BuildConfig.GIT_BRANCH_NAME} · ${BuildConfig.GIT_REVISION.take(8)}\n${OverdubApp.hostId}")
            }
        }
    }
}

@Composable
@ReadOnlyComposable
private fun TrackInfo.details(): String? = listOfNotNull(
    title.takeIf { it != label && !isMain },
    commit.take(8),
    if (changes) stringResource(R.string.screen_overdub_changes) else null,
    machine,
).filter { it.isNotEmpty() }.joinToString(" · ").ifEmpty { null }

@Composable
private fun CheckRow(state: ApkUpdateState, isUpToDate: Boolean, onCheck: () -> Unit) {
    val message = when {
        state == ApkUpdateState.Checking -> stringResource(R.string.screen_overdub_checking)
        state is ApkUpdateState.Downloading -> stringResource(R.string.screen_overdub_downloading, (state.progress * 100).toInt())
        state.isWorking -> stringResource(R.string.screen_overdub_installing)
        isUpToDate -> stringResource(R.string.screen_overdub_current)
        else -> null
    }
    ListItem(
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        content = { Text(stringResource(R.string.screen_overdub_check)) },
        leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Download())),
        supportingContent = message?.let { { Text(it) } },
        onClick = onCheck.takeIf { state == ApkUpdateState.Idle || state is ApkUpdateState.Failed },
    )
}

@Composable
private fun ChoiceRow(
    title: String,
    details: String?,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onForget: (() -> Unit)? = null,
) {
    ListItem(
        content = { Text(title) },
        supportingContent = details?.let { { Text(it) } },
        leadingContent = ListItemContent.RadioButton(isSelected),
        onClick = onSelect.takeIf { !isSelected },
        trailingContent = onForget?.let { forget ->
            ListItemContent.Custom {
                IconButton(onClick = forget) {
                    Icon(imageVector = CompoundIcons.Delete(), contentDescription = stringResource(R.string.screen_overdub_forget, title))
                }
            }
        },
    )
}

@Composable
private fun Hint(text: String) {
    Text(
        text = text,
        style = ElementTheme.typography.fontBodyMdRegular,
        color = ElementTheme.colors.textSecondary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

internal class TrackStatePreviewParam : PreviewParameterProvider<TrackState> {
    private val main = TrackInfo("main", title = "Main")
    private val pull = TrackInfo("camera", "Open the camera from the composer without leaving the chat", 42, "8d41c0aa5512", changes = true, machine = "laptop")
    private val branch = TrackInfo("fix-badge", "fix-badge", commit = "77ab01f29981", machine = "laptop")
    private val live = OverdubLink.Dev("a".repeat(64), "b".repeat(87), "", "feature/camera")
    override val values = sequenceOf(
        TrackState(main),
        TrackState(main, listOf(main, pull, branch)),
        TrackState(pull, listOf(main, pull, branch)),
        TrackState(pull, listOf(main, branch), hasEnded = true),
        TrackState(main, listOf(main, pull), preview = live, previews = listOf(live)),
    )
}

@PreviewsDayNight
@Composable
internal fun TrackPagePreview(@PreviewParameter(TrackStatePreviewParam::class) state: TrackState) = ElementPreview {
    val previews = remember { Previews().also { it.status = DevStatus.ACTIVE } }
    Column {
        TrackBar(state, previews, ApkUpdateState.Idle, onOpen = {})
        TrackPage(state, previews, ApkUpdateState.Idle, isUpToDate = true, onBack = {}, onEvent = {})
    }
}
