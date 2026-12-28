/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.spaces

import com.google.common.truth.Truth.assertThat
import io.element.android.features.invite.api.SeenInvitesStore
import io.element.android.features.invite.test.InMemorySeenInvitesStore
import io.element.android.libraries.dateformatter.test.FakeDateFormatter
import io.element.android.libraries.eventformatter.test.FakeRoomLatestEventFormatter
import io.element.android.libraries.featureflag.api.FeatureFlags
import io.element.android.libraries.featureflag.api.ShowAllActivityInRoomListFeature
import io.element.android.libraries.featureflag.test.FakeFeatureFlagService
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.room.CurrentUserMembership
import io.element.android.libraries.matrix.api.room.RoomNotificationMode
import io.element.android.libraries.matrix.api.roomlist.RoomSummary
import io.element.android.libraries.matrix.api.spaces.SpaceServiceFilter
import io.element.android.libraries.matrix.test.FakeMatrixClient
import io.element.android.libraries.matrix.test.room.aLocalLatestEvent
import io.element.android.libraries.matrix.test.room.aRemoteLatestEvent
import io.element.android.libraries.matrix.test.room.aRoomInfo
import io.element.android.libraries.matrix.test.roomlist.FakeDynamicRoomList
import io.element.android.libraries.matrix.test.roomlist.FakeRoomListService
import io.element.android.libraries.matrix.test.spaces.FakeSpaceService
import io.element.android.libraries.matrix.ui.components.SpaceChatMapper
import io.element.android.libraries.previewutils.room.aSpaceRoom
import io.element.android.tests.testutils.test
import io.element.android.tests.testutils.testCoroutineDispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

class HomeSpacesPresenterTest {
    @Test
    fun `failed local sends and muted rooms respect room list display settings`() = runTest {
        val flags = FakeFeatureFlagService()
        flags.setFeatureEnabled(FeatureFlags.UnreadIndicatorCount, true)
        flags.setFeatureEnabled(ShowAllActivityInRoomListFeature, false)
        val mapper = SpaceChatMapper(FakeDateFormatter(), FakeRoomLatestEventFormatter(), flags, testCoroutineDispatchers())
        val muted = aRoomInfo(numUnreadNotifications = 2, numUnreadMessages = 3, userDefinedNotificationMode = RoomNotificationMode.MUTE)
        val room = aRoomInfo(id = RoomId("!general:example.org"), numUnreadNotifications = 4)
        val rooms = listOf(RoomSummary(muted, aLocalLatestEvent(isSending = false)), RoomSummary(room, aRemoteLatestEvent()))
        val space = aSpaceRoom()
        val chats = mapper.observe(flowOf(rooms), flowOf(mapOf(space.roomId to listOf(muted.id, room.id))))
        val first = chats.first().getValue(space.roomId)
        assertThat(first.first().failed).isTrue()
        assertThat(first.first().unreadCount).isNull()
        assertThat(first.last().unreadCount).isEqualTo(4L)
        flags.setFeatureEnabled(FeatureFlags.UnreadIndicatorCount, false)
        assertThat(chats.first().getValue(space.roomId).last().unreadCount).isEqualTo(0L)
    }

    @Test
    fun `space previews show the three newest distinct joined descendants only`() = runTest {
        val spaces = FakeSpaceService()
        val rooms = FakeDynamicRoomList()
        val ids = List(7) { RoomId("!room$it:example.org") }
        rooms.summaries.value = ids.mapIndexed { index, id ->
            val membership = if (index == 4) CurrentUserMembership.INVITED else CurrentUserMembership.JOINED
            RoomSummary(aRoomInfo(id = id, isSpace = index == 5, currentUserMembership = membership), aRemoteLatestEvent(timestamp = index.toLong()))
        }
        val parent = aSpaceRoom()
        val client = FakeMatrixClient(spaceService = spaces, roomListService = FakeRoomListService(allRooms = rooms))
        createPresenter(client).test {
            awaitItem()
            runCurrent()
            spaces.emitSpaceFilters(listOf(SpaceServiceFilter(parent, 0, ids.take(6) + ids[3])))
            val chats = awaitItem().chats.getValue(parent.roomId)
            assertThat(chats.map { it.roomId }).containsExactly(ids[3], ids[2], ids[1]).inOrder()
        }
    }

    @Test
    fun `present - initial state`() = runTest {
        val presenter = createPresenter()
        presenter.test {
            val state = awaitItem()
            assertThat(state.space).isEqualTo(CurrentSpace.Root)
            assertThat(state.spaceRooms).isEmpty()
            assertThat(state.hideInvitesAvatar).isFalse()
            assertThat(state.seenSpaceInvites).isEmpty()
        }
    }

    private fun TestScope.createPresenter(
        client: MatrixClient = FakeMatrixClient(),
        seenInvitesStore: SeenInvitesStore = InMemorySeenInvitesStore(),
    ) = HomeSpacesPresenter(
        client = client,
        seenInvitesStore = seenInvitesStore,
        chatMapper = SpaceChatMapper(FakeDateFormatter(), FakeRoomLatestEventFormatter(), FakeFeatureFlagService(), testCoroutineDispatchers()),
    )
}
