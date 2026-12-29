/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

package io.element.android.libraries.designsystem.components.dialogs

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.element.android.libraries.core.bridge.NameSuffixFilter
import io.element.android.libraries.designsystem.components.list.TextFieldListItem
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.TextButton
import io.element.android.libraries.ui.strings.CommonStrings

@Composable
fun NameSuffixDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val input = rememberTextFieldState(initial)
    val expression = input.text.toString()
    val filter = remember(expression) { NameSuffixFilter.compile(expression) }
    val label = stringResource(CommonStrings.screen_chat_appearance_regex)
    ListDialog(
        title = stringResource(CommonStrings.screen_chat_appearance_suffix),
        subtitle = stringResource(CommonStrings.screen_chat_appearance_suffix_hint),
        enabled = filter != null,
        onDismissRequest = onDismiss,
        submitText = stringResource(CommonStrings.action_save),
        onSubmit = { filter?.let { onSave(it.expression) } },
    ) {
        item {
            TextFieldListItem(
                modifier = Modifier.semantics { contentDescription = label },
                label = label,
                placeholder = """\(Work\)""",
                state = input,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                maxLines = 6,
                error = if (filter == null) stringResource(CommonStrings.error_name_suffix_regex) else null,
            )
        }
        item {
            TextButton(
                text = stringResource(CommonStrings.action_reset),
                onClick = { input.setTextAndPlaceCursorAtEnd(NameSuffixFilter.DEFAULT) },
            )
        }
    }
}

@PreviewsDayNight
@Composable
internal fun NameSuffixDialogPreview() = ElementPreview {
    NameSuffixDialog(initial = NameSuffixFilter.DEFAULT, onDismiss = {}, onSave = {})
}

@PreviewsDayNight
@Composable
internal fun InvalidNameSuffixDialogPreview() = ElementPreview {
    NameSuffixDialog(initial = "[", onDismiss = {}, onSave = {})
}
