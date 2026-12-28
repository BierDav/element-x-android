/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.spaces

import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.spaces.SpaceRoom
import io.element.android.libraries.matrix.ui.components.SpaceChat
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentMapOf

data class HomeSpacesState(
    val space: CurrentSpace,
    val spaceRooms: ImmutableList<SpaceRoom>,
    val seenSpaceInvites: ImmutableSet<RoomId>,
    val hideInvitesAvatar: Boolean,
    val canExploreSpaces: Boolean,
    val chats: ImmutableMap<RoomId, ImmutableList<SpaceChat>> = persistentMapOf(),
    val eventSink: (HomeSpacesEvent) -> Unit,
)

sealed interface CurrentSpace {
    object Root : CurrentSpace
    data class Space(val spaceRoom: SpaceRoom) : CurrentSpace
}
