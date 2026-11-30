package com.example.lambda_bbb_events.view.ui.components.map

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.lambda_bbb_events.model.campsite.GeoPoint
import com.example.lambda_bbb_events.model.campsite.SearchArea
import com.example.lambda_bbb_events.model.services.MapFallback
import com.example.lambda_bbb_events.model.services.MapProvider
import kotlin.math.roundToInt

/*
 * Provides a map for choosing an area to filter campsites by. Tapping the map places the
 * area's centre, and dragging the handle on its edge resizes it. The Google and OpenStreetMap
 * versions are in GoogleAreaMap.kt and OpenStreetAreaMap.kt.
 *
 * Outstanding issues: None known.
 */

/** Where the map looks before an area is chosen, the same place as the location picker. */
internal val AREA_MAP_START = GeoPoint(51.1869, -115.5323)

/** Zoom used before an area is chosen, far enough out to show a region. */
internal const val AREA_MAP_START_ZOOM = 6

/** Opacity of the area's fill, so the map under it stays readable. */
internal const val AREA_FILL_ALPHA = 0.15f

/** Width of the area's outline in pixels. */
internal const val AREA_STROKE_WIDTH = 4f

/** How much of the map's width a new area's radius takes, so its handle starts on screen. */
private const val NEW_AREA_WIDTH_FRACTION = 0.25f

/** Size of the resize handle, big enough to grab with a finger. */
private val HANDLE_SIZE = 28.dp

/** Width of the coloured ring around the resize handle. */
private val HANDLE_BORDER = 3.dp

/**
 * Converts between places and pixels on a map, so things drawn over the map can follow it.
 */
internal interface MapProjector {

    /** Where [point] is on the map, in pixels from its top left, or `null` before the map is ready. */
    fun toScreen(point: GeoPoint): Offset?

    /** The place at [screen] pixels from the map's top left, or `null` before the map is ready. */
    fun toPoint(screen: Offset): GeoPoint?
}

/**
 * Displays a map for choosing a circular area.
 *
 * Tapping the map places a marker with a circle around it, or moves the circle there if one is
 * already placed. Dragging the handle on the circle's edge resizes it. The map is Google's, or
 * OpenStreetMap's when there is no Google API key.
 *
 * @param area The chosen area, or `null` if none is chosen yet.
 * @param onAreaChange Called with the new area each time it is placed, moved or resized.
 * @param modifier Modifier for styling and layout.
 * @param height Height of the map.
 */
@Composable
fun AreaMap(
    area: SearchArea?,
    onAreaChange: (SearchArea) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 260.dp
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .testTag("areaMap"),
        shape = RoundedCornerShape(12.dp)
    ) {
        when (MapFallback.shared.mapProvider) {
            MapProvider.GOOGLE -> GoogleAreaMap(area, onAreaChange, Modifier.fillMaxSize())
            MapProvider.OPEN_STREET_MAP -> OpenStreetAreaMap(area, onAreaChange, Modifier.fillMaxSize())
        }
    }
}

/**
 * Finds the area after the map is tapped at [tap]: the current area moved there, or a new one
 * there whose radius is a quarter of the map's width.
 *
 * @param current The area before the tap, or `null` if none was chosen.
 * @param projector Measures the map, to size a new area.
 * @param mapWidthPx The map's width in pixels.
 */
internal fun areaAfterTap(
    tap: GeoPoint,
    current: SearchArea?,
    projector: MapProjector,
    mapWidthPx: Int
): SearchArea = current?.movedTo(tap) ?: SearchArea.of(tap, newAreaRadiusKm(tap, projector, mapWidthPx))

/**
 * The radius for a new area at [center]: the distance covered by a quarter of the map's width,
 * or [SearchArea.DEFAULT_RADIUS_KM] if the map cannot be measured yet.
 */
private fun newAreaRadiusKm(center: GeoPoint, projector: MapProjector, mapWidthPx: Int): Double {
    val centerOnScreen = projector.toScreen(center) ?: return SearchArea.DEFAULT_RADIUS_KM
    val edgeOnScreen = centerOnScreen + Offset(mapWidthPx * NEW_AREA_WIDTH_FRACTION, 0f)
    val edge = projector.toPoint(edgeOnScreen) ?: return SearchArea.DEFAULT_RADIUS_KM
    return center.distanceKmTo(edge)
}

/**
 * Draws the resize handle on [area]'s edge, over the map. Callers must recompose it whenever
 * the map moves, so the handle stays on the edge.
 *
 * @param area The area to resize, or `null` to draw nothing.
 * @param projector Places the handle and converts drags back to places.
 * @param onAreaChange Called with the resized area while the handle is dragged.
 */
@Composable
internal fun AreaResizeHandle(
    area: SearchArea?,
    projector: MapProjector,
    onAreaChange: (SearchArea) -> Unit
) {
    if (area == null) return
    val position = projector.toScreen(area.edge) ?: return
    RadiusHandle(position) { screen ->
        projector.toPoint(screen)?.let { onAreaChange(area.resizedTo(it)) }
    }
}

/**
 * A round handle centred on [position] that reports where it is dragged to.
 *
 * @param position Where the handle is, in pixels from the map's top left.
 * @param onDragTo Called with the handle's new position, in the same pixels, while it is dragged.
 */
@Composable
private fun RadiusHandle(position: Offset, onDragTo: (Offset) -> Unit) {
    val currentPosition by rememberUpdatedState(position)
    val currentOnDragTo by rememberUpdatedState(onDragTo)
    val halfSizePx = with(LocalDensity.current) { HANDLE_SIZE.toPx() / 2 }

    Box(
        modifier = Modifier
            .offset { IntOffset((position.x - halfSizePx).roundToInt(), (position.y - halfSizePx).roundToInt()) }
            .size(HANDLE_SIZE)
            .background(Color.White, CircleShape)
            .border(HANDLE_BORDER, MaterialTheme.colorScheme.primary, CircleShape)
            .pointerInput(Unit) {
                detectDragGestures { change, drag ->
                    change.consume()
                    currentOnDragTo(currentPosition + drag)
                }
            }
            .testTag("areaRadiusHandle")
    )
}
