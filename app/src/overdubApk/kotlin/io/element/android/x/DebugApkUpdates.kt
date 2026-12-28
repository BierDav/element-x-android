/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.x

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import at.quickme.overdub.Overdub
import at.quickme.overdub.OverdubHost
import at.quickme.overdub.android.ApkUpdateState
import at.quickme.overdub.android.OverdubUpdateDialog
import at.quickme.overdub.android.rememberApkUpdates
import at.quickme.overdub.app.OverdubApp
import at.quickme.overdub.dev.DevStatus
import at.quickme.overdub.dev.OverdubDev
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.SingleIn
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.preferences.api.ApkUpdatesRenderer
import io.element.android.libraries.designsystem.components.list.ListItemContent
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.IconSource
import io.element.android.libraries.designsystem.theme.components.ListItem
import io.element.android.libraries.designsystem.theme.components.Surface
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.di.annotations.ApplicationContext
import io.element.android.services.appnavstate.api.AppForegroundStateService
import io.element.android.services.appnavstate.api.AppNavigationStateService
import io.element.android.services.appnavstate.api.NavigationState
import kotlinx.coroutines.delay

@SingleIn(AppScope::class)
@ContributesIntoSet(AppScope::class)
class DebugApkUpdates(
    @ApplicationContext context: Context,
    private val navigation: AppNavigationStateService,
    private val foreground: AppForegroundStateService,
) : ApkUpdatesRenderer {
    private val host: OverdubHost = OverdubApp
    private val sources = OverdubSources(
        context.getSharedPreferences("overdub-sources", Context.MODE_PRIVATE),
        host.devServer.takeIf { BuildConfig.OVERDUB_LOCAL_DEV },
    )
    private var showSettings by mutableStateOf(false)

    @Composable
    override fun Observe(content: @Composable () -> Unit) {
        val location by navigation.appNavigationState.collectAsState()
        val inCall by foreground.isInCall.collectAsState()
        val ringing by foreground.hasRingingCall.collectAsState()
        val selected = sources.selected
        var installRequested by remember(selected) { mutableStateOf(false) }
        val idle = location.navigationState is NavigationState.Session && !inCall && !ringing
        val safe = sources.canInstall(idle, installRequested)
        val groups = sources.groups
        val updates = rememberApkUpdates(safeToInstall = safe, groups = groups)
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        if (selected is OverdubSource.Server) {
            // Native edits publish a signed APK even if no hot-reloadable functions changed.
            LaunchedEffect(lifecycle, selected) {
                lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    while (true) {
                        val current = updates.state.value
                        if (current == ApkUpdateState.Idle || current is ApkUpdateState.Failed) updates.checkForUpdates()
                        delay(10_000)
                    }
                }
            }
        }
        var previousGroups by remember { mutableStateOf(groups) }
        LaunchedEffect(groups) {
            if (previousGroups != groups) {
                previousGroups = groups
                updates.checkForUpdates()
            }
        }
        val state by updates.state.collectAsState()
        LaunchedEffect(state) {
            if (state == ApkUpdateState.Idle || state is ApkUpdateState.Failed) installRequested = false
        }
        var manualCheck by remember(selected, state == ApkUpdateState.Checking || state == ApkUpdateState.Idle) { mutableStateOf(false) }
        val offMain = selected != mainTrack
        val topInset = if (offMain) Modifier.background(ElementTheme.colors.bgAccentSubtle).statusBarsPadding() else Modifier
        Column(Modifier.fillMaxSize().then(topInset)) {
            if (offMain) {
                OverdubBar(sources) { showSettings = !showSettings }
            }
            Box(Modifier.fillMaxSize()) {
                Box(if (showSettings) Modifier.clearAndSetSemantics {} else Modifier) {
                    PreviewContent(host, selected, onStatus = {
                        sources.status = it
                        updates.onStatus(it)
                    }, content = content)
                }
                if (showSettings) {
                    val close = { showSettings = false }
                    BackHandler(onBack = close)
                    Surface {
                        OverdubPage(
                            sources = sources,
                            state = state,
                            manualCheck = manualCheck,
                            onBack = close,
                            onSelect = { source ->
                                if (source != selected) {
                                    sources.select(source)
                                    if (state == ApkUpdateState.Ready && groups != sources.groups) updates.dismiss()
                                }
                            },
                            onInstall = {
                                installRequested = true
                                if (state == ApkUpdateState.Idle) {
                                    manualCheck = true
                                    updates.checkForUpdates(manual = true)
                                }
                            },
                            onCheck = {
                                if (state == ApkUpdateState.Ready) {
                                    installRequested = true
                                } else {
                                    manualCheck = true
                                    updates.checkForUpdates(manual = true)
                                }
                            },
                        )
                    }
                }
            }
        }
        val showDialog = when {
            state == ApkUpdateState.AwaitingApproval || state == ApkUpdateState.AwaitingShizuku -> safe
            state is ApkUpdateState.Available -> safe || showSettings
            else -> showSettings
        }
        if (showDialog) {
            OverdubUpdateDialog(updates)
        }
    }

    @Composable
    override fun Render(modifier: Modifier) {
        ListItem(
            modifier = modifier,
            content = { Text(stringResource(R.string.screen_settings_overdub_title)) },
            leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Code())),
            trailingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.ChevronRight())),
            supportingContent = { Text(sources.summary()) },
            onClick = { showSettings = true },
        )
    }
}

