/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.messagecomposer

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.libraries.designsystem.theme.components.ButtonSize
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.components.TextButton
import io.element.android.libraries.ui.strings.CommonStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

private const val MAX_RECENT_GALLERY_PHOTOS = 80
private const val VISIBLE_PHOTOS_IN_STRIP = 5

@Immutable
private data class QuickGalleryPhoto(
    val id: Long,
    val uri: Uri,
)

/**
 * Horizontal photo picker strip shown at the top of the attachment sheet.
 * Displays the 5 most recent gallery photos side-by-side immediately for 1-tap selection,
 * with horizontal scrolling to older photos and a trailing button to open the full gallery.
 */
@Composable
internal fun QuickGalleryStrip(
    onPhotoSelected: (Uri) -> Unit,
    onOpenFullGallery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isInspection = LocalInspectionMode.current
    if (isInspection) {
        QuickGalleryPreviewPlaceholder(
            onOpenFullGallery = onOpenFullGallery,
            modifier = modifier,
        )
        return
    }

    val context = LocalContext.current
    var hasPhotoPermission by remember { mutableStateOf(hasGalleryReadPermission(context)) }
    var photos by remember { mutableStateOf<List<QuickGalleryPhoto>>(emptyList()) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        hasPhotoPermission = hasGalleryReadPermission(context)
    }

    LaunchedEffect(hasPhotoPermission) {
        if (hasPhotoPermission) {
            photos = withContext(Dispatchers.IO) {
                loadRecentGalleryPhotos(context)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(CommonStrings.screen_room_quick_gallery_title),
                style = ElementTheme.typography.fontBodySmMedium,
                color = ElementTheme.colors.textSecondary,
            )
            TextButton(
                text = stringResource(CommonStrings.screen_room_quick_gallery_more),
                size = ButtonSize.Small,
                onClick = onOpenFullGallery,
            )
        }

        if (!hasPhotoPermission) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ElementTheme.colors.bgSubtleSecondary)
                    .clickable {
                        permissionLauncher.launch(requiredGalleryPermissions())
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = CompoundIcons.Image(),
                    contentDescription = null,
                    tint = ElementTheme.colors.iconSecondary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(CommonStrings.screen_room_quick_gallery_permission_title),
                    style = ElementTheme.typography.fontBodySmRegular,
                    color = ElementTheme.colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(CommonStrings.screen_room_quick_gallery_permission_action),
                    style = ElementTheme.typography.fontBodySmMedium,
                    color = ElementTheme.colors.textActionAccent,
                )
            }
        } else if (photos.isNotEmpty()) {
            val spacing = 6.dp
            val horizontalPadding = 16.dp
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val tileSize = ((maxWidth - horizontalPadding * 2 - spacing * (VISIBLE_PHOTOS_IN_STRIP - 1)) / VISIBLE_PHOTOS_IN_STRIP)
                    .coerceIn(52.dp, 88.dp)

                LazyRow(
                    contentPadding = PaddingValues(horizontal = horizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    items(
                        items = photos,
                        key = { it.id },
                    ) { photo ->
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(photo.uri)
                                .size(240)
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(tileSize)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ElementTheme.colors.bgSubtleSecondary)
                                .clickable { onPhotoSelected(photo.uri) },
                        )
                    }
                    item(key = "open_full_gallery_tile") {
                        Box(
                            modifier = Modifier
                                .size(tileSize)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ElementTheme.colors.bgSubtleSecondary)
                                .clickable(onClick = onOpenFullGallery),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = CompoundIcons.Image(),
                                contentDescription = stringResource(CommonStrings.screen_room_quick_gallery_more),
                                tint = ElementTheme.colors.iconPrimary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickGalleryPreviewPlaceholder(
    onOpenFullGallery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = 6.dp
    val horizontalPadding = 16.dp
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(CommonStrings.screen_room_quick_gallery_title),
                style = ElementTheme.typography.fontBodySmMedium,
                color = ElementTheme.colors.textSecondary,
            )
            TextButton(
                text = stringResource(CommonStrings.screen_room_quick_gallery_more),
                size = ButtonSize.Small,
                onClick = onOpenFullGallery,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val tileSize = ((maxWidth - horizontalPadding * 2 - spacing * (VISIBLE_PHOTOS_IN_STRIP - 1)) / VISIBLE_PHOTOS_IN_STRIP)
                .coerceIn(52.dp, 88.dp)
            Row(
                modifier = Modifier.padding(horizontal = horizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(spacing),
            ) {
                repeat(VISIBLE_PHOTOS_IN_STRIP) {
                    Box(
                        modifier = Modifier
                            .size(tileSize)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ElementTheme.colors.bgSubtleSecondary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = CompoundIcons.Image(),
                            contentDescription = null,
                            tint = ElementTheme.colors.iconSecondary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun requiredGalleryPermissions(): Array<String> {
    return when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
        )
        else -> arrayOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
        )
    }
}

private fun hasGalleryReadPermission(context: Context): Boolean {
    return when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
        }
        else -> {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }
}

private fun loadRecentGalleryPhotos(context: Context): List<QuickGalleryPhoto> {
    val result = mutableListOf<QuickGalleryPhoto>()
    val projection = arrayOf(
        MediaStore.Images.Media._ID,
        MediaStore.Images.Media.DATE_ADDED,
    )
    try {
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            "${MediaStore.Images.Media.DATE_ADDED} DESC",
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            while (cursor.moveToNext() && result.size < MAX_RECENT_GALLERY_PHOTOS) {
                val id = cursor.getLong(idColumn)
                val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                result.add(QuickGalleryPhoto(id = id, uri = uri))
            }
        }
    } catch (t: Throwable) {
        Timber.w(t, "Failed to query recent gallery photos")
    }
    return result
}
