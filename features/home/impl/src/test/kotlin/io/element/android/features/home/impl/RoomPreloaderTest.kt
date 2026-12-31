/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl

import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.matrix.test.A_ROOM_ID
import io.element.android.libraries.matrix.test.A_ROOM_ID_2
import io.element.android.libraries.matrix.test.FakeMatrixClient
import io.element.android.libraries.matrix.test.room.FakeBaseRoom
import io.element.android.libraries.matrix.test.room.FakeJoinedRoom
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RoomPreloaderTest {
    private val room = FakeJoinedRoom(baseRoom = FakeBaseRoom(roomId = A_ROOM_ID))
    private val client = FakeMatrixClient().apply { givenGetRoomResult(A_ROOM_ID, room) }
    private val isDestroyed get() = runCatching { room.baseRoom.assertDestroyed() }.isSuccess

    @Test
    fun `a chat is loaded before it is opened, and then belongs to whoever opened it`() = runTest {
        val preloader = RoomPreloader(client, backgroundScope)

        preloader.preload(listOf(A_ROOM_ID))
        runCurrent()
        client.givenGetRoomResult(A_ROOM_ID, null)

        assertThat(preloader.take(A_ROOM_ID)).isSameInstanceAs(room)
        preloader.preload(emptyList())
        runCurrent()
        assertThat(isDestroyed).isFalse()
    }

    @Test
    fun `a chat that leaves the list while it loads is destroyed`() = runTest {
        val preloader = RoomPreloader(client, backgroundScope)

        preloader.preload(listOf(A_ROOM_ID))
        preloader.preload(listOf(A_ROOM_ID_2))
        runCurrent()

        assertThat(isDestroyed).isTrue()
    }

    @Test
    fun `a chat is destroyed after the session has ended`() = runTest {
        val session = CoroutineScope(coroutineContext + Job())
        val preloader = RoomPreloader(client, session)

        preloader.preload(listOf(A_ROOM_ID))
        runCurrent()
        session.cancel()
        preloader.preload(emptyList())

        assertThat(isDestroyed).isTrue()
    }
}
