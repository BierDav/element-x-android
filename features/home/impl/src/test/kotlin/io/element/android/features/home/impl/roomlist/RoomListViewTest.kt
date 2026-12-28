/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2024, 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalTestApi::class)

package io.element.android.features.home.impl.roomlist

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.AndroidComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import io.element.android.features.home.impl.HomeEvent
import io.element.android.features.home.impl.HomeNavigationBarItem
import io.element.android.features.home.impl.HomeView
import io.element.android.features.home.impl.R
import io.element.android.features.home.impl.aHomeState
import io.element.android.features.home.impl.components.RoomListMenuAction
import io.element.android.features.home.impl.model.RoomListRoomSummary
import io.element.android.features.home.impl.model.RoomSummaryDisplayType
import io.element.android.features.home.impl.model.aRoomListRoomSummary
import io.element.android.features.home.impl.search.GlobalSearchEvent
import io.element.android.features.home.impl.search.aGlobalSearchState
import io.element.android.features.home.impl.search.aRoomListSearchState
import io.element.android.features.home.impl.spaces.HomeSpacesState
import io.element.android.features.home.impl.spaces.aHomeSpacesState
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.previewutils.room.aSpaceRoom
import io.element.android.libraries.ui.strings.CommonStrings
import io.element.android.tests.testutils.EnsureNeverCalled
import io.element.android.tests.testutils.EnsureNeverCalledWithParam
import io.element.android.tests.testutils.EventsRecorder
import io.element.android.tests.testutils.clickOn
import io.element.android.tests.testutils.ensureCalledOnce
import io.element.android.tests.testutils.ensureCalledOnceWithParam
import io.element.android.tests.testutils.robolectric.RobolectricTest
import io.element.android.tests.testutils.setSafeContent
import kotlinx.collections.immutable.toImmutableList
import org.junit.Test
import org.robolectric.annotation.Config

class RoomListViewTest : RobolectricTest() {
    @Test
    fun `only the Chats list is a conversation back target for activity motion`() {
        val home = aHomeState()
        assertThat(home.isChatListVisible).isTrue()
        assertThat(home.copy(currentHomeNavigationBarItem = HomeNavigationBarItem.Spaces).isChatListVisible).isFalse()
        assertThat(home.copy(roomListState = home.roomListState.copy(isViewingArchived = true)).isChatListVisible).isFalse()
        val global = aRoomListState(globalSearchState = aGlobalSearchState(isSearchActive = true))
        val local = aRoomListState(
            globalSearchState = aGlobalSearchState(isEnabled = false),
            searchState = aRoomListSearchState(isSearchActive = true),
        )
        assertThat(home.copy(roomListState = global).isChatListVisible).isFalse()
        assertThat(home.copy(roomListState = local).isChatListVisible).isFalse()
    }

