package com.example.lambda_bbb_events.model.campsite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/*
 * Unit tests for GeoPoint distances and SearchArea checks, resizing and outlines.
 *
 * Outstanding issues: None known.
 */

/**
 * Tests [GeoPoint] distances and [SearchArea] checks, resizing, and outlines.
 */
class SearchAreaUnitTest {
    private val edmonton = GeoPoint(53.5461, -113.4938)
    private val calgary = GeoPoint(51.0447, -114.0719)
    private val banff = GeoPoint(51.1784, -115.5708)

    private fun campsiteAt(point: GeoPoint) = Campsite(
        campsiteId = "site",
        latitude = point.latitude,
        longitude = point.longitude
    )

    @Test
    fun distanceBetweenCitiesMatchesTheMap() {
        assertEquals(280.0, edmonton.distanceKmTo(calgary), 5.0)
        assertEquals(105.0, calgary.distanceKmTo(banff), 5.0)
    }

    @Test
    fun distanceToItselfIsZero() {
        assertEquals(0.0, banff.distanceKmTo(banff), 1e-9)
    }

    @Test
    fun destinationIsTheGivenDistanceAway() {
        for (bearing in listOf(0.0, 45.0, 90.0, 180.0, 270.0)) {
            assertEquals(50.0, banff.distanceKmTo(banff.destination(50.0, bearing)), 1e-6)
        }
    }

    @Test
    fun destinationWrapsAcrossTheDateLine() {
        val point = GeoPoint(0.0, 179.9).destination(50.0, 90.0)
        assertTrue(point.longitude in -180.0..-179.0)
    }

    @Test
    fun containsCampsitesInsideTheCircleOnly() {
        val area = SearchArea.of(calgary, 150.0)

        assertTrue(area.contains(campsiteAt(banff)))
        assertFalse(area.contains(campsiteAt(edmonton)))
    }

    @Test
    fun campsiteOnTheEdgeIsInside() {
        val area = SearchArea.of(calgary, 100.0)

        assertTrue(area.contains(campsiteAt(area.edge)))
    }

    @Test
    fun campsiteWithoutLocationIsNeverInside() {
        val area = SearchArea.of(GeoPoint(0.0, 0.0), SearchArea.MAX_RADIUS_KM)

        assertFalse(area.contains(campsiteAt(GeoPoint(0.0, 0.0))))
    }

    @Test
    fun radiusIsKeptWithinLimits() {
        assertEquals(SearchArea.MIN_RADIUS_KM, SearchArea.of(banff, 0.01).radiusKm, 0.0)
        assertEquals(SearchArea.MAX_RADIUS_KM, SearchArea.of(banff, 10_000.0).radiusKm, 0.0)
    }

    @Test
    fun resizingMakesTheEdgePassThroughThePoint() {
        val area = SearchArea.of(calgary, 10.0).resizedTo(banff)

        assertEquals(calgary.distanceKmTo(banff), area.radiusKm, 1e-9)
        assertEquals(calgary, area.center)
    }

    @Test
    fun resizingIsKeptWithinLimits() {
        val area = SearchArea.of(calgary, 10.0)

        assertEquals(SearchArea.MIN_RADIUS_KM, area.resizedTo(calgary).radiusKm, 0.0)
        assertEquals(SearchArea.MAX_RADIUS_KM, area.resizedTo(GeoPoint(-calgary.latitude, 60.0)).radiusKm, 0.0)
    }

    @Test
    fun movingKeepsTheRadius() {
        val area = SearchArea.of(calgary, 42.0).movedTo(banff)

        assertEquals(banff, area.center)
        assertEquals(42.0, area.radiusKm, 0.0)
    }

    @Test
    fun edgeIsDueEastAtTheRadius() {
        val area = SearchArea.of(calgary, 30.0)

        assertEquals(30.0, calgary.distanceKmTo(area.edge), 1e-6)
        assertEquals(calgary.latitude, area.edge.latitude, 0.01)
        assertTrue(area.edge.longitude > calgary.longitude)
    }

    @Test
    fun outlineIsClosedAndOnTheEdge() {
        val outline = SearchArea.of(banff, 20.0).outline(points = 16)

        assertEquals(17, outline.size)
        assertEquals(outline.first().latitude, outline.last().latitude, 1e-9)
        assertEquals(outline.first().longitude, outline.last().longitude, 1e-9)
        outline.forEach { assertEquals(20.0, banff.distanceKmTo(it), 1e-6) }
    }

    @Test
    fun extremesAreTheFourCompassPoints() {
        val extremes = SearchArea.of(banff, 20.0).extremes()

        assertEquals(4, extremes.size)
        assertTrue(extremes[0].latitude > banff.latitude)
        assertTrue(extremes[1].longitude > banff.longitude)
        assertTrue(extremes[2].latitude < banff.latitude)
        assertTrue(extremes[3].longitude < banff.longitude)
    }
}
