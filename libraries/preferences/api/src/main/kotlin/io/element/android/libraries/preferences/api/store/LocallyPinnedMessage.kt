/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.preferences.api.store

/**
 * A message pinned on this device only, for the rooms where the user is not allowed to pin messages for everyone.
 *
 * @property eventId the id of the message.
 * @property timestamp when the message was sent.
 */
data class LocallyPinnedMessage(
    val eventId: String,
    val timestamp: Long,
)