    @Test
    fun `only switching tabs produces a haptic tick`() = runAndroidComposeUiTest {
        val ticks = mutableListOf<HapticFeedbackType>()
        val feedback = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                ticks.add(hapticFeedbackType)
            }
        }
        setRoomListView(aRoomListState(), haptics = feedback)
        onAllNodesWithText(activity!!.getString(R.string.screen_home_tab_chats)).onLast().performClick()
        assertThat(ticks).isEmpty()
        clickOn(R.string.screen_home_tab_spaces)
        assertThat(ticks).containsExactly(HapticFeedbackType.SegmentTick)
    }

    @Test
    fun `search stays pinned below the title when scrolling chats`() = runAndroidComposeUiTest {
        val rooms = List(40) { aRoomListRoomSummary(id = "!room$it:example.org", name = "Room $it") }
        setRoomListView(aRoomListState(contentState = aRoomsContentState(summaries = rooms.toImmutableList())))
        val search = onNodeWithText(activity!!.getString(CommonStrings.action_search))
        val top = search.getUnclippedBoundsInRoot().top
        onNode(hasScrollToIndexAction() and hasAnyDescendant(hasText("Room 1"))).performTouchInput { swipeUp() }
        onNodeWithText("Room 1").assertDoesNotExist()
        search.assertIsDisplayed()
        assertThat(search.getUnclippedBoundsInRoot().top).isEqualTo(top)
    }

    @Test
    fun `a short first drag scrolls spaces even when chat filters are hidden`() = runAndroidComposeUiTest<ComponentActivity> {
        val spaces = List(20) { aSpaceRoom(roomId = RoomId("!space$it:example.org"), displayName = "Space $it") }
        setRoomListView(aRoomListState(), tab = HomeNavigationBarItem.Spaces, spaces = aHomeSpacesState(spaceRooms = spaces))
        val row = onNodeWithText("Space 1")
        val top = row.getUnclippedBoundsInRoot().top
        onNode(hasScrollToIndexAction() and hasAnyDescendant(hasText("Space 1"))).performTouchInput {
            swipeUp(startY = centerY, endY = centerY - 36.dp.toPx(), durationMillis = 600)
        }
        assertThat(row.getUnclippedBoundsInRoot().top).isLessThan(top)
    }

    @Test
    fun `the archive retains its own header and hides the main chat shortcuts`() = runAndroidComposeUiTest<ComponentActivity> {
        setRoomListView(aRoomListState().copy(isViewingArchived = true))
        val context = checkNotNull(activity)
        onNodeWithText(context.getString(CommonStrings.common_archived)).assertIsDisplayed()
        onNodeWithText(context.getString(CommonStrings.action_search)).assertDoesNotExist()
        onNodeWithContentDescription(context.getString(CommonStrings.action_start_chat)).assertDoesNotExist()
    }

    @Test
    fun `the chat shortcuts stay off the spaces tab`() = runAndroidComposeUiTest<ComponentActivity> {
        setRoomListView(aRoomListState(), tab = HomeNavigationBarItem.Spaces)
        val context = checkNotNull(activity)
        onNodeWithText(context.getString(CommonStrings.action_search)).assertDoesNotExist()
        onNodeWithContentDescription(context.getString(CommonStrings.action_start_chat)).assertDoesNotExist()
    }

    @Test
    fun `the search bar opens global search when enabled`() = runAndroidComposeUiTest {
        val events = EventsRecorder<GlobalSearchEvent>()
        setRoomListView(aRoomListState(globalSearchState = aGlobalSearchState(eventSink = events)))
        clickOn(CommonStrings.action_search)
        events.assertSingle(GlobalSearchEvent.ToggleSearchVisibility)
    }

    @Test
    fun `the search bar falls back to room search`() = runAndroidComposeUiTest {
        val events = EventsRecorder<RoomListEvent>()
        setRoomListView(aRoomListState(globalSearchState = aGlobalSearchState(isEnabled = false), eventSink = events))
        events.clear()
        clickOn(CommonStrings.action_search)
        events.assertSingle(RoomListEvent.ToggleSearchResults)
    }

    @Test
    fun `the floating button starts a chat`() = runAndroidComposeUiTest {
        ensureCalledOnce { callback ->
            setRoomListView(aRoomListState(), onCreateRoomClick = callback)
            onNodeWithContentDescription(activity!!.getString(CommonStrings.action_start_chat)).performClick()
        }
    }

    @Config(qualifiers = "h1024dp")
    @Test
    fun `displaying the view automatically sends a couple of UpdateVisibleRangeEvents`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<RoomListEvent>()
        setRoomListView(
            state = aRoomListState(
                contentState = aRoomsContentState(securityBannerState = SecurityBannerState.RecoveryKeyConfirmation),
                eventSink = eventsRecorder,
            )
        )

        // The banner is not included in the range, only the rooms are
        eventsRecorder.assertList(
            listOf(
                RoomListEvent.UpdateVisibleRange(0..4),
            )
        )
    }

    @Test
    fun `clicking on close recovery key banner emits the expected Event`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<RoomListEvent>()
        setRoomListView(
            state = aRoomListState(
                contentState = aRoomsContentState(securityBannerState = SecurityBannerState.RecoveryKeyConfirmation),
                // Ignore the visible range updates, which are also emitted when the banner is shrinking
                eventSink = { event ->
                    if (event !is RoomListEvent.UpdateVisibleRange) {
                        eventsRecorder(event)
                    }
                },
            )
        )

        val close = activity!!.getString(CommonStrings.action_close)
        onNodeWithContentDescription(close).performClick()
        eventsRecorder.assertSingle(RoomListEvent.DismissBanner)
    }

    @Test
    fun `clicking on close setup key banner emits the expected Event`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<RoomListEvent>()
        setRoomListView(
            state = aRoomListState(
                contentState = aRoomsContentState(securityBannerState = SecurityBannerState.SetUpRecovery),
                // Ignore the visible range updates, which are also emitted when the banner is shrinking
                eventSink = { event ->
                    if (event !is RoomListEvent.UpdateVisibleRange) {
                        eventsRecorder(event)
                    }
                },
            )
        )

        val close = activity!!.getString(CommonStrings.action_close)
        onNodeWithContentDescription(close).performClick()
        eventsRecorder.assertSingle(RoomListEvent.DismissBanner)
    }

    @Test
    fun `clicking on close swipe avatar banner emits the expected Event`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<RoomListEvent>()
        setRoomListView(
            state = aRoomListState(
                contentState = aRoomsContentState(showSwipeAvatarBanner = true),
                // Ignore the visible range updates, which are also emitted when the banner is shrinking
                eventSink = { event ->
                    if (event !is RoomListEvent.UpdateVisibleRange) {
                        eventsRecorder(event)
                    }
                },
            )
        )

        eventsRecorder.assertEmpty()
        val close = activity!!.getString(CommonStrings.action_close)
        onNodeWithContentDescription(close).performClick()
        eventsRecorder.assertSingle(RoomListEvent.DismissSwipeAvatarBanner)
    }

    @Test
    fun `clicking on continue recovery key banner invokes the expected callback`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<RoomListEvent>()
        ensureCalledOnce { callback ->
            setRoomListView(
                state = aRoomListState(
                    contentState = aRoomsContentState(securityBannerState = SecurityBannerState.RecoveryKeyConfirmation),
                    eventSink = eventsRecorder,
                ),
                onConfirmRecoveryKeyClick = callback,
            )

            // Remove automatic initial events
            eventsRecorder.clear()

            clickOn(CommonStrings.action_continue)

            eventsRecorder.assertEmpty()
        }
    }

    @Test
    fun `clicking on continue setup key banner invokes the expected callback`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<RoomListEvent>()
        ensureCalledOnce { callback ->
            setRoomListView(
                state = aRoomListState(
                    contentState = aRoomsContentState(securityBannerState = SecurityBannerState.SetUpRecovery),
                    eventSink = eventsRecorder,
                ),
                onSetUpRecoveryClick = callback,
            )
            // Remove automatic initial events
            eventsRecorder.clear()
            clickOn(R.string.banner_set_up_recovery_submit)
            eventsRecorder.assertEmpty()
        }
    }

    @Test
    fun `clicking on start chat when the session has no room invokes the expected callback`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<RoomListEvent>(expectEvents = false)
        ensureCalledOnce { callback ->
            setRoomListView(
                state = aRoomListState(
                    eventSink = eventsRecorder,
                    contentState = anEmptyContentState(),
                ),
                onCreateRoomClick = callback,
            )
            clickOn(CommonStrings.action_start_chat)
        }
    }

    @Test
    fun `clicking on a room invokes the expected callback`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<RoomListEvent>()
        val state = aRoomListState(
            eventSink = eventsRecorder,
        )
        val room0 = state.contentAsRooms().summaries.first {
            it.displayType == RoomSummaryDisplayType.ROOM
        }
        ensureCalledOnceWithParam(room0.roomId) { callback ->
            setRoomListView(
                state = state,
                onRoomClick = callback,
            )

            // Remove automatic initial events
            eventsRecorder.clear()

            onNodeWithText(room0.latestEvent.content().toString()).performClick()
        }

        eventsRecorder.assertEmpty()
    }

    @Test
    fun `clicking on a room twice invokes the expected callback only once`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<RoomListEvent>()
        val state = aRoomListState(
            eventSink = eventsRecorder,
        )
        val room0 = state.contentAsRooms().summaries.first {
            it.displayType == RoomSummaryDisplayType.ROOM
        }
        ensureCalledOnceWithParam(room0.roomId) { callback ->
            setRoomListView(
                state = state,
                onRoomClick = callback,
            )
            // Remove automatic initial events
            eventsRecorder.clear()
            onNodeWithText(room0.latestEvent.content().toString())
                .performClick()
                .performClick()
        }
        eventsRecorder.assertEmpty()
    }

    @Test
    fun `long clicking on a room emits the expected Event`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<RoomListEvent>()
        val state = aRoomListState(
            eventSink = eventsRecorder,
        )
        val room0 = state.contentAsRooms().summaries.first {
            it.displayType == RoomSummaryDisplayType.ROOM
        }
        setRoomListView(
            state = state,
        )
        // Remove automatic initial events
        eventsRecorder.clear()

        onNodeWithText(room0.latestEvent.content().toString()).performTouchInput { longClick() }
        eventsRecorder.assertSingle(RoomListEvent.ShowContextMenu(room0))
    }

    @Test
    fun `clicking on a room setting invokes the expected callback and emits expected Event`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<RoomListEvent>()
        val state = aRoomListState(
            contextMenu = aContextMenuShown(),
            eventSink = eventsRecorder,
        )
        val room0 = (state.contextMenu as RoomListState.ContextMenu.Shown).roomId
        ensureCalledOnceWithParam(room0) { callback ->
            setRoomListView(
                state = state,
                onRoomSettingsClick = callback,
            )

            // Remove automatic initial events
            eventsRecorder.clear()

            clickOn(CommonStrings.common_settings)
        }

        eventsRecorder.assertSingle(RoomListEvent.HideContextMenu)
    }

    @Test
    fun `clicking on accept and decline invite emits the expected Events`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<RoomListEvent>()
        val state = aRoomListState(
            eventSink = eventsRecorder,
        )
        val invitedRoom = state.contentAsRooms().summaries.first {
            it.displayType == RoomSummaryDisplayType.INVITE
        }
        setRoomListView(state = state)

        // Remove automatic initial events
        eventsRecorder.clear()

        clickOn(CommonStrings.action_accept)
        clickOn(CommonStrings.action_decline)
        eventsRecorder.assertList(
            listOf(
                RoomListEvent.AcceptInvite(invitedRoom),
                RoomListEvent.ShowDeclineInviteMenu(invitedRoom),
            )
        )
    }

    @Test
    fun `clicking on add account in the multi-account announcement emits the expected Event and invokes the callback`() = runAndroidComposeUiTest {
        val eventsRecorder = EventsRecorder<HomeEvent>()
        ensureCalledOnce { callback ->
            setRoomListView(
                state = aRoomListState(),
                showMultiAccountAnnouncement = true,
                homeEventSink = eventsRecorder,
                onAddAccountClick = callback,
            )
            clickOn(R.string.screen_multi_account_announcement_action)
            // Wait for the bottom sheet to be hidden
            waitForIdle()
        }
        eventsRecorder.assertSingle(HomeEvent.DismissMultiAccountAnnouncement)
    }
}

