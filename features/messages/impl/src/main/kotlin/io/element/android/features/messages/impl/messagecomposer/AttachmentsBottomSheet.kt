/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.messagecomposer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.libraries.androidutils.ui.hideKeyboard
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.HorizontalDivider
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.ModalBottomSheet
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.ui.strings.CommonStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AttachmentsBottomSheet(
    state: MessageComposerState,
    onSendLocationClick: () -> Unit,
    onCreatePollClick: () -> Unit,
    enableTextFormatting: Boolean,
    modifier: Modifier = Modifier,
) {
    val localView = LocalView.current
    var isVisible by rememberSaveable { mutableStateOf(state.showAttachmentSourcePicker) }

    BackHandler(enabled = isVisible) {
        isVisible = false
    }

    LaunchedEffect(state.showAttachmentSourcePicker) {
        isVisible = if (state.showAttachmentSourcePicker) {
            // We need to use this instead of `LocalFocusManager.clearFocus()` to hide the keyboard when focus is on an Android View
            localView.hideKeyboard()
            true
        } else {
            false
        }
    }
    // Send 'DismissAttachmentMenu' event when the bottomsheet was just hidden
    LaunchedEffect(isVisible) {
        if (!isVisible) {
            state.eventSink(MessageComposerEvent.DismissAttachmentMenu)
        }
    }

    if (isVisible) {
        ModalBottomSheet(
            modifier = modifier,
            sheetState = rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
            onDismissRequest = { isVisible = false },
            scrollable = false,
        ) {
            AttachmentSourcePickerMenu(
                state = state,
                enableTextFormatting = enableTextFormatting,
                onSendLocationClick = onSendLocationClick,
                onCreatePollClick = onCreatePollClick,
            )
        }
    }
}

private data class AttachmentGridAction(
    val label: String,
    val icon: ImageVector,
    val containerColor: Color,
    val onClick: () -> Unit,
)

@Composable
private fun AttachmentSourcePickerMenu(
    state: MessageComposerState,
    onSendLocationClick: () -> Unit,
    onCreatePollClick: () -> Unit,
    enableTextFormatting: Boolean,
) {
    val actions = buildList {
        add(
            AttachmentGridAction(
                label = stringResource(CommonStrings.screen_room_attachment_gallery),
                icon = CompoundIcons.Image(),
                containerColor = Color(0xFF9C27B0),
                onClick = { state.eventSink(MessageComposerEvent.PickAttachmentSource.FromGallery) },
            )
        )
        add(
            AttachmentGridAction(
                label = stringResource(CommonStrings.screen_room_attachment_camera),
                icon = CompoundIcons.TakePhoto(),
                containerColor = Color(0xFFE91E63),
                onClick = { state.eventSink(MessageComposerEvent.PickAttachmentSource.PhotoFromCamera) },
            )
        )
        add(
            AttachmentGridAction(
                label = stringResource(CommonStrings.screen_room_attachment_video),
                icon = CompoundIcons.VideoCall(),
                containerColor = Color(0xFFFF5722),
                onClick = { state.eventSink(MessageComposerEvent.PickAttachmentSource.VideoFromCamera) },
            )
        )
        add(
            AttachmentGridAction(
                label = stringResource(CommonStrings.screen_room_attachment_document),
                icon = CompoundIcons.Attachment(),
                containerColor = Color(0xFF5C6BC0),
                onClick = { state.eventSink(MessageComposerEvent.PickAttachmentSource.FromFiles) },
            )
        )
        if (state.canShareLocation) {
            add(
                AttachmentGridAction(
                    label = stringResource(CommonStrings.screen_room_attachment_location),
                    icon = CompoundIcons.LocationPin(),
                    containerColor = Color(0xFF00A884),
                    onClick = {
                        state.eventSink(MessageComposerEvent.PickAttachmentSource.Location)
                        onSendLocationClick()
                    },
                )
            )
        }
        add(
            AttachmentGridAction(
                label = stringResource(CommonStrings.screen_room_attachment_poll),
                icon = CompoundIcons.Polls(),
                containerColor = Color(0xFFFFA000),
                onClick = {
                    state.eventSink(MessageComposerEvent.PickAttachmentSource.Poll)
                    onCreatePollClick()
                },
            )
        )
        if (enableTextFormatting) {
            add(
                AttachmentGridAction(
                    label = stringResource(CommonStrings.screen_room_attachment_formatting),
                    icon = CompoundIcons.TextFormatting(),
                    containerColor = Color(0xFF546E7A),
                    onClick = { state.eventSink(MessageComposerEvent.ToggleTextFormatting(enabled = true)) },
                )
            )
        }
    }

    Column(
        modifier = Modifier
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        QuickGalleryStrip(
            onPhotoSelected = { uri ->
                state.eventSink(MessageComposerEvent.PickAttachmentSource.FromQuickGallery(uri))
            },
            onOpenFullGallery = {
                state.eventSink(MessageComposerEvent.PickAttachmentSource.FromGallery)
            },
        )
        HorizontalDivider(color = ElementTheme.colors.separatorSecondary)
        Spacer(modifier = Modifier.height(16.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            actions.chunked(3).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    rowItems.forEach { action ->
                        AttachmentGridItem(
                            action = action,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(3 - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun AttachmentGridItem(
    action: AttachmentGridAction,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = action.onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(action.containerColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = action.icon,
                contentDescription = action.label,
                tint = Color.White,
                modifier = Modifier.size(26.dp),
            )
        }
        Text(
            text = action.label,
            style = ElementTheme.typography.fontBodySmMedium,
            color = ElementTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@PreviewsDayNight
@Composable
internal fun AttachmentsBottomSheetPreview() = ElementPreview(fillMaxSize = true) {
    AttachmentsBottomSheet(
        state = aMessageComposerState(
            canShareLocation = true,
            showAttachmentSourcePicker = true,
        ),
        onSendLocationClick = {},
        onCreatePollClick = {},
        enableTextFormatting = true,
    )
}
