/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.x

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import at.quickme.overdub.Module
import at.quickme.overdub.dev.DevStatus

internal sealed interface OverdubSource {
    data class Track(val name: String) : OverdubSource
    data class Server(val key: String) : OverdubSource {
        val fingerprint = "${key.take(8)}…${key.takeLast(6)}"
    }

    data class Snapshot(
        val number: Int,
        val server: Server,
        val module: Module,
        val capturedAt: Long = System.currentTimeMillis(),
    ) : OverdubSource
}

internal val mainTrack = OverdubSource.Track("main")

internal fun devKey(input: String?) = input?.trim()?.removePrefix("overdub://dev/")?.lowercase()?.takeIf {
    it.matches(Regex("[a-f0-9]{64}"))
}

internal fun validTrack(name: String) = name.matches(Regex("[a-z0-9][a-z0-9-]{0,39}"))

/** Only the build's own computer can start automatically. Pasted identities need an explicit selection. */
internal class OverdubSources(private val prefs: SharedPreferences, embedded: String?) {
    val local = devKey(embedded)?.let { OverdubSource.Server(it) }
    var servers by mutableStateOf(
        listOfNotNull(local) + saved("servers").sorted().mapNotNull(::devKey).map { OverdubSource.Server(it) }.filterNot { it == local }
    )
        private set
    var tracks by mutableStateOf(listOf(mainTrack) + saved("tracks").sorted().filter(::validTrack).map { OverdubSource.Track(it) })
        private set
    var selected by mutableStateOf<OverdubSource>(
        tracks.find { it.name == prefs.getString("track", null) } ?: local ?: mainTrack
    )
        private set
    var status by mutableStateOf(DevStatus.STOPPED)
    var automatic by mutableStateOf(prefs.getBoolean("automatic", true))
        private set
    var snapshots by mutableStateOf(emptyList<OverdubSource.Snapshot>())
        private set
    private var nextNumber = 1

    val groups: Set<String>
        get() = selected.let { if (it is OverdubSource.Track && it != mainTrack) setOf(it.name) else emptySet() }

    fun canInstall(idle: Boolean, requested: Boolean) = when (selected) {
        is OverdubSource.Server -> true
        is OverdubSource.Track -> requested || automatic && idle
        is OverdubSource.Snapshot -> false
    }

    fun setAutomaticInstall(enabled: Boolean) {
        automatic = enabled
        prefs.edit { putBoolean("automatic", enabled) }
    }

    fun select(source: OverdubSource) {
        if (source == selected) return
        selected = source
        status = if (source is OverdubSource.Server) DevStatus.CONNECTING else DevStatus.STOPPED
        prefs.edit {
            when (source) {
                is OverdubSource.Track -> putString("track", source.name)
                local -> remove("track")
                is OverdubSource.Snapshot, is OverdubSource.Server -> putString("track", mainTrack.name)
            }
        }
    }

    fun saveTrack(name: String) {
        if (!validTrack(name)) return
        tracks = (tracks + OverdubSource.Track(name)).distinct()
        prefs.edit { putStringSet("tracks", tracks.drop(1).map { it.name }.toSet()) }
    }

    fun saveServer(link: String) {
        val server = OverdubSource.Server(devKey(link) ?: return)
        servers = (servers + server).distinct()
        prefs.edit { putStringSet("servers", servers.filterNot { it == local }.map { it.key }.toSet()) }
    }

    fun canForget(source: OverdubSource) = source != selected && source != local && source != mainTrack &&
        source != (selected as? OverdubSource.Snapshot)?.server

    fun forget(source: OverdubSource) {
        if (!canForget(source)) return
        when (source) {
            is OverdubSource.Track -> {
                tracks = tracks - source
                prefs.edit { putStringSet("tracks", saved("tracks") - source.name) }
            }
            is OverdubSource.Server -> {
                servers = servers - source
                snapshots = snapshots.filterNot { it.server == source }
                prefs.edit { putStringSet("servers", saved("servers") - source.key) }
            }
            is OverdubSource.Snapshot -> snapshots = snapshots - source
        }
    }

    // Only keep modules already loaded by OverdubDev for this process and host. Never persist executable bytes.
    fun capture(module: Module?) {
        val server = selected as? OverdubSource.Server ?: return
        if (status != DevStatus.ACTIVE || module == null) return
        val snapshot = snapshots.find { it.module === module } ?: OverdubSource.Snapshot(nextNumber++, server, module)
        snapshots = (listOf(snapshot) + (snapshots - snapshot)).take(5)
        select(snapshot)
    }

    private fun saved(key: String) = prefs.getStringSet(key, emptySet()).orEmpty()
}
