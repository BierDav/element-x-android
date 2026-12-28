/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.preferences.impl.store

import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.SessionId
import io.element.android.libraries.preferences.api.store.ChatTheme
import io.element.android.tests.testutils.robolectric.RobolectricTest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class DefaultSessionPreferencesStoreTest : RobolectricTest() {
    @Test
    fun `themes are scoped to a room and can be reset`() = runTest {
        val store = DefaultSessionPreferencesStore(ApplicationProvider.getApplicationContext(), SessionId("@user:example.org"), backgroundScope)
        val room = RoomId("!one:example.org")
        store.setChatTheme(room, ChatTheme.Mint)
        assertThat(store.chatTheme(room).first()).isEqualTo(ChatTheme.Mint)
        assertThat(store.chatTheme(RoomId("!two:example.org")).first()).isEqualTo(ChatTheme.Default)
        store.setChatTheme(room, ChatTheme.Default)
        assertThat(store.chatTheme(room).first()).isEqualTo(ChatTheme.Default)
    }
}
