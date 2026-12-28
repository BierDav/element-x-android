/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.designsystem.colors

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.util.Locale
import kotlin.math.abs

/**
 * An opaque color, with [hue] in 0..360 and [saturation] and [lightness] in 0..1.
 */
data class HslColor(
    val hue: Float,
    val saturation: Float,
    val lightness: Float,
) {
    fun toColor(): Color = Color.hsl(hue.coerceIn(0f, 360f), saturation.coerceIn(0f, 1f), lightness.coerceIn(0f, 1f))

    fun toHex(): String = String.format(Locale.ROOT, "#%06X", toColor().toArgb() and 0xFFFFFF)

    companion object {
        fun from(color: Color): HslColor {
            val max = maxOf(color.red, color.green, color.blue)
            val min = minOf(color.red, color.green, color.blue)
            val delta = max - min
            val lightness = (max + min) / 2
            if (delta == 0f) return HslColor(0f, 0f, lightness)
            val saturation = delta / (1 - abs(2 * lightness - 1))
            val sector = when (max) {
                color.red -> (color.green - color.blue) / delta
                color.green -> (color.blue - color.red) / delta + 2
                else -> (color.red - color.green) / delta + 4
            }
            return HslColor((sector * 60 + 360) % 360, saturation.coerceIn(0f, 1f), lightness)
        }

        /** Parses `#RRGGBB`, with or without the leading `#`. */
        fun parseHex(hex: String): HslColor? {
            val digits = hex.trim().removePrefix("#")
            if (!digits.matches(Regex("[0-9a-fA-F]{6}"))) return null
            return from(Color(0xFF000000.toInt() or digits.toInt(16)))
        }
    }
}
