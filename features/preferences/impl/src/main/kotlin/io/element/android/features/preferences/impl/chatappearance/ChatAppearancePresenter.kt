/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.chatappearance

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import dev.zacsweers.metro.Inject
import io.element.android.libraries.architecture.Presenter
import io.element.android.libraries.core.bridge.NameSuffixFilter
import io.element.android.libraries.di.annotations.SessionCoroutineScope
import io.element.android.libraries.preferences.api.store.AppPreferencesStore
import io.element.android.libraries.preferences.api.store.ChatAppearance
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Inject
class ChatAppearancePresenter(
    private val appPreferencesStore: AppPreferencesStore,
    @SessionCoroutineScope
    private val sessionCoroutineScope: CoroutineScope,
) : Presenter<ChatAppearanceState> {
    @Composable
    override fun present(): ChatAppearanceState {
        val storedAppearance by remember {
            appPreferencesStore.getChatAppearanceFlow()
        }.collectAsState(initial = ChatAppearance())
        val hiddenFilters by remember {
            appPreferencesStore.getHiddenChatListFiltersFlow()
        }.collectAsState(initial = emptySet())
        val nameSuffixRegex by remember {
            appPreferencesStore.getNameSuffixRegexFlow()
        }.collectAsState(initial = null)
        val isSpacesTabVisible by remember {
            appPreferencesStore.isSpacesTabVisibleFlow()
        }.collectAsState(initial = true)
        val editedAppearance = remember { mutableStateOf<ChatAppearance?>(null) }

        fun store(appearance: ChatAppearance) {
            editedAppearance.value = appearance
            sessionCoroutineScope.launch { appPreferencesStore.setChatAppearance(appearance) }
        }

        fun handleEvent(event: ChatAppearanceEvent) {
            val current = editedAppearance.value ?: storedAppearance
            when (event) {
                is ChatAppearanceEvent.Preview -> editedAppearance.value = event.appearance
                ChatAppearanceEvent.Commit -> store(current)
                is ChatAppearanceEvent.SetColor -> store(current.withColor(event.target, event.color))
                is ChatAppearanceEvent.SetFilterVisible -> sessionCoroutineScope.launch {
                    appPreferencesStore.setChatListFilterHidden(event.filter, hidden = !event.visible)
                }
                is ChatAppearanceEvent.SetNameSuffixRegex -> {
                    val filter = NameSuffixFilter.compile(event.expression) ?: return
                    sessionCoroutineScope.launch {
                        appPreferencesStore.setNameSuffixRegex(filter.expression.takeUnless { it == NameSuffixFilter.DEFAULT })
                    }
                }
                is ChatAppearanceEvent.SetSpacesTabVisible -> sessionCoroutineScope.launch {
                    appPreferencesStore.setSpacesTabVisible(event.visible)
                }
                ChatAppearanceEvent.Reset -> store(ChatAppearance())
            }
        }

        return ChatAppearanceState(
            appearance = editedAppearance.value ?: storedAppearance,
            hiddenFilters = hiddenFilters.toImmutableSet(),
            nameSuffixRegex = nameSuffixRegex,
            isSpacesTabVisible = isSpacesTabVisible,
            eventSink = ::handleEvent,
        )
    }
}
