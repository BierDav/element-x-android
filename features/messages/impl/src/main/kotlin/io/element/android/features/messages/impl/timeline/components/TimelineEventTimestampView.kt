/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.timeline.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.messages.impl.timeline.TimelineEvent
import io.element.android.features.messages.impl.timeline.model.TimelineItem
import io.element.android.features.messages.impl.timeline.model.event.isEdited
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.LocalChatAppearance
import io.element.android.libraries.designsystem.theme.ReadReceiptOnMediaColor
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.customTextColor
import io.element.android.libraries.designsystem.theme.messageTimestampColor
import io.element.android.libraries.designsystem.theme.readReceiptReadColor
import io.element.android.libraries.matrix.api.timeline.item.event.LocalEventSendState
import io.element.android.libraries.testtags.TestTags
import io.element.android.libraries.testtags.testTag
import io.element.android.libraries.ui.strings.CommonStrings

enum class MessageReceiptStatus {
    None,
    Sending,
    Sent,
    Read,
}

@Composable
fun TimelineEventTimestampView(
    event: TimelineItem.Event,
    eventSink: (TimelineEvent.TimelineItemEvent) -> Unit,
    modifier: Modifier = Modifier,
    isLayoutDirectionMismatched: Boolean = false,
    receiptStatus: MessageReceiptStatus = MessageReceiptStatus.None,
    contentColorOverride: Color? = null,
    onReadReceiptsClick: (() -> Unit)? = null,
) {
    val formattedTime = event.sentTime
    val hasError = event.failedToSend
    val isMessageEdited = event.content.isEdited()
    val tint = when {
        hasError -> ElementTheme.colors.textCriticalPrimary
        contentColorOverride != null -> contentColorOverride
        LocalChatAppearance.current.customTextColor(event.isMine) != null -> ElementTheme.colors.textSecondary
        else -> ElementTheme.colors.messageTimestampColor(event.isMine)
    }

    val isVerifiedUserSendFailure = event.localSendState is LocalEventSendState.Failed.VerifiedUser
    val canOpenReadReceipts = !hasError && onReadReceiptsClick != null && event.readReceiptState.receipts.isNotEmpty()
    val onClickLabel = when {
        hasError -> stringResource(CommonStrings.a11y_view_details)
        isVerifiedUserSendFailure -> stringResource(CommonStrings.action_open_context_menu)
        canOpenReadReceipts -> stringResource(CommonStrings.a11y_read_receipts_tap_to_show_all_android)
        else -> null
    }
    val shape = RoundedCornerShape(8.dp)
    val clickableModifier = remember(event, canOpenReadReceipts, onReadReceiptsClick, onClickLabel) {
        when {
            hasError -> {
                Modifier.clickable(
                    interactionSource = null,
                    indication = ripple(focusRingShape = shape),
                    onClickLabel = onClickLabel,
                ) {
                    eventSink(TimelineEvent.ShowSendFailureDialog(event))
                }
            }
            canOpenReadReceipts -> {
                Modifier.clickable(
                    interactionSource = null,
                    indication = ripple(focusRingShape = shape),
                    onClickLabel = onClickLabel,
                ) {
                    onReadReceiptsClick?.invoke()
                }
            }
            else -> Modifier
        }
    }

    val padding = if (!isLayoutDirectionMismatched) {
        PaddingValues(start = TimelineEventTimestampViewDefaults.spacing)
    } else {
        PaddingValues(end = TimelineEventTimestampViewDefaults.spacing)
    }

    Row(
        modifier = Modifier
            .padding(padding)
            // For a better click target, make the corners rounded
            .clip(shape)
            .then(if (canOpenReadReceipts) Modifier.testTag(TestTags.messageReadReceipts) else Modifier)
            .then(clickableModifier)
            .then(modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isMessageEdited) {
            Text(
                stringResource(CommonStrings.common_edited),
                style = ElementTheme.typography.fontBodyXsRegular,
                color = tint,
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            formattedTime,
            style = ElementTheme.typography.fontBodyXsRegular,
            color = tint,
        )
        if (hasError) {
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
                imageVector = CompoundIcons.ErrorSolid(),
                contentDescription = stringResource(id = CommonStrings.common_sending_failed),
                tint = tint,
                modifier = Modifier.size(15.dp, 18.dp),
            )
        } else {
            when (receiptStatus) {
                MessageReceiptStatus.None -> Unit
                MessageReceiptStatus.Sending -> {
                    Spacer(modifier = Modifier.width(3.dp))
                    Icon(
                        imageVector = CompoundIcons.Time(),
                        contentDescription = stringResource(id = CommonStrings.common_sending),
                        tint = tint,
                        modifier = Modifier.size(13.dp),
                    )
                }
                MessageReceiptStatus.Sent -> {
                    Spacer(modifier = Modifier.width(3.dp))
                    WhatsAppDoubleCheckIcon(
                        color = tint,
                        contentDescription = stringResource(id = CommonStrings.common_sent),
                    )
                }
                MessageReceiptStatus.Read -> {
                    Spacer(modifier = Modifier.width(3.dp))
                    WhatsAppDoubleCheckIcon(
                        color = if (contentColorOverride != null) ReadReceiptOnMediaColor else ElementTheme.colors.readReceiptReadColor,
                        contentDescription = stringResource(id = CommonStrings.a11y_read_receipts_tap_to_show_all_android),
                    )
                }
            }
        }
    }
}

@Composable
private fun WhatsAppDoubleCheckIcon(
    color: Color,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .size(width = 16.dp, height = 11.dp)
            .semantics { this.contentDescription = contentDescription }
    ) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(
            width = 1.4.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val firstTick = Path().apply {
            moveTo(w * 0.06f, h * 0.55f)
            lineTo(w * 0.28f, h * 0.78f)
            lineTo(w * 0.64f, h * 0.22f)
        }
        val secondTick = Path().apply {
            moveTo(w * 0.44f, h * 0.65f)
            lineTo(w * 0.56f, h * 0.78f)
            lineTo(w * 0.94f, h * 0.22f)
        }
        drawPath(path = firstTick, color = color, style = stroke)
        drawPath(path = secondTick, color = color, style = stroke)
    }
}

@PreviewsDayNight
@Composable
internal fun TimelineEventTimestampViewPreview(@PreviewParameter(
    TimelineItemEventForTimestampViewPreviewParam::class
) event: TimelineItem.Event) = ElementPreview {
    TimelineEventTimestampView(
        event = event,
        eventSink = {},
        receiptStatus = if (event.isMine && !event.failedToSend) MessageReceiptStatus.Read else MessageReceiptStatus.None,
    )
}

object TimelineEventTimestampViewDefaults {
    val spacing = 16.dp
}
