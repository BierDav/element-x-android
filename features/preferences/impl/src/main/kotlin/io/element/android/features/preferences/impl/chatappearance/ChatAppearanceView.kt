/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.chatappearance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.libraries.core.bridge.NameSuffixFilter
import io.element.android.libraries.designsystem.colors.HslColor
import io.element.android.libraries.designsystem.components.dialogs.NameSuffixDialog
import io.element.android.libraries.designsystem.components.list.ListItemContent
import io.element.android.libraries.designsystem.components.preferences.PreferenceCategory
import io.element.android.libraries.designsystem.components.preferences.PreferencePage
import io.element.android.libraries.designsystem.components.preferences.PreferenceSwitch
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.bubbleColor
import io.element.android.libraries.designsystem.theme.chatGlow
import io.element.android.libraries.designsystem.theme.components.ListItem
import io.element.android.libraries.designsystem.theme.components.Slider
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.customTextColor
import io.element.android.libraries.preferences.api.store.ChatAppearance
import io.element.android.libraries.preferences.api.store.ChatListFilter
import io.element.android.libraries.ui.strings.CommonStrings
import kotlin.math.roundToInt

@Composable
fun ChatAppearanceView(
    state: ChatAppearanceState,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editedColor by rememberSaveable { mutableStateOf<ChatColorTarget?>(null) }
    PreferencePage(
        title = stringResource(CommonStrings.screen_chat_appearance_title),
        onBackClick = onBackClick,
        modifier = modifier,
    ) {
        BubblesSample(state.appearance)
        GlowSection(state)
        PreferenceCategory(title = stringResource(CommonStrings.screen_chat_appearance_colors)) {
            ChatColorTarget.entries.forEach { target ->
                ColorItem(
                    label = target.label(),
                    color = state.appearance.displayedColor(target),
                    isCustom = state.appearance.color(target) != null,
                    onClick = { editedColor = target },
                )
            }
        }
        PreferenceCategory(title = stringResource(CommonStrings.screen_chat_appearance_list)) {
            NameSuffixPreference(state.nameSuffixRegex) { state.eventSink(ChatAppearanceEvent.SetNameSuffixRegex(it)) }
        }
        PreferenceCategory(title = stringResource(CommonStrings.screen_chat_appearance_filters)) {
            ChatListFilter.entries.forEach { filter ->
                PreferenceSwitch(
                    title = filter.label(),
                    isChecked = filter !in state.hiddenFilters,
                    onCheckedChange = { state.eventSink(ChatAppearanceEvent.SetFilterVisible(filter, visible = it)) },
                )
            }
        }
        PreferenceCategory(title = stringResource(CommonStrings.screen_chat_appearance_navigation)) {
            PreferenceSwitch(
                title = stringResource(CommonStrings.screen_chat_appearance_spaces_tab),
                isChecked = state.isSpacesTabVisible,
                onCheckedChange = { state.eventSink(ChatAppearanceEvent.SetSpacesTabVisible(it)) },
            )
        }
        PreferenceCategory {
            ListItem(
                content = { Text(stringResource(CommonStrings.screen_chat_appearance_reset)) },
                onClick = { state.eventSink(ChatAppearanceEvent.Reset) },
            )
        }
    }
    editedColor?.let { target ->
        ColorPickerDialog(
            title = target.label(),
            initialColor = state.appearance.displayedColor(target),
            onColorSelected = { color ->
                state.eventSink(ChatAppearanceEvent.SetColor(target, color?.toArgb()))
                editedColor = null
            },
            onDismiss = { editedColor = null },
        )
    }
}

