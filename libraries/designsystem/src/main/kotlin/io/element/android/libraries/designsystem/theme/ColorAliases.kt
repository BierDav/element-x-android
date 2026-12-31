/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.designsystem.theme

import androidx.compose.ui.graphics.Color
import io.element.android.compound.annotations.CoreColorToken
import io.element.android.compound.tokens.generated.SemanticColors
import io.element.android.compound.tokens.generated.internal.DarkColorTokens
import io.element.android.compound.tokens.generated.internal.LightColorTokens

/**
 * Room list.
 */
val SemanticColors.roomListRoomName
    get() = textPrimary

val SemanticColors.roomListRoomMessage
    get() = textSecondary

val SemanticColors.roomListRoomMessageDate
    get() = textSecondary

val SemanticColors.placeholderBackground
    get() = bgSubtleSecondary

val SemanticColors.messageFromMeBackground
    get() = if (isLight) Color(0xFFD9FDD3) else Color(0xFF144D37)

val SemanticColors.messageFromOtherBackground
    get() = if (isLight) Color(0xFFFFFFFF) else Color(0xFF20272B)

val SemanticColors.readReceiptReadColor
    get() = if (isLight) Color(0xFF007BFC) else ReadReceiptOnMediaColor

/** Pictures darken what is below the time, so this one has to be bright in both themes. */
val ReadReceiptOnMediaColor = Color(0xFF53BDEB)

fun SemanticColors.messageTimestampColor(isMine: Boolean) = when {
    isMine -> if (isLight) Color(0xFF4E5F57) else Color(0xFFA1B8AF)
    else -> if (isLight) Color(0xFF596064) else Color(0xFFA6A8AA)
}

/** What a quoted message or a player button lies on inside a bubble. */
val SemanticColors.messageInsetBackground
    get() = if (isLight) Color(0x0D0A1014) else Color(0x330A1014)

val SemanticColors.chatBackground
    get() = if (isLight) Color(0xFFF5F1EB) else Color(0xFF0A1014)

val SemanticColors.chatDoodles
    get() = if (isLight) Color(0xFFEAE0D3) else Color(0xFF23282C)

val SemanticColors.composerBackground
    get() = if (isLight) Color(0xFFFFFFFF) else Color(0xFF20272B)

/** In dark mode, menus have to stand out from bubbles and from the dimmed page. */
val SemanticColors.menuBackground
    get() = if (isLight) Color(0xFFFFFFFF) else Color(0xFF2A3136)

val SemanticColors.searchBarBackground
    get() = if (isLight) Color(0xFFF6F5F4) else Color(0xFF23282C)

val SemanticColors.navBarSelectedIndicatorContainer
    get() = if (isLight) Color(0xFFD9FDD3) else Color(0xFF103529)

val SemanticColors.navBarSelectedIndicatorIcon
    get() = if (isLight) Color(0xFF15603E) else Color(0xFFD9FDD3)

// This color is not present in Semantic color, so put hard-coded value for now
@OptIn(CoreColorToken::class)
val SemanticColors.progressIndicatorTrackColor
    get() = if (isLight) LightColorTokens.colorAlphaGray500 else DarkColorTokens.colorAlphaGray500

// Temporary color, which is not in the token right now
val SemanticColors.temporaryColorBgSpecial
    get() = if (isLight) Color(0xFFE4E8F0) else Color(0xFF3A4048)

// This color is not present in Semantic color, so put hard-coded value for now
@OptIn(CoreColorToken::class)
val SemanticColors.pinDigitBg
    get() = if (isLight) LightColorTokens.colorGray300 else DarkColorTokens.colorGray400

@OptIn(CoreColorToken::class)
val SemanticColors.pinnedMessageBannerIndicator
    get() = if (isLight) LightColorTokens.colorAlphaGray600 else DarkColorTokens.colorAlphaGray600

@OptIn(CoreColorToken::class)
val SemanticColors.pinnedMessageBannerBorder
    get() = if (isLight) LightColorTokens.colorAlphaGray400 else DarkColorTokens.colorAlphaGray400

val SemanticColors.floatingDateBadgeBackground
    get() = if (isLight) Color(0xFFFDFDFC) else Color(0xFF12181C)