private fun AndroidComposeUiTest<ComponentActivity>.setRoomListView(
    state: RoomListState,
    tab: HomeNavigationBarItem = HomeNavigationBarItem.Chats,
    haptics: HapticFeedback? = null,
    spaces: HomeSpacesState = aHomeSpacesState(),
    onRoomClick: (RoomId) -> Unit = EnsureNeverCalledWithParam(),
    onSettingsClick: () -> Unit = EnsureNeverCalled(),
    onSetUpRecoveryClick: () -> Unit = EnsureNeverCalled(),
    onConfirmRecoveryKeyClick: () -> Unit = EnsureNeverCalled(),
    onCreateRoomClick: () -> Unit = EnsureNeverCalled(),
    onCreateSpaceClick: () -> Unit = EnsureNeverCalled(),
    onRoomSettingsClick: (RoomId) -> Unit = EnsureNeverCalledWithParam(),
    onMenuActionClick: (RoomListMenuAction) -> Unit = EnsureNeverCalledWithParam(),
    onReportRoomClick: (RoomId) -> Unit = EnsureNeverCalledWithParam(),
    onDeclineInviteAndBlockUser: (RoomListRoomSummary) -> Unit = EnsureNeverCalledWithParam(),
    onAddAccountClick: () -> Unit = EnsureNeverCalled(),
    showMultiAccountAnnouncement: Boolean = false,
    homeEventSink: (HomeEvent) -> Unit = {},
) {
    setSafeContent {
        CompositionLocalProvider(LocalHapticFeedback provides (haptics ?: LocalHapticFeedback.current)) {
            HomeView(
                homeState = aHomeState(
                    currentHomeNavigationBarItem = tab,
                    homeSpacesState = spaces,
                    roomListState = state,
                    showMultiAccountAnnouncement = showMultiAccountAnnouncement,
                    eventSink = homeEventSink,
                ),
                onRoomClick = { roomId, _ -> onRoomClick(roomId) },
                onSettingsClick = onSettingsClick,
                onAddAccountClick = onAddAccountClick,
                onSwitchToAccount = EnsureNeverCalledWithParam(),
                onSetUpRecoveryClick = onSetUpRecoveryClick,
                onConfirmRecoveryKeyClick = onConfirmRecoveryKeyClick,
                onStartChatClick = onCreateRoomClick,
                onCreateSpaceClick = onCreateSpaceClick,
                onRoomSettingsClick = onRoomSettingsClick,
                onMenuActionClick = onMenuActionClick,
                onDeclineInviteAndBlockUser = onDeclineInviteAndBlockUser,
                onReportRoomClick = onReportRoomClick,
                acceptDeclineInviteView = {},
                leaveRoomView = {},
            )
        }
    }
}
