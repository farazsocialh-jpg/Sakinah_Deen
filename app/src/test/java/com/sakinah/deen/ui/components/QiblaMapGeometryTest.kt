package com.sakinah.deen.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QiblaMapGeometryTest {

    @Test
    fun tileAnchorPutsCoordinatesInsideTheCentreTile() {
        val anchor = osmTileAnchor(25.2048, 55.2708, 17)
        val tileCount = 1 shl 17
        assertTrue(anchor.centerTileX in 0 until tileCount)
        assertTrue(anchor.centerTileY in 0 until tileCount)
        assertTrue(anchor.fractionXPx in 0f..256f)
        assertTrue(anchor.fractionYPx in 0f..256f)
    }

    @Test
    fun gridContainsNineTilesIncludingTheCentre() {
        val anchor = osmTileAnchor(25.2048, 55.2708, 17)
        val specs = osmTileSpecs(anchor)
        assertEquals(9, specs.size)
        assertEquals(1, specs.count { it.x == anchor.centerTileX && it.y == anchor.centerTileY })
    }

    @Test
    fun zoomLevelRecomputesTileIndicesAndUrls() {
        val z15 = osmTileAnchor(25.2048, 55.2708, 15)
        val z19 = osmTileAnchor(25.2048, 55.2708, 19)
        assertTrue(z19.centerTileX > z15.centerTileX)
        assertTrue(z19.centerTileY > z15.centerTileY)
        val specs = osmTileSpecs(z19, zoom = 19)
        assertEquals(9, specs.size)
        assertTrue(specs.all { it.zoom == 19 && it.url.startsWith("https://tile.openstreetmap.org/19/") })
    }

    @Test
    fun tileUrlUsesAsciiDigits() {
        assertEquals(
            "https://tile.openstreetmap.org/17/123/456.png",
            OsmTileSpec(123, 456).url
        )
    }

    @Test
    fun antimeridianDeltaUsesTheNearestWrappedTile() {
        val tileCount = 1 shl 17
        assertEquals(-1, wrappedTileDelta(tileCount - 1, 0))
        assertEquals(1, wrappedTileDelta(0, tileCount - 1))
    }

    @Test
    fun alignmentUsesTheShortestAngularDistance() {
        assertEquals(0f, angularDistanceDeg(10f, 10f), 0.0001f)
        assertEquals(5f, angularDistanceDeg(5f, 0f), 0.0001f)
        assertEquals(10f, angularDistanceDeg(355f, 5f), 0.0001f)
        assertTrue(angularDistanceDeg(356f, 0f) <= 5f)
        assertTrue(angularDistanceDeg(6f, 0f) > 5f)
    }
}
