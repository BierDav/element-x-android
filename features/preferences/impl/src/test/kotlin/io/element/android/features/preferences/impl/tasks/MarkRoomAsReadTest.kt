/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalCoroutinesApi::class)

package io.element.android.features.preferences.impl.tasks

import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.SessionId
import io.element.android.libraries.matrix.api.timeline.ReceiptType
import io.element.android.libraries.matrix.api.timeline.Timeline
import io.element.android.libraries.matrix.test.AN_EVENT_ID
import io.element.android.libraries.matrix.test.A_ROOM_ID
import io.element.android.libraries.matrix.test.A_SESSION_ID
import io.element.android.libraries.matrix.test.FakeMatrixClient
import io.element.android.libraries.matrix.test.room.FakeBaseRoom
import io.element.android.libraries.matrix.test.room.FakeJoinedRoom
import io.element.android.libraries.matrix.test.timeline.FakeTimeline
import io.element.android.libraries.preferences.test.InMemorySessionPreferencesStore
import io.element.android.libraries.push.test.notifications.FakeNotificationCleaner
import io.element.android.tests.testutils.lambda.lambdaRecorder
import io.element.android.tests.testutils.lambda.value
import io.element.android.tests.testutils.testCoroutineDispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

class MarkRoomAsReadTest {
    @Test
    fun `invoke - clears notifications, clears unread flag and sends public read receipt`() = runTest {
        val markAsReadResult = lambdaRecorder<ReceiptType, Result<Unit>> { Result.success(Unit) }
        val room = FakeBaseRoom(markAsReadResult = markAsReadResult)
        val matrixClient = FakeMatrixClient().apply {
            givenGetRoomResult(A_ROOM_ID, room)
        }
        val clearMessagesForRoomLambda = lambdaRecorder { _: SessionId, _: RoomId -> }
        val notificationCleaner = FakeNotificationCleaner(clearMessagesForRoomLambda = clearMessagesForRoomLambda)
        val sessionPreferencesStore = InMemorySessionPreferencesStore()
        val markRoomAsRead = DefaultMarkRoomAsRead(
            client = matrixClient,
            notificationCleaner = notificationCleaner,
            sessionPreferencesStore = sessionPreferencesStore,
            coroutineDispatchers = testCoroutineDispatchers(),
        )

        val result = markRoomAsRead(A_ROOM_ID)
        runCurrent()

        assertThat(result.isSuccess).isTrue()
        clearMessagesForRoomLambda.assertions().isCalledOnce()
            .with(value(A_SESSION_ID), value(A_ROOM_ID))
        assertThat(room.setUnreadFlagCalls).isEqualTo(listOf(false))
        markAsReadResult.assertions().isCalledOnce().with(value(ReceiptType.READ))
    }

    @Test
    fun `invoke - sends private read receipt when public receipts are disabled`() = runTest {
        val markAsReadResult = lambdaRecorder<ReceiptType, Result<Unit>> { Result.success(Unit) }
        val room = FakeBaseRoom(markAsReadResult = markAsReadResult)
        val matrixClient = FakeMatrixClient().apply {
            givenGetRoomResult(A_ROOM_ID, room)
        }
        val sessionPreferencesStore = InMemorySessionPreferencesStore(isSendPublicReadReceiptsEnabled = false)
        val markRoomAsRead = DefaultMarkRoomAsRead(
            client = matrixClient,
            notificationCleaner = FakeNotificationCleaner(clearMessagesForRoomLambda = { _, _ -> }),
            sessionPreferencesStore = sessionPreferencesStore,
            coroutineDispatchers = testCoroutineDispatchers(),
        )

        val result = markRoomAsRead(A_ROOM_ID)
        runCurrent()

        assertThat(result.isSuccess).isTrue()
        markAsReadResult.assertions().isCalledOnce().with(value(ReceiptType.READ_PRIVATE))
    }

    @Test
    fun `invoke - sends single receipt and fully_read marker for joined room with cached latest event`() = runTest {
        val markAsReadResult = lambdaRecorder<ReceiptType, Result<Unit>> { Result.success(Unit) }
        val fullyReadRecorder = lambdaRecorder<RoomId, EventId, Result<Unit>> { _, _ -> Result.success(Unit) }
        val baseRoom = FakeBaseRoom(markAsReadResult = markAsReadResult)
        val timeline = FakeTimeline(getLatestEventIdResult = { Result.success(AN_EVENT_ID) })
        val joinedRoom = FakeJoinedRoom(baseRoom = baseRoom, liveTimeline = timeline)
        val matrixClient = FakeMatrixClient(markRoomAsFullyReadResult = fullyReadRecorder).apply {
            givenGetRoomResult(A_ROOM_ID, joinedRoom)
        }
        val markRoomAsRead = DefaultMarkRoomAsRead(
            client = matrixClient,
            notificationCleaner = FakeNotificationCleaner(clearMessagesForRoomLambda = { _, _ -> }),
            sessionPreferencesStore = InMemorySessionPreferencesStore(),
            coroutineDispatchers = testCoroutineDispatchers(),
        )

        val result = markRoomAsRead(A_ROOM_ID)
        runCurrent()

        assertThat(result.isSuccess).isTrue()
        assertThat(baseRoom.sendSingleReceiptCalls).isEqualTo(listOf(ReceiptType.READ to AN_EVENT_ID))
        fullyReadRecorder.assertions().isCalledOnce().with(value(A_ROOM_ID), value(AN_EVENT_ID))
    }

    @Test
    fun `invoke - paginates backwards once when joined room timeline cache is empty`() = runTest {
        val markAsReadResult = lambdaRecorder<ReceiptType, Result<Unit>> { Result.success(Unit) }
        val fullyReadRecorder = lambdaRecorder<RoomId, EventId, Result<Unit>> { _, _ -> Result.success(Unit) }
        var paginated = false
        val baseRoom = FakeBaseRoom(markAsReadResult = markAsReadResult)
        val timeline = FakeTimeline(
            getLatestEventIdResult = { Result.success(if (paginated) AN_EVENT_ID else null) }
        ).apply {
            paginateLambda = { direction ->
                assertThat(direction).isEqualTo(Timeline.PaginationDirection.BACKWARDS)
                paginated = true
                Result.success(true)
            }
        }
        val joinedRoom = FakeJoinedRoom(baseRoom = baseRoom, liveTimeline = timeline)
        val matrixClient = FakeMatrixClient(markRoomAsFullyReadResult = fullyReadRecorder).apply {
            givenGetRoomResult(A_ROOM_ID, joinedRoom)
        }
        val markRoomAsRead = DefaultMarkRoomAsRead(
            client = matrixClient,
            notificationCleaner = FakeNotificationCleaner(clearMessagesForRoomLambda = { _, _ -> }),
            sessionPreferencesStore = InMemorySessionPreferencesStore(),
            coroutineDispatchers = testCoroutineDispatchers(),
        )

        val result = markRoomAsRead(A_ROOM_ID)
        runCurrent()

        assertThat(result.isSuccess).isTrue()
        assertThat(paginated).isTrue()
        assertThat(baseRoom.sendSingleReceiptCalls).isEqualTo(listOf(ReceiptType.READ to AN_EVENT_ID))
        fullyReadRecorder.assertions().isCalledOnce().with(value(A_ROOM_ID), value(AN_EVENT_ID))
    }
}
