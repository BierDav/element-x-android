/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.designsystem.components.wallpaper

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.paint
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.vectorResource
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.size.Scale
import io.element.android.compound.theme.ElementTheme
import io.element.android.libraries.designsystem.R
import io.element.android.libraries.designsystem.theme.chatBackground
import io.element.android.libraries.designsystem.theme.chatDoodles
import kotlin.math.roundToInt

/**
 * Renders the configured chat wallpaper behind a timeline or preview, overlaid with
 * a theme-aware dimming scrim so message text remains legible. Without a picture, it draws doodles.
 *
 * @param wallpaperValue the stored wallpaper, or null for the default one.
 * @param dimming how much of the picture the scrim covers.
 * @param tint the color of the chat theme, or null for the default one.
 */
@Composable
fun Modifier.chatWallpaper(
    wallpaperValue: String?,
    dimming: Float,
    tint: Color? = null,
): Modifier {
    val model = remember(wallpaperValue) {
        ChatWallpaperCatalog.toCoilModel(wallpaperValue)
    } ?: return chatDoodles(tint)

    val context = LocalContext.current
    val window = LocalWindowInfo.current.containerSize
    val request = remember(context, model, window) {
        ImageRequest.Builder(context)
            .data(model)
            .size(window.width.coerceAtLeast(1), window.height.coerceAtLeast(1))
            .scale(Scale.FILL)
            .build()
    }
    val clampedDimming = dimming.coerceIn(0f, 0.75f)
    val scrimColor = if (ElementTheme.isLightTheme) {
        Color.White.copy(alpha = clampedDimming * 0.85f)
    } else {
        Color.Black.copy(alpha = clampedDimming)
    }
    return background(ElementTheme.colors.chatBackground)
        .clipToBounds()
        .paint(rememberAsyncImagePainter(request), sizeToIntrinsics = false, contentScale = ContentScale.Crop)
        .background(scrimColor)
        .background(tint?.copy(alpha = 0.25f) ?: Color.Transparent)
}

/** The background of a chat without a picture. */
@Composable
fun Modifier.chatDoodles(tint: Color? = null): Modifier {
    val colors = ElementTheme.colors
    val background = tint ?: colors.chatBackground
    val lines = if (tint == null) colors.chatDoodles else colors.textPrimary.copy(alpha = 0.07f)
    val doodles = rememberVectorPainter(ImageVector.vectorResource(R.drawable.chat_doodles))
    return drawWithCache {
        // Drawing one tile and repeating it keeps scrolling and the transitions of the pages cheap.
        val tile = ImageBitmap(doodles.intrinsicSize.width.roundToInt(), doodles.intrinsicSize.height.roundToInt())
        CanvasDrawScope().draw(this, layoutDirection, Canvas(tile), doodles.intrinsicSize) {
            with(doodles) { draw(size, colorFilter = ColorFilter.tint(lines)) }
        }
        val brush = ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
        onDrawBehind {
            drawRect(background)
            drawRect(brush)
        }
    }
}
