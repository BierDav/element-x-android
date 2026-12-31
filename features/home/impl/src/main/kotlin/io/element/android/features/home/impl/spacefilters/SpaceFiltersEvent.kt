/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.spacefilters

import io.element.android.libraries.matrix.api.spaces.SpaceServiceFilter

sealed interface SpaceFiltersEvent {
    // Only valid in Unselected and Selected state. Without a filter, all the chats are shown
    data class SelectTab(val spaceFilter: SpaceServiceFilter?) : Unselected, Selected

    sealed interface Unselected : SpaceFiltersEvent {
        // Valid in Selected state too, to go from a tab to one of the nested spaces
        data object ShowFilters : Unselected, Selected
    }

    // Only valid in Selecting state
    sealed interface Selecting : SpaceFiltersEvent {
        data object Cancel : Selecting
        data class SelectFilter(val spaceFilter: SpaceServiceFilter) : Selecting
    }

    // Only valid in Selected state
    sealed interface Selected : SpaceFiltersEvent {
        data object ClearSelection : Selected
    }
}
