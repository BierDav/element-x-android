/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.spacefilters

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.zacsweers.metro.Inject
import io.element.android.libraries.architecture.Presenter
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.room.CurrentUserMembership
import io.element.android.libraries.matrix.api.room.RoomNotificationMode
import io.element.android.libraries.matrix.api.roomlist.RoomSummary
import io.element.android.libraries.matrix.api.spaces.SpaceServiceFilter
import io.element.android.libraries.matrix.ui.components.unreadIndicatorCount
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Inject
class SpaceFiltersPresenter(
    private val matrixClient: MatrixClient,
) : Presenter<SpaceFiltersState> {
    @Composable
    override fun present(): SpaceFiltersState {
        val availableFilters by remember {
            matrixClient.spaceService.spaceFiltersFlow.map { it.toImmutableList() }
        }.collectAsState(initial = persistentListOf())

        if (availableFilters.isEmpty()) {
            return SpaceFiltersState.Disabled
        }

        var selectionMode by remember { mutableStateOf<SelectionMode>(SelectionMode.Unselected) }

        // This list has every room and is always kept up to date, so counting does not need any new subscription
        val unreadRooms by remember {
            matrixClient.roomListService.allRooms.summaries.map { it.unreadRoomIds() }.distinctUntilChanged()
        }.collectAsState(initial = emptySet())
        val selectedSpaceId = selectionMode.filter?.spaceRoom?.roomId
        val tabs = remember(availableFilters, unreadRooms, selectedSpaceId) {
            createTabs(availableFilters, unreadRooms, selectedSpaceId)
        }

        fun handleSelectTab(event: SpaceFiltersEvent.SelectTab) {
            selectionMode = SelectionMode.of(event.spaceFilter)
        }

        fun handleUnselectedEvent(event: SpaceFiltersEvent.Unselected) {
            when (event) {
                SpaceFiltersEvent.Unselected.ShowFilters -> {
                    selectionMode = SelectionMode.Selecting(filter = null)
                }
                is SpaceFiltersEvent.SelectTab -> handleSelectTab(event)
            }
        }

        fun handleSelectingEvent(event: SpaceFiltersEvent.Selecting) {
            when (event) {
                SpaceFiltersEvent.Selecting.Cancel -> {
                    selectionMode = SelectionMode.of(selectionMode.filter)
                }
                is SpaceFiltersEvent.Selecting.SelectFilter -> {
                    selectionMode = SelectionMode.Selected(event.spaceFilter)
                }
            }
        }

        fun handleSelectedEvent(event: SpaceFiltersEvent.Selected) {
            when (event) {
                SpaceFiltersEvent.Selected.ClearSelection -> {
                    selectionMode = SelectionMode.Unselected
                }
                SpaceFiltersEvent.Unselected.ShowFilters -> {
                    selectionMode = SelectionMode.Selecting(selectionMode.filter)
                }
                is SpaceFiltersEvent.SelectTab -> handleSelectTab(event)
            }
        }

        return when (val mode = selectionMode) {
            SelectionMode.Unselected -> SpaceFiltersState.Unselected(
                tabs = tabs,
                eventSink = ::handleUnselectedEvent,
            )
            is SelectionMode.Selecting -> {
                val searchQuery = rememberTextFieldState()
                SpaceFiltersState.Selecting(
                    tabs = tabs,
                    availableFilters = availableFilters,
                    previousFilter = mode.filter,
                    searchQuery = searchQuery,
                    eventSink = ::handleSelectingEvent,
                )
            }
            is SelectionMode.Selected -> {
                var selectedFilter by remember(mode) { mutableStateOf(mode.filter) }
                // Makes sure the selectedFilter stays in sync with the available filters
                LaunchedEffect(availableFilters, mode) {
                    val upToDateFilter = availableFilters
                        .firstOrNull { it.spaceRoom.roomId == mode.filter.spaceRoom.roomId }
                    if (upToDateFilter == null) {
                        selectionMode = SelectionMode.Unselected
                    } else {
                        selectedFilter = upToDateFilter
                    }
                }
                SpaceFiltersState.Selected(
                    tabs = tabs,
                    selectedFilter = selectedFilter,
                    eventSink = ::handleSelectedEvent,
                )
            }
        }
    }
}

private fun createTabs(
    filters: List<SpaceServiceFilter>,
    unreadRooms: Set<RoomId>,
    selectedSpaceId: RoomId?,
): ImmutableList<SpaceTab> {
    val topLevelFilters = filters.filter { it.level == 0 }
    // The descendants of a top level space are its direct children, including the spaces
    val selectedFilter = topLevelFilters.firstOrNull { it.spaceRoom.roomId == selectedSpaceId }
        ?: topLevelFilters.firstOrNull { filter -> filter.descendants.any { it == selectedSpaceId } }
    val allChats = SpaceTab(filter = null, isSelected = selectedSpaceId == null, unreadCount = unreadRooms.size)
    val spaces = topLevelFilters.map { filter ->
        SpaceTab(
            filter = filter,
            isSelected = filter === selectedFilter,
            unreadCount = filter.descendants.toSet().count { it in unreadRooms },
        )
    }
    return (listOf(allChats) + spaces).toImmutableList()
}

/** The chats with unread messages, without the archived ones. Activity in muted chats does not count, even when the list has a dot for it. */
private fun List<RoomSummary>.unreadRoomIds(): Set<RoomId> = mapNotNullTo(mutableSetOf()) { room ->
    val info = room.info
    val unreadCount = unreadIndicatorCount(
        muted = info.userDefinedNotificationMode == RoomNotificationMode.MUTE,
        notifications = info.numUnreadNotifications,
        messages = info.numUnreadMessages,
        markedUnread = info.isMarkedUnread,
        showUnreadCount = false,
        showAllActivity = false,
    )
    room.roomId.takeIf {
        unreadCount != null && !info.isSpace && !info.isLowPriority && info.currentUserMembership == CurrentUserMembership.JOINED
    }
}

private sealed interface SelectionMode {
    val filter: SpaceServiceFilter?

    data object Unselected : SelectionMode {
        override val filter = null
    }

    /** [filter] stays in use until another one is picked. */
    data class Selecting(override val filter: SpaceServiceFilter?) : SelectionMode
    data class Selected(override val filter: SpaceServiceFilter) : SelectionMode

    companion object {
        fun of(filter: SpaceServiceFilter?): SelectionMode = filter?.let(::Selected) ?: Unselected
    }
}
