/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.spacefilters

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import io.element.android.libraries.matrix.api.core.RoomAlias
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.spaces.SpaceServiceFilter
import io.element.android.libraries.previewutils.room.aSpaceRoom
import kotlinx.collections.immutable.toImmutableList

class SpaceFiltersStatePreviewParam : PreviewParameterProvider<SpaceFiltersState> {
    override val values: Sequence<SpaceFiltersState>
        get() = sequenceOf(
            aSelectingSpaceFiltersState(),
            aSelectingSpaceFiltersState(searchQuery = "Pr")
        )
}

fun aDisabledSpaceFiltersState() = SpaceFiltersState.Disabled

fun anUnselectedSpaceFiltersState(
    tabs: List<SpaceTab> = emptyList(),
    eventSink: (SpaceFiltersEvent.Unselected) -> Unit = {},
) = SpaceFiltersState.Unselected(
    tabs = tabs.toImmutableList(),
    eventSink = eventSink,
)

fun aSelectingSpaceFiltersState(
    tabs: List<SpaceTab> = emptyList(),
    availableFilters: List<SpaceServiceFilter> = listOf(
        aSpaceServiceFilter(
            displayName = "Work",
            canonicalAlias = RoomAlias("#work:example.com"),
        ),
        aSpaceServiceFilter(
            displayName = "Personal",
            roomId = RoomId("!personal:example.com"),
        ),
        aSpaceServiceFilter(
            displayName = "Projects",
            roomId = RoomId("!projects:example.com"),
            canonicalAlias = RoomAlias("#projects:example.com"),
            level = 1,
        ),
        aSpaceServiceFilter(
            displayName = "Gaming",
            roomId = RoomId("!gaming:example.com"),
        ),
    ),
    searchQuery: String = "",
    eventSink: (SpaceFiltersEvent.Selecting) -> Unit = {},
) = SpaceFiltersState.Selecting(
    tabs = tabs.toImmutableList(),
    availableFilters = availableFilters.toImmutableList(),
    previousFilter = null,
    searchQuery = TextFieldState(searchQuery),
    eventSink = eventSink,
)

fun aSelectedSpaceFiltersState(
    tabs: List<SpaceTab> = emptyList(),
    selectedFilter: SpaceServiceFilter = aSpaceServiceFilter(displayName = "Work"),
    eventSink: (SpaceFiltersEvent.Selected) -> Unit = {},
) = SpaceFiltersState.Selected(
    tabs = tabs.toImmutableList(),
    selectedFilter = selectedFilter,
    eventSink = eventSink,
)

/** All the chats, then "Work", "Family" and a space with a long name. */
fun aSpaceTabList(
    selectedIndex: Int? = 0,
): List<SpaceTab> = listOf(null, "Work", "Family", "A space with quite a long name").mapIndexed { index, name ->
    SpaceTab(
        filter = name?.let { aSpaceServiceFilter(displayName = it, roomId = RoomId("!space$index:example.com")) },
        isSelected = index == selectedIndex,
        unreadCount = listOf(120, 3, 0, 12)[index],
    )
}

fun aSpaceServiceFilter(
    displayName: String = "Space",
    roomId: RoomId = RoomId("!space:example.com"),
    canonicalAlias: RoomAlias? = null,
    level: Int = 0,
    descendants: List<RoomId> = emptyList(),
) = SpaceServiceFilter(
    spaceRoom = aSpaceRoom(displayName = displayName, roomId = roomId, canonicalAlias = canonicalAlias),
    level = level,
    descendants = descendants,
)
