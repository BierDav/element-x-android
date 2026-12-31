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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import at.quickme.overdub.android.OverdubTrackBar
import at.quickme.overdub.android.OverdubTrackDialog
import at.quickme.overdub.android.OverdubTrackList
import at.quickme.overdub.android.OverdubUpdateDialog
import at.quickme.overdub.android.Tracks
import at.quickme.overdub.android.rememberApkUpdates
import at.quickme.overdub.app.OverdubApp
import at.quickme.overdub.dev.DevActivity
import at.quickme.overdub.dev.DevPhase
import at.quickme.overdub.dev.OverdubDevSession
import at.quickme.overdub.ui.OverdubDevBar
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.SingleIn
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.preferences.api.ApkUpdatesRenderer
import io.element.android.libraries.designsystem.components.list.ListItemContent
import io.element.android.libraries.designsystem.components.preferences.PreferencePage
import io.element.android.libraries.designsystem.theme.components.IconSource
import io.element.android.libraries.designsystem.theme.components.ListItem
import io.element.android.libraries.designsystem.theme.components.Surface
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.di.annotations.ApplicationContext
import io.element.android.services.appnavstate.api.AppForegroundStateService
import io.element.android.services.appnavstate.api.AppNavigationStateService

/** A nightly is on Main or on the track of a branch. See docs/custom-fork.md. */
@ContributesIntoSet(AppScope::class)
class TrackOrigin(@ApplicationContext private val context: Context) : OverdubOrigin {
    override fun updates(directory: String): OverdubOrigin.Source {
        val updates = checkNotNull(Tracks.get(context)).updates(OverdubApp, directory)
        return OverdubOrigin.Source(updates.directory, updates.publicKey, updates.server)
    }
}

/** Lets people try the build of a branch, or the code of a computer, and go back to Main. Overdub draws and does all of it. */
@SingleIn(AppScope::class)
@ContributesIntoSet(AppScope::class)
class TrackUpdatesRenderer(
    @ApplicationContext context: Context,
    private val navigation: AppNavigationStateService,
    private val foreground: AppForegroundStateService,
) : ApkUpdatesRenderer {
    private val tracks = checkNotNull(Tracks.get(context))
    private var showPage by mutableStateOf(false)

    @Composable
    override fun Observe(content: @Composable () -> Unit) {
        val state by tracks.state.collectAsState()
        val isBusy = isBusy(navigation, foreground)
        val updates = rememberApkUpdates(safeToInstall = !isBusy)
        val preview = state.preview
        var activity by remember(state.devServer) { mutableStateOf(DevActivity(DevPhase.CONNECTING)) }
        val hasBar = preview != null || !state.current.isMain

        Column(Modifier.fillMaxSize()) {
            if (preview != null) {
                OverdubDevBar(activity, preview.name, onOpen = { showPage = !showPage }, darkTheme = !ElementTheme.isLightTheme)
            } else if (hasBar) {
                Box(Modifier.background(MaterialTheme.colorScheme.secondaryContainer).statusBarsPadding()) {
                    OverdubTrackBar(tracks, onClick = { showPage = !showPage })
                }
            }
            Box(Modifier.fillMaxSize().then(if (hasBar) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier)) {
                Box(if (showPage) Modifier.clearAndSetSemantics {} else Modifier) {
                    OverdubDevSession(OverdubApp, state.devServer, onActivity = { activity = it }, content = content)
                }
                if (showPage) {
                    val close = { showPage = false }
                    BackHandler(onBack = close)
                    Surface {
                        PreferencePage(title = stringResource(R.string.screen_overdub_title), onBackClick = close) {
                            CheckForUpdates(updates)
                            OverdubTrackList(tracks)
                        }
                    }
                }
            }
        }
        // Nobody wants to read about an update in the middle of a chat or a call.
        if (showPage || !isBusy) OverdubUpdateDialog(updates)
        OverdubTrackDialog(tracks)
    }

    @Composable
    override fun Render(modifier: Modifier) {
        val state by tracks.state.collectAsState()
        ListItem(
            modifier = modifier,
            content = { Text(stringResource(R.string.screen_overdub_title)) },
            leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Code())),
            trailingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.ChevronRight())),
            supportingContent = { Text(state.preview?.name ?: state.current.label) },
            onClick = { showPage = true },
        )
    }
}
