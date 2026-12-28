/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalTestApi::class)

package io.element.android.features.messages.impl

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import com.google.common.truth.Truth.assertThat
import io.element.android.features.messages.api.MessagesEntryPoint.ChatDestination
import io.element.android.libraries.preferences.api.store.ChatTheme
import io.element.android.libraries.ui.strings.CommonStrings
import io.element.android.tests.testutils.clickOn
import io.element.android.tests.testutils.robolectric.RobolectricTest
import org.junit.Test
import org.robolectric.annotation.Config

@Config(qualifiers = "h900dp")
class ChatMenuTest : RobolectricTest() {
    @Test
    fun `direct message actions dismiss the menu and dispatch once`() = runAndroidComposeUiTest<ComponentActivity> {
        val actions = mutableListOf<Any>()
        setContent {
            ChatMenu(
                isDm = true,
                muted = false,
                theme = ChatTheme.Default,
                refresh = {},
                onToggleMute = { actions.add(it) },
                onTheme = { actions.add(it) },
                onDetails = { actions.add("contact") },
                onDestination = { actions.add(it) },
                onPinned = { actions.add("pinned") },
            )
        }
        fun openMenu() {
            onNodeWithContentDescription(activity!!.getString(CommonStrings.action_open_context_menu)).performClick()
        }
        openMenu()
        clickOn(R.string.screen_room_menu_contact)
        onNodeWithText(activity!!.getString(CommonStrings.action_search)).assertDoesNotExist()
        openMenu()
        clickOn(CommonStrings.action_search)
        openMenu()
        clickOn(R.string.screen_room_menu_media)
        openMenu()
        clickOn(R.string.screen_room_menu_mute)
        openMenu()
        clickOn(R.string.screen_room_menu_more)
        clickOn(R.string.screen_pinned_timeline_screen_title_empty)
        openMenu()
        clickOn(R.string.screen_room_menu_chat_theme)
        clickOn(R.string.screen_room_theme_sky)
        openMenu()
        clickOn(R.string.screen_room_menu_new_group)
        assertThat(actions).containsExactly(
            "contact",
            ChatDestination.Search,
            ChatDestination.Media,
            true,
            "pinned",
            ChatTheme.Sky,
            ChatDestination.NewGroup,
        ).inOrder()
    }
}
