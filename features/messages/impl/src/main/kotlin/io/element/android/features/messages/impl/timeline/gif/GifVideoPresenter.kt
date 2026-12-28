/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.timeline.gif

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import io.element.android.features.messages.impl.timeline.di.TimelineItemPresenterFactory
import io.element.android.features.messages.impl.timeline.model.event.TimelineItemVideoContent
import io.element.android.libraries.architecture.Presenter
import io.element.android.libraries.matrix.api.media.MatrixMediaLoader
import io.element.android.libraries.matrix.api.media.MediaFile
import kotlinx.coroutines.awaitCancellation
import timber.log.Timber

/**
 * Downloads a GIF sent as a video, and keeps the file for as long as the item is displayed.
 */
@AssistedInject
class GifVideoPresenter(
    private val mediaLoader: MatrixMediaLoader,
    @Assisted private val content: TimelineItemVideoContent,
) : Presenter<GifVideoState> {
    @AssistedFactory
    fun interface Factory : TimelineItemPresenterFactory<TimelineItemVideoContent, GifVideoState> {
        override fun create(content: TimelineItemVideoContent): GifVideoPresenter
    }

    @Composable
    override fun present(): GifVideoState {
        val filePath by produceState<String?>(initialValue = null, content.mediaSource) {
            var mediaFile: MediaFile? = null
            try {
                mediaLoader.downloadMediaFile(
                    source = content.mediaSource,
                    mimeType = content.mimeType,
                    filename = content.filename,
                ).onSuccess {
                    mediaFile = it
                    value = it.path()
                }.onFailure {
                    Timber.w(it, "Unable to download the GIF")
                }
                awaitCancellation()
            } finally {
                mediaFile?.close()
            }
        }
        return GifVideoState(filePath = filePath)
    }
}

/**
 * @property filePath the downloaded video, or null while it is not available.
 */
data class GifVideoState(
    val filePath: String?,
)
