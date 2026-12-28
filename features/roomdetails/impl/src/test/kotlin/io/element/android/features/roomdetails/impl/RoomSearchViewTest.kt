/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalTestApi::class)

package io.element.android.features.roomdetails.impl

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.matrix.api.core.UniqueId
import io.element.android.libraries.matrix.api.media.MediaSource
import io.element.android.libraries.matrix.api.search.MessageSearchResult
import io.element.android.libraries.matrix.api.timeline.MatrixTimelineItem
import io.element.android.libraries.matrix.api.timeline.item.event.ImageMessageType
import io.element.android.libraries.matrix.test.AN_EVENT_ID
import io.element.android.libraries.matrix.test.A_ROOM_ID
import io.element.android.libraries.matrix.test.A_USER_ID
import io.element.android.libraries.matrix.test.search.FakeMessageSearch
import io.element.android.libraries.matrix.test.timeline.aMessageContent
import io.element.android.libraries.matrix.test.timeline.aProfileDetails
import io.element.android.libraries.matrix.test.timeline.anEventTimelineItem
import io.element.android.libraries.ui.strings.CommonStrings
import io.element.android.tests.testutils.clickOn
import io.element.android.tests.testutils.robolectric.RobolectricTest
import kotlinx.collections.immutable.persistentListOf
import org.junit.Test

class RoomSearchViewTest : RobolectricTest() {
    @Test
    fun `room search supports empty intermediate pages and links to the selected event`() = runAndroidComposeUiTest<ComponentActivity> {
        var offline = false
        val cursor = FakeMessageSearch(paginateResult = {
            if (offline) Result.failure(IllegalStateException()) else Result.success(Unit)
        })
        var selected: EventId? = null
        setContent { RoomSearchView(cursor, {}, { selected = it }) }
        val field = onNode(hasSetTextAction())
        field.performTextInput("match")
        waitForIdle()
        mainClock.advanceTimeBy(500)
        waitForIdle()
        assertThat(cursor.lastQuery).isEqualTo("match")
        clickOn(CommonStrings.action_load_more)
        waitForIdle()
        assertThat(cursor.paginateCallCount).isEqualTo(1)
        cursor.emitResults(
            persistentListOf(
                MessageSearchResult(A_ROOM_ID, AN_EVENT_ID, A_USER_ID, aProfileDetails(), aMessageContent("a match"), 1L)
            )
        )
        offline = true
        clickOn(CommonStrings.action_load_more)
        onNodeWithText("a match").assertExists()
        offline = false
        clickOn(CommonStrings.action_retry)
        waitForIdle()
        assertThat(cursor.paginateCallCount).isEqualTo(3)
        onNodeWithText("a match").performClick()
        assertThat(selected).isEqualTo(AN_EVENT_ID)
        field.performTextClearance()
        onNodeWithText("a match").assertDoesNotExist()
    }

    @Test
    fun `contact card uses only the latest eight synced media previews`() {
        val items = List(12) { index ->
            val image = ImageMessageType("$index.jpg", null, null, MediaSource("mxc://example.org/$index"), null)
            MatrixTimelineItem.Event(
                UniqueId("$index"),
                anEventTimelineItem(isRemote = index != 11, content = aMessageContent(messageType = image)),
            )
        }
        val previews = items.recentMedia()
        assertThat(previews).hasSize(8)
        assertThat(previews.first().thumbnailSource).isEqualTo(MediaSource("mxc://example.org/10"))
        assertThat(previews.last().thumbnailSource).isEqualTo(MediaSource("mxc://example.org/3"))
    }
}
