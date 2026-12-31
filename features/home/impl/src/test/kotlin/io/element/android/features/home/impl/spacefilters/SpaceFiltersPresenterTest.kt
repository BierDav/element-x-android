/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.spacefilters

import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.room.RoomNotificationMode
import io.element.android.libraries.matrix.test.A_ROOM_ID
import io.element.android.libraries.matrix.test.A_ROOM_ID_2
import io.element.android.libraries.matrix.test.A_ROOM_ID_3
import io.element.android.libraries.matrix.test.FakeMatrixClient
import io.element.android.libraries.matrix.test.room.aRoomInfo
import io.element.android.libraries.matrix.test.room.aRoomSummary
import io.element.android.libraries.matrix.test.roomlist.FakeDynamicRoomList
import io.element.android.libraries.matrix.test.roomlist.FakeRoomListService
import io.element.android.libraries.matrix.test.spaces.FakeSpaceService
import io.element.android.tests.testutils.awaitLastSequentialItem
import io.element.android.tests.testutils.test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SpaceFiltersPresenterTest {
    @Test
    fun `present - when available filters is empty returns Disabled state`() = runTest {
        val presenter = createSpaceFiltersPresenter()
        presenter.test {
            val state = awaitLastSequentialItem()
            assertThat(state).isEqualTo(SpaceFiltersState.Disabled)
        }
    }

    @Test
    fun `present - when filters exist returns Unselected state`() = runTest {
        val spaceFilter = aSpaceServiceFilter(displayName = "Test Space")
        val spaceService = FakeSpaceService()
        val matrixClient = FakeMatrixClient(spaceService = spaceService)

        val presenter = createSpaceFiltersPresenter(
            matrixClient = matrixClient,
        )
        presenter.test {
            // Emit filters
            spaceService.emitSpaceFilters(listOf(spaceFilter))

            val state = awaitLastSequentialItem()
            assertThat(state).isInstanceOf(SpaceFiltersState.Unselected::class.java)
        }
    }

    @Test
    fun `present - ShowFilters event transitions from Unselected to Selecting`() = runTest {
        val spaceFilter = aSpaceServiceFilter(displayName = "Test Space")
        val spaceService = FakeSpaceService()
        val matrixClient = FakeMatrixClient(spaceService = spaceService)

        val presenter = createSpaceFiltersPresenter(
            matrixClient = matrixClient,
        )
        presenter.test {
            // Emit filters first
            spaceService.emitSpaceFilters(listOf(spaceFilter))

            val unselectedState = awaitLastSequentialItem() as SpaceFiltersState.Unselected
            unselectedState.eventSink(SpaceFiltersEvent.Unselected.ShowFilters)

            val selectingState = awaitLastSequentialItem()
            assertThat(selectingState).isInstanceOf(SpaceFiltersState.Selecting::class.java)
        }
    }

    @Test
    fun `present - Cancel event in Selecting state transitions back to Unselected`() = runTest {
        val spaceFilter = aSpaceServiceFilter(displayName = "Test Space")
        val spaceService = FakeSpaceService()
        val matrixClient = FakeMatrixClient(spaceService = spaceService)

        val presenter = createSpaceFiltersPresenter(
            matrixClient = matrixClient,
        )
        presenter.test {
            // Emit filters first
            spaceService.emitSpaceFilters(listOf(spaceFilter))

            // Start in Unselected
            val unselectedState = awaitLastSequentialItem() as SpaceFiltersState.Unselected
            unselectedState.eventSink(SpaceFiltersEvent.Unselected.ShowFilters)

            // Now in Selecting
            val selectingState = awaitLastSequentialItem() as SpaceFiltersState.Selecting
            selectingState.eventSink(SpaceFiltersEvent.Selecting.Cancel)

            // Back to Unselected
            val finalState = awaitLastSequentialItem()
            assertThat(finalState).isInstanceOf(SpaceFiltersState.Unselected::class.java)
        }
    }

    @Test
    fun `present - SelectFilter event in Selecting state transitions to Selected`() = runTest {
        val spaceFilter = aSpaceServiceFilter(displayName = "Test Space")
        val spaceService = FakeSpaceService()
        val matrixClient = FakeMatrixClient(spaceService = spaceService)

        val presenter = createSpaceFiltersPresenter(
            matrixClient = matrixClient,
        )
        presenter.test {
            // Emit filters first
            spaceService.emitSpaceFilters(listOf(spaceFilter))

            // Start in Unselected
            val unselectedState = awaitLastSequentialItem() as SpaceFiltersState.Unselected
            unselectedState.eventSink(SpaceFiltersEvent.Unselected.ShowFilters)

            // Now in Selecting
            val selectingState = awaitLastSequentialItem() as SpaceFiltersState.Selecting
            selectingState.eventSink(SpaceFiltersEvent.Selecting.SelectFilter(spaceFilter))

            // Now in Selected
            val selectedState = awaitLastSequentialItem() as SpaceFiltersState.Selected
            assertThat(selectedState.selectedFilter).isEqualTo(spaceFilter)
        }
    }

    @Test
    fun `present - ClearSelection event in Selected state transitions back to Unselected`() = runTest {
        val spaceFilter = aSpaceServiceFilter(displayName = "Test Space")
        val spaceService = FakeSpaceService()
        val matrixClient = FakeMatrixClient(spaceService = spaceService)

        val presenter = createSpaceFiltersPresenter(
            matrixClient = matrixClient,
        )
        presenter.test {
            // Emit filters first
            spaceService.emitSpaceFilters(listOf(spaceFilter))

            // Start in Unselected
            val unselectedState = awaitLastSequentialItem() as SpaceFiltersState.Unselected
            unselectedState.eventSink(SpaceFiltersEvent.Unselected.ShowFilters)

            // Now in Selecting
            val selectingState = awaitLastSequentialItem() as SpaceFiltersState.Selecting
            selectingState.eventSink(SpaceFiltersEvent.Selecting.SelectFilter(spaceFilter))

            // Now in Selected
            val selectedState = awaitLastSequentialItem() as SpaceFiltersState.Selected
            selectedState.eventSink(SpaceFiltersEvent.Selected.ClearSelection)

            // Back to Unselected
            val finalState = awaitLastSequentialItem()
            assertThat(finalState).isInstanceOf(SpaceFiltersState.Unselected::class.java)
        }
    }

    @Test
    fun `present - ShowFilters event in Selected state keeps the tab until another space is picked`() = runTest {
        val spaceFilter = aSpaceServiceFilter(displayName = "Test Space")
        val spaceService = FakeSpaceService()
        createSpaceFiltersPresenter(matrixClient = FakeMatrixClient(spaceService = spaceService)).test {
            spaceService.emitSpaceFilters(listOf(spaceFilter))
            val unselectedState = awaitLastSequentialItem() as SpaceFiltersState.Unselected
            unselectedState.eventSink(SpaceFiltersEvent.SelectTab(spaceFilter))
            val selectedState = awaitLastSequentialItem() as SpaceFiltersState.Selected
            selectedState.eventSink(SpaceFiltersEvent.Unselected.ShowFilters)
            val selectingState = awaitLastSequentialItem() as SpaceFiltersState.Selecting
            assertThat(selectingState.selectedFilter()).isEqualTo(spaceFilter)
            assertThat(selectingState.tabs.single { it.isSelected }.filter).isEqualTo(spaceFilter)
            selectingState.eventSink(SpaceFiltersEvent.Selecting.Cancel)
            assertThat(awaitLastSequentialItem().selectedFilter()).isEqualTo(spaceFilter)
        }
    }

    @Test
    fun `present - available filters are passed from SpaceService`() = runTest {
        val spaceFilter1 = aSpaceServiceFilter(displayName = "Work", roomId = RoomId("!work:example.com"))
        val spaceFilter2 = aSpaceServiceFilter(displayName = "Personal", roomId = RoomId("!personal:example.com"))
        val spaceFilters = listOf(spaceFilter1, spaceFilter2)

        val spaceService = FakeSpaceService()
        val matrixClient = FakeMatrixClient(spaceService = spaceService)

        val presenter = createSpaceFiltersPresenter(
            matrixClient = matrixClient,
        )
        presenter.test {
            // Emit space filters
            spaceService.emitSpaceFilters(spaceFilters)

            // Start in Unselected
            val unselectedState = awaitLastSequentialItem() as SpaceFiltersState.Unselected
            unselectedState.eventSink(SpaceFiltersEvent.Unselected.ShowFilters)

            // Now in Selecting with available filters
            val selectingState = awaitLastSequentialItem() as SpaceFiltersState.Selecting
            assertThat(selectingState.availableFilters).containsExactly(spaceFilter1, spaceFilter2).inOrder()
        }
    }

    @Test
    fun `present - selected filter is cleared when space is removed from available filters`() = runTest {
        val spaceFilter = aSpaceServiceFilter(displayName = "Work", roomId = RoomId("!work:example.com"))
        val otherSpaceFilter = aSpaceServiceFilter(displayName = "Personal", roomId = RoomId("!personal:example.com"))

        val spaceService = FakeSpaceService()
        val matrixClient = FakeMatrixClient(spaceService = spaceService)

        val presenter = createSpaceFiltersPresenter(
            matrixClient = matrixClient,
        )
        presenter.test {
            // Emit filters first
            spaceService.emitSpaceFilters(listOf(spaceFilter, otherSpaceFilter))

            // Go to Selecting
            val unselectedState = awaitLastSequentialItem() as SpaceFiltersState.Unselected
            unselectedState.eventSink(SpaceFiltersEvent.Unselected.ShowFilters)

            // Select the filter
            val selectingState = awaitLastSequentialItem() as SpaceFiltersState.Selecting
            selectingState.eventSink(SpaceFiltersEvent.Selecting.SelectFilter(spaceFilter))

            // Verify in Selected state
            val selectedState = awaitLastSequentialItem() as SpaceFiltersState.Selected
            assertThat(selectedState.selectedFilter).isEqualTo(spaceFilter)

            // Remove the selected space from available filters (but keep other spaces)
            spaceService.emitSpaceFilters(listOf(otherSpaceFilter))

            // Should auto-transition to Unselected
            val finalState = awaitLastSequentialItem()
            assertThat(finalState).isInstanceOf(SpaceFiltersState.Unselected::class.java)
        }
    }

    @Test
    fun `present - selected filter stays in sync when available filters update`() = runTest {
        val originalFilter = aSpaceServiceFilter(
            displayName = "Work",
            roomId = RoomId("!work:example.com"),
            descendants = listOf(RoomId("!room1:example.com"))
        )
        val updatedFilter = aSpaceServiceFilter(
            displayName = "Work",
            roomId = RoomId("!work:example.com"),
            descendants = listOf(RoomId("!room1:example.com"), RoomId("!room2:example.com"))
        )

        val spaceService = FakeSpaceService()
        val matrixClient = FakeMatrixClient(spaceService = spaceService)

        val presenter = createSpaceFiltersPresenter(
            matrixClient = matrixClient,
        )
        presenter.test {
            // Emit initial space filters
            spaceService.emitSpaceFilters(listOf(originalFilter))

            // Start in Unselected
            val unselectedState = awaitLastSequentialItem() as SpaceFiltersState.Unselected
            unselectedState.eventSink(SpaceFiltersEvent.Unselected.ShowFilters)

            // Now in Selecting
            val selectingState = awaitLastSequentialItem() as SpaceFiltersState.Selecting
            selectingState.eventSink(SpaceFiltersEvent.Selecting.SelectFilter(originalFilter))

            // Now in Selected
            val selectedState = awaitLastSequentialItem() as SpaceFiltersState.Selected
            assertThat(selectedState.selectedFilter.descendants).hasSize(1)

            // Emit updated space filters
            spaceService.emitSpaceFilters(listOf(updatedFilter))

            // Selected filter should be updated
            val updatedSelectedState = awaitLastSequentialItem() as SpaceFiltersState.Selected
            assertThat(updatedSelectedState.selectedFilter.descendants).hasSize(2)
        }
    }

    @Test
    fun `present - only top level spaces become tabs, with the number of their unread chats`() = runTest {
        val nested = aSpaceServiceFilter(displayName = "Nested", roomId = RoomId("!nested:example.com"), level = 1)
        val work = aSpaceServiceFilter(
            displayName = "Work",
            roomId = RoomId("!work:example.com"),
            // The SDK can repeat a room
            descendants = listOf(A_ROOM_ID, A_ROOM_ID, A_ROOM_ID_2, nested.spaceRoom.roomId),
        )
        val family = aSpaceServiceFilter(displayName = "Family", roomId = RoomId("!family:example.com"), descendants = listOf(A_ROOM_ID_3))
        val spaceService = FakeSpaceService()
        val rooms = listOf(
            aRoomSummary(aRoomInfo(id = A_ROOM_ID, numUnreadNotifications = 4)),
            aRoomSummary(aRoomInfo(id = A_ROOM_ID_2)),
            aRoomSummary(aRoomInfo(id = A_ROOM_ID_3, numUnreadNotifications = 2, userDefinedNotificationMode = RoomNotificationMode.MUTE)),
            aRoomSummary(aRoomInfo(id = RoomId("!other:example.com"), isMarkedUnread = true)),
            aRoomSummary(aRoomInfo(id = RoomId("!archived:example.com"), numUnreadNotifications = 1, isLowPriority = true)),
        )
        val roomListService = FakeRoomListService(allRooms = FakeDynamicRoomList(summaries = MutableStateFlow(rooms)))
        createSpaceFiltersPresenter(FakeMatrixClient(spaceService = spaceService, roomListService = roomListService)).test {
            spaceService.emitSpaceFilters(listOf(work, nested, family))
            assertThat(awaitLastSequentialItem().tabs).containsExactly(
                SpaceTab(filter = null, isSelected = true, unreadCount = 2),
                SpaceTab(filter = work, isSelected = false, unreadCount = 1),
                SpaceTab(filter = family, isSelected = false, unreadCount = 0),
            ).inOrder()
        }
    }

    @Test
    fun `present - tabs select a space, another one and all the chats again`() = runTest {
        val work = aSpaceServiceFilter(displayName = "Work", roomId = RoomId("!work:example.com"))
        val family = aSpaceServiceFilter(displayName = "Family", roomId = RoomId("!family:example.com"))
        val spaceService = FakeSpaceService()
        createSpaceFiltersPresenter(FakeMatrixClient(spaceService = spaceService)).test {
            spaceService.emitSpaceFilters(listOf(work, family))
            val unselected = awaitLastSequentialItem()
            unselected.selectTab(unselected.tabs[1])
            val workState = awaitLastSequentialItem()
            assertThat(workState.selectedFilter()).isEqualTo(work)
            assertThat(workState.tabs.map { it.isSelected }).containsExactly(false, true, false).inOrder()
            workState.selectTab(workState.tabs[2])
            val familyState = awaitLastSequentialItem()
            assertThat(familyState.selectedFilter()).isEqualTo(family)
            assertThat(familyState.tabs.map { it.isSelected }).containsExactly(false, false, true).inOrder()
            familyState.selectTab(familyState.tabs[0])
            val finalState = awaitLastSequentialItem()
            assertThat(finalState).isInstanceOf(SpaceFiltersState.Unselected::class.java)
            assertThat(finalState.tabs.map { it.isSelected }).containsExactly(true, false, false).inOrder()
        }
    }

    @Test
    fun `present - when the space of the second selected tab disappears all the chats are selected`() = runTest {
        val work = aSpaceServiceFilter(displayName = "Work", roomId = RoomId("!work:example.com"))
        val family = aSpaceServiceFilter(displayName = "Family", roomId = RoomId("!family:example.com"))
        val spaceService = FakeSpaceService()
        createSpaceFiltersPresenter(FakeMatrixClient(spaceService = spaceService)).test {
            spaceService.emitSpaceFilters(listOf(work, family))
            awaitLastSequentialItem().let { it.selectTab(it.tabs[1]) }
            awaitLastSequentialItem().let { it.selectTab(it.tabs[2]) }
            assertThat(awaitLastSequentialItem().selectedFilter()).isEqualTo(family)
            spaceService.emitSpaceFilters(listOf(work))
            val finalState = awaitLastSequentialItem()
            assertThat(finalState).isInstanceOf(SpaceFiltersState.Unselected::class.java)
            assertThat(finalState.tabs.map { it.filter to it.isSelected }).containsExactly(null to true, work to false).inOrder()
        }
    }

    @Test
    fun `present - a nested space highlights the tab of its parent, if that is known`() = runTest {
        val nested = aSpaceServiceFilter(displayName = "Nested", roomId = RoomId("!nested:example.com"), level = 1)
        val orphan = aSpaceServiceFilter(displayName = "Orphan", roomId = RoomId("!orphan:example.com"), level = 1)
        val work = aSpaceServiceFilter(displayName = "Work", roomId = RoomId("!work:example.com"), descendants = listOf(nested.spaceRoom.roomId))
        val spaceService = FakeSpaceService()
        createSpaceFiltersPresenter(FakeMatrixClient(spaceService = spaceService)).test {
            spaceService.emitSpaceFilters(listOf(work, nested, orphan))
            for ((filter, isParentSelected) in listOf(nested to true, orphan to false)) {
                (awaitLastSequentialItem() as SpaceFiltersState.Unselected).eventSink(SpaceFiltersEvent.Unselected.ShowFilters)
                (awaitLastSequentialItem() as SpaceFiltersState.Selecting).eventSink(SpaceFiltersEvent.Selecting.SelectFilter(filter))
                val state = awaitLastSequentialItem() as SpaceFiltersState.Selected
                assertThat(state.selectedFilter).isEqualTo(filter)
                assertThat(state.tabs.map { it.isSelected }).containsExactly(false, isParentSelected).inOrder()
                state.eventSink(SpaceFiltersEvent.Selected.ClearSelection)
            }
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun createSpaceFiltersPresenter(
        matrixClient: FakeMatrixClient = FakeMatrixClient(),
    ): SpaceFiltersPresenter {
        return SpaceFiltersPresenter(
            matrixClient = matrixClient,
        )
    }
}
