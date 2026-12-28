/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.messages.api.MessagesEntryPoint.ChatDestination
import io.element.android.libraries.designsystem.components.dialogs.AlertDialog
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.DropdownMenuItem
import io.element.android.libraries.designsystem.theme.components.HorizontalDivider
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.IconButton
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.preferences.api.store.ChatTheme
import io.element.android.libraries.ui.strings.CommonStrings

private enum class Panel { Main, More, Theme, Disappearing }

@Composable
internal fun ChatMenu(
    isDm: Boolean,
    muted: Boolean?,
    theme: ChatTheme,
    refresh: suspend () -> Unit,
    onToggleMute: (Boolean) -> Unit,
    onTheme: (ChatTheme) -> Unit,
    onDetails: () -> Unit,
    onDestination: (ChatDestination) -> Unit,
    onPinned: () -> Unit,
) {
    var panel by remember { mutableStateOf<Panel?>(null) }
    val current = panel
    val keyboard = LocalSoftwareKeyboardController.current
    Box {
        IconButton(onClick = {
            keyboard?.hide()
            panel = Panel.Main
        }) {
            Icon(CompoundIcons.OverflowVertical(), contentDescription = stringResource(CommonStrings.action_open_context_menu))
        }
        if (current == Panel.Disappearing) {
            AlertDialog(
                title = stringResource(R.string.screen_room_menu_disappearing),
                content = stringResource(R.string.screen_room_menu_disappearing_unavailable),
                onDismiss = { panel = null },
            )
        }
        val visible = current != null && current != Panel.Disappearing
        if (visible) LaunchedEffect(Unit) { refresh() }
        DropdownMenu(
            expanded = visible,
            modifier = Modifier.widthIn(min = 208.dp),
            onDismissRequest = { panel = null },
            shape = RoundedCornerShape(14.dp),
            containerColor = ElementTheme.colors.bgCanvasDefaultLevel1,
        ) {
            fun select(action: () -> Unit) {
                panel = null
                action()
            }

            when (current) {
                Panel.Theme -> {
                    MenuRow(CommonStrings.action_back) { panel = Panel.Main }
                    HorizontalDivider()
                    for (choice in ChatTheme.entries) {
                        val label = when (choice) {
                            ChatTheme.Default -> R.string.screen_room_theme_default
                            ChatTheme.Mint -> R.string.screen_room_theme_mint
                            ChatTheme.Sky -> R.string.screen_room_theme_sky
                            ChatTheme.Rose -> R.string.screen_room_theme_rose
                        }
                        DropdownMenuItem(
                            leadingIcon = { Box(Modifier.size(24.dp).background(choice.background(), CircleShape)) },
                            text = { Text(stringResource(label)) },
                            trailingIcon = { if (theme == choice) Icon(CompoundIcons.Check(), null) },
                            onClick = { select { onTheme(choice) } },
                        )
                    }
                }
                Panel.More -> {
                    MenuRow(CommonStrings.action_back) { panel = Panel.Main }
                    HorizontalDivider()
                    MenuRow(R.string.screen_pinned_timeline_screen_title_empty) { select(onPinned) }
                    MenuRow(R.string.screen_room_menu_notifications) { select { onDestination(ChatDestination.Notifications) } }
                }
                else -> {
                    MenuRow(R.string.screen_room_menu_new_group) { select { onDestination(ChatDestination.NewGroup) } }
                    HorizontalDivider()
                    MenuRow(if (isDm) R.string.screen_room_menu_contact else R.string.screen_room_menu_group_info) { select(onDetails) }
                    MenuRow(CommonStrings.action_search) { select { onDestination(ChatDestination.Search) } }
                    MenuRow(R.string.screen_room_menu_media) { select { onDestination(ChatDestination.Media) } }
                    when (muted) {
                        true -> MenuRow(R.string.screen_room_menu_unmute) { select { onToggleMute(false) } }
                        false -> MenuRow(R.string.screen_room_menu_mute) { select { onToggleMute(true) } }
                        null -> MenuRow(R.string.screen_room_menu_notifications) { select { onDestination(ChatDestination.Notifications) } }
                    }
                    MenuRow(R.string.screen_room_menu_disappearing) { panel = Panel.Disappearing }
                    MenuRow(R.string.screen_room_menu_chat_theme) { panel = Panel.Theme }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.screen_room_menu_more)) },
                        trailingIcon = { Icon(CompoundIcons.ChevronRight(), null) },
                        onClick = { panel = Panel.More },
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuRow(@StringRes label: Int, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = onClick)
}

@Composable
internal fun ChatTheme.background(): Color = when (this) {
    ChatTheme.Default -> ElementTheme.colors.bgCanvasDefault
    ChatTheme.Mint -> ElementTheme.colors.bgSuccessSubtle
    ChatTheme.Sky -> ElementTheme.colors.bgInfoSubtle
    ChatTheme.Rose -> ElementTheme.colors.bgCriticalSubtle
}

@PreviewsDayNight
@Composable
internal fun ChatMenuPreview() = ElementPreview {
    Column {
        ChatMenu(true, false, ChatTheme.Default, {}, {}, {}, {}, {}, {})
        ChatMenu(false, true, ChatTheme.Sky, {}, {}, {}, {}, {}, {})
    }
}
