/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.pinned.navigation

import com.google.common.truth.Truth.assertThat
import io.element.android.features.messages.impl.pinned.banner.createPinnedEventsTimelineProvider
import io.element.android.libraries.matrix.api.timeline.MatrixTimelineItem
import io.element.android.libraries.matrix.test.AN_EVENT_ID
import io.element.android.libraries.matrix.test.AN_EVENT_ID_2
import io.element.android.libraries.matrix.test.A_UNIQUE_ID
import io.element.android.libraries.matrix.test.room.FakeJoinedRoom
import io.element.android.libraries.matrix.test.timeline.FakeTimeline
import io.element.android.libraries.matrix.test.timeline.anEventTimelineItem
import io.element.android.libraries.preferences.test.InMemoryAppPreferencesStore
import io.element.android.tests.testutils.consumeItemsUntilPredicate
import io.element.android.tests.testutils.test
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test

class PinNavigationPresenterTest {
    private val store = InMemoryAppPreferencesStore()

    @Test
    fun `present - nothing is pinned`() = runTest {
        createPresenter(FakeJoinedRoom(createTimelineResult = { Result.success(FakeTimeline()) })).test {
            assertThat(awaitItem().nextEventId).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - goes from the most recent to the oldest message and starts again`() = runTest {
        val timeline = FakeTimeline(
            timelineItems = flowOf(
                listOf(MatrixTimelineItem.Event(A_UNIQUE_ID, anEventTimelineItem(eventId = AN_EVENT_ID, timestamp = 10)))
            )
        )
        val room = FakeJoinedRoom(createTimelineResult = { Result.success(timeline) })
        store.setMessageLocallyPinned(room.roomId.value, AN_EVENT_ID_2.value, timestamp = 20, pinned = true)
        createPresenter(room).test {
            val first = consumeItemsUntilPredicate { it.pinnedEventIds.size == 2 }.last()
            assertThat(first.hasSharedPins).isTrue()
            assertThat(first.nextEventId).isEqualTo(AN_EVENT_ID_2)
            first.eventSink(PinNavigationEvent.MoveToNext)
            val second = awaitItem()
            assertThat(second.nextEventId).isEqualTo(AN_EVENT_ID)
            second.eventSink(PinNavigationEvent.MoveToNext)
            assertThat(awaitItem().nextEventId).isEqualTo(AN_EVENT_ID_2)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun TestScope.createPresenter(room: FakeJoinedRoom): PinNavigationPresenter {
        val timelineProvider = createPinnedEventsTimelineProvider(room = room)
        timelineProvider.launchIn(backgroundScope)
        return PinNavigationPresenter(
            room = room,
            pinnedEventsTimelineProvider = timelineProvider,
            appPreferencesStore = store,
        )
    }
}
