package com.example.lambda_bbb_events.ui.owner

import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lambda_bbb_events.controller.AppControllers
import com.example.lambda_bbb_events.controller.lottery.LotteryController
import com.example.lambda_bbb_events.model.campsite.Campsite
import com.example.lambda_bbb_events.model.lottery.Lottery
import com.example.lambda_bbb_events.model.lottery.LotteryStatus
import com.example.lambda_bbb_events.model.repository.LotteryRepository
import com.example.lambda_bbb_events.model.user.CampsiteOwner
import com.example.lambda_bbb_events.view.ui.owner_screens.CreateLotteryScreen
import com.example.lambda_bbb_events.view.ui.owner_screens.CreateMultipleCampsiteLotteryScreen
import com.example.lambda_bbb_events.view.ui.owner_screens.EditLotteryScreen
import com.example.lambda_bbb_events.view.ui.owner_screens.LotteryRequestsScreen
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

/*
 * UI tests for creating, editing and accepting lotteries (US 02.04.01 to 02.04.08).
 *
 * Outstanding issues: None known.
 */

/**
 * Tests the campsite owner's lottery screens: creating a lottery for one campsite or several,
 * editing one, and accepting or declining a lottery other owners added their campsite to.
 *
 * A real [LotteryController] checks every form, so the same rules as in the app apply; only the
 * database behind it is faked.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "Okay implement the missing tests."
 */
