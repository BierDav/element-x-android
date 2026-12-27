/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.x.initializer

import android.content.Context
import androidx.emoji2.text.EmojiCompat
import androidx.emoji2.text.MetadataRepo
import androidx.startup.Initializer
import timber.log.Timber
import java.util.concurrent.Executors

internal const val BUNDLED_EMOJI_FONT_ASSET = "fonts/NotoColorEmoji-emojicompat.ttf"

class EmojiInitializer : Initializer<Unit> {
    override fun create(context: Context) {
        val appContext = context.applicationContext ?: context
        val config = BundledAssetEmojiCompatConfig(appContext)
            .setReplaceAll(true)
            .setUseAfterUpdatableSystemFonts(true)
        EmojiCompat.init(config)
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = emptyList()
}

internal class BundledAssetEmojiCompatConfig(
    context: Context,
    assetPath: String = BUNDLED_EMOJI_FONT_ASSET,
) : EmojiCompat.Config(AssetMetadataRepoLoader(context.applicationContext ?: context, assetPath))

private class AssetMetadataRepoLoader(
    private val context: Context,
    private val assetPath: String,
) : EmojiCompat.MetadataRepoLoader {
    override fun load(loaderCallback: EmojiCompat.MetadataRepoLoaderCallback) {
        val executor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "QuickMeEmojiCompat").apply {
                priority = Thread.NORM_PRIORITY
            }
        }
        executor.execute {
            try {
                val metadataRepo = MetadataRepo.create(context.assets, assetPath)
                loaderCallback.onLoaded(metadataRepo)
            } catch (throwable: Throwable) {
                Timber.w(throwable, "Failed to load bundled emoji font from assets: %s", assetPath)
                loaderCallback.onFailed(throwable)
            } finally {
                executor.shutdown()
            }
        }
    }
}
