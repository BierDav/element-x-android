/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.actionlist

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.messages.impl.R
import io.element.android.features.messages.impl.actionlist.model.TimelineItemAction
import io.element.android.features.messages.impl.crypto.sendfailure.VerifiedUserSendFailure
import io.element.android.features.messages.impl.crypto.sendfailure.VerifiedUserSendFailure.ChangedIdentity
import io.element.android.features.messages.impl.crypto.sendfailure.VerifiedUserSendFailure.None
import io.element.android.features.messages.impl.crypto.sendfailure.VerifiedUserSendFailure.UnsignedDevice
import io.element.android.features.messages.impl.timeline.a11y.a11yReactionAction
import io.element.android.features.messages.impl.timeline.model.TimelineItem
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.text.toSp
import io.element.android.libraries.designsystem.theme.components.DropdownMenuDefaults
import io.element.android.libraries.designsystem.theme.components.DropdownMenuItem
import io.element.android.libraries.designsystem.theme.components.HorizontalDivider
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.Surface
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.menuBackground
import io.element.android.libraries.ui.strings.CommonStrings
import kotlinx.collections.immutable.ImmutableList

@Composable
fun ActionListView(
    state: ActionListState,
    onSelectAction: (action: TimelineItemAction, TimelineItem.Event) -> Unit,
    onEmojiReactionClick: (String, TimelineItem.Event) -> Unit,
    onCustomReactionClick: (TimelineItem.Event) -> Unit,
    onVerifiedUserSendFailureClick: (TimelineItem.Event) -> Unit,
    modifier: Modifier = Modifier,
) {
    val targetItem = (state.target as? ActionListState.Target.Success)?.event ?: return

    fun closeAnd(block: () -> Unit) {
        state.eventSink(ActionListEvent.Clear)
        block()
    }

    Dialog(
        onDismissRequest = { closeAnd {} },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        // The menu lies next to this and not inside it, so that a tap on its padding does not close it.
        val title = stringResource(CommonStrings.common_message_actions)
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(targetItem.id) { detectTapGestures { closeAnd {} } }
                .semantics {
                    paneTitle = title
                    dismiss {
                        closeAnd {}
                        true
                    }
                }
        )
        NextToPressedMessage(event = targetItem, modifier = modifier) {
            AnimatedVisibility(
                visibleState = remember { MutableTransitionState(false).apply { targetState = true } },
                enter = fadeIn() + scaleIn(initialScale = 0.9f),
            ) {
                ActionListViewContent(
                    state = state,
                    onActionClick = { action -> closeAnd { onSelectAction(action, targetItem) } },
                    onEmojiReactionClick = { emoji -> closeAnd { onEmojiReactionClick(emoji, targetItem) } },
                    onCustomReactionClick = { closeAnd { onCustomReactionClick(targetItem) } },
                    onVerifiedUserSendFailureClick = { closeAnd { onVerifiedUserSendFailureClick(targetItem) } },
                )
            }
        }
    }
}

@Composable
private fun NextToPressedMessage(
    event: TimelineItem.Event,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val pressedMessage = LocalPressedMessage.current
    Layout(
        content = content,
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(8.dp),
    ) { measurables, constraints ->
        val menu = measurables.first().measure(constraints.copy(minWidth = 0, minHeight = 0))
        layout(constraints.maxWidth, constraints.maxHeight) {
            val origin = coordinates?.positionOnScreen() ?: Offset.Zero
            val offset = messageMenuOffset(
                message = pressedMessage.boundsOf(event.id)?.translate(-origin),
                menu = IntSize(menu.width, menu.height),
                area = IntSize(constraints.maxWidth, constraints.maxHeight),
                gap = 8.dp.roundToPx(),
                alignRight = event.isMine == (layoutDirection == LayoutDirection.Ltr),
            )
            menu.place(offset)
        }
    }
}

@Composable
private fun ActionListViewContent(
    state: ActionListState,
    onActionClick: (TimelineItemAction) -> Unit,
    onEmojiReactionClick: (String) -> Unit,
    onCustomReactionClick: () -> Unit,
    onVerifiedUserSendFailureClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val target = state.target as? ActionListState.Target.Success ?: return
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = if (target.event.isMine) Alignment.End else Alignment.Start,
    ) {
        if (target.displayEmojiReactions) {
            MenuSurface(
                shape = CircleShape,
                // Make it appear after the more useful actions for the accessibility service
                modifier = Modifier.semantics { traversalIndex = 1f },
            ) {
                EmojiReactionsRow(
                    recentEmojis = target.recentEmojis,
                    highlightedEmojis = target.event.reactionsState.highlightedKeys,
                    onEmojiReactionClick = onEmojiReactionClick,
                    onCustomReactionClick = onCustomReactionClick,
                )
            }
        }
        val hasSendFailure = target.verifiedUserSendFailure != None
        if (hasSendFailure || target.actions.isNotEmpty()) {
            MenuSurface(
                shape = DropdownMenuDefaults.shape,
                modifier = Modifier.weight(1f, fill = false),
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(min = DropdownMenuDefaults.minWidth)
                        .width(IntrinsicSize.Max)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp)
                ) {
                    if (hasSendFailure) {
                        VerifiedUserSendFailureView(
                            sendFailure = target.verifiedUserSendFailure,
                            onClick = onVerifiedUserSendFailureClick,
                        )
                        if (target.actions.isNotEmpty()) HorizontalDivider()
                    }
                    target.actions.forEach { action ->
                        MessageActionItem(action = action, onClick = { onActionClick(action) })
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = ElementTheme.colors.menuBackground,
        contentColor = ElementTheme.colors.textPrimary,
        shadowElevation = DropdownMenuDefaults.elevation,
        content = content,
    )
}

@Composable
private fun MessageActionItem(
    action: TimelineItemAction,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Text(
                text = stringResource(id = action.titleRes),
                color = if (action.destructive) ElementTheme.colors.textCriticalPrimary else Color.Unspecified,
            )
        },
        onClick = onClick,
        modifier = Modifier.semantics { role = Role.Button },
        leadingIcon = {
            Icon(
                resourceId = action.icon,
                contentDescription = null,
                tint = if (action.destructive) ElementTheme.colors.iconCriticalPrimary else LocalContentColor.current,
            )
        },
    )
}

