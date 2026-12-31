/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalTestApi::class)

package io.element.android.features.home.impl.spacefilters

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.AndroidComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.ui.strings.CommonStrings
import io.element.android.tests.testutils.EventsRecorder
import io.element.android.tests.testutils.robolectric.RobolectricTest
import org.junit.Test

class SpaceTabsViewTest : RobolectricTest() {
    private val tabs = aSpaceTabList(selectedIndex = 1)

    @Test
    fun `tapping a tab selects its space, and the first one all the chats`() = runAndroidComposeUiTest<ComponentActivity> {
        val events = EventsRecorder<SpaceFiltersEvent>()
        setContent { SpaceTabsView(aSelectedSpaceFiltersState(tabs = tabs, eventSink = events)) }
        onNodeWithText("Work").assertIsSelected().assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        onNodeWithText("Family").assertIsNotSelected().performClick()
        onNodeWithText(activity!!.getString(CommonStrings.screen_chat_wallpaper_category_all)).performClick()
        events.assertList(listOf(SpaceFiltersEvent.SelectTab(tabs[2].filter), SpaceFiltersEvent.SelectTab(null)))
    }

    @Test
    fun `no tab is selected when the parent of the space is unknown`() = runAndroidComposeUiTest<ComponentActivity> {
        setContent { SpaceTabsView(aSelectedSpaceFiltersState(tabs = aSpaceTabList(selectedIndex = null))) }
        onNodeWithText("Work").assertIsNotSelected()
    }

    @Test
    fun `swiping the chats goes to the next and the previous tab`() = runAndroidComposeUiTest<ComponentActivity> {
        val events = EventsRecorder<SpaceFiltersEvent>()
        setChats(events)
        onNodeWithTag(CHATS).performTouchInput { swipeLeft() }
        onNodeWithTag(CHATS).performTouchInput { swipeRight() }
        events.assertList(listOf(SpaceFiltersEvent.SelectTab(tabs[2].filter), SpaceFiltersEvent.SelectTab(null)))
    }

    @Test
    fun `scrolling, short and cancelled swipes keep the tab`() = runAndroidComposeUiTest<ComponentActivity> {
        val events = EventsRecorder<SpaceFiltersEvent>(expectEvents = false)
        var scrolled = 0
        setChats(events, onScroll = { scrolled = it })
        onNodeWithTag(CHATS).performTouchInput { swipeUp() }
        waitForIdle()
        assertThat(scrolled).isGreaterThan(0)
        onNodeWithTag(CHATS).performTouchInput { swipeLeft(startX = centerX, endX = centerX - 40.dp.toPx()) }
        onNodeWithTag(CHATS).performTouchInput {
            down(centerLeft)
            repeat(10) { moveBy(Offset(width / 20f, 0f)) }
            cancel()
        }
    }

    @Test
    fun `swipes are ignored where the tabs are hidden`() = runAndroidComposeUiTest<ComponentActivity> {
        setChats(EventsRecorder(expectEvents = false), isEnabled = false)
        onNodeWithTag(CHATS).performTouchInput { swipeLeft() }
    }

    private fun AndroidComposeUiTest<ComponentActivity>.setChats(
        events: EventsRecorder<SpaceFiltersEvent>,
        isEnabled: Boolean = true,
        onScroll: (Int) -> Unit = {},
    ) = setContent {
        val listState = rememberLazyListState()
        onScroll(listState.firstVisibleItemIndex)
        LazyColumn(
            state = listState,
            modifier = Modifier
                .testTag(CHATS)
                .swipeSpaceTabs(aSelectedSpaceFiltersState(tabs = tabs, eventSink = events), isEnabled = isEnabled, onTabChange = {})
                .fillMaxSize(),
        ) {
            items(100) { Box(Modifier.fillParentMaxHeight(0.1f)) }
        }
    }
}

private const val CHATS = "chats"
