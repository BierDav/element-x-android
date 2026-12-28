/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Entry in Settings contributed only by builds with a development APK feed. */
interface ApkUpdatesRenderer {
    @Composable
    fun Observe(content: @Composable () -> Unit)

    @Composable
    fun Render(modifier: Modifier)
}
