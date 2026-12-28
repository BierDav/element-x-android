/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.timeline.components.event

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import kotlin.math.roundToInt

private const val GIF_SCALE = 2 / 3f

internal const val MAX_GIF_HEIGHT_IN_DP = (MAX_HEIGHT_IN_DP * GIF_SCALE).toInt()

/** GIFs are displayed smaller than the other media. */
internal fun Modifier.gifWidth(isGif: Boolean): Modifier = if (!isGif) {
    this
} else {
    layout { measurable, constraints ->
        val maxWidth = if (constraints.hasBoundedWidth) {
            (constraints.maxWidth * GIF_SCALE).roundToInt().coerceAtLeast(constraints.minWidth)
        } else {
            constraints.maxWidth
        }
        val placeable = measurable.measure(constraints.copy(maxWidth = maxWidth))
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
}
