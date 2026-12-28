/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.designsystem.components.wallpaper

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import io.element.android.compound.theme.ElementTheme

/**
 * Renders the configured chat wallpaper behind a timeline or preview, overlaid with
 * a theme-aware dimming scrim so message text remains legible.
 */
@Composable
fun ChatWallpaperBackground(
    wallpaperValue: String?,
    dimming: Float,
    modifier: Modifier = Modifier,
) {
    val model = remember(wallpaperValue) {
        ChatWallpaperCatalog.toCoilModel(wallpaperValue)
    } ?: return

    val context = LocalContext.current
    val isLight = ElementTheme.isLightTheme
    val clampedDimming = dimming.coerceIn(0f, 0.75f)
    val scrimColor = if (isLight) {
        Color.White.copy(alpha = clampedDimming * 0.85f)
    } else {
        Color.Black.copy(alpha = clampedDimming)
    }

    Box(modifier = modifier.fillMaxSize()) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(model)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (clampedDimming > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimColor),
            )
        }
    }
}
