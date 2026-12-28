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
