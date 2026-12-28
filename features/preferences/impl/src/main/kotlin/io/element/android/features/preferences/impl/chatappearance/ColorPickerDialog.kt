/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.chatappearance

import android.content.ClipData
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.libraries.designsystem.colors.HslColor
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.IconButton
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.components.TextButton
import io.element.android.libraries.designsystem.theme.components.TextField
import io.element.android.libraries.designsystem.theme.components.TextFieldValidity
import io.element.android.libraries.ui.strings.CommonStrings
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Lets the user pick a color with HSL sliders or with a hex code.
 *
 * @param title what the color is for.
 * @param initialColor the color the sliders start on.
 * @param onColorSelected called with the picked color, or with null to go back to the color of the theme.
 * @param onDismiss called when nothing has to change.
 */
@Composable
internal fun ColorPickerDialog(
    title: String,
    initialColor: Color,
    onColorSelected: (Color?) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        ColorPickerContent(
            title = title,
            initialColor = initialColor,
            onColorSelected = onColorSelected,
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun ColorPickerContent(
    title: String,
    initialColor: Color,
    onColorSelected: (Color?) -> Unit,
    onDismiss: () -> Unit,
) {
    var hsl by remember { mutableStateOf(HslColor.from(initialColor)) }
    val hexState = rememberTextFieldState(hsl.toHex())
    val clipboard = LocalClipboard.current
    val coroutineScope = rememberCoroutineScope()
    val isHexValid = HslColor.parseHex(hexState.text.toString()) != null

    fun onSliderChange(newColor: HslColor) {
        hsl = newColor
        hexState.setTextAndPlaceCursorAtEnd(newColor.toHex())
    }

    LaunchedEffect(hexState) {
        snapshotFlow { hexState.text.toString() }.collect { text ->
            // Keep the exact position of the sliders when the code comes from them
            HslColor.parseHex(text)?.takeIf { it.toHex() != hsl.toHex() }?.let { hsl = it }
        }
    }

    Column(
        modifier = Modifier
            .background(ElementTheme.colors.bgCanvasDefault, RoundedCornerShape(28.dp))
            .verticalScroll(rememberScrollState())
            .padding(vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            modifier = Modifier.padding(horizontal = 16.dp),
            text = title,
            style = ElementTheme.typography.fontHeadingSmMedium,
            color = ElementTheme.colors.textPrimary,
        )
        val swatchShape = RoundedCornerShape(12.dp)
        Box(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .height(56.dp)
                .background(hsl.toColor(), swatchShape)
                .border(1.dp, ElementTheme.colors.borderInteractiveSecondary, swatchShape),
        )
        LabelledSlider(
            label = stringResource(CommonStrings.screen_chat_appearance_hue),
            valueText = "${hsl.hue.roundToInt()}°",
            value = hsl.hue,
            valueRange = 0f..360f,
            onValueChange = { onSliderChange(hsl.copy(hue = it)) },
        )
        LabelledSlider(
            label = stringResource(CommonStrings.screen_chat_appearance_saturation),
            valueText = "${(hsl.saturation * 100).roundToInt()} %",
            value = hsl.saturation,
            valueRange = 0f..1f,
            onValueChange = { onSliderChange(hsl.copy(saturation = it)) },
        )
        LabelledSlider(
            label = stringResource(CommonStrings.screen_chat_appearance_lightness),
            valueText = "${(hsl.lightness * 100).roundToInt()} %",
            value = hsl.lightness,
            valueRange = 0f..1f,
            onValueChange = { onSliderChange(hsl.copy(lightness = it)) },
        )
        TextField(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth(),
            state = hexState,
            label = stringResource(CommonStrings.screen_chat_appearance_hex),
            validity = if (isHexValid) TextFieldValidity.None else TextFieldValidity.Invalid,
            lineLimits = TextFieldLineLimits.SingleLine,
            trailingIcon = {
                IconButton(
                    onClick = {
                        coroutineScope.launch {
                            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("color", hsl.toHex())))
                        }
                    },
                ) {
                    Icon(CompoundIcons.Copy(), contentDescription = stringResource(CommonStrings.action_copy))
                }
            },
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(
                text = stringResource(CommonStrings.screen_chat_wallpaper_subtitle_default),
                onClick = { onColorSelected(null) },
            )
            Row {
                TextButton(text = stringResource(CommonStrings.action_cancel), onClick = onDismiss)
                TextButton(
                    text = stringResource(CommonStrings.action_save),
                    enabled = isHexValid,
                    onClick = { onColorSelected(hsl.toColor()) },
                )
            }
        }
    }
}

@PreviewsDayNight
@Composable
internal fun ColorPickerContentPreview() = ElementPreview {
    ColorPickerContent(
        title = "Own messages",
        initialColor = Color(0xFF144D37),
        onColorSelected = {},
        onDismiss = {},
    )
}
