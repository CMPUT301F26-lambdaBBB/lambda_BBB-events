package com.example.lambda_bbb_events.ui.campsites

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lambda_bbb_events.controller.AppControllers
import com.example.lambda_bbb_events.controller.campsite.CampsiteController
import com.example.lambda_bbb_events.model.campsite.Campsite
import com.example.lambda_bbb_events.model.campsite.CampsiteStore
import com.example.lambda_bbb_events.view.ui.user_screens.explore.ExploreDefaultScreen
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/*
 * UI tests for searching campsites from the Explore screen's own search bar (US 01.01.01).
 *
 * Outstanding issues: None known.
 */

/**
 * Tests that typing in the Explore screen's search bar narrows the list straight away, using a
 * real [CampsiteController] over three campsites.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "Okay implement the missing tests."
 */
@RunWith(AndroidJUnit4::class)
class ExploreSearchUITest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val campsites = listOf(
        Campsite(campsiteId = "lake", campsiteName = "Lakeside Retreat", address = "Banff", active = true),
        Campsite(campsiteId = "forest", campsiteName = "Forest Hideout", address = "Jasper", active = true),
        Campsite(campsiteId = "meadow", campsiteName = "Meadow Field", address = "Canmore", active = true)
    ).associateBy { it.campsiteId }.toMutableMap()

    @Before
    fun setUp() {
        val store = mockk<CampsiteStore>(relaxed = true)
        every { store.campsites } returns campsites
        val controllers = mockk<AppControllers>(relaxed = true)
        every { controllers.campsites } returns CampsiteController(store, scope = CoroutineScope(Dispatchers.Unconfined))
        composeTestRule.setContent { ExploreDefaultScreen(rememberNavController(), controllers) }
    }

    /** How many times [name] is shown. */
    private fun shown(name: String) = composeTestRule.onAllNodes(hasText(name))

    @Test
    fun typingNarrowsTheListStraightAway() {
        composeTestRule.onNode(hasSetTextAction()).performTextInput("forest")
        composeTestRule.waitForIdle()

        shown("Forest Hideout").assertCountEquals(1)
        shown("Lakeside Retreat").assertCountEquals(0)
        shown("Meadow Field").assertCountEquals(0)
    }

    @Test
    fun searchingByPlaceFindsTheCampsiteThere() {
        composeTestRule.onNode(hasSetTextAction()).performTextInput("Canmore")
        composeTestRule.onNode(hasSetTextAction()).performImeAction()
        composeTestRule.waitForIdle()

        shown("Meadow Field").assertCountEquals(1)
        shown("Forest Hideout").assertCountEquals(0)
    }

    @Test
    fun clearingTheSearchShowsEveryCampsiteAgain() {
        composeTestRule.onNode(hasSetTextAction()).performTextInput("forest")
        composeTestRule.waitForIdle()
        composeTestRule.onNode(hasSetTextAction()).performTextClearance()
        composeTestRule.waitForIdle()

        shown("Lakeside Retreat").assertCountEquals(1)
        shown("Meadow Field").assertCountEquals(1)
    }
}
