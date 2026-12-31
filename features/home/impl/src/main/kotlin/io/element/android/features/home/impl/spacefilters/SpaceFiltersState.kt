/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.spacefilters

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import io.element.android.libraries.matrix.api.roomlist.RoomListFilter
import io.element.android.libraries.matrix.api.spaces.SpaceServiceFilter
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

@Immutable
sealed interface SpaceFiltersState {
    /** The tabs above the chats: one for all of them, then one per top level space. Empty when there are no spaces. */
    val tabs: ImmutableList<SpaceTab>

    data object Disabled : SpaceFiltersState {
        override val tabs: ImmutableList<SpaceTab> = persistentListOf()
    }

    data class Unselected(
        override val tabs: ImmutableList<SpaceTab>,
        val eventSink: (SpaceFiltersEvent.Unselected) -> Unit,
    ) : SpaceFiltersState

    data class Selecting(
        override val tabs: ImmutableList<SpaceTab>,
        val availableFilters: ImmutableList<SpaceServiceFilter>,
        val previousFilter: SpaceServiceFilter?,
        val searchQuery: TextFieldState,
        val eventSink: (SpaceFiltersEvent.Selecting) -> Unit,
    ) : SpaceFiltersState {
        val visibleFilters: ImmutableList<SpaceServiceFilter>
            get() {
                val query = searchQuery.text.toString()
                if (query.isBlank()) return availableFilters
                return availableFilters.filter { filter ->
                    filter.spaceRoom.displayName.contains(query, ignoreCase = true) ||
                        filter.spaceRoom.canonicalAlias?.value.orEmpty().contains(query, ignoreCase = true)
                }.toImmutableList()
            }
    }

    data class Selected(
        override val tabs: ImmutableList<SpaceTab>,
        val selectedFilter: SpaceServiceFilter,
        val eventSink: (SpaceFiltersEvent.Selected) -> Unit,
    ) : SpaceFiltersState
}

/**
 * @property filter The top level space of this tab, or null for the tab with all the chats.
 * @property isSelected True as well when the selected filter is a space directly inside this one.
 * @property unreadCount The number of chats with something unread.
 */
data class SpaceTab(
    val filter: SpaceServiceFilter?,
    val isSelected: Boolean,
    val unreadCount: Int,
)

fun SpaceFiltersState.selectTab(tab: SpaceTab) {
    when (this) {
        is SpaceFiltersState.Unselected -> eventSink(SpaceFiltersEvent.SelectTab(tab.filter))
        is SpaceFiltersState.Selected -> eventSink(SpaceFiltersEvent.SelectTab(tab.filter))
        SpaceFiltersState.Disabled,
        is SpaceFiltersState.Selecting -> Unit
    }
}

fun SpaceFiltersState.selectedFilter(): SpaceServiceFilter? {
    return when (this) {
        is SpaceFiltersState.Selected -> this.selectedFilter
        is SpaceFiltersState.Selecting -> this.previousFilter
        SpaceFiltersState.Disabled,
        is SpaceFiltersState.Unselected -> null
    }
}

fun SpaceServiceFilter?.into(): RoomListFilter? {
    return this?.let { RoomListFilter.Identifiers(descendants) }
}
