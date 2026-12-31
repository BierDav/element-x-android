/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.designsystem.components.wallpaper

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.libraries.designsystem.theme.components.ButtonSize
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.IconButton
import io.element.android.libraries.designsystem.theme.components.OutlinedButton
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.components.TextButton
import io.element.android.libraries.designsystem.theme.messageFromMeBackground
import io.element.android.libraries.designsystem.theme.messageFromOtherBackground
import io.element.android.libraries.ui.strings.CommonStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/**
 * Full-screen dialog allowing users to pick one of the 40 bundled CC0/Public-Domain stock
 * wallpapers across 8 categories or pick a custom photo from their gallery, preview it live
 * behind sample chat bubbles, and tune the dimming scrim.
 */
@Composable
fun ChatWallpaperPickerDialog(
    currentWallpaper: String?,
    currentDimming: Float,
    onSave: (wallpaper: String?, dimming: Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var selectedWallpaper by remember(currentWallpaper) { mutableStateOf(currentWallpaper) }
    var dimming by remember(currentDimming) { mutableFloatStateOf(currentDimming.coerceIn(0f, 0.75f)) }
    var selectedCategory by remember { mutableStateOf<ChatWallpaperCategory?>(null) }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val savedStoredValue = withContext(Dispatchers.IO) {
                    copyCustomWallpaperToInternalStorage(context, uri)
                }
                if (savedStoredValue != null) {
                    selectedWallpaper = savedStoredValue
                }
            }
        }
    }

    val filteredPresets = remember(selectedCategory) {
        if (selectedCategory == null) {
            ChatWallpaperCatalog.presets
        } else {
            ChatWallpaperCatalog.presets.filter { it.category == selectedCategory }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = ElementTheme.colors.bgCanvasDefault,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                // Top bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = CompoundIcons.Close(),
                            contentDescription = stringResource(CommonStrings.action_cancel),
                            tint = ElementTheme.colors.iconPrimary,
                        )
                    }
                    Text(
                        text = stringResource(CommonStrings.common_chat_wallpaper),
                        style = ElementTheme.typography.fontHeadingSmMedium,
                        color = ElementTheme.colors.textPrimary,
                    )
                    TextButton(
                        text = stringResource(CommonStrings.action_save),
                        onClick = {
                            onSave(selectedWallpaper, dimming)
                            onDismiss()
                        },
                    )
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Live preview card
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        WallpaperLivePreviewCard(
                            wallpaperValue = selectedWallpaper,
                            dimming = dimming,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp),
                        )
                    }

                    // Dimming slider
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(CommonStrings.screen_chat_wallpaper_dimming),
                                    style = ElementTheme.typography.fontBodyMdMedium,
                                    color = ElementTheme.colors.textPrimary,
                                )
                                Text(
                                    text = "${(dimming * 100f).roundToInt()}%",
                                    style = ElementTheme.typography.fontBodySmRegular,
                                    color = ElementTheme.colors.textSecondary,
                                )
                            }
                            Slider(
                                value = dimming,
                                onValueChange = { dimming = it },
                                valueRange = 0f..0.75f,
                                enabled = selectedWallpaper != null,
                            )
                        }
                    }

                    // Gallery & reset buttons
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                text = stringResource(CommonStrings.screen_chat_wallpaper_pick_from_gallery),
                                size = ButtonSize.Medium,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    galleryPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            )
                            OutlinedButton(
                                text = stringResource(CommonStrings.screen_chat_wallpaper_reset_default),
                                size = ButtonSize.Medium,
                                enabled = selectedWallpaper != null,
                                onClick = { selectedWallpaper = null },
                            )
                        }
                    }

                    // Category filter chips
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item {
                                FilterChip(
                                    selected = selectedCategory == null,
                                    onClick = { selectedCategory = null },
                                    label = { Text(stringResource(CommonStrings.screen_chat_wallpaper_category_all)) },
                                )
                            }
                            items(ChatWallpaperCategory.entries) { category ->
                                FilterChip(
                                    selected = selectedCategory == category,
                                    onClick = { selectedCategory = category },
                                    label = { Text(stringResource(category.labelRes)) },
                                )
                            }
                        }
                    }

                    // 40 stock wallpaper thumbnails
                    items(
                        items = filteredPresets,
                        key = { it.id },
                    ) { preset ->
                        val isSelected = selectedWallpaper == preset.storedValue
                        WallpaperPresetTile(
                            preset = preset,
                            isSelected = isSelected,
                            onClick = { selectedWallpaper = preset.storedValue },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WallpaperLivePreviewCard(
    wallpaperValue: String?,
    dimming: Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .chatWallpaper(wallpaperValue, dimming)
            .border(1.dp, ElementTheme.colors.borderInteractiveSecondary, RoundedCornerShape(16.dp)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.Start)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ElementTheme.colors.messageFromOtherBackground)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = stringResource(CommonStrings.screen_chat_wallpaper_preview_incoming),
                    style = ElementTheme.typography.fontBodyMdRegular,
                    color = ElementTheme.colors.textPrimary,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .align(Alignment.End)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ElementTheme.colors.messageFromMeBackground)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = stringResource(CommonStrings.screen_chat_wallpaper_preview_outgoing),
                    style = ElementTheme.typography.fontBodyMdRegular,
                    color = ElementTheme.colors.textPrimary,
                )
            }
        }
    }
}

@Composable
private fun WallpaperPresetTile(
    preset: ChatWallpaperPreset,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val borderColor = if (isSelected) ElementTheme.colors.iconAccentPrimary else Color.Transparent
    val borderWidth = if (isSelected) 2.5.dp else 0.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(9f / 14f)
            .clip(RoundedCornerShape(12.dp))
            .background(ElementTheme.colors.bgSubtleSecondary)
            .border(borderWidth, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(preset.assetUri)
                .size(300)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(ElementTheme.colors.iconAccentPrimary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = CompoundIcons.Check(),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

private fun copyCustomWallpaperToInternalStorage(context: Context, uri: Uri): String? {
    return try {
        val dir = File(context.filesDir, "chat_wallpapers").apply { mkdirs() }
        val outFile = File(dir, "custom_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(outFile).use { output ->
                input.copyTo(output)
            }
        } ?: return null
        ChatWallpaperCatalog.customFileStoredValue(outFile.absolutePath)
    } catch (t: Throwable) {
        Timber.e(t, "Failed to copy custom chat wallpaper")
        null
    }
}
