/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.chatappearance

import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.preferences.api.store.ChatAppearance
import io.element.android.libraries.preferences.api.store.ChatListFilter
import io.element.android.libraries.preferences.test.InMemoryAppPreferencesStore
import io.element.android.tests.testutils.WarmUpRule
import io.element.android.tests.testutils.consumeItemsUntilPredicate
import io.element.android.tests.testutils.test
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

class ChatAppearancePresenterTest {
    @get:Rule
    val warmUpRule = WarmUpRule()

    private val store = InMemoryAppPreferencesStore()

    @Test
    fun `a custom name filter survives invalid edits and resetting bubble colours`() = runTest {
        ChatAppearancePresenter(store, backgroundScope).test {
            awaitItem().eventSink(ChatAppearanceEvent.SetNameSuffixRegex("Signal"))
            val custom = consumeItemsUntilPredicate { it.nameSuffixRegex == "Signal" }.last()
            custom.eventSink(ChatAppearanceEvent.SetNameSuffixRegex("["))
            custom.eventSink(ChatAppearanceEvent.Reset)
            testScheduler.runCurrent()
            assertThat(store.getNameSuffixRegexFlow().first()).isEqualTo("Signal")
            custom.eventSink(ChatAppearanceEvent.SetNameSuffixRegex(""))
            consumeItemsUntilPredicate { it.nameSuffixRegex == "" }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - the glow is stored only once the slider is let go`() = runTest {
        ChatAppearancePresenter(store, backgroundScope).test {
            val edited = ChatAppearance(glowRadiusDp = 12)
            awaitItem().eventSink(ChatAppearanceEvent.Preview(edited))
            val state = consumeItemsUntilPredicate { it.appearance == edited }.last()
            assertThat(store.getChatAppearanceFlow().first()).isEqualTo(ChatAppearance())
            state.eventSink(ChatAppearanceEvent.Commit)
            testScheduler.runCurrent()
            assertThat(store.getChatAppearanceFlow().first()).isEqualTo(edited)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - colors can be set, cleared and reset`() = runTest {
        ChatAppearancePresenter(store, backgroundScope).test {
            val state = awaitItem()
            ChatColorTarget.entries.forEachIndexed { index, target ->
                state.eventSink(ChatAppearanceEvent.SetColor(target, index))
            }
            testScheduler.runCurrent()
            assertThat(store.getChatAppearanceFlow().first()).isEqualTo(
                ChatAppearance(outgoingBubbleColor = 0, outgoingTextColor = 1, incomingBubbleColor = 2, incomingTextColor = 3)
            )
            state.eventSink(ChatAppearanceEvent.SetColor(ChatColorTarget.IncomingText, null))
            testScheduler.runCurrent()
            assertThat(store.getChatAppearanceFlow().first().incomingTextColor).isNull()
            state.eventSink(ChatAppearanceEvent.Reset)
            testScheduler.runCurrent()
            assertThat(store.getChatAppearanceFlow().first()).isEqualTo(ChatAppearance())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `present - filters can be hidden and shown`() = runTest {
        ChatAppearancePresenter(store, backgroundScope).test {
            awaitItem().eventSink(ChatAppearanceEvent.SetFilterVisible(ChatListFilter.Unread, visible = false))
            val hidden = consumeItemsUntilPredicate { ChatListFilter.Unread in it.hiddenFilters }.last()
            hidden.eventSink(ChatAppearanceEvent.SetFilterVisible(ChatListFilter.Unread, visible = true))
            consumeItemsUntilPredicate { it.hiddenFilters.isEmpty() }
        }
    }
}
