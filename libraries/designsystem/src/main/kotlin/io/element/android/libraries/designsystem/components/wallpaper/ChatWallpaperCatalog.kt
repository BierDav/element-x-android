/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.designsystem.components.wallpaper

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import io.element.android.libraries.ui.strings.CommonStrings
import java.io.File

enum class ChatWallpaperCategory(
    @StringRes val labelRes: Int,
) {
    NATURE(CommonStrings.screen_chat_wallpaper_category_nature),
    MOUNTAINS(CommonStrings.screen_chat_wallpaper_category_mountains),
    NIGHT(CommonStrings.screen_chat_wallpaper_category_night),
    BOTANICAL(CommonStrings.screen_chat_wallpaper_category_botanical),
    ARCHITECTURE(CommonStrings.screen_chat_wallpaper_category_architecture),
    ART(CommonStrings.screen_chat_wallpaper_category_art),
    MINIMAL(CommonStrings.screen_chat_wallpaper_category_minimal),
    DARK(CommonStrings.screen_chat_wallpaper_category_dark),
}

@Immutable
data class ChatWallpaperPreset(
    val id: String,
    val assetFileName: String,
    val category: ChatWallpaperCategory,
) {
    val storedValue: String
        get() = "$ASSET_PREFIX$assetFileName"

    val assetUri: String
        get() = "file:///android_asset/wallpapers/$assetFileName"
}

sealed interface ChatWallpaperValue {
    data object None : ChatWallpaperValue
    data class Asset(val fileName: String) : ChatWallpaperValue
    data class CustomFile(val filePath: String) : ChatWallpaperValue
}

private const val ASSET_PREFIX = "asset:"
private const val FILE_PREFIX = "file:"

