/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.x

import android.content.pm.PackageManager
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import at.quickme.overdub.android.ApkUpdateState
import io.element.android.libraries.designsystem.theme.components.Button
import io.element.android.libraries.designsystem.theme.components.ListItem
import io.element.android.libraries.designsystem.theme.components.Text
import rikka.shizuku.Shizuku

@Composable
internal fun InstallNowButton(state: ApkUpdateState, onClick: () -> Unit) {
    if (state == ApkUpdateState.Idle || state == ApkUpdateState.Ready || state is ApkUpdateState.Available) {
        Button(
            text = stringResource(R.string.screen_settings_overdub_install_now),
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
internal fun ShizukuPreference() {
    var running by remember { mutableStateOf(false) }
    var authorised by remember { mutableStateOf(false) }
    fun refresh() {
        running = Shizuku.pingBinder() && !Shizuku.isPreV11()
        authorised = running && runCatching { Shizuku.checkSelfPermission() }.getOrNull() == PackageManager.PERMISSION_GRANTED
    }
    LifecycleResumeEffect(Unit) {
        refresh()
        onPauseOrDispose {}
    }
    DisposableEffect(Unit) {
        val connected = Shizuku.OnBinderReceivedListener { refresh() }
        val disconnected = Shizuku.OnBinderDeadListener { refresh() }
        val permission = Shizuku.OnRequestPermissionResultListener { _, _ -> refresh() }
        Shizuku.addBinderReceivedListenerSticky(connected)
        Shizuku.addBinderDeadListener(disconnected)
        Shizuku.addRequestPermissionResultListener(permission)
        onDispose {
            Shizuku.removeBinderReceivedListener(connected)
            Shizuku.removeBinderDeadListener(disconnected)
            Shizuku.removeRequestPermissionResultListener(permission)
        }
    }
    val hint = when {
        authorised -> R.string.screen_settings_overdub_shizuku_enabled
        running -> R.string.screen_settings_overdub_shizuku_warning
        else -> R.string.screen_settings_overdub_shizuku_offline
    }
    ListItem(
        content = { Text(stringResource(if (authorised) R.string.screen_settings_overdub_shizuku else R.string.screen_settings_overdub_enable_shizuku)) },
        supportingContent = { Text(stringResource(hint)) },
        onClick = if (!running || authorised) null else {
            { runCatching { Shizuku.requestPermission(1) }.onFailure { refresh() } }
        },
    )
}
