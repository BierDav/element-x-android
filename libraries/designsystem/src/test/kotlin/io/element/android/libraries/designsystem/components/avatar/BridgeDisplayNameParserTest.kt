/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.designsystem.components.avatar

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class BridgeDisplayNameParserTest {
    @Test
    fun `parse - strips WhatsApp parenthetical suffix and detects WHATSAPP`() {
        val result = BridgeDisplayNameParser.parse("Max Mustermann (WA)")
        assertThat(result).isEqualTo(
            ParsedBridgeName(
                cleanName = "Max Mustermann",
                bridgeType = BridgeType.WHATSAPP,
            )
        )
    }

    @Test
    fun `parse - handles case-insensitive WhatsApp, Telegram, and SMS suffixes`() {
        assertThat(BridgeDisplayNameParser.parse("Anna (whatsapp)")).isEqualTo(
            ParsedBridgeName("Anna", BridgeType.WHATSAPP)
        )
        assertThat(BridgeDisplayNameParser.parse("Familie (WA Bridge)")).isEqualTo(
            ParsedBridgeName("Familie", BridgeType.WHATSAPP)
        )
        assertThat(BridgeDisplayNameParser.parse("News [TG]")).isEqualTo(
            ParsedBridgeName("News", BridgeType.TELEGRAM)
        )
        assertThat(BridgeDisplayNameParser.parse("Support (Telegram)")).isEqualTo(
            ParsedBridgeName("Support", BridgeType.TELEGRAM)
        )
        assertThat(BridgeDisplayNameParser.parse("Paketdienst - SMS")).isEqualTo(
            ParsedBridgeName("Paketdienst", BridgeType.SMS)
        )
        assertThat(BridgeDisplayNameParser.parse("Bank (Google Messages)")).isEqualTo(
            ParsedBridgeName("Bank", BridgeType.SMS)
        )
    }

    @Test
    fun `parse - strips stacked bridge suffixes`() {
        val result = BridgeDisplayNameParser.parse("Team Chat (WA) [WhatsApp]")
        assertThat(result).isEqualTo(
            ParsedBridgeName("Team Chat", BridgeType.WHATSAPP)
        )
    }

    @Test
    fun `parse - falls back to hintIds when display name has no suffix`() {
        assertThat(
            BridgeDisplayNameParser.parse("Max Mustermann", hintIds = listOf("@whatsapp_43660123456:quickme.at"))
        ).isEqualTo(
            ParsedBridgeName("Max Mustermann", BridgeType.WHATSAPP)
        )
        assertThat(
            BridgeDisplayNameParser.parse("Alex", hintIds = listOf("@telegram_12345:quickme.at"))
        ).isEqualTo(
            ParsedBridgeName("Alex", BridgeType.TELEGRAM)
        )
        assertThat(
            BridgeDisplayNameParser.parse("+43 660 123", hintIds = listOf("@gmessages_99:quickme.at"))
        ).isEqualTo(
            ParsedBridgeName("+43 660 123", BridgeType.SMS)
        )
    }

    @Test
    fun `parse - leaves regular Matrix rooms untouched`() {
        assertThat(
            BridgeDisplayNameParser.parse("Element Android", hintIds = listOf("@alice:matrix.org"))
        ).isEqualTo(
            ParsedBridgeName("Element Android", null)
        )
    }

    @Test
    fun `parse - handles blank, null, and suffix-only names safely`() {
        assertThat(BridgeDisplayNameParser.stripSuffix(null)).isNull()
        assertThat(BridgeDisplayNameParser.parse("")).isEqualTo(ParsedBridgeName("", null))
        assertThat(BridgeDisplayNameParser.parse("(WA)")).isEqualTo(ParsedBridgeName("(WA)", BridgeType.WHATSAPP))
    }
}
