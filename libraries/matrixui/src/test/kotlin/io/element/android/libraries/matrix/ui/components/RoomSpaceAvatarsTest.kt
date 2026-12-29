/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

package io.element.android.libraries.matrix.ui.components

import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.room.CurrentUserMembership
import io.element.android.libraries.matrix.api.spaces.SpaceServiceFilter
import io.element.android.libraries.previewutils.room.aSpaceRoom
import org.junit.Test

class RoomSpaceAvatarsTest {
    private val chat = RoomId("!chat:example.org")
    private val parent = aSpaceRoom(
        roomId = RoomId("!outer:example.org"),
        displayName = "Outer",
        state = CurrentUserMembership.JOINED,
    )
    private val child = parent.copy(roomId = RoomId("!child:example.org"), displayName = "Child", avatarUrl = "mxc://example.org/a")

    @Test
    fun `the nearest joined space wins and changes follow membership`() {
        val outer = SpaceServiceFilter(parent, 0, listOf(chat))
        val inner = SpaceServiceFilter(child, 1, listOf(chat))
        val avatars = listOf(outer, inner).roomSpaceAvatars()
        assertThat(avatars[chat.value]?.url).isEqualTo(child.avatarUrl)
        assertThat(avatars).isEqualTo(listOf(inner, outer).roomSpaceAvatars())
        val left = inner.copy(spaceRoom = child.copy(state = CurrentUserMembership.LEFT))
        assertThat(listOf(left, outer).roomSpaceAvatars()[chat.value]?.initialLetter).isEqualTo("O")
        assertThat(listOf(left).roomSpaceAvatars()).isEmpty()
    }

    @Test
    fun `when spaces share a level prefer an image then a stable space id`() {
        val a = SpaceServiceFilter(parent, 0, listOf(chat))
        val b = SpaceServiceFilter(child, 0, listOf(chat))
        assertThat(listOf(a, b).roomSpaceAvatars()[chat.value]?.name).isEqualTo("Child")
        val c = a.copy(spaceRoom = parent.copy(avatarUrl = "mxc://example.org/b"))
        assertThat(listOf(c, b).roomSpaceAvatars()).isEqualTo(listOf(b, c).roomSpaceAvatars())
    }
}
