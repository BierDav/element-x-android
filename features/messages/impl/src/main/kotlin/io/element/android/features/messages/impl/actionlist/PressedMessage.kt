/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.actionlist

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.element.android.libraries.matrix.api.core.UniqueId
import kotlin.math.roundToInt

/** Where the message is on the screen whose menu opens. */
@Stable
class PressedMessage {
    private var id by mutableStateOf<UniqueId?>(null)
    private var bounds by mutableStateOf<Rect?>(null)

    fun press(id: UniqueId) {
        if (this.id != id) bounds = null
        this.id = id
    }

    fun isPressed(id: UniqueId) = this.id == id

    fun boundsOf(id: UniqueId): Rect? = bounds?.takeIf { isPressed(id) && !it.isEmpty }

    fun moveTo(bounds: Rect) {
        this.bounds = bounds
    }
}

val LocalPressedMessage = staticCompositionLocalOf { PressedMessage() }

/** Only the pressed message reports, and it goes on while it moves, because the keyboard closes when the menu opens. */
@Composable
fun Modifier.reportPressedBounds(id: UniqueId): Modifier {
    val pressedMessage = LocalPressedMessage.current
    val isPressed by remember(pressedMessage, id) { derivedStateOf { pressedMessage.isPressed(id) } }
    if (!isPressed) return this
    return onGloballyPositioned { coordinates ->
        // The menu has its own window, so only positions on the screen compare.
        pressedMessage.moveTo(coordinates.boundsInWindow().translate(coordinates.positionOnScreen() - coordinates.positionInWindow()))
    }
}

/**
 * Below the message if the menu fits there, else above it, else over it. Always inside of [area], which [message] is relative to.
 * Without a [message] the menu is in the center.
 */
internal fun messageMenuOffset(message: Rect?, menu: IntSize, area: IntSize, gap: Int, alignRight: Boolean): IntOffset {
    val maxX = (area.width - menu.width).coerceAtLeast(0)
    val maxY = (area.height - menu.height).coerceAtLeast(0)
    if (message == null) return IntOffset(maxX / 2, maxY / 2)
    val x = if (alignRight) message.right.roundToInt() - menu.width else message.left.roundToInt()
    val below = message.bottom.roundToInt() + gap
    val above = message.top.roundToInt() - gap - menu.height
    val y = if (below > maxY && above >= 0) above else below
    return IntOffset(x.coerceIn(0, maxX), y.coerceIn(0, maxY))
}
