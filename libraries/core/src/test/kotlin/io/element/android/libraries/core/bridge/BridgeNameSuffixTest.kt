/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.core.bridge

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class BridgeNameSuffixTest {
    @Test
    fun `custom expressions replace the defaults and only remove complete trailing matches`() {
        val filter = requireNotNull(NameSuffixFilter.compile("""(?i)\(work\)|\[Signal\]"""))
        assertThat(filter.strip("Sam (Work) Team")).isEqualTo("Sam (Work) Team")
        assertThat(filter.strip("Sam (Work) [signal]  ")).isEqualTo("Sam")
        assertThat(filter.strip("Sam (WA)")).isEqualTo("Sam (WA)")
        assertThat(filter.strip("(Work) [Signal]")).isEqualTo("(Work) [Signal]")
    }

    @Test
    fun `disabled and zero length suffixes leave names intact and invalid syntax is rejected`() {
        for (regex in listOf("", " ", "$", ".*", "^", "x*")) {
            assertThat(requireNotNull(NameSuffixFilter.compile(regex)).strip("Sam (WA)")).isEqualTo("Sam (WA)")
        }
        assertThat(NameSuffixFilter.compile("[")).isNull()
        assertThat(NameSuffixFilter.compile("a)|(?:b")).isNull()
        assertThat(NameSuffixFilter.compile("x".repeat(513))).isNull()
    }

    @Test
    fun `default handles bridge aliases in every supported format`() {
        for (suffix in listOf("(wa bridge)", "(TG Bridge)", "(Google Messages)", "[RCS]", "· SMS", "- WhatsApp", "| Telegram")) {
            assertThat(BridgeNameSuffix.strip("Sam $suffix")).isEqualTo("Sam")
        }
    }

    @Test
    fun `strip removes the network markers`() {
        assertThat(BridgeNameSuffix.strip("Alex (WA)")).isEqualTo("Alex")
        assertThat(BridgeNameSuffix.strip("Alex [Telegram]")).isEqualTo("Alex")
        assertThat(BridgeNameSuffix.strip("Alex (SMS) (WA)")).isEqualTo("Alex")
    }

    @Test
    fun `strip keeps the other names`() {
        assertThat(BridgeNameSuffix.strip("Alex")).isEqualTo("Alex")
        assertThat(BridgeNameSuffix.strip("Alex (Work)")).isEqualTo("Alex (Work)")
        assertThat(BridgeNameSuffix.strip("(WA)")).isEqualTo("(WA)")
    }
}
