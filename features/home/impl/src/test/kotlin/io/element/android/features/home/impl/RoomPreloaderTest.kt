/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl

import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.matrix.api.timeline.MatrixTimelineItem
import io.element.android.libraries.matrix.test.A_ROOM_ID
import io.element.android.libraries.matrix.test.A_ROOM_ID_2
import io.element.android.libraries.matrix.test.FakeMatrixClient
import io.element.android.libraries.matrix.test.room.FakeBaseRoom
import io.element.android.libraries.matrix.test.room.FakeJoinedRoom
import io.element.android.libraries.matrix.test.timeline.FakeTimeline
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RoomPreloaderTest {
    private val messages = MutableStateFlow(emptyList<MatrixTimelineItem>())

    @Test
    fun `a chat of the list has its messages before it is opened, and is then no longer destroyed`() = runTest {
        val room = aRoom()
        val preloader = RoomPreloader(FakeMatrixClient().apply { givenGetRoomResult(A_ROOM_ID, room) }, backgroundScope)

        preloader.preload(listOf(A_ROOM_ID))
        runCurrent()
        assertThat(messages.subscriptionCount.value).isEqualTo(1)

        assertThat(preloader.take(A_ROOM_ID)).isSameInstanceAs(room)
        preloader.preload(emptyList())
        runCurrent()
        assertThat(runCatching { room.baseRoom.assertDestroyed() }.isFailure).isTrue()
    }

    @Test
    fun `a chat that leaves the list is destroyed`() = runTest {
        val room = aRoom()
        val preloader = RoomPreloader(FakeMatrixClient().apply { givenGetRoomResult(A_ROOM_ID, room) }, backgroundScope)

        preloader.preload(listOf(A_ROOM_ID))
        preloader.preload(listOf(A_ROOM_ID_2))
        runCurrent()

        room.baseRoom.assertDestroyed()
    }

    private fun TestScope.aRoom() = FakeJoinedRoom(
        baseRoom = FakeBaseRoom(roomId = A_ROOM_ID),
        liveTimeline = FakeTimeline(timelineItems = messages),
        roomCoroutineScope = backgroundScope,
    )
}
