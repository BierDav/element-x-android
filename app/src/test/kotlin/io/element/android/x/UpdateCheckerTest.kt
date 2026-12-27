/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.x

import com.google.common.truth.Truth.assertThat
import io.element.android.features.preferences.api.AppUpdates.Status
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateCheckerTest {
    @Test
    fun `updates are hidden until started and concurrent checks share one download`() = runTest {
        var downloads = 0
        val checker = UpdateChecker(this) {
            downloads++
            Status.UpToDate
        }
        assertThat(checker.status.value).isNull()
        checker.checkForUpdates()
        checker.checkForUpdates()
        assertThat(checker.status.value).isEqualTo(Status.Checking)
        runCurrent()
        assertThat(downloads).isEqualTo(1)
        assertThat(checker.status.value).isEqualTo(Status.UpToDate)
    }

    @Test
    fun `a check can be retried after failure and a later error keeps the restart prompt`() = runTest {
        var attempts = 0
        val checker = UpdateChecker(this) {
            when (++attempts) {
                1 -> throw IOException()
                2 -> Status.RestartRequired
                else -> Status.Failed
            }
        }
        checker.checkForUpdates()
        runCurrent()
        assertThat(checker.status.value).isEqualTo(Status.Failed)
        checker.checkForUpdates()
        runCurrent()
        assertThat(checker.status.value).isEqualTo(Status.RestartRequired)
        checker.checkForUpdates()
        runCurrent()
        assertThat(checker.status.value).isEqualTo(Status.RestartRequired)
    }
}
