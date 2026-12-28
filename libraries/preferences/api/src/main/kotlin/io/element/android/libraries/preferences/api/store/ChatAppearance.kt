/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.preferences.api.store

/**
 * How message bubbles are drawn. Colors are ARGB values, and `null` means the color of the theme.
 */
data class ChatAppearance(
    val glowRadiusDp: Int = DEFAULT_GLOW_RADIUS_DP,
    val glowOpacity: Float = DEFAULT_GLOW_OPACITY,
    val incomingBubbleColor: Int? = null,
    val outgoingBubbleColor: Int? = null,
    val incomingTextColor: Int? = null,
    val outgoingTextColor: Int? = null,
) {
    companion object {
        const val DEFAULT_GLOW_RADIUS_DP = 6
        const val MAX_GLOW_RADIUS_DP = 24
        const val DEFAULT_GLOW_OPACITY = 0.35f
    }
}

/**
 * The filters above the chat list which can be hidden.
 */
enum class ChatListFilter {
    Unread,
    Mentions,
    Favourites,
    People,
    Rooms,
    Invites,
}
