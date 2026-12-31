/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.x

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import at.quickme.overdub.android.ApkUpdateState
import at.quickme.overdub.android.ApkUpdates
import at.quickme.overdub.android.OverdubUpdateDialog
import at.quickme.overdub.android.rememberApkUpdates
import at.quickme.overdub.app.OverdubApp
import at.quickme.overdub.ui.LocalOpenOverdubControls
import at.quickme.overdub.ui.OverdubDevFrame
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.SingleIn
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.preferences.api.ApkUpdatesRenderer
import io.element.android.libraries.designsystem.components.list.ListItemContent
import io.element.android.libraries.designsystem.theme.components.IconSource
import io.element.android.libraries.designsystem.theme.components.ListItem
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.di.annotations.ApplicationContext
import io.element.android.services.appnavstate.api.AppForegroundStateService
import io.element.android.services.appnavstate.api.AppNavigationStateService
import io.element.android.services.appnavstate.api.NavigationState
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

/** Overdub shows the code of a computer and offers new builds. This only says when an update may interrupt. */
@SingleIn(AppScope::class)
@ContributesIntoSet(AppScope::class)
class DebugApkUpdates(
    @ApplicationContext context: Context,
    private val navigation: AppNavigationStateService,
    private val foreground: AppForegroundStateService,
) : ApkUpdatesRenderer {
    private val updates = ApkUpdates.get(context)

    /** Somebody has tapped the row, also before the sign-in, so the update does not wait for a better moment. */
    private var isWanted by mutableStateOf(false)

    @Composable
    override fun Observe(content: @Composable () -> Unit) {
        val location by navigation.appNavigationState.collectAsState()
        val state by updates.state.collectAsState()
        LaunchedEffect(state) {
            // Not after a failure, or its Retry would wait for ever.
            if (state == ApkUpdateState.Idle) isWanted = false
        }
        // An update ends the app, so it waits for the end of a sign-in, a chat or a call. Whoever changes the code does not.
        val isIdle = isWanted || location.navigationState is NavigationState.Session
        val isSafe = BuildConfig.OVERDUB_LOCAL_DEV || isIdle && !isInCall(foreground)
        rememberApkUpdates(safeToInstall = isSafe)
        if (BuildConfig.OVERDUB_LOCAL_DEV) CheckOften()
        OverdubDevFrame(OverdubApp, darkTheme = !ElementTheme.isLightTheme, content = content)
        if (isSafe) {
            Box(Modifier.statusBarsPadding()) { OverdubUpdateDialog(updates) }
        }
    }

    /** An edit of native code comes as a new APK. */
    @Composable
    private fun CheckOften() {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    updates.checkForUpdates()
                    delay(10.seconds)
                }
            }
        }
    }

    @Composable
    override fun Render(modifier: Modifier) {
        val open = LocalOpenOverdubControls.current
        val state by updates.state.collectAsState()
        Column(modifier) {
            ListItem(
                content = { Text(stringResource(R.string.screen_overdub_title)) },
                leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Code())),
                trailingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.ChevronRight())),
                onClick = open,
            )
            CheckForUpdates(state) {
                isWanted = true
                updates.checkForUpdates(manual = true)
            }
        }
    }
}
