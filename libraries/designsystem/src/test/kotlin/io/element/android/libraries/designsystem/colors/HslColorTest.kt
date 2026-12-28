/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.designsystem.colors

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class HslColorTest {
    @Test
    fun `hex codes survive the conversion to HSL`() {
        listOf("#000000", "#FFFFFF", "#808080", "#FF0000", "#144D37", "#D9FDD3", "#1F272A", "#7B2FBE").forEach { hex ->
            assertThat(HslColor.parseHex(hex)?.toHex()).isEqualTo(hex)
        }
    }

    @Test
    fun `parseHex accepts a missing hash and rejects invalid codes`() {
        assertThat(HslColor.parseHex(" 144d37 ")?.toHex()).isEqualTo("#144D37")
        assertThat(HslColor.parseHex("#12345")).isNull()
        assertThat(HslColor.parseHex("#GG0000")).isNull()
    }
}