/** Dispose the previous preview before rendering the new one, even if its server is offline. */
@Composable
internal fun PreviewContent(
    host: OverdubHost,
    source: OverdubSource,
    onStatus: (DevStatus) -> Unit,
    content: @Composable () -> Unit,
) {
    val server = (source as? OverdubSource.Server)?.key
    val snapshot = (source as? OverdubSource.Snapshot)?.module
    key(server, snapshot) {
        var ready by remember { mutableStateOf(Overdub.active == null && snapshot == null) }
        DisposableEffect(Unit) {
            if (snapshot != null) Overdub.install(snapshot, live = true, force = true)
            ready = true
            onDispose {
                if (snapshot != null && Overdub.active === snapshot) Overdub.uninstall(force = true)
            }
        }
        // The runtime changes its active module after composition. Recreate just the frame
        // once that change takes effect, keeping the native host composed throughout.
        key(ready) {
            if (ready && server != null) OverdubDev(host, server, onStatus, content) else content()
        }
    }
}

@Composable
internal fun DebugApkUpdateRow(
    state: ApkUpdateState,
    manualCheck: Boolean,
    onCheck: () -> Unit,
    modifier: Modifier = Modifier,
    previewing: Boolean = false,
) {
    val message = when (state) {
        ApkUpdateState.Idle -> if (manualCheck) R.string.screen_settings_overdub_apk_current else R.string.screen_settings_overdub_apk_check
        ApkUpdateState.Checking -> R.string.screen_settings_overdub_apk_checking
        is ApkUpdateState.Downloading -> R.string.screen_settings_overdub_apk_downloading
        ApkUpdateState.Verifying -> R.string.screen_settings_overdub_apk_verifying
        ApkUpdateState.Ready -> if (previewing) R.string.screen_settings_overdub_paused else R.string.screen_settings_overdub_apk_ready
        ApkUpdateState.Installing -> R.string.screen_settings_overdub_apk_installing
        // Overdub handles offers, approval and errors in its dialog.
        is ApkUpdateState.Available, ApkUpdateState.AwaitingApproval, ApkUpdateState.AwaitingShizuku, is ApkUpdateState.Failed -> null
    }
    ListItem(
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        content = { Text(stringResource(R.string.screen_settings_overdub_apk_title)) },
        leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Download())),
        supportingContent = message?.let { { Text(stringResource(it)) } },
        onClick = if (state == ApkUpdateState.Idle || state == ApkUpdateState.Ready && !previewing) onCheck else null,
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
        ApkUpdateState.AwaitingShizuku,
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
