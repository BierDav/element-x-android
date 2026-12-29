/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

package io.element.android.libraries.matrix.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import io.element.android.libraries.designsystem.components.avatar.AvatarData
import io.element.android.libraries.designsystem.components.avatar.AvatarSize
import io.element.android.libraries.designsystem.components.avatar.LocalRoomSpaceAvatars
import io.element.android.libraries.matrix.api.room.CurrentUserMembership
import io.element.android.libraries.matrix.api.spaces.SpaceService
import io.element.android.libraries.matrix.api.spaces.SpaceServiceFilter
import io.element.android.libraries.matrix.ui.model.getAvatarData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

@Composable
fun ProvideRoomSpaceAvatars(service: SpaceService, content: @Composable () -> Unit) {
    val avatars by remember(service) {
        service.spaceFiltersFlow.map { it.roomSpaceAvatars() }.flowOn(Dispatchers.Default)
    }.collectAsState(emptyMap())
    CompositionLocalProvider(LocalRoomSpaceAvatars provides avatars, content = content)
}

// Descendants include indirect children. Prefer the most specific space and break ties consistently.
fun List<SpaceServiceFilter>.roomSpaceAvatars(): Map<String, AvatarData> = buildMap {
    val priority = compareByDescending<SpaceServiceFilter> { it.level }
        .thenBy { it.spaceRoom.avatarUrl.isNullOrBlank() }
        .thenBy { it.spaceRoom.roomId.value }
    for (filter in this@roomSpaceAvatars.sortedWith(priority)) {
        val space = filter.spaceRoom
        if (!space.isSpace || space.state != CurrentUserMembership.JOINED) continue
        val avatar = space.getAvatarData(AvatarSize.SpaceMember)
        for (room in filter.descendants) {
            if (room != space.roomId) putIfAbsent(room.value, avatar)
        }
    }
}
