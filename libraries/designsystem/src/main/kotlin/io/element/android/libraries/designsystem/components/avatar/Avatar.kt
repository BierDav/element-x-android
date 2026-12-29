/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.designsystem.components.avatar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import at.quickme.element.AvatarWithSpaceBadge
import io.element.android.compound.theme.ElementTheme
import io.element.android.libraries.designsystem.components.avatar.internal.RoomAvatar
import io.element.android.libraries.designsystem.components.avatar.internal.SpaceAvatar
import io.element.android.libraries.designsystem.components.avatar.internal.UserAvatar
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.ElementThemedPreview
import io.element.android.libraries.designsystem.preview.PreviewGroup
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.utils.CommonDrawables
import kotlinx.collections.immutable.persistentListOf

/** Room ID to the closest joined space. Scoped to the active Matrix session. */
val LocalRoomSpaceAvatars = compositionLocalOf<Map<String, AvatarData>> { emptyMap() }

@Composable
fun Avatar(
    avatarData: AvatarData,
    avatarType: AvatarType,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    // If not null, will be used instead of the size from avatarData
    forcedAvatarSize: Dp? = null,
    // If true, will show initials even if avatarData.url is not null
    hideImage: Boolean = false,
) {
    val space = if (avatarType is AvatarType.Room && !hideImage && !avatarType.isTombstoned) {
        LocalRoomSpaceAvatars.current[avatarData.id]
    } else {
        null
    }
    if (space == null) {
        AvatarContent(avatarData, avatarType, modifier, contentDescription, forcedAvatarSize, hideImage)
    } else {
        AvatarWithSpaceBadge(
            modifier = modifier,
            size = forcedAvatarSize ?: avatarData.size.dp,
            background = ElementTheme.colors.bgCanvasDefault,
            avatar = { AvatarContent(avatarData, avatarType, Modifier, contentDescription, forcedAvatarSize) },
            badge = { size ->
                SpaceAvatar(
                    avatarData = space,
                    avatarType = AvatarType.Space(),
                    forcedAvatarSize = size,
                    contentDescription = space.name,
                )
            },
        )
    }
}

@Composable
private fun AvatarContent(
    avatarData: AvatarData,
    avatarType: AvatarType,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    forcedAvatarSize: Dp? = null,
    hideImage: Boolean = false,
) {
    when (avatarType) {
        is AvatarType.Room -> RoomAvatar(
            avatarData = avatarData,
            avatarType = avatarType,
            modifier = modifier,
            hideAvatarImage = hideImage,
            forcedAvatarSize = forcedAvatarSize,
            contentDescription = contentDescription,
        )
        AvatarType.User -> UserAvatar(
            avatarData = avatarData,
            modifier = modifier,
            contentDescription = contentDescription,
            forcedAvatarSize = forcedAvatarSize,
            hideImage = hideImage,
        )
        is AvatarType.Space -> SpaceAvatar(
            avatarData = avatarData,
            avatarType = avatarType,
            modifier = modifier,
            hideAvatarImage = hideImage,
            forcedAvatarSize = forcedAvatarSize,
            contentDescription = contentDescription,
        )
    }
}

@Preview(group = PreviewGroup.Avatars)
@Composable
internal fun AvatarPreview() = ElementThemedPreview(
    drawableFallbackForImages = CommonDrawables.sample_background,
) {
    Column(
        modifier = Modifier.padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(
            anAvatarData(size = AvatarSize.UserListItem),
            anAvatarData(size = AvatarSize.UserListItem, name = null),
            anAvatarData(size = AvatarSize.UserListItem, url = "aUrl"),
        ).forEach { avatarData ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Avatar(
                    avatarData = avatarData,
                    avatarType = AvatarType.User,
                )
                Avatar(
                    avatarData = avatarData,
                    avatarType = AvatarType.Room(isTombstoned = false),
                )
                Avatar(
                    avatarData = avatarData,
                    avatarType = AvatarType.Room(
                        heroes = persistentListOf(
                            anAvatarData("@carol:server.org", "Carol", size = AvatarSize.UserListItem),
                            anAvatarData("@david:server.org", "David", size = AvatarSize.UserListItem),
                            anAvatarData("@eve:server.org", "Eve", size = AvatarSize.UserListItem),
                            anAvatarData("@justin:server.org", "Justin", size = AvatarSize.UserListItem),
                        )
                    )
                )
                Avatar(
                    avatarData = avatarData,
                    avatarType = AvatarType.Room(isTombstoned = true),
                )
                Avatar(
                    avatarData = avatarData,
                    avatarType = AvatarType.Space(isTombstoned = false),
                )
                Avatar(
                    avatarData = avatarData,
                    avatarType = AvatarType.Space(isTombstoned = true),
                )
            }
        }
    }
}

@PreviewsDayNight
@Composable
internal fun RoomSpaceBadgePreview() = ElementPreview {
    val room = anAvatarData(size = AvatarSize.RoomListItem)
    val space = anAvatarData(id = "!space:example.org", name = "Design", size = AvatarSize.SpaceMember)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Avatar(room, AvatarType.Room())
        CompositionLocalProvider(LocalRoomSpaceAvatars provides mapOf(room.id to space)) {
            Avatar(room, AvatarType.Room())
            Avatar(room, AvatarType.Room(), forcedAvatarSize = 32.dp)
            Avatar(room, AvatarType.Room(), hideImage = true)
        }
    }
}
