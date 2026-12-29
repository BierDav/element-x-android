/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

package io.element.android.libraries.matrix.ui.model

import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.matrix.test.room.aRoomMember
import org.junit.Test

class InviteSenderTest {
    @Test
    fun `invitations hide suffixes from the sender and keep the empty name fallback`() {
        val sender = aRoomMember(displayName = "Sam (WA)").toInviteSender()
        assertThat(sender.displayName).isEqualTo("Sam")
        assertThat(sender.avatarData.name).isEqualTo("Sam")
        assertThat(aRoomMember(displayName = null).toInviteSender().displayName).isEmpty()
    }
}
