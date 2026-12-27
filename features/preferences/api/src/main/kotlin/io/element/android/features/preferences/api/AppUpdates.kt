/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.api

import kotlinx.coroutines.flow.StateFlow

interface AppUpdates {
    /** Null when this build has no in-app updater. */
    val status: StateFlow<Status?>

    fun checkForUpdates()

    enum class Status {
        Checking,
        UpToDate,
        RestartRequired,
        Failed,
    }
}
