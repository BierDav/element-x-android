/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2022-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.timeline.components

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.theme.ElementThemeTextColor
import io.element.android.features.messages.impl.timeline.model.bubble.BubbleState
import io.element.android.features.messages.impl.timeline.model.bubble.BubbleStatePreviewParam
import io.element.android.libraries.core.extensions.to01
import io.element.android.libraries.designsystem.modifiers.onKeyboardContextMenuAction
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.text.toDp
import io.element.android.libraries.designsystem.text.toPx
import io.element.android.libraries.designsystem.theme.LocalChatAppearance
import io.element.android.libraries.designsystem.theme.bubbleColor
import io.element.android.libraries.designsystem.theme.chatGlow
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.customTextColor
import io.element.android.libraries.testtags.TestTags
import io.element.android.libraries.testtags.testTag
import io.element.android.libraries.ui.utils.a11y.isTalkbackActive
import io.element.android.libraries.ui.utils.graphics.drawInLayer

private val BUBBLE_RADIUS = 14.dp
private val TAIL_WIDTH = 7.dp
private val TAIL_HEIGHT = 10.dp

private val MIN_BUBBLE_WIDTH = 80.dp

@Composable
fun MessageEventBubble(
    state: BubbleState,
    interactionSource: MutableInteractionSource,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    customBackgroundColor: Color? = null,
    borderColor: Color? = null,
    showGlow: Boolean = true,
    content: @Composable BoxScope.() -> Unit = {},
) {
    // Media without a bubble has nothing to attach the tail to.
    val hasTail = state.hasTail && customBackgroundColor == null
    val bubbleShape = remember(hasTail, state.isMine) { MessageEventBubbleDefaults.shape(hasTail, state.isMine) }
    val clickableModifier = if (isTalkbackActive()) {
        Modifier
    } else {
        Modifier
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                indication = ripple(focusRingShape = bubbleShape),
                interactionSource = interactionSource
            )
            .onKeyboardContextMenuAction(onLongClick)
    }

    val chatAppearance = LocalChatAppearance.current
    // Ignore state.isHighlighted for now, we need a design decision on it.
    val backgroundBubbleColor by rememberUpdatedState(customBackgroundColor ?: MessageEventBubbleDefaults.backgroundBubbleColor(state.isMine))
    val updatedBorderColor by rememberUpdatedState(borderColor)
    BoxWithConstraints(
        modifier = modifier
            .then(if (showGlow) Modifier.chatGlow(bubbleShape, chatAppearance) else Modifier)
            .drawWithCache {
                // Calculate the outline of the background and cache it
                val outline = bubbleShape.createOutline(size, layoutDirection, this)
                val tail = if (hasTail) bubbleTail(isAtEnd = state.isMine == (layoutDirection == LayoutDirection.Ltr)) else null

                onDrawWithContent {
                    tail?.let { drawPath(it, backgroundBubbleColor) }
                    // Draw the contents in a layer to be able to clip them with the same outline
                    // For some reason, doing this clipping outside a layer messes up with the touch events
                    drawInLayer(
                        composingStrategy = CompositingStrategy.Offscreen,
                        outline = outline,
                        clip = true,
                    ) {
                        // Draw the background first, so that it's behind the content
                        drawRect(backgroundBubbleColor)

                        // Then draw the content on top of it
                        drawContent()

                        // Draw border color, if any
                        updatedBorderColor?.let { drawOutline(outline, it, style = Stroke(width = 1.dp.toPx())) }
                    }
                }
            },
        // Need to set the contentAlignment again (it's already set in TimelineItemEventRow), for the case
        // when content width is low.
        contentAlignment = if (state.isMine) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .testTag(TestTags.messageBubble)
                .widthIn(
                    min = MIN_BUBBLE_WIDTH,
                    max = (constraints.maxWidth * MessageEventBubbleDefaults.BUBBLE_WIDTH_RATIO)
                        .toInt()
                        .toDp()
                )
                .then(clickableModifier),
        ) {
            val textColor = chatAppearance.customTextColor(state.isMine)
            if (textColor == null) {
                content()
            } else {
                ElementThemeTextColor(textColor) { content() }
            }
        }
    }
}

/** The small triangle next to the top corner, with a soft tip. */
private fun CacheDrawScope.bubbleTail(isAtEnd: Boolean) = Path().apply {
    val edge = if (isAtEnd) size.width else 0f
    val out = if (isAtEnd) TAIL_WIDTH.toPx() else -TAIL_WIDTH.toPx()
    val height = TAIL_HEIGHT.toPx()
    // One pixel into the bubble, so that no line shows between them.
    val inside = edge - if (isAtEnd) 1f else -1f
    moveTo(inside, 0f)
    lineTo(edge + out * 0.8f, 0f)
    quadraticTo(edge + out * 1.1f, 0f, edge + out * 0.85f, height * 0.18f)
    lineTo(edge, height)
    lineTo(inside, height)
    close()
}

object MessageEventBubbleDefaults {
    fun shape(hasTail: Boolean, isMine: Boolean): Shape = RoundedCornerShape(
        topStart = if (hasTail && !isMine) 0.dp else BUBBLE_RADIUS,
        topEnd = if (hasTail && isMine) 0.dp else BUBBLE_RADIUS,
        bottomEnd = BUBBLE_RADIUS,
        bottomStart = BUBBLE_RADIUS,
    )

    @Composable
    @ReadOnlyComposable
    fun backgroundBubbleColor(isMine: Boolean): Color {
        return LocalChatAppearance.current.bubbleColor(isMine)
    }

    // Design says: The maximum width of a bubble is still 3/4 of the screen width. WhatsApp uses 82%.
    const val BUBBLE_WIDTH_RATIO = 0.82f
}

@PreviewsDayNight
@Composable
internal fun MessageEventBubblePreview(@PreviewParameter(BubbleStatePreviewParam::class) state: BubbleState) = ElementPreview {
    // Due to position offset, surround with a Box
    Box(
        modifier = Modifier
            .size(width = 240.dp, height = 64.dp)
            .padding(vertical = 8.dp),
        contentAlignment = if (state.isMine) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        MessageEventBubble(
            state = state,
            interactionSource = remember { MutableInteractionSource() },
            onClick = {},
            onLongClick = {},
        ) {
            // Render the state as a text to better understand the previews
            Box(
                modifier = Modifier
                    .size(width = 120.dp, height = 32.dp)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${state.groupPosition.javaClass.simpleName} isMine:${state.isMine.to01()}",
                    style = ElementTheme.typography.fontBodyXsRegular,
                )
            }
        }
    }
}
