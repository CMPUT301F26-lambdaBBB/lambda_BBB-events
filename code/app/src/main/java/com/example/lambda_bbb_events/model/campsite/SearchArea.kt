package com.example.lambda_bbb_events.model.campsite

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Describes a circle on the map that campsites can be filtered by.
 *
 * Outstanding issues: None known.
 */

/**
 * A point on Earth.
 *
 * @property latitude Degrees north of the equator.
 * @property longitude Degrees east of Greenwich.
 */
data class GeoPoint(val latitude: Double, val longitude: Double) {

    /**
     * Finds the distance to [other] along Earth's surface, using the haversine formula.
     *
     * @return The distance in kilometres.
     */
    fun distanceKmTo(other: GeoPoint): Double {
        val dLat = Math.toRadians(other.latitude - latitude)
        val dLon = Math.toRadians(other.longitude - longitude)
        val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(latitude)) * cos(Math.toRadians(other.latitude)) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_KM * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    /**
     * Finds the point reached by travelling [distanceKm] from here along Earth's surface.
     *
     * @param distanceKm How far to travel, in kilometres.
     * @param bearingDegrees The direction to travel, in degrees clockwise from north.
     * @return The point reached, with its longitude between -180 and 180.
     */
    fun destination(distanceKm: Double, bearingDegrees: Double): GeoPoint {
        val angle = distanceKm / EARTH_RADIUS_KM
        val bearing = Math.toRadians(bearingDegrees)
        val lat1 = Math.toRadians(latitude)
        val lat2 = asin(sin(lat1) * cos(angle) + cos(lat1) * sin(angle) * cos(bearing))
        val lon2 = Math.toRadians(longitude) +
                atan2(sin(bearing) * sin(angle) * cos(lat1), cos(angle) - sin(lat1) * sin(lat2))
        return GeoPoint(Math.toDegrees(lat2), normalizeLongitude(Math.toDegrees(lon2)))
    }

    companion object {
        /** Earth's mean radius in kilometres. */
        const val EARTH_RADIUS_KM = 6371.0

        /** Wraps [degrees] into the range -180 to 180. */
        private fun normalizeLongitude(degrees: Double): Double = ((degrees + 540.0) % 360.0) - 180.0
    }
}

/**
 * A circle on the map that campsites must be inside to match the filter.
 *
 * Create one with [of], which keeps the radius between [MIN_RADIUS_KM] and [MAX_RADIUS_KM].
 *
 * @property center The middle of the circle.
 * @property radiusKm How far the circle reaches from [center], in kilometres.
 */
data class SearchArea(val center: GeoPoint, val radiusKm: Double) {

    /** The point on the circle's edge due east of [center], where its resize handle sits. */
    val edge: GeoPoint
        get() = center.destination(radiusKm, EAST)

    /**
     * Checks whether [campsite] is inside the circle, counting its edge. Campsites without a
     * location never are. Distances within [EDGE_TOLERANCE_KM] of the edge count as on it, so
     * rounding cannot leave out a campsite exactly on the edge.
     */
    fun contains(campsite: Campsite): Boolean =
        campsite.hasLocation() &&
                center.distanceKmTo(GeoPoint(campsite.latitude, campsite.longitude)) <= radiusKm + EDGE_TOLERANCE_KM

    /** The same circle moved so its middle is at [newCenter]. */
    fun movedTo(newCenter: GeoPoint): SearchArea = copy(center = newCenter)

    /** The same circle resized so its edge passes through [edgePoint], within the allowed radii. */
    fun resizedTo(edgePoint: GeoPoint): SearchArea = of(center, center.distanceKmTo(edgePoint))

    /**
     * Points evenly spaced around the circle's edge, for drawing it. The first point is repeated
     * at the end so the outline is closed.
     *
     * @param points How many different points to use.
     */
    fun outline(points: Int = OUTLINE_POINTS): List<GeoPoint> =
        (0..points).map { center.destination(radiusKm, FULL_TURN * it / points) }

    /** The circle's northernmost, easternmost, southernmost and westernmost points, for framing it. */
    fun extremes(): List<GeoPoint> =
        listOf(NORTH, EAST, SOUTH, WEST).map { center.destination(radiusKm, it) }

    companion object {
        /** The smallest radius in kilometres. */
        const val MIN_RADIUS_KM = 1.0

        /** The largest radius in kilometres. */
        const val MAX_RADIUS_KM = 500.0

        /** The radius used when the map cannot measure a better one. */
        const val DEFAULT_RADIUS_KM = 25.0

        /** How far past the edge, in kilometres, still counts as on it: one millimetre. */
        const val EDGE_TOLERANCE_KM = 1e-6

        /** How many points [outline] uses by default, enough to look round on a phone. */
        const val OUTLINE_POINTS = 64

        private const val NORTH = 0.0
        private const val EAST = 90.0
        private const val SOUTH = 180.0
        private const val WEST = 270.0
        private const val FULL_TURN = 360.0

        /**
         * Creates a circle, keeping [radiusKm] between [MIN_RADIUS_KM] and [MAX_RADIUS_KM].
         */
        fun of(center: GeoPoint, radiusKm: Double): SearchArea =
            SearchArea(center, radiusKm.coerceIn(MIN_RADIUS_KM, MAX_RADIUS_KM))
    }
}
