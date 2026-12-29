/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.chatappearance

import io.element.android.libraries.preferences.api.store.ChatAppearance
import io.element.android.libraries.preferences.api.store.ChatListFilter

sealed interface ChatAppearanceEvent {
    /** Shows [appearance] on the sample, without storing it. */
    data class Preview(val appearance: ChatAppearance) : ChatAppearanceEvent

    /** Stores the appearance shown on the sample. */
    data object Commit : ChatAppearanceEvent

    data class SetColor(val target: ChatColorTarget, val color: Int?) : ChatAppearanceEvent
    data class SetFilterVisible(val filter: ChatListFilter, val visible: Boolean) : ChatAppearanceEvent
    data class SetNameSuffixRegex(val expression: String) : ChatAppearanceEvent
    data class SetSpacesTabVisible(val visible: Boolean) : ChatAppearanceEvent
    data object Reset : ChatAppearanceEvent
}
