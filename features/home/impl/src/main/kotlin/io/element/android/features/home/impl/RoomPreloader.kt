/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl

import dev.zacsweers.metro.Inject
import io.element.android.libraries.core.extensions.runCatchingExceptions
import io.element.android.libraries.di.annotations.SessionCoroutineScope
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.room.JoinedRoom
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * Has the first chats of the list ready with their messages, so a tap only has to show them.
 * Call it on the main thread. A room belongs to the preloader until [take] hands it over.
 */
@Inject
class RoomPreloader(
    private val client: MatrixClient,
    @SessionCoroutineScope private val scope: CoroutineScope,
) {
    private val rooms = mutableMapOf<RoomId, Deferred<JoinedRoom?>>()

    /** Loads [roomIds], and lets go of every other room. */
    fun preload(roomIds: List<RoomId>) {
        (rooms.keys - roomIds.toSet()).forEach { release(rooms.remove(it)) }
        (roomIds - rooms.keys).forEach { roomId ->
            rooms[roomId] = scope.async { runCatchingExceptions { client.getJoinedRoom(roomId) }.getOrNull()?.also(::loadMessages) }
        }
    }

    /** A timeline has messages only while somebody listens to it. */
    private fun loadMessages(room: JoinedRoom) {
        room.roomCoroutineScope.launch { room.liveTimeline.timelineItems.collect {} }
    }

    /** The caller has to destroy the room. */
    suspend fun take(roomId: RoomId): JoinedRoom? {
        val room = rooms.remove(roomId)
        return try {
            room?.await() ?: client.getJoinedRoom(roomId)
        } catch (e: CancellationException) {
            release(room)
            throw e
        }
    }

    private fun release(room: Deferred<JoinedRoom?>?) {
        if (room != null) scope.launch { room.await()?.destroy() }
    }

    companion object {
        const val MAX_ROOMS = 5
    }
}
