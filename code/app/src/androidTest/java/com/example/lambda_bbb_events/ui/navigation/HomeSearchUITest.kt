package com.example.lambda_bbb_events.ui.navigation

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lambda_bbb_events.controller.AppControllers
import com.example.lambda_bbb_events.controller.campsite.CampsiteController
import com.example.lambda_bbb_events.model.campsite.Campsite
import com.example.lambda_bbb_events.model.campsite.CampsiteStore
import com.example.lambda_bbb_events.view.ui.user_screens.explore.ExploreDefaultScreen
import com.example.lambda_bbb_events.view.ui.user_screens.home.HomeScreen
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.unmockkAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/*
 * UI tests for searching campsites from the home screen (US 01.01.01).
 *
 * Outstanding issues: None known.
 */

/**
 * Tests searching from the home screen, which opens the explore screen with the results, using
 * a real [CampsiteController] over three campsites.
 */
@RunWith(AndroidJUnit4::class)
class HomeSearchUITest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var navController: NavHostController

    private val campsites = listOf(
        Campsite(campsiteId = "lake", campsiteName = "Lakeside Retreat", address = "Banff"),
        Campsite(campsiteId = "forest", campsiteName = "Forest Hideout", address = "Jasper"),
        Campsite(campsiteId = "meadow", campsiteName = "Meadow Field", address = "Canmore")
    ).associateBy { it.campsiteId }.toMutableMap()

    @Before
    fun setup() {
        val store = mockk<CampsiteStore>(relaxed = true)
        every { store.campsites } returns campsites
        val campsiteController = CampsiteController(store, scope = CoroutineScope(Dispatchers.Unconfined))
        val controllers = mockk<AppControllers>(relaxed = true)
        every { controllers.campsites } returns campsiteController

        composeTestRule.setContent {
            navController = rememberNavController()
            NavHost(navController, startDestination = "home") {
                composable("home") { HomeScreen(navController, controllers) }
                composable("explore_default") { ExploreDefaultScreen(navController, controllers) }
            }
        }
    }

    @After
    fun cleanUp() {
        unmockkAll()
        clearAllMocks()
    }

    /** Types [text] into the home search bar, replacing what was there, and presses search. */
    private fun searchFromHome(text: String) {
        val input = composeTestRule.onNodeWithTag("searchInput")
        input.performTextClearance()
        if (text.isNotEmpty()) {
            input.performTextInput(text)
        }
        input.performImeAction()
        composeTestRule.waitForIdle()
    }

    /** How many times [name] is shown on the current screen. */
    private fun shown(name: String): Int =
        composeTestRule.onAllNodesWithText(name).fetchSemanticsNodes().size

    @Test
    fun searchingFromHomeShowsMatchingCampsites() {
        searchFromHome("Lake")

        assertEquals("explore_default", navController.currentDestination?.route)
        assertEquals(1, shown("Lakeside Retreat"))
        assertEquals(0, shown("Forest Hideout"))
    }

    @Test
    fun searchingNothingFromHomeAfterASearchShowsEveryCampsite() {
        searchFromHome("Lake")
        composeTestRule.runOnIdle { navController.popBackStack() }
        composeTestRule.waitForIdle()

        searchFromHome("")

        assertEquals("explore_default", navController.currentDestination?.route)
        assertEquals(1, shown("Forest Hideout"))
        assertEquals(1, shown("Meadow Field"))
    }

    @Test
    fun clearingTheHomeSearchBarThenSearchingShowsEveryCampsite() {
        val input = composeTestRule.onNodeWithTag("searchInput")
        input.performTextInput("Lake")
        input.performTextClearance()
        input.performImeAction()
        composeTestRule.waitForIdle()

        assertEquals("explore_default", navController.currentDestination?.route)
        assertEquals(1, shown("Forest Hideout"))
    }
}
