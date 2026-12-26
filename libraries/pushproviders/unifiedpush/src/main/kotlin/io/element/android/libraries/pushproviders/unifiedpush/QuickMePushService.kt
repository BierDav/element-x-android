/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.pushproviders.unifiedpush

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.IBinder
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import io.element.android.libraries.architecture.bindings
import io.element.android.libraries.core.extensions.runCatchingExceptions
import io.element.android.libraries.designsystem.utils.CommonDrawables
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import timber.log.Timber

@ContributesTo(AppScope::class)
interface QuickMePushBindings {
    fun quickMePushPreferences(): SharedPreferences
    fun quickMePushListener(): QuickMePushListener
}

class QuickMePushBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val preferences = context.bindings<QuickMePushBindings>().quickMePushPreferences()
        if (QuickMePush.subscriptions(preferences).isNotEmpty()) {
            QuickMePush.start(context).onFailure { Timber.w("Unable to resume QuickMe push") }
        }
    }
}

class QuickMePushService : Service(), SharedPreferences.OnSharedPreferenceChangeListener {
    private val scope = MainScope()
    private val bindings by lazy { bindings<QuickMePushBindings>() }
    private val preferences by lazy { bindings.quickMePushPreferences() }
    private val listener by lazy { bindings.quickMePushListener() }
    private val subscriptions = mutableMapOf<String, Job>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        preferences.registerOnSharedPreferenceChangeListener(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val title = getString(R.string.common_quickme_push_listening_android)
        val channel = "quickme_push"
        NotificationManagerCompat.from(this).createNotificationChannel(
            NotificationChannelCompat.Builder(channel, NotificationManagerCompat.IMPORTANCE_LOW).setName(title).build()
        )
        val notification = NotificationCompat.Builder(this, channel)
            .setSmallIcon(CommonDrawables.ic_notification)
            .setContentTitle(title)
            .setOngoing(true)
            .setSilent(true)
            .build()
        runCatchingExceptions { startForeground(1002, notification) }.onFailure {
            Timber.w("Unable to start QuickMe push in the foreground")
            stopSelf(startId)
            return START_NOT_STICKY
        }
        updateSubscriptions()
        return START_STICKY
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences, key: String?) {
        if (key == null ||
            key.startsWith(SharedPreferencesUnifiedPushStore.PREFS_ENDPOINT_OR_TOKEN) ||
            key.startsWith(SharedPreferencesUnifiedPushStore.PREFS_PUSH_GATEWAY)
        ) {
            updateSubscriptions()
        }
    }

    private fun updateSubscriptions() {
        val active = QuickMePush.subscriptions(preferences)
        for (topic in subscriptions.keys - active.values.toSet()) {
            subscriptions.remove(topic)?.cancel()
        }
        for ((secret, topic) in active) {
            if (topic !in subscriptions) {
                subscriptions[topic] = scope.launch { listener.listen(topic, secret) }
            }
        }
        if (active.isEmpty()) stopSelf()
    }

    override fun onDestroy() {
        preferences.unregisterOnSharedPreferenceChangeListener(this)
        scope.cancel()
        super.onDestroy()
    }
}
