/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.chatappearance

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import io.element.android.libraries.preferences.api.store.ChatAppearance
import io.element.android.libraries.preferences.api.store.ChatListFilter
import kotlinx.collections.immutable.toImmutableSet

class ChatAppearanceStatePreviewParam : PreviewParameterProvider<ChatAppearanceState> {
    override val values: Sequence<ChatAppearanceState>
        get() = sequenceOf(
            aChatAppearanceState(),
            aChatAppearanceState(
                appearance = ChatAppearance(
                    glowRadiusDp = ChatAppearance.MAX_GLOW_RADIUS_DP,
                    glowOpacity = 0.8f,
                    outgoingBubbleColor = 0xFF7B2FBE.toInt(),
                    outgoingTextColor = 0xFFFFFFFF.toInt(),
                    incomingBubbleColor = 0xFFFFE082.toInt(),
                    incomingTextColor = 0xFF3E2723.toInt(),
                ),
                hiddenFilters = setOf(ChatListFilter.Mentions, ChatListFilter.Invites),
            ),
            aChatAppearanceState(nameSuffixRegex = ""),
            aChatAppearanceState(nameSuffixRegex = """\(Work\)"""),
        )
}

fun aChatAppearanceState(
    appearance: ChatAppearance = ChatAppearance(),
    hiddenFilters: Set<ChatListFilter> = emptySet(),
    nameSuffixRegex: String? = null,
    isSpacesTabVisible: Boolean = true,
    eventSink: (ChatAppearanceEvent) -> Unit = {},
) = ChatAppearanceState(
    appearance = appearance,
    hiddenFilters = hiddenFilters.toImmutableSet(),
    nameSuffixRegex = nameSuffixRegex,
    isSpacesTabVisible = isSpacesTabVisible,
    eventSink = eventSink,
)
