/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.location.api.internal

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import io.element.android.features.location.api.Location
import io.element.android.features.location.api.R
import io.element.android.libraries.designsystem.components.LocationPin
import io.element.android.libraries.designsystem.components.PinVariant
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.tan

private const val OSM_USER_AGENT = "ElementX-QuickMe/1.0 (Android; +https://github.com/BierDav/element-x-android)"
private const val OSM_MIN_ZOOM = 1
private const val OSM_MAX_ZOOM = 19
private const val OSM_MAX_LATITUDE = 85.0511
private val OSM_TILE_SIZE = 256.dp

internal data class OsmTileCoord(
    val x: Int,
    val y: Int,
    val fracX: Double,
    val fracY: Double,
    val zoom: Int,
) {
    fun tileUrl(dx: Int = 0, dy: Int = 0): String? {
        val tileCount = 1 shl zoom
        val ty = y + dy
        if (ty < 0 || ty >= tileCount) return null
        val tx = ((x + dx) % tileCount + tileCount) % tileCount
        return "https://tile.openstreetmap.org/$zoom/$tx/$ty.png"
    }
}

internal fun osmTileCoordinates(
    lat: Double,
    lon: Double,
    zoom: Int,
): OsmTileCoord {
    val clampedZoom = zoom.coerceIn(OSM_MIN_ZOOM, OSM_MAX_ZOOM)
    val clampedLat = lat.coerceIn(-OSM_MAX_LATITUDE, OSM_MAX_LATITUDE)
    val normalizedLon = ((lon + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
    val tileCount = 1 shl clampedZoom
    val n = tileCount.toDouble()
    val xExact = (normalizedLon + 180.0) / 360.0 * n
    val latRad = Math.toRadians(clampedLat)
    val yExact = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
    val xFloor = floor(xExact).toInt().coerceIn(0, tileCount - 1)
    val yFloor = floor(yExact).toInt().coerceIn(0, tileCount - 1)
    return OsmTileCoord(
        x = xFloor,
        y = yFloor,
        fracX = (xExact - xFloor).coerceIn(0.0, 1.0),
        fracY = (yExact - yFloor).coerceIn(0.0, 1.0),
        zoom = clampedZoom,
    )
}

/**
 * Renders a static map preview using a 3x3 OpenStreetMap slippy tile mosaic centered on [location].
 * Used as a keyless fallback when no MapTiler API key is configured.
 */
@Composable
internal fun OpenStreetMapStaticTileView(
    location: Location,
    zoom: Double,
    pinVariant: PinVariant,
    contentDescription: String?,
    width: Dp,
    height: Dp,
    darkMode: Boolean,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val tileZoom = remember(zoom) { zoom.roundToInt().coerceIn(OSM_MIN_ZOOM, OSM_MAX_ZOOM) }
    val coord = remember(location.lat, location.lon, tileZoom) {
        osmTileCoordinates(lat = location.lat, lon = location.lon, zoom = tileZoom)
    }
    val tileSizePx = with(density) { OSM_TILE_SIZE.toPx() }
    val shiftOffset = remember(coord, tileSizePx) {
        IntOffset(
            x = ((0.5 - coord.fracX) * tileSizePx).roundToInt(),
            y = ((0.5 - coord.fracY) * tileSizePx).roundToInt(),
        )
    }
    val headers = remember {
        NetworkHeaders.Builder()
            .set("User-Agent", OSM_USER_AGENT)
            .build()
    }

    Box(
        modifier = Modifier
            .size(width = width, height = height)
            .clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        // Blurred map fallback while tiles load or when offline
        Image(
            painter = painterResource(R.drawable.blurred_map),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(width = width, height = height),
        )

        Column(
            modifier = Modifier
                .requiredSize(OSM_TILE_SIZE * 3)
                .offset { shiftOffset },
        ) {
            for (dy in -1..1) {
                Row {
                    for (dx in -1..1) {
                        val tileUrl = coord.tileUrl(dx = dx, dy = dy)
                        if (tileUrl != null) {
                            val request = remember(tileUrl) {
                                ImageRequest.Builder(context)
                                    .data(tileUrl)
                                    .httpHeaders(headers)
                                    .build()
                            }
                            AsyncImage(
                                model = request,
                                contentDescription = null,
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.size(OSM_TILE_SIZE),
                            )
                        } else {
                            Box(modifier = Modifier.size(OSM_TILE_SIZE))
                        }
                    }
                }
            }
        }

        if (darkMode) {
            Box(
                modifier = Modifier
                    .size(width = width, height = height)
                    .background(Color.Black.copy(alpha = 0.25f)),
            )
        }

        LocationPin(
            variant = pinVariant,
            modifier = Modifier.centerBottomEdge(this),
        )
    }
}
