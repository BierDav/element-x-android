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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import at.quickme.overdub.Overdub
import at.quickme.overdub.android.ApkUpdates
import at.quickme.overdub.android.OverdubTrackDialog
import at.quickme.overdub.android.OverdubUpdateDialog
import at.quickme.overdub.android.Tracks
import at.quickme.overdub.android.rememberApkUpdates
import at.quickme.overdub.app.OverdubApp
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.SingleIn
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.preferences.api.ApkUpdatesRenderer
import io.element.android.libraries.designsystem.components.list.ListItemContent
import io.element.android.libraries.designsystem.theme.components.IconSource
import io.element.android.libraries.designsystem.theme.components.ListItem
import io.element.android.libraries.designsystem.theme.components.Surface
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.di.annotations.AppCoroutineScope
import io.element.android.libraries.di.annotations.ApplicationContext
import io.element.android.services.appnavstate.api.AppForegroundStateService
import io.element.android.services.appnavstate.api.AppNavigationStateService
import io.element.android.services.appnavstate.api.NavigationState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

/** A nightly is on Main or on the track of a branch. See docs/custom-fork.md. */
@ContributesIntoSet(AppScope::class)
class TrackOrigin(@ApplicationContext private val context: Context) : OverdubOrigin {
    override fun updates(directory: String): OverdubOrigin.Source {
        val updates = checkNotNull(Tracks.get(context)).updates(OverdubApp, directory)
        return OverdubOrigin.Source(updates.directory, updates.publicKey, updates.server)
    }
}

/** Lets people try the build of a branch, or the code of a computer, and go back to Main. */
@SingleIn(AppScope::class)
@ContributesIntoSet(AppScope::class)
class TrackUpdatesRenderer(
    @ApplicationContext context: Context,
    private val navigation: AppNavigationStateService,
    private val foreground: AppForegroundStateService,
    private val nightlyUpdates: NightlyUpdates,
    @AppCoroutineScope appScope: CoroutineScope,
) : ApkUpdatesRenderer {
    private val tracks = checkNotNull(Tracks.get(context))
    private val previews = Previews()
    private var showPage by mutableStateOf(false)

    /** Outlives the activity, or a check from before would look like a wish. */
    private val history = ApkUpdates.get(context).state.history().stateIn(appScope, SharingStarted.Eagerly, UpdateStep())

    /** The number of the check that somebody asked for on the page. */
    private var wantedCheck by mutableStateOf<Int?>(null)

    @Composable
    override fun Observe(content: @Composable () -> Unit) {
        val location by navigation.appNavigationState.collectAsState()
        val inCall by foreground.isInCall.collectAsState()
        val ringing by foreground.hasRingingCall.collectAsState()
        val state by tracks.state.collectAsState()
        val updates = rememberApkUpdates(safeToInstall = !inCall && !ringing)
        val check by history.collectAsState()
        val updateState = check.now
        LaunchedEffect(state.preview) {
            if (state.preview != null) previews.snapshot = null
        }

        val showBar = state.isAwayFromMain(previews) || updateState.isWorking
        val inset = if (showBar) Modifier.background(ElementTheme.colors.bgAccentSubtle).statusBarsPadding() else Modifier
        Column(Modifier.fillMaxSize().then(inset)) {
            if (showBar) TrackBar(state, previews, updateState) { show(!showPage) }
            Box(Modifier.fillMaxSize()) {
                Box(if (showPage) Modifier.clearAndSetSemantics {} else Modifier) {
                    PreviewContent(
                        host = OverdubApp,
                        server = state.devServer,
                        snapshot = previews.snapshot?.module,
                        onStatus = { previews.status = it },
                        content = content,
                    )
                }
                if (showPage) {
                    BackHandler { show(false) }
                    Surface {
                        TrackPage(
                            state = state,
                            previews = previews,
                            updateState = updateState,
                            isUpToDate = check.foundNothing && check.checks == wantedCheck,
                            onBack = { show(false) },
                            onEvent = { event ->
                                if (event == TrackEvent.Check) {
                                    wantedCheck = check.checks + 1
                                    nightlyUpdates.checkForUpdates()
                                    updates.checkForUpdates(manual = true)
                                } else {
                                    handle(event)
                                }
                            },
                        )
                        LaunchedEffect(Unit) { tracks.refresh() }
                    }
                }
            }
        }
        // Nobody wants to read about a check in the middle of a chat or a call. A switch was their own wish.
        val isBusy = inCall || ringing || location.navigationState is NavigationState.Room || location.navigationState is NavigationState.Thread
        if (!updateState.isWorking && (showPage || !isBusy || !check.isFromCheck)) OverdubUpdateDialog(updates)
        OverdubTrackDialog(tracks)
    }

    private fun show(page: Boolean) {
        showPage = page
        wantedCheck = null
    }

    private fun handle(event: TrackEvent) {
        when (event) {
            TrackEvent.Check -> Unit
            is TrackEvent.Open -> tracks.open(event.name)
            TrackEvent.ShowInstalled -> {
                previews.snapshot = null
                tracks.stopPreview()
            }
            is TrackEvent.ShowPreview -> tracks.preview(event.link)
            is TrackEvent.ForgetPreview -> tracks.forget(event.link)
            TrackEvent.Capture -> {
                tracks.state.value.preview?.let { previews.capture(it.name, Overdub.active) }
                if (previews.snapshot != null) tracks.stopPreview()
            }
            is TrackEvent.ShowSnapshot -> {
                previews.snapshot = event.snapshot
                // Or the live code would come back with the next activity.
                tracks.stopPreview()
            }
            is TrackEvent.ForgetSnapshot -> previews.forget(event.snapshot)
            TrackEvent.ForgetComputers -> {
                previews.snapshot = null
                tracks.forgetComputers()
            }
        }
    }

    @Composable
    override fun Render(modifier: Modifier) {
        val state by tracks.state.collectAsState()
        ListItem(
            modifier = modifier,
            content = { Text(stringResource(R.string.screen_overdub_title)) },
            leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Code())),
            trailingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.ChevronRight())),
            supportingContent = { Text(state.summary(previews)) },
            onClick = { show(true) },
        )
    }
}
