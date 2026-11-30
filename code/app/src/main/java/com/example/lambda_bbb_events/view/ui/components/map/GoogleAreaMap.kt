package com.example.lambda_bbb_events.view.ui.components.map

import android.graphics.Point
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.lambda_bbb_events.model.campsite.GeoPoint
import com.example.lambda_bbb_events.model.campsite.SearchArea
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.CameraPositionState
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.GoogleMapComposable
import com.google.maps.android.compose.MapEffect
import com.google.maps.android.compose.MapsComposeExperimentalApi
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import kotlin.math.roundToInt

/*
 * The Google version of AreaMap, using the native Maps SDK for Android.
 *
 * Outstanding issues: None known.
 */

/** Metres in a kilometre, for Google's circle radius. */
private const val METRES_PER_KM = 1000.0

/** The same place as a Google map location. */
private fun GeoPoint.toLatLng(): LatLng = LatLng(latitude, longitude)

/** The same place as a [GeoPoint]. */
private fun LatLng.toGeoPoint(): GeoPoint = GeoPoint(latitude, longitude)

/**
 * Converts between places and pixels on a Google map.
 *
 * @param state The map's camera, which gives its projection once the map is ready.
 */
private class GoogleProjector(private val state: CameraPositionState) : MapProjector {

    override fun toScreen(point: GeoPoint): Offset? =
        state.projection?.toScreenLocation(point.toLatLng())?.let { Offset(it.x.toFloat(), it.y.toFloat()) }

    override fun toPoint(screen: Offset): GeoPoint? =
        state.projection?.fromScreenLocation(Point(screen.x.roundToInt(), screen.y.roundToInt()))?.toGeoPoint()
}

/**
 * Moves [map] so the whole of [area] is in view.
 *
 * @param paddingPx Space kept between the circle and the edge of the map.
 */
private fun frameArea(map: GoogleMap, area: SearchArea, paddingPx: Int) {
    val bounds = LatLngBounds.builder()
    area.extremes().forEach { bounds.include(it.toLatLng()) }
    map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(), paddingPx))
}

/**
 * The circle and centre marker of [area] on a Google map.
 *
 * @param color Colour of the circle's outline and, faded, its fill.
 */
@Composable
@GoogleMapComposable
private fun GoogleAreaShape(area: SearchArea, color: Color) {
    Circle(
        center = area.center.toLatLng(),
        radius = area.radiusKm * METRES_PER_KM,
        fillColor = color.copy(alpha = AREA_FILL_ALPHA),
        strokeColor = color,
        strokeWidth = AREA_STROKE_WIDTH
    )
    Marker(
        state = rememberUpdatedMarkerState(area.center.toLatLng()),
        title = "Area centre",
        onClick = { true }
    )
}

/**
 * The Google version of [AreaMap]. The map frames the area once it loads, if one was already
 * chosen. The resize handle is drawn over it as soon as the map is attached, which is when taps
 * start working, without waiting for the tiles to finish loading.
 *
 * @param area The chosen area, or `null` if none is chosen yet.
 * @param onAreaChange Called with the new area each time it is placed, moved or resized.
 * @param modifier Sets the size and shape of the map.
 */
@OptIn(MapsComposeExperimentalApi::class)
@Composable
internal fun GoogleAreaMap(
    area: SearchArea?,
    onAreaChange: (SearchArea) -> Unit,
    modifier: Modifier
) {
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom((area?.center ?: AREA_MAP_START).toLatLng(), AREA_MAP_START_ZOOM.toFloat())
    }
    val projector = remember(cameraPositionState) { GoogleProjector(cameraPositionState) }
    val paddingPx = with(LocalDensity.current) { BOUNDS_PADDING.dp.roundToPx() }
    val color = MaterialTheme.colorScheme.primary
    var isLoaded by remember { mutableStateOf(false) }
    var widthPx by remember { mutableIntStateOf(0) }

    Box(modifier = modifier.onSizeChanged { widthPx = it.width }) {
        AppGoogleMap(
            cameraPositionState = cameraPositionState,
            modifier = Modifier.matchParentSize(),
            onMapClick = { onAreaChange(areaAfterTap(it.toGeoPoint(), area, projector, widthPx)) },
            onMapLoaded = { isLoaded = true }
        ) {
            MapEffect(isLoaded) { map ->
                if (isLoaded) {
                    area?.let { frameArea(map, it, paddingPx) }
                }
            }
            area?.let { GoogleAreaShape(it, color) }
        }
        key(cameraPositionState.position) {
            AreaResizeHandle(area, projector, onAreaChange)
        }
    }
}
