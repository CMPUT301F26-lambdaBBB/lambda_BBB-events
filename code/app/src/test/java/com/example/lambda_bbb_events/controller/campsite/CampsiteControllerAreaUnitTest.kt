package com.example.lambda_bbb_events.controller.campsite

import com.example.lambda_bbb_events.model.campsite.Campsite
import com.example.lambda_bbb_events.model.campsite.CampsiteStore
import com.example.lambda_bbb_events.model.campsite.GeoPoint
import com.example.lambda_bbb_events.model.campsite.SearchArea
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/*
 * Unit tests for CampsiteController filtering campsites by an area on the map.
 *
 * Outstanding issues: None known.
 */

/**
 * Tests [CampsiteController] filtering campsites by an area on the map.
 */
class CampsiteControllerAreaUnitTest {
    private val store = mockk<CampsiteStore>()
    private lateinit var controller: CampsiteController

    private val calgary = GeoPoint(51.0447, -114.0719)

    private val banffSite = Campsite(
        campsiteId = "banff",
        campsiteName = "Tunnel Mountain",
        address = "Banff",
        latitude = 51.1784,
        longitude = -115.5708
    )
    private val jasperSite = Campsite(
        campsiteId = "jasper",
        campsiteName = "Whistlers",
        address = "Jasper",
        latitude = 52.8737,
        longitude = -118.0814
    )
    private val unlocatedSite = Campsite(
        campsiteId = "unlocated",
        campsiteName = "Somewhere",
        address = "Banff"
    )

    @Before
    fun setup() {
        val campsites = listOf(banffSite, jasperSite, unlocatedSite).associateBy { it.campsiteId }
        every { store.campsites } returns campsites.toMutableMap()
        controller = CampsiteController(store, scope = TestScope())
    }

    private fun Map<String, Campsite>.ids() = keys.sorted()

    @Test
    fun areaKeepsOnlyCampsitesInsideIt() {
        val results = controller.applyFilters(area = SearchArea.of(calgary, 150.0))

        assertEquals(listOf("banff"), results.ids())
    }

    @Test
    fun largerAreaKeepsMoreCampsites() {
        val results = controller.applyFilters(area = SearchArea.of(calgary, 450.0))

        assertEquals(listOf("banff", "jasper"), results.ids())
    }

    @Test
    fun campsitesWithoutLocationAreLeftOutOfAnArea() {
        val results = controller.applyFilters(area = SearchArea.of(calgary, SearchArea.MAX_RADIUS_KM))

        assertEquals(listOf("banff", "jasper"), results.ids())
    }

    @Test
    fun noAreaKeepsEveryCampsite() {
        assertEquals(listOf("banff", "jasper", "unlocated"), controller.applyFilters().ids())
    }

    @Test
    fun areaCombinesWithTheTextLocationFilter() {
        val results = controller.applyFilters(location = "Jasper", area = SearchArea.of(calgary, 150.0))

        assertEquals(emptyList<String>(), results.ids())
    }

    @Test
    fun clearingFiltersRemovesTheArea() {
        controller.applyFilters(area = SearchArea.of(calgary, 150.0))
        controller.clearFilters()

        assertNull(controller.filters.area)
        assertEquals(listOf("banff", "jasper", "unlocated"), controller.filteredCampsites.ids())
    }
}
