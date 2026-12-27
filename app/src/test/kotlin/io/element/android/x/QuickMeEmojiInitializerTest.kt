/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.x

import android.app.Application
import com.google.common.truth.Truth.assertThat
import io.element.android.tests.testutils.robolectric.RobolectricTest
import io.element.android.x.initializer.BUNDLED_EMOJI_FONT_ASSET
import io.element.android.x.initializer.BundledAssetEmojiCompatConfig
import io.element.android.x.initializer.EmojiInitializer
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

@Config(application = Application::class)
class QuickMeEmojiInitializerTest : RobolectricTest() {
    @Test
    fun `bundled open-source emoji font asset contains CBDT and EmojiCompat metadata tables`() {
        val fontFile = File("src/main/assets/$BUNDLED_EMOJI_FONT_ASSET")
        assertThat(fontFile.isFile).isTrue()
        val bytes = fontFile.readBytes()
        assertThat(bytes.size).isGreaterThan(1_000_000)

        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        val numTables = buffer.getShort(4).toInt() and 0xFFFF
        val tableTags = buildMap {
            for (index in 0 until numTables) {
                val entryOffset = 12 + index * 16
                val tag = String(bytes, entryOffset, 4, Charsets.US_ASCII)
                val offset = buffer.getInt(entryOffset + 8)
                val length = buffer.getInt(entryOffset + 12)
                put(tag, offset to length)
            }
        }

        assertThat(tableTags.keys).containsAtLeast("CBDT", "CBLC", "meta")

        val (metaOffset, _) = checkNotNull(tableTags["meta"])
        val dataMapsCount = buffer.getInt(metaOffset + 12)
        val metaTags = buildList {
            for (index in 0 until dataMapsCount) {
                val mapOffset = metaOffset + 16 + index * 12
                add(String(bytes, mapOffset, 4, Charsets.US_ASCII))
            }
        }
        assertThat(metaTags).contains("Emji")
    }

    @Test
    fun `emoji initializer builds a valid bundled config`() {
        val initializer = EmojiInitializer()
        assertThat(initializer.dependencies()).isEmpty()
        val config = BundledAssetEmojiCompatConfig(RuntimeEnvironment.getApplication())
            .setReplaceAll(true)
            .setUseAfterUpdatableSystemFonts(true)
        assertThat(config).isNotNull()
    }
}
