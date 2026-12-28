/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.designsystem.components.wallpaper

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ChatWallpaperCatalogTest {
    @Test
    fun `catalog contains 40 unique presets evenly distributed across 8 categories`() {
        val presets = ChatWallpaperCatalog.presets
        assertThat(presets).hasSize(40)
        assertThat(presets.map { it.id }.toSet()).hasSize(40)
        assertThat(presets.map { it.assetFileName }.toSet()).hasSize(40)
        assertThat(ChatWallpaperCategory.entries).hasSize(8)

        ChatWallpaperCategory.entries.forEach { category ->
            val categoryPresets = presets.filter { it.category == category }
            assertThat(categoryPresets).hasSize(5)
        }
    }

    @Test
    fun `parse and serialize roundtrip works for assets, custom files, and null`() {
        val first = ChatWallpaperCatalog.presets.first()
        assertThat(ChatWallpaperCatalog.parse(first.storedValue))
            .isEqualTo(ChatWallpaperValue.Asset(first.assetFileName))
        assertThat(ChatWallpaperCatalog.findPreset(first.storedValue)).isEqualTo(first)
        assertThat(ChatWallpaperCatalog.toCoilModel(first.storedValue))
            .isEqualTo("file:///android_asset/wallpapers/${first.assetFileName}")

        val customStored = ChatWallpaperCatalog.customFileStoredValue("/data/user/0/custom.jpg")
        assertThat(ChatWallpaperCatalog.parse(customStored))
            .isEqualTo(ChatWallpaperValue.CustomFile("/data/user/0/custom.jpg"))
        assertThat(ChatWallpaperCatalog.findPreset(customStored)).isNull()

        assertThat(ChatWallpaperCatalog.parse(null)).isEqualTo(ChatWallpaperValue.None)
        assertThat(ChatWallpaperCatalog.parse("")).isEqualTo(ChatWallpaperValue.None)
        assertThat(ChatWallpaperCatalog.parse("unknown:foo")).isEqualTo(ChatWallpaperValue.None)
        assertThat(ChatWallpaperCatalog.toCoilModel(null)).isNull()
    }
}
