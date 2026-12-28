/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.tasks

import dev.zacsweers.metro.ContributesBinding
import io.element.android.libraries.core.coroutine.CoroutineDispatchers
import io.element.android.libraries.di.SessionScope
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.room.BaseRoom
import io.element.android.libraries.matrix.api.room.JoinedRoom
import io.element.android.libraries.matrix.api.timeline.ReceiptType
import io.element.android.libraries.matrix.api.timeline.Timeline
import io.element.android.libraries.preferences.api.store.SessionPreferencesStore
import io.element.android.libraries.push.api.notifications.NotificationCleaner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import timber.log.Timber

interface MarkRoomAsRead {
    suspend operator fun invoke(roomId: RoomId): Result<Unit>
}

@ContributesBinding(SessionScope::class)
class DefaultMarkRoomAsRead(
    private val client: MatrixClient,
    private val notificationCleaner: NotificationCleaner,
    private val sessionPreferencesStore: SessionPreferencesStore,
    private val coroutineDispatchers: CoroutineDispatchers,
) : MarkRoomAsRead {
    override suspend fun invoke(roomId: RoomId): Result<Unit> = withContext(coroutineDispatchers.io) {
        notificationCleaner.clearMessagesForRoom(client.sessionId, roomId)
        val room = client.getRoom(roomId) ?: return@withContext Result.failure(IllegalStateException("Room not found"))
        room.use {
            it.setUnreadFlag(isUnread = false)
            val receiptType = if (sessionPreferencesStore.isSendPublicReadReceiptsEnabled().first()) {
                ReceiptType.READ
            } else {
                ReceiptType.READ_PRIVATE
            }
            val markResult = it.markAsRead(receiptType)
            val latestEventId = resolveLatestEventId(it)
            if (latestEventId != null) {
                val receiptResult = it.sendSingleReceipt(receiptType, latestEventId)
                runCatching {
                    client.markRoomAsFullyRead(roomId, latestEventId)
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                    Timber.w(error, "Failed to update fully_read marker for $roomId")
                }
                if (receiptResult.isSuccess || markResult.isSuccess) {
                    Result.success(Unit)
                } else {
                    receiptResult
                }
            } else {
                markResult
            }
        }
    }

    private suspend fun resolveLatestEventId(room: BaseRoom): EventId? {
        val joinedRoom = room as? JoinedRoom ?: return null
        val cachedLatest = runCatching {
            joinedRoom.liveTimeline.getLatestEventId().getOrNull()
        }.onFailure { error ->
            if (error is CancellationException) throw error
        }.getOrNull()
        if (cachedLatest != null) return cachedLatest

        // Unopened rooms may have an empty local timeline cache; paginate once to resolve the latest event.
        runCatching {
            joinedRoom.liveTimeline.paginate(Timeline.PaginationDirection.BACKWARDS)
        }.onFailure { error ->
            if (error is CancellationException) throw error
        }
        return runCatching {
            joinedRoom.liveTimeline.getLatestEventId().getOrNull()
        }.onFailure { error ->
            if (error is CancellationException) throw error
        }.getOrNull()
    }
}
