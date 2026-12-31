/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.actionlist

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ActionListPlacementTest {
    private val area = IntSize(400, 800)
    private val menu = IntSize(200, 300)

    @Test
    fun `the menu is below the message, at its side`() {
        val message = Rect(20f, 100f, 300f, 200f)
        assertThat(offset(message, alignRight = false)).isEqualTo(IntOffset(20, 210))
        assertThat(offset(message, alignRight = true)).isEqualTo(IntOffset(100, 210))
    }

    @Test
    fun `the menu is above a message near the bottom`() {
        assertThat(offset(Rect(20f, 600f, 300f, 700f))).isEqualTo(IntOffset(20, 290))
    }

    @Test
    fun `the menu covers a message that leaves no room`() {
        assertThat(offset(Rect(20f, 100f, 300f, 750f))).isEqualTo(IntOffset(20, 500))
    }

    @Test
    fun `the menu stays on the screen`() {
        assertThat(offset(Rect(-50f, -90f, 60f, -20f))).isEqualTo(IntOffset(0, 0))
        assertThat(offset(Rect(350f, 100f, 390f, 200f))).isEqualTo(IntOffset(200, 210))
        assertThat(offset(Rect(20f, 100f, 60f, 200f), menu = IntSize(500, 900))).isEqualTo(IntOffset(0, 0))
    }

    @Test
    fun `the menu is in the center without a message`() {
        assertThat(offset(null)).isEqualTo(IntOffset(100, 250))
    }

    private fun offset(message: Rect?, alignRight: Boolean = false, menu: IntSize = this.menu) =
        messageMenuOffset(message, menu, area, gap = 10, alignRight)
}
