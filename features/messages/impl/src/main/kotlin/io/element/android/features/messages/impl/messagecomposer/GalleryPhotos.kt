/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.messagecomposer

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.IconButton
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.ui.strings.CommonStrings
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val VISIBLE_PHOTOS_IN_CAROUSEL = 5
private const val GALLERY_COLUMNS = 3

/**
 * The photos of the device, the most recent first.
 *
 * @property hasPermission whether the photos can be read.
 * @property photos the photos, empty until they are loaded.
 * @property onRequestPermission asks the user for the access to the photos.
 */
@Immutable
internal data class GalleryPhotosState(
    val hasPermission: Boolean,
    val photos: ImmutableList<QuickGalleryPhoto>,
    val onRequestPermission: () -> Unit,
)

@Composable
internal fun rememberGalleryPhotosState(): GalleryPhotosState {
    if (LocalInspectionMode.current) {
        return GalleryPhotosState(
            hasPermission = true,
            photos = List(12) { QuickGalleryPhoto(id = it.toLong(), uri = Uri.EMPTY) }.toImmutableList(),
            onRequestPermission = {},
        )
    }
    val context = LocalContext.current
    var hasPermission by remember { mutableStateOf(hasGalleryReadPermission(context)) }
    var photos by remember { mutableStateOf<ImmutableList<QuickGalleryPhoto>>(persistentListOf()) }
    // Selecting other photos on Android 14+ does not change the permission, so count the requests to load them again
    var requestCount by remember { mutableStateOf(0) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasPermission = hasGalleryReadPermission(context)
        requestCount++
    }
    LaunchedEffect(hasPermission, requestCount) {
        if (hasPermission) {
            photos = withContext(Dispatchers.IO) {
                loadGalleryPhotos(context, limit = Int.MAX_VALUE).toImmutableList()
            }
        }
    }
    return GalleryPhotosState(
        hasPermission = hasPermission,
        photos = photos,
        onRequestPermission = { permissionLauncher.launch(requiredGalleryPermissions()) },
    )
}

/**
 * A row where the 5 most recent photos are visible, and which scrolls to the older ones.
 */
@Composable
internal fun GalleryPhotoCarousel(
    gallery: GalleryPhotosState,
    onPhotoSelected: (Uri) -> Unit,
    onOpenFullGallery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!gallery.hasPermission) {
        GalleryPermissionRow(gallery.onRequestPermission, modifier)
        return
    }
    val spacing = 6.dp
    val horizontalPadding = 12.dp
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val tileSize = ((maxWidth - horizontalPadding * 2 - spacing * (VISIBLE_PHOTOS_IN_CAROUSEL - 1)) / VISIBLE_PHOTOS_IN_CAROUSEL)
            .coerceIn(52.dp, 96.dp)
        LazyRow(
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(spacing),
        ) {
            items(items = gallery.photos, key = { it.id }) { photo ->
                GalleryPhotoTile(
                    photo = photo,
                    onClick = { onPhotoSelected(photo.uri) },
                    modifier = Modifier
                        .size(tileSize)
                        .clip(RoundedCornerShape(10.dp)),
                )
            }
            item(key = "open_full_gallery") {
                Box(
                    modifier = Modifier
                        .size(tileSize)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ElementTheme.colors.bgSubtleSecondary)
                        .clickable(onClick = onOpenFullGallery),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(CompoundIcons.Image(), contentDescription = stringResource(CommonStrings.screen_room_quick_gallery_more))
                }
            }
        }
    }
}

/**
 * All the photos of the device, on an opaque background.
 */
@Composable
internal fun FullGalleryView(
    gallery: GalleryPhotosState,
    onPhotoSelected: (Uri) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ElementTheme.colors.bgCanvasDefault)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(onClose) {
                    detectVerticalDragGestures { _, dragAmount -> if (dragAmount > 8.dp.toPx()) onClose() }
                }
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(CompoundIcons.ChevronDown(), contentDescription = stringResource(CommonStrings.action_close))
            }
            Text(
                text = stringResource(CommonStrings.screen_room_quick_gallery_more),
                style = ElementTheme.typography.fontHeadingSmMedium,
                color = ElementTheme.colors.textPrimary,
            )
        }
        if (!gallery.hasPermission) {
            GalleryPermissionRow(gallery.onRequestPermission)
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(GALLERY_COLUMNS),
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(items = gallery.photos, key = { it.id }) { photo ->
                GalleryPhotoTile(
                    photo = photo,
                    onClick = { onPhotoSelected(photo.uri) },
                    modifier = Modifier.aspectRatio(1f),
                )
            }
        }
    }
}

@Composable
private fun GalleryPhotoTile(
    photo: QuickGalleryPhoto,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    AsyncImage(
        model = remember(photo) { ImageRequest.Builder(context).data(photo.uri).size(320).build() },
        contentDescription = stringResource(CommonStrings.common_image),
        contentScale = ContentScale.Crop,
        modifier = modifier
            .background(ElementTheme.colors.bgSubtleSecondary)
            .clickable(onClick = onClick),
    )
}

@Composable
private fun GalleryPermissionRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ElementTheme.colors.bgSubtleSecondary)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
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
}