@Composable
private fun NameSuffixPreference(expression: String?, onSave: (String) -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    ListItem(
        content = { Text(stringResource(CommonStrings.screen_chat_appearance_suffix)) },
        supportingContent = {
            val summary = when {
                expression == null -> stringResource(CommonStrings.screen_chat_appearance_suffix_default)
                expression.isEmpty() -> stringResource(CommonStrings.screen_chat_appearance_suffix_off)
                else -> expression
            }
            Text(summary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        onClick = { editing = true },
    )
    if (editing) {
        NameSuffixDialog(
            initial = expression ?: NameSuffixFilter.DEFAULT,
            onDismiss = { editing = false },
            onSave = {
                onSave(it)
                editing = false
            },
        )
    }
}

@Composable
private fun GlowSection(state: ChatAppearanceState) {
    val appearance = state.appearance
    PreferenceCategory(title = stringResource(CommonStrings.screen_chat_appearance_glow)) {
        LabelledSlider(
            label = stringResource(CommonStrings.screen_chat_appearance_glow_radius),
            valueText = "${appearance.glowRadiusDp} dp",
            value = appearance.glowRadiusDp.toFloat(),
            valueRange = 0f..ChatAppearance.MAX_GLOW_RADIUS_DP.toFloat(),
            onValueChange = { state.eventSink(ChatAppearanceEvent.Preview(appearance.copy(glowRadiusDp = it.roundToInt()))) },
            onValueChangeFinish = { state.eventSink(ChatAppearanceEvent.Commit) },
        )
        LabelledSlider(
            label = stringResource(CommonStrings.screen_chat_appearance_glow_opacity),
            valueText = "${(appearance.glowOpacity * 100).roundToInt()} %",
            value = appearance.glowOpacity,
            valueRange = 0f..1f,
            onValueChange = { state.eventSink(ChatAppearanceEvent.Preview(appearance.copy(glowOpacity = it))) },
            onValueChangeFinish = { state.eventSink(ChatAppearanceEvent.Commit) },
        )
    }
}

@Composable
internal fun LabelledSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onValueChangeFinish: () -> Unit = {},
) {
    Column(modifier = modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = label, style = ElementTheme.typography.fontBodyMdRegular, color = ElementTheme.colors.textPrimary)
            Text(text = valueText, style = ElementTheme.typography.fontBodyMdRegular, color = ElementTheme.colors.textSecondary)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinish = onValueChangeFinish,
            valueRange = valueRange,
        )
    }
}

@Composable
private fun BubblesSample(appearance: ChatAppearance) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ElementTheme.colors.bgSubtlePrimary)
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        SampleBubble(appearance, isMine = false, text = stringResource(CommonStrings.screen_chat_wallpaper_preview_incoming))
        SampleBubble(appearance, isMine = true, text = stringResource(CommonStrings.screen_chat_wallpaper_preview_outgoing))
    }
}

@Composable
private fun SampleBubble(
    appearance: ChatAppearance,
    isMine: Boolean,
    text: String,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Text(
            modifier = Modifier
                .chatGlow(shape, appearance)
                .background(appearance.bubbleColor(isMine), shape)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            text = text,
            style = ElementTheme.typography.fontBodyLgRegular,
            color = appearance.customTextColor(isMine) ?: ElementTheme.colors.textPrimary,
        )
    }
}

@Composable
private fun ColorItem(
    label: String,
    color: Color,
    isCustom: Boolean,
    onClick: () -> Unit,
) {
    ListItem(
        content = { Text(label) },
        supportingContent = {
            Text(if (isCustom) HslColor.from(color).toHex() else stringResource(CommonStrings.screen_chat_wallpaper_subtitle_default))
        },
        trailingContent = ListItemContent.Custom {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(color, CircleShape)
                    .border(1.dp, ElementTheme.colors.borderInteractiveSecondary, CircleShape),
            )
        },
        onClick = onClick,
    )
}

@Composable
private fun ChatAppearance.displayedColor(target: ChatColorTarget): Color = when (target) {
    ChatColorTarget.OutgoingBubble -> bubbleColor(isMine = true)
    ChatColorTarget.IncomingBubble -> bubbleColor(isMine = false)
    ChatColorTarget.OutgoingText -> customTextColor(isMine = true) ?: ElementTheme.colors.textPrimary
    ChatColorTarget.IncomingText -> customTextColor(isMine = false) ?: ElementTheme.colors.textPrimary
}

@Composable
private fun ChatColorTarget.label(): String = stringResource(
    when (this) {
        ChatColorTarget.OutgoingBubble -> CommonStrings.screen_chat_appearance_color_outgoing_bubble
        ChatColorTarget.OutgoingText -> CommonStrings.screen_chat_appearance_color_outgoing_text
        ChatColorTarget.IncomingBubble -> CommonStrings.screen_chat_appearance_color_incoming_bubble
        ChatColorTarget.IncomingText -> CommonStrings.screen_chat_appearance_color_incoming_text
    }
)

@Composable
private fun ChatListFilter.label(): String = stringResource(
    when (this) {
        ChatListFilter.Unread -> CommonStrings.screen_chat_appearance_filter_unread
        ChatListFilter.Mentions -> CommonStrings.screen_chat_appearance_filter_mentions
        ChatListFilter.Favourites -> CommonStrings.screen_chat_appearance_filter_favourites
        ChatListFilter.People -> CommonStrings.screen_chat_appearance_filter_people
        ChatListFilter.Rooms -> CommonStrings.screen_chat_appearance_filter_groups
        ChatListFilter.Invites -> CommonStrings.screen_chat_appearance_filter_invites
    }
)

@PreviewsDayNight
@Composable
internal fun ChatAppearanceViewPreview(@PreviewParameter(ChatAppearanceStatePreviewParam::class) state: ChatAppearanceState) = ElementPreview {
    ChatAppearanceView(
        state = state,
        onBackClick = {},
    )
}