@RunWith(AndroidJUnit4::class)
class OwnerLotteryScreensUITest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val controllers = mockk<AppControllers>(relaxed = true)
    private val repository = mockk<LotteryRepository>(relaxed = true)
    private val saved = slot<Lottery>()

    private val olive = CampsiteOwner(deviceId = "owner-1", name = "Olive")
    private val pineLake = Campsite(campsiteId = "site-1", ownerId = "owner-1", campsiteName = "Pine Lake", active = true)
    private val birchBay = Campsite(campsiteId = "site-2", ownerId = "owner-2", campsiteName = "Birch Bay", active = true)

    private val registrationStart = LocalDate.now().plusDays(1)
    private val registrationEnd = LocalDate.now().plusDays(10)
    private val bookingStart = LocalDate.now().plusDays(20)
    private val bookingEnd = LocalDate.now().plusDays(25)

    @Before
    fun setUp() {
        every { controllers.lotteries } returns LotteryController(repository)
        every { controllers.users.user } returns olive
        every { controllers.campsites.getCampsite("site-1") } returns pineLake
        every { controllers.campsites.getCampsite("site-2") } returns birchBay
        every { controllers.campsites.campsites } returns mapOf("site-1" to pineLake, "site-2" to birchBay)
        every { repository.getLotteriesForCampsite(any()) } returns emptyList()
        coEvery { repository.addLottery(capture(saved)) } just runs
        coEvery { repository.updateLottery(capture(saved)) } just runs
    }

    /** Opens [screen] on top of a home screen, so going back after saving can be seen. */
    private fun open(screen: @androidx.compose.runtime.Composable (androidx.navigation.NavController) -> Unit) {
        composeTestRule.setContent {
            val navController = rememberNavController()
            NavHost(navController, startDestination = "home") {
                composable("home") { Text("Home screen") }
                composable("screen") { screen(navController) }
            }
            LaunchedEffect(Unit) { navController.navigate("screen") }
        }
        composeTestRule.waitForIdle()
    }

    /** The [index]th text field on the screen, scrolled into view. */
    private fun field(index: Int): SemanticsNodeInteraction =
        composeTestRule.onAllNodes(hasSetTextAction())[index].performScrollTo()

    /** Types the four lottery dates, starting from the [first] text field. */
    private fun enterDates(first: Int = 0) {
        listOf(registrationStart, registrationEnd, bookingStart, bookingEnd).forEachIndexed { i, date ->
            field(first + i).performTextReplacement("")
            field(first + i).performTextInput(date.toString().replace("-", ""))
        }
    }

    /** Taps the button or card labelled [label], scrolling to it first when the screen scrolls. */
    private fun tap(label: String) {
        val node = composeTestRule.onNode(hasText(label) and hasClickAction())
        runCatching { node.performScrollTo() }
        node.performClick()
        composeTestRule.waitForIdle()
    }

    /** Converts [date] to the start of that day, as lotteries store it. */
    private fun startOf(date: LocalDate): Date = Date.from(date.atStartOfDay(ZoneId.systemDefault()).toInstant())

    /** A lottery at Pine Lake run by Olive, with Birch Bay's owner [pending] if given. */
    private fun lottery(pending: List<String> = emptyList()) = Lottery(
        lotteryId = "lottery-1",
        campsiteIds = listOf("site-1", "site-2"),
        ownerIds = listOf("owner-2", "owner-1"),
        pendingOwnerIds = pending,
        registrationStart = startOf(registrationStart),
        registrationEnd = startOf(registrationEnd),
        bookingStart = startOf(bookingStart),
        bookingEnd = startOf(bookingEnd),
        numberOfWinners = 2
    )

    @Test
    fun ownerCreatesALotteryForTheirCampsite() {
        open { CreateLotteryScreen(it, controllers, "site-1") }

        enterDates()
        field(4).performTextReplacement("3")
        field(5).performTextInput("20")
        tap("Create lottery")

        composeTestRule.onNodeWithText("Home screen").assertIsDisplayed()
        assertEquals(listOf("site-1"), saved.captured.campsiteIds)
        assertEquals(listOf("owner-1"), saved.captured.ownerIds)
        assertEquals(3, saved.captured.numberOfWinners)
        assertEquals(20, saved.captured.waitlistCapacity)
        assertEquals(startOf(registrationStart), saved.captured.registrationStart)
    }

    @Test
    fun missingDatesAreExplainedAndNothingIsSaved() {
        open { CreateLotteryScreen(it, controllers, "site-1") }

        tap("Create lottery")

        composeTestRule.onNodeWithText("Please pick all four dates.").assertIsDisplayed()
        coVerify(exactly = 0) { repository.addLottery(any()) }
    }

    @Test
    fun bookingMustStartAfterRegistrationEnds() {
        open { CreateLotteryScreen(it, controllers, "site-1") }
        enterDates()

        field(2).performTextReplacement("")
        field(2).performTextInput(registrationStart.toString().replace("-", ""))
        tap("Create lottery")

        composeTestRule.onNodeWithText("The booking period must start after the registration period ends.")
            .assertIsDisplayed()
    }

    @Test
    fun waitlistMustHoldAtLeastTheWinners() {
        open { CreateLotteryScreen(it, controllers, "site-1") }
        enterDates()

        field(4).performTextReplacement("5")
        field(5).performTextInput("2")
        tap("Create lottery")

        composeTestRule.onNodeWithText("The waitlist capacity must be at least the number of winners.")
            .assertIsDisplayed()
    }

    @Test
    fun ownerEditsTheNumberOfWinners() {
        coEvery { repository.getLottery("lottery-1") } returns lottery()
        open { EditLotteryScreen(it, controllers, "lottery-1") }

        field(4).performTextReplacement("4")
        tap("Save changes")

        composeTestRule.onNodeWithText("Home screen").assertIsDisplayed()
        assertEquals("lottery-1", saved.captured.lotteryId)
        assertEquals(4, saved.captured.numberOfWinners)
    }

    @Test
    fun ownerSeesAndAcceptsALotteryRequest() {
        var requests = listOf(lottery(pending = listOf("owner-1")))
        coEvery { repository.getLotteriesByOwner("owner-1") } answers { requests }
        coEvery { repository.updateLottery(capture(saved)) } answers { requests = listOf(saved.captured) }
        open { LotteryRequestsScreen(it, controllers) }
        composeTestRule.onNode(hasText("Pine Lake", substring = true)).assertIsDisplayed()
        composeTestRule.onNodeWithText("2 winners").assertIsDisplayed()

        tap("Accept")

        assertEquals(emptyList<String>(), saved.captured.pendingOwnerIds)
        composeTestRule.onNodeWithText("You don't currently have any lottery requests.").assertIsDisplayed()
    }

    @Test
    fun decliningALotteryRequestCancelsIt() {
        var requests = listOf(lottery(pending = listOf("owner-1")))
        coEvery { repository.getLotteriesByOwner("owner-1") } answers { requests }
        coEvery { repository.updateLottery(capture(saved)) } answers { requests = listOf(saved.captured) }
        open { LotteryRequestsScreen(it, controllers) }

        tap("Decline")

        assertEquals(LotteryStatus.CANCELLED, saved.captured.status)
        composeTestRule.onNodeWithText("You don't currently have any lottery requests.").assertIsDisplayed()
    }

    @Test
    fun ownerCreatesALotteryWithAnotherOwnersCampsite() {
        open { CreateMultipleCampsiteLotteryScreen(it, controllers) }

        tap("Pine Lake")
        tap("Select Other Peoples Campsites (optional)")
        tap("Birch Bay")
        enterDates()
        tap("Create lottery")

        composeTestRule.onNodeWithText("Home screen").assertIsDisplayed()
        assertEquals(setOf("site-1", "site-2"), saved.captured.campsiteIds.toSet())
        assertEquals(setOf("owner-1", "owner-2"), saved.captured.ownerIds.toSet())
        assertEquals(listOf("owner-2"), saved.captured.pendingOwnerIds)
    }
}