object ChatWallpaperCatalog {
    val presets: List<ChatWallpaperPreset> = listOf(
        // Nature (1-5)
        ChatWallpaperPreset("nature_1", "wallpaper_01.webp", ChatWallpaperCategory.NATURE),
        ChatWallpaperPreset("nature_2", "wallpaper_02.webp", ChatWallpaperCategory.NATURE),
        ChatWallpaperPreset("nature_3", "wallpaper_03.webp", ChatWallpaperCategory.NATURE),
        ChatWallpaperPreset("nature_4", "wallpaper_04.webp", ChatWallpaperCategory.NATURE),
        ChatWallpaperPreset("nature_5", "wallpaper_05.webp", ChatWallpaperCategory.NATURE),
        // Mountains & Water (6-10)
        ChatWallpaperPreset("mountains_1", "wallpaper_06.webp", ChatWallpaperCategory.MOUNTAINS),
        ChatWallpaperPreset("mountains_2", "wallpaper_07.webp", ChatWallpaperCategory.MOUNTAINS),
        ChatWallpaperPreset("mountains_3", "wallpaper_08.webp", ChatWallpaperCategory.MOUNTAINS),
        ChatWallpaperPreset("mountains_4", "wallpaper_09.webp", ChatWallpaperCategory.MOUNTAINS),
        ChatWallpaperPreset("mountains_5", "wallpaper_10.webp", ChatWallpaperCategory.MOUNTAINS),
        // Night & Space (11-15)
        ChatWallpaperPreset("night_1", "wallpaper_11.webp", ChatWallpaperCategory.NIGHT),
        ChatWallpaperPreset("night_2", "wallpaper_12.webp", ChatWallpaperCategory.NIGHT),
        ChatWallpaperPreset("night_3", "wallpaper_13.webp", ChatWallpaperCategory.NIGHT),
        ChatWallpaperPreset("night_4", "wallpaper_14.webp", ChatWallpaperCategory.NIGHT),
        ChatWallpaperPreset("night_5", "wallpaper_15.webp", ChatWallpaperCategory.NIGHT),
        // Botanical (16-20)
        ChatWallpaperPreset("botanical_1", "wallpaper_16.webp", ChatWallpaperCategory.BOTANICAL),
        ChatWallpaperPreset("botanical_2", "wallpaper_17.webp", ChatWallpaperCategory.BOTANICAL),
        ChatWallpaperPreset("botanical_3", "wallpaper_18.webp", ChatWallpaperCategory.BOTANICAL),
        ChatWallpaperPreset("botanical_4", "wallpaper_19.webp", ChatWallpaperCategory.BOTANICAL),
        ChatWallpaperPreset("botanical_5", "wallpaper_20.webp", ChatWallpaperCategory.BOTANICAL),
        // Architecture (21-25)
        ChatWallpaperPreset("architecture_1", "wallpaper_21.webp", ChatWallpaperCategory.ARCHITECTURE),
        ChatWallpaperPreset("architecture_2", "wallpaper_22.webp", ChatWallpaperCategory.ARCHITECTURE),
        ChatWallpaperPreset("architecture_3", "wallpaper_23.webp", ChatWallpaperCategory.ARCHITECTURE),
        ChatWallpaperPreset("architecture_4", "wallpaper_24.webp", ChatWallpaperCategory.ARCHITECTURE),
        ChatWallpaperPreset("architecture_5", "wallpaper_25.webp", ChatWallpaperCategory.ARCHITECTURE),
        // Art (26-30)
        ChatWallpaperPreset("art_1", "wallpaper_26.webp", ChatWallpaperCategory.ART),
        ChatWallpaperPreset("art_2", "wallpaper_27.webp", ChatWallpaperCategory.ART),
        ChatWallpaperPreset("art_3", "wallpaper_28.webp", ChatWallpaperCategory.ART),
        ChatWallpaperPreset("art_4", "wallpaper_29.webp", ChatWallpaperCategory.ART),
        ChatWallpaperPreset("art_5", "wallpaper_30.webp", ChatWallpaperCategory.ART),
        // Minimal & Textures (31-35)
        ChatWallpaperPreset("minimal_1", "wallpaper_31.webp", ChatWallpaperCategory.MINIMAL),
        ChatWallpaperPreset("minimal_2", "wallpaper_32.webp", ChatWallpaperCategory.MINIMAL),
        ChatWallpaperPreset("minimal_3", "wallpaper_33.webp", ChatWallpaperCategory.MINIMAL),
        ChatWallpaperPreset("minimal_4", "wallpaper_34.webp", ChatWallpaperCategory.MINIMAL),
        ChatWallpaperPreset("minimal_5", "wallpaper_35.webp", ChatWallpaperCategory.MINIMAL),
        // Dark (36-40)
        ChatWallpaperPreset("dark_1", "wallpaper_36.webp", ChatWallpaperCategory.DARK),
        ChatWallpaperPreset("dark_2", "wallpaper_37.webp", ChatWallpaperCategory.DARK),
        ChatWallpaperPreset("dark_3", "wallpaper_38.webp", ChatWallpaperCategory.DARK),
        ChatWallpaperPreset("dark_4", "wallpaper_39.webp", ChatWallpaperCategory.DARK),
        ChatWallpaperPreset("dark_5", "wallpaper_40.webp", ChatWallpaperCategory.DARK),
    )

    fun parse(stored: String?): ChatWallpaperValue {
        if (stored.isNullOrBlank()) return ChatWallpaperValue.None
        return when {
            stored.startsWith(ASSET_PREFIX) -> {
                val fileName = stored.removePrefix(ASSET_PREFIX)
                if (fileName.isNotBlank()) ChatWallpaperValue.Asset(fileName) else ChatWallpaperValue.None
            }
            stored.startsWith(FILE_PREFIX) -> {
                val path = stored.removePrefix(FILE_PREFIX)
                if (path.isNotBlank()) ChatWallpaperValue.CustomFile(path) else ChatWallpaperValue.None
            }
            else -> ChatWallpaperValue.None
        }
    }

    fun customFileStoredValue(filePath: String): String = "$FILE_PREFIX$filePath"

    fun toCoilModel(stored: String?): Any? {
        return when (val parsed = parse(stored)) {
            ChatWallpaperValue.None -> null
            is ChatWallpaperValue.Asset -> "file:///android_asset/wallpapers/${parsed.fileName}"
            is ChatWallpaperValue.CustomFile -> File(parsed.filePath).takeIf { it.exists() }
        }
    }

    fun findPreset(stored: String?): ChatWallpaperPreset? {
        val asset = parse(stored) as? ChatWallpaperValue.Asset ?: return null
        return presets.firstOrNull { it.assetFileName == asset.fileName }
    }
}