private val emojiRippleRadius = 20.dp

@Composable
private fun EmojiReactionsRow(
    recentEmojis: ImmutableList<String>,
    highlightedEmojis: ImmutableList<String>,
    onEmojiReactionClick: (String) -> Unit,
    onCustomReactionClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(end = 8.dp, top = 6.dp, bottom = 6.dp),
    ) {
        LazyRow(
            modifier = Modifier
                .weight(1f, fill = false)
                // Fade the emojis out, whatever the color of the sheet is
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    val gradientWidth = 24.dp.toPx()
                    val width = size.width
                    drawContent()

                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.0f to Color.Black,
                            1.0f to Color.Transparent,
                            startX = width - gradientWidth,
                            endX = width,
                        ),
                        topLeft = Offset(width - gradientWidth, 0f),
                        size = Size(gradientWidth, size.height),
                        blendMode = BlendMode.DstIn,
                    )
                },
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(recentEmojis) { emoji ->
                val isHighlighted = highlightedEmojis.contains(emoji)
                EmojiButton(
                    modifier = Modifier
                        // Make it appear after the more useful actions for the accessibility service
                        .semantics {
                            traversalIndex = 1f
                        },
                    emoji = emoji,
                    isHighlighted = isHighlighted,
                    onClick = onEmojiReactionClick
                )
            }
        }

        Box(
            modifier = Modifier
                .padding(end = 4.dp)
                .requiredSize(40.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Icon(
                imageVector = CompoundIcons.ReactionAdd(),
                contentDescription = stringResource(id = CommonStrings.a11y_react_with_other_emojis),
                tint = ElementTheme.colors.iconSecondary,
                modifier = Modifier
                    .size(24.dp)
                    .clickable(
                        enabled = true,
                        onClick = onCustomReactionClick,
                        indication = ripple(bounded = false, radius = emojiRippleRadius),
                        interactionSource = remember { MutableInteractionSource() }
                    )
                    // Make it appear after the more useful actions for the accessibility service
                    .semantics {
                        traversalIndex = 1f
                    }
            )
        }
    }
}

@Composable
private fun VerifiedUserSendFailureView(
    sendFailure: VerifiedUserSendFailure,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    @Composable
    @ReadOnlyComposable
    fun VerifiedUserSendFailure.headline(): String {
        return when (this) {
            is None -> ""
            is UnsignedDevice.FromOther -> stringResource(R.string.screen_timeline_item_menu_send_failure_unsigned_device, userDisplayName)
            is UnsignedDevice.FromYou -> stringResource(R.string.screen_timeline_item_menu_send_failure_you_unsigned_device)
            is ChangedIdentity -> stringResource(R.string.screen_timeline_item_menu_send_failure_changed_identity, userDisplayName)
        }
    }

    DropdownMenuItem(
        text = {
            Text(
                text = sendFailure.headline(),
                style = ElementTheme.typography.fontBodySmMedium,
                color = ElementTheme.colors.textCriticalPrimary,
            )
        },
        onClick = onClick,
        modifier = modifier.semantics { role = Role.Button },
        leadingIcon = { Icon(CompoundIcons.ErrorSolid(), contentDescription = null, tint = ElementTheme.colors.iconCriticalPrimary) },
        trailingIcon = { Icon(CompoundIcons.ChevronRight(), contentDescription = null, tint = ElementTheme.colors.iconPrimary) },
    )
}

@Composable
private fun EmojiButton(
    emoji: String,
    isHighlighted: Boolean,
    onClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val backgroundColor = if (isHighlighted) {
        ElementTheme.colors.bgActionPrimaryRest
    } else {
        Color.Transparent
    }
    val a11yClickLabel = a11yReactionAction(
        emoji = emoji,
        userAlreadyReacted = isHighlighted,
    )
    Box(
        modifier = modifier
            .size(40.dp)
            .background(backgroundColor, CircleShape)
            .clickable(
                onClickLabel = a11yClickLabel,
                onClick = { onClick(emoji) },
                indication = ripple(bounded = false, radius = emojiRippleRadius),
                interactionSource = remember { MutableInteractionSource() }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            emoji,
            style = ElementTheme.typography.fontBodyLgRegular.copy(fontSize = 22.dp.toSp(), color = Color.White),
        )
    }
}

@PreviewsDayNight
@Composable
internal fun ActionListViewContentPreview(
    @PreviewParameter(ActionListStatePreviewParam::class) state: ActionListState
) = ElementPreview {
    ActionListViewContent(
        state = state,
        onActionClick = {},
        onEmojiReactionClick = {},
        onCustomReactionClick = {},
        onVerifiedUserSendFailureClick = {},
    )
}
