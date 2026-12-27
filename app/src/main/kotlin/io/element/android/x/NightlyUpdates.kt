/*
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

package io.element.android.x

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import at.quickme.overdub.Updates
import at.quickme.overdub.app.OverdubApp
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import io.element.android.features.preferences.api.AppUpdates
import io.element.android.features.preferences.api.AppUpdates.Status
import io.element.android.libraries.core.coroutine.CoroutineDispatchers
import io.element.android.libraries.di.annotations.AppCoroutineScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlin.time.Duration.Companion.seconds

private const val SERVER = "https://overdub.quickme.at/element-x-android"
private const val PUBLIC_KEY = "BMTiyS1K4vmrkiw/ws6efv6uusgI+7lrCbc+RFf7igL2hJhASurUP+tBHHm3HORuomEBDBCWwTSohgd/ykdkcYE="

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class NightlyUpdates(
    @AppCoroutineScope appScope: CoroutineScope,
    dispatchers: CoroutineDispatchers,
) : AppUpdates {
    private val checker = UpdateChecker(appScope + dispatchers.io) {
        when {
            Updates.download(SERVER) -> Status.RestartRequired
            Updates.problem != null -> Status.Failed
            else -> Status.UpToDate
        }
    }

    override val status = checker.status

    override fun checkForUpdates() {
        if (BuildConfig.BUILD_TYPE == "nightly") checker.checkForUpdates()
    }

    fun start(directory: String) {
        // UnifiedPush and background workers can start a process without an activity.
        Updates.start(directory, PUBLIC_KEY, OverdubApp, withUi = false)
        checkForUpdates()
    }

    fun observe(owner: LifecycleOwner) {
        if (BuildConfig.BUILD_TYPE != "nightly") return
        owner.lifecycleScope.launch {
            owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                Updates.opened()
                delay(5.seconds)
                Updates.worked()
                checkForUpdates()
            }
        }
    }
}

/** Startup, foreground and manual checks share one download and its result across accounts. */
internal class UpdateChecker(
    private val scope: CoroutineScope,
    private val check: () -> Status,
) {
    private val current = MutableStateFlow<Status?>(null)
    val status = current.asStateFlow()

    fun checkForUpdates() {
        val previous = current.value
        if (previous == Status.Checking || !current.compareAndSet(previous, Status.Checking)) return
        scope.launch {
            val result = try {
                check()
            } catch (_: Exception) {
                Status.Failed
            }
            // A failed refresh cannot invalidate an update already stored for the next launch.
            current.value = if (previous == Status.RestartRequired && result == Status.Failed) previous else result
        }
    }
}
