/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.location.api.internal

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class OpenFreeMapFallbackTest {
    @Test
    fun `openFreeMapStyleUrl - returns liberty for light and dark for dark mode`() {
        assertThat(openFreeMapStyleUrl(darkMode = false)).isEqualTo("https://tiles.openfreemap.org/styles/liberty")
        assertThat(openFreeMapStyleUrl(darkMode = true)).isEqualTo("https://tiles.openfreemap.org/styles/dark")
    }

    @Test
    fun `osmTileCoordinates - equator prime meridian at zoom 1`() {
        val coord = osmTileCoordinates(lat = 0.0, lon = 0.0, zoom = 1)
        assertThat(coord.zoom).isEqualTo(1)
        assertThat(coord.x).isEqualTo(1)
        assertThat(coord.y).isEqualTo(1)
        assertThat(coord.fracX).isWithin(1e-6).of(0.0)
        assertThat(coord.fracY).isWithin(1e-6).of(0.0)
        assertThat(coord.tileUrl()).isEqualTo("https://tile.openstreetmap.org/1/1/1.png")
    }

    @Test
    fun `osmTileCoordinates - Vienna coordinates at zoom 15`() {
        val coord = osmTileCoordinates(lat = 48.2082, lon = 16.3738, zoom = 15)
        assertThat(coord.zoom).isEqualTo(15)
        assertThat(coord.x).isEqualTo(17874)
        assertThat(coord.y).isEqualTo(11362)
        assertThat(coord.fracX).isAtLeast(0.0)
        assertThat(coord.fracX).isAtMost(1.0)
        assertThat(coord.fracY).isAtLeast(0.0)
        assertThat(coord.fracY).isAtMost(1.0)
        assertThat(coord.tileUrl()).isEqualTo("https://tile.openstreetmap.org/15/17874/11362.png")
    }

    @Test
    fun `osmTileCoordinates - clamps zoom and latitude and wraps antimeridian`() {
        val clampedHigh = osmTileCoordinates(lat = 90.0, lon = 180.0, zoom = 30)
        assertThat(clampedHigh.zoom).isEqualTo(19)
        assertThat(clampedHigh.y).isEqualTo(0)
        // North pole tile has no tile above it (dy = -1)
        assertThat(clampedHigh.tileUrl(dy = -1)).isNull()

        val clampedLow = osmTileCoordinates(lat = -90.0, lon = -180.0, zoom = 0)
        assertThat(clampedLow.zoom).isEqualTo(1)
        assertThat(clampedLow.x).isEqualTo(0)
        // Wrapping west from x = 0 at zoom 1 lands on x = 1
        assertThat(clampedLow.tileUrl(dx = -1, dy = 0)).isEqualTo("https://tile.openstreetmap.org/1/1/1.png")
    }
}
