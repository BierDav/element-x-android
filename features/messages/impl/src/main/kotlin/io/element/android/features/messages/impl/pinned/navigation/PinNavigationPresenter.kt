/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.pinned.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.zacsweers.metro.Inject
import io.element.android.features.messages.impl.pinned.DefaultPinnedEventsTimelineProvider
import io.element.android.libraries.architecture.AsyncData
import io.element.android.libraries.architecture.Presenter
import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.matrix.api.room.BaseRoom
import io.element.android.libraries.matrix.api.timeline.MatrixTimelineItem
import io.element.android.libraries.matrix.api.timeline.item.event.RedactedContent
import io.element.android.libraries.preferences.api.store.AppPreferencesStore
import io.element.android.libraries.preferences.api.store.LocallyPinnedMessage
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * Goes through the pinned messages of a room from the most recent to the oldest one, then starts again.
 */
@Inject
class PinNavigationPresenter(
    private val room: BaseRoom,
    private val pinnedEventsTimelineProvider: DefaultPinnedEventsTimelineProvider,
    private val appPreferencesStore: AppPreferencesStore,
) : Presenter<PinNavigationState> {
    @Composable
    override fun present(): PinNavigationState {
        val sharedPins by remember { sharedPinsFlow() }.collectAsState(initial = emptyList())
        val localPins by remember {
            appPreferencesStore.getLocallyPinnedMessagesFlow(room.roomId.value)
        }.collectAsState(initial = emptyList())
        val pinnedEventIds = remember(sharedPins, localPins) {
            (sharedPins + localPins)
                .distinctBy { it.eventId }
                .sortedByDescending { it.timestamp }
                .map { EventId(it.eventId) }
                .toImmutableList()
        }
        var nextIndex by remember(pinnedEventIds) { mutableIntStateOf(0) }

        fun handleEvent(event: PinNavigationEvent) {
            when (event) {
                PinNavigationEvent.MoveToNext -> if (pinnedEventIds.isNotEmpty()) {
                    nextIndex = (nextIndex + 1) % pinnedEventIds.size
                }
            }
        }

        return PinNavigationState(
            pinnedEventIds = pinnedEventIds,
            nextIndex = nextIndex,
            hasSharedPins = sharedPins.isNotEmpty(),
            eventSink = ::handleEvent,
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun sharedPinsFlow(): Flow<List<LocallyPinnedMessage>> {
        return pinnedEventsTimelineProvider.timelineStateFlow.flatMapLatest { timeline ->
            if (timeline is AsyncData.Success) {
                timeline.data.timelineItems.map { items -> items.mapNotNull { it.toPin() } }
            } else {
                flowOf(emptyList())
            }
        }
    }

    private fun MatrixTimelineItem.toPin(): LocallyPinnedMessage? {
        val item = this as? MatrixTimelineItem.Event ?: return null
        val eventId = item.eventId ?: return null
        if (item.event.content is RedactedContent) return null
        return LocallyPinnedMessage(eventId = eventId.value, timestamp = item.event.timestamp)
    }
}
