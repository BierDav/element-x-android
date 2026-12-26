/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.pushproviders.unifiedpush

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import androidx.core.content.ContextCompat
import io.element.android.libraries.core.extensions.runCatchingExceptions
import io.element.android.libraries.pushproviders.api.Distributor
import java.util.UUID

internal object QuickMePush {
    const val HOST = "matrix-push.quickme.at"
    const val GATEWAY = "https://$HOST/_matrix/push/v1/notify"
    val distributor = Distributor(HOST, "QuickMe")
    private val endpointPattern = Regex("https://${Regex.escape(HOST)}/(up[0-9a-f]{32})\\?up=1")

    fun topic(endpoint: String?): String? = endpoint?.let { endpointPattern.matchEntire(it)?.groupValues?.get(1) }

    fun newEndpoint(): String = "https://$HOST/up${UUID.randomUUID().toString().replace("-", "")}?up=1"

    fun subscriptions(preferences: SharedPreferences): Map<String, String> {
        val prefix = SharedPreferencesUnifiedPushStore.PREFS_ENDPOINT_OR_TOKEN
        return buildMap {
            for ((key, value) in preferences.all) {
                if (key.startsWith(prefix)) {
                    val topic = topic(value as? String) ?: continue
                    val secret = key.removePrefix(prefix)
                    if (preferences.getString(SharedPreferencesUnifiedPushStore.PREFS_PUSH_GATEWAY + secret, null) == GATEWAY) {
                        put(secret, topic)
                    }
                }
            }
        }
    }

    fun start(context: Context): Result<Unit> = runCatchingExceptions {
        ContextCompat.startForegroundService(context, Intent(context, QuickMePushService::class.java))
    }
}
