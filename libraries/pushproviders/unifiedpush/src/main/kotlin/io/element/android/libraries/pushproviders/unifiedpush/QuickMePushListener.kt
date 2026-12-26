/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.pushproviders.unifiedpush

import android.content.SharedPreferences
import androidx.core.content.edit
import dev.zacsweers.metro.Inject
import io.element.android.libraries.androidutils.json.JsonProvider
import io.element.android.libraries.core.extensions.runCatchingExceptions
import io.element.android.libraries.pushproviders.api.PushHandler
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds

/**
 * ntfy wraps the original Matrix push in a JSON message. Each session has a private
 * subscription URL. Keep it out of HTTP logging, breadcrumbs and notification history.
 */
@Inject
class QuickMePushListener(
    private val preferences: SharedPreferences,
    private val json: JsonProvider,
    private val parser: UnifiedPushParser,
    private val pushHandler: PushHandler,
) {
    private val client = OkHttpClient.Builder().pingInterval(45, TimeUnit.SECONDS).build()

    suspend fun listen(topic: String, clientSecret: String) {
        var backoff = 1.seconds
        callbackFlow {
            val since = preferences.getString(cursorKey(clientSecret), "all")
            val request = Request.Builder().url("wss://${QuickMePush.HOST}/$topic/ws?since=$since").build()
            val socket = client.newWebSocket(request, object : WebSocketListener() {
                override fun onMessage(webSocket: WebSocket, text: String) {
                    trySendBlocking(text)
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    close(IOException("Push stream closed"))
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    close(IOException("Push stream disconnected"))
                }
            })
            awaitClose { socket.cancel() }
        }.retryWhen { _, _ ->
            delay(backoff)
            backoff = (backoff * 2).coerceAtMost(60.seconds)
            true
        }.collect { text ->
            backoff = 1.seconds
            handle(text, clientSecret)
        }
    }

    internal suspend fun handle(text: String, clientSecret: String) {
        val frame = runCatchingExceptions { json().decodeFromString<Frame>(text) }.getOrNull() ?: return
        if (frame.event != "message") return
        val push = runCatchingExceptions { parser.parse(frame.message.toByteArray(), clientSecret) }.getOrNull()
        if (push != null) pushHandler.handle(push, QuickMePush.distributor.name)
        preferences.edit { putString(cursorKey(clientSecret), frame.id) }
    }

    @Serializable
    private data class Frame(val id: String, val event: String, val message: String = "")

    companion object {
        internal fun cursorKey(clientSecret: String) = "QUICKME_PUSH_CURSOR_$clientSecret"
    }
}
