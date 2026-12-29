/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.chatappearance

import io.element.android.libraries.preferences.api.store.ChatAppearance
import io.element.android.libraries.preferences.api.store.ChatListFilter
import kotlinx.collections.immutable.ImmutableSet

data class ChatAppearanceState(
    val appearance: ChatAppearance,
    val hiddenFilters: ImmutableSet<ChatListFilter>,
    val nameSuffixRegex: String?,
    val isSpacesTabVisible: Boolean,
    val eventSink: (ChatAppearanceEvent) -> Unit,
)

enum class ChatColorTarget {
    OutgoingBubble,
    OutgoingText,
    IncomingBubble,
    IncomingText,
}

internal fun ChatAppearance.color(target: ChatColorTarget): Int? = when (target) {
    ChatColorTarget.OutgoingBubble -> outgoingBubbleColor
    ChatColorTarget.OutgoingText -> outgoingTextColor
    ChatColorTarget.IncomingBubble -> incomingBubbleColor
    ChatColorTarget.IncomingText -> incomingTextColor
}

internal fun ChatAppearance.withColor(target: ChatColorTarget, color: Int?): ChatAppearance = when (target) {
    ChatColorTarget.OutgoingBubble -> copy(outgoingBubbleColor = color)
    ChatColorTarget.OutgoingText -> copy(outgoingTextColor = color)
    ChatColorTarget.IncomingBubble -> copy(incomingBubbleColor = color)
    ChatColorTarget.IncomingText -> copy(incomingTextColor = color)
}
