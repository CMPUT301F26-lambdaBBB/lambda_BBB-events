package com.example.lambda_bbb_events.view.ui.components.map

import android.graphics.PointF
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.lambda_bbb_events.model.campsite.GeoPoint
import com.example.lambda_bbb_events.model.campsite.SearchArea
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon

/*
 * The OpenStreetMap version of AreaMap, drawn natively with MapLibre. The circle is a polygon
 * layer under the marker layer.
 *
 * Outstanding issues: None known.
 */

/** The ID of the source that holds the area's circle. */
private const val AREA = "area"

/** The ID of the layer that fills the area's circle. */
private const val AREA_FILL = "area-fill"

/** The ID of the layer that outlines the area's circle. */
private const val AREA_OUTLINE = "area-outline"

/** Nothing, for clearing a source when no area is chosen. */
private val NOTHING: FeatureCollection = FeatureCollection.fromFeatures(emptyList())

/** The same place as a MapLibre location. */
private fun GeoPoint.toOsmLatLng(): LatLng = LatLng(latitude, longitude)

/**
 * Converts between places and pixels on an OpenStreetMap map.
 */
private class OsmProjector(private val map: MapLibreMap) : MapProjector {

    override fun toScreen(point: GeoPoint): Offset =
        map.projection.toScreenLocation(point.toOsmLatLng()).let { Offset(it.x, it.y) }

    override fun toPoint(screen: Offset): GeoPoint =
        map.projection.fromScreenLocation(PointF(screen.x, screen.y)).let { GeoPoint(it.latitude, it.longitude) }
}

/**
 * The sources an OpenStreetMap map draws an area with: the circle, and the marker at its centre.
 */
private class OsmAreaSources(private val circle: GeoJsonSource, private val marker: GeoJsonSource) {

    /** Draws [area] on the map, or clears it if [area] is `null`. */
    fun show(area: SearchArea?) {
        if (area == null) {
            circle.setGeoJson(NOTHING)
            marker.setGeoJson(NOTHING)
            return
        }
        circle.setGeoJson(Polygon.fromLngLats(listOf(area.outline().map { Point.fromLngLat(it.longitude, it.latitude) })))
        marker.setGeoJson(markerPoint(area.center.latitude, area.center.longitude))
    }

    companion object {
        /**
         * Adds the circle's source and layers to [map], under the marker layer so the centre
         * marker is drawn on top.
         *
         * @param marker The map's marker source, which shows the centre.
         * @param color Colour of the circle's outline and, faded, its fill.
         */
        fun addTo(map: MapLibreMap, marker: GeoJsonSource, color: Int): OsmAreaSources {
            val circle = GeoJsonSource(AREA)
            map.style?.apply {
                addSource(circle)
                addLayerBelow(FillLayer(AREA_FILL, AREA).withProperties(fillColor(color), fillOpacity(AREA_FILL_ALPHA)), MARKERS)
                addLayerBelow(LineLayer(AREA_OUTLINE, AREA).withProperties(lineColor(color), lineWidth(AREA_STROKE_WIDTH / 2)), MARKERS)
            }
            return OsmAreaSources(circle, marker)
        }
    }
}

/**
 * Moves [map] so the whole of [area] is in view.
 *
 * @param paddingPx Space kept between the circle and the edge of the map.
 */
private fun frameOsmArea(map: MapLibreMap, area: SearchArea, paddingPx: Int) {
    val bounds = LatLngBounds.Builder()
    area.extremes().forEach { bounds.include(it.toOsmLatLng()) }
    map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(), paddingPx))
}

/**
 * The OpenStreetMap version of [AreaMap]. The map frames the area when it opens, if one was
 * already chosen, and the resize handle is drawn over it once it is ready.
 *
 * @param area The chosen area, or `null` if none is chosen yet.
 * @param onAreaChange Called with the new area each time it is placed, moved or resized.
 * @param modifier Sets the size and shape of the map.
 */
@Composable
internal fun OpenStreetAreaMap(
    area: SearchArea?,
    onAreaChange: (SearchArea) -> Unit,
    modifier: Modifier
) {
    val currentArea by rememberUpdatedState(area)
    val currentOnAreaChange by rememberUpdatedState(onAreaChange)
    val paddingPx = with(LocalDensity.current) { BOUNDS_PADDING.dp.roundToPx() }
    val color = MaterialTheme.colorScheme.primary.toArgb()
    var sources by remember { mutableStateOf<OsmAreaSources?>(null) }
    var projector by remember { mutableStateOf<OsmProjector?>(null) }
    var cameraMoves by remember { mutableIntStateOf(0) }
    var widthPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(sources, area) {
        sources?.show(area)
    }

    val start = CameraPosition.Builder()
        .target((area?.center ?: AREA_MAP_START).toOsmLatLng())
        .zoom(AREA_MAP_START_ZOOM.toDouble())
        .build()
    OsmMap(
        start = start,
        modifier = modifier.onSizeChanged { widthPx = it.width },
        overlay = {
            projector?.let {
                key(cameraMoves) {
                    AreaResizeHandle(area, it, onAreaChange)
                }
            }
        }
    ) { map, marker ->
        val mapProjector = OsmProjector(map)
        sources = OsmAreaSources.addTo(map, marker, color)
        map.addOnCameraMoveListener { cameraMoves++ }
        map.addOnMapClickListener { location ->
            val tap = GeoPoint(location.latitude, location.longitude)
            currentOnAreaChange(areaAfterTap(tap, currentArea, mapProjector, widthPx))
            true
        }
        currentArea?.let { frameOsmArea(map, it, paddingPx) }
        projector = mapProjector
    }
}
