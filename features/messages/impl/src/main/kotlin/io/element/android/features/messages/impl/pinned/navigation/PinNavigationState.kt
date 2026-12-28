/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.pinned.navigation

import io.element.android.libraries.matrix.api.core.EventId
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * @property pinnedEventIds the pinned messages, the most recent first.
 * @property nextIndex the index of the message to show on the next click.
 * @property hasSharedPins whether some messages are pinned for everyone in the room.
 * @property eventSink the sink for the events.
 */
data class PinNavigationState(
    val pinnedEventIds: ImmutableList<EventId>,
    val nextIndex: Int,
    val hasSharedPins: Boolean,
    val eventSink: (PinNavigationEvent) -> Unit,
) {
    val nextEventId: EventId? = pinnedEventIds.getOrNull(nextIndex)
}

sealed interface PinNavigationEvent {
    /** The next message has been shown, so move to the one before it. */
    data object MoveToNext : PinNavigationEvent
}

internal fun aPinNavigationState(
    pinnedEventIds: List<EventId> = persistentListOf(),
    nextIndex: Int = 0,
    hasSharedPins: Boolean = false,
    eventSink: (PinNavigationEvent) -> Unit = {},
) = PinNavigationState(
    pinnedEventIds = pinnedEventIds.toImmutableList(),
    nextIndex = nextIndex,
    hasSharedPins = hasSharedPins,
    eventSink = eventSink,
)
