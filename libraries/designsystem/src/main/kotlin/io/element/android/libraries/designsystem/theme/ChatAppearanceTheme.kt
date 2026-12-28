/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.libraries.preferences.api.store.ChatAppearance

val LocalChatAppearance = staticCompositionLocalOf { ChatAppearance() }

/**
 * Draws a soft dark glow around [shape], so that it stands out from the chat wallpaper.
 */
fun Modifier.chatGlow(shape: Shape, appearance: ChatAppearance): Modifier {
    if (appearance.glowRadiusDp <= 0 || appearance.glowOpacity <= 0f) return this
    return dropShadow(
        shape = shape,
        shadow = Shadow(
            radius = appearance.glowRadiusDp.dp,
            color = Color.Black,
            alpha = appearance.glowOpacity.coerceIn(0f, 1f),
        ),
    )
}

@Composable
@ReadOnlyComposable
fun ChatAppearance.bubbleColor(isMine: Boolean): Color {
    val custom = if (isMine) outgoingBubbleColor else incomingBubbleColor
    return custom?.let { Color(it) }
        ?: if (isMine) ElementTheme.colors.messageFromMeBackground else ElementTheme.colors.messageFromOtherBackground
}

/** The custom text color, or null to use the one from the theme. */
fun ChatAppearance.customTextColor(isMine: Boolean): Color? {
    return (if (isMine) outgoingTextColor else incomingTextColor)?.let { Color(it) }
}
