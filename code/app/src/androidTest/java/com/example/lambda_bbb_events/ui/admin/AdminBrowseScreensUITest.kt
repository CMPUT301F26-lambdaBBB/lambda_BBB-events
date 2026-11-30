package com.example.lambda_bbb_events.ui.admin

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lambda_bbb_events.controller.admin.AdminLogController
import com.example.lambda_bbb_events.controller.AppControllers
import com.example.lambda_bbb_events.controller.campsite.CampsiteController
import com.example.lambda_bbb_events.model.admin.AdminLog
import com.example.lambda_bbb_events.model.admin.LogType
import com.example.lambda_bbb_events.model.campsite.Campsite
import com.example.lambda_bbb_events.model.campsite.CampsiteStore
import com.example.lambda_bbb_events.model.image.ImageMetaData
import com.example.lambda_bbb_events.model.local.InMemoryNotificationLogStore
import com.example.lambda_bbb_events.model.repository.AdminLogRepository
import com.example.lambda_bbb_events.model.user.Admin
import com.example.lambda_bbb_events.model.user.Entrant
import com.example.lambda_bbb_events.view.ui.admin_screens.AdminCampsitesScreen
import com.example.lambda_bbb_events.view.ui.admin_screens.AdminImagesScreen
import com.example.lambda_bbb_events.view.ui.admin_screens.logs.AdminLogsScreen
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/*
 * UI tests for admins browsing campsites, images and message logs (US 03.01.01, 03.03.01,
 * 03.04.01, 03.06.01, 03.12.01).
 *
 * Outstanding issues: None known.
 */

/**
 * Tests the admin screens for browsing and searching campsites, browsing and removing images,
 * and reviewing the messages campsite owners sent. Campsite search uses a real
 * [CampsiteController] and the logs a real [AdminLogController]; only the database behind them
 * is faked.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "Okay implement the missing tests."
 */
@RunWith(AndroidJUnit4::class)
class AdminBrowseScreensUITest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val controllers = mockk<AppControllers>(relaxed = true)
    private val pineLake = Campsite(
        campsiteId = "site-1",
        campsiteName = "Pine Lake",
        address = "Banff",
        active = true,
        imageIds = listOf(ImageMetaData(imageId = "img-site"))
    )
    private val birchBay = Campsite(campsiteId = "site-2", campsiteName = "Birch Bay", address = "Jasper", active = true)
    private val ed = Entrant(deviceId = "user-1", name = "Ed", profilePictureImageId = "img-ed")

    @Before
    fun signInAsAdmin() {
        every { controllers.users.currentUser } returns Admin(deviceId = "admin-1", name = "Ada")
    }

    /** Opens [screen], with a stand-in for the campsite page admins open from the list. */
    private fun open(screen: @androidx.compose.runtime.Composable (androidx.navigation.NavController) -> Unit) {
        composeTestRule.setContent {
            val navController = rememberNavController()
            NavHost(navController, startDestination = "screen") {
                composable("screen") { screen(navController) }
                composable("owner_campsite_details/{campsiteId}") {
                    Text("Details of ${it.arguments?.getString("campsiteId")}")
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    /** Uses a real campsite controller over Pine Lake and Birch Bay. */
    private fun useRealCampsites() {
        val store = mockk<CampsiteStore>(relaxed = true)
        every { store.campsites } returns mutableMapOf("site-1" to pineLake, "site-2" to birchBay)
        every { controllers.campsites } returns CampsiteController(store, scope = CoroutineScope(Dispatchers.Unconfined))
    }

    /** Taps the clickable element labelled [label]. */
    private fun tap(label: String) {
        composeTestRule.onNode(hasText(label) and hasClickAction()).performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun adminSeesEveryCampsite() {
        useRealCampsites()
        open { AdminCampsitesScreen(it, controllers) }

        composeTestRule.onAllNodesWithTag("adminCampsiteItem").assertCountEquals(2)
        composeTestRule.onNodeWithText("Pine Lake").assertIsDisplayed()
        composeTestRule.onNodeWithText("Birch Bay").assertIsDisplayed()
    }

    @Test
    fun adminSearchesCampsites() {
        useRealCampsites()
        open { AdminCampsitesScreen(it, controllers) }

        composeTestRule.onNode(hasSetTextAction()).performTextInput("birch")
        composeTestRule.waitForIdle()

        composeTestRule.onAllNodesWithTag("adminCampsiteItem").assertCountEquals(1)
        composeTestRule.onNodeWithText("Birch Bay").assertIsDisplayed()
    }

    @Test
    fun adminOpensACampsiteToRemoveIt() {
        useRealCampsites()
        open { AdminCampsitesScreen(it, controllers) }

        composeTestRule.onNodeWithText("Pine Lake").performClick()

        composeTestRule.onNodeWithText("Details of site-1").assertIsDisplayed()
    }

    @Test
    fun nonAdminsCannotBrowseCampsites() {
        useRealCampsites()
        every { controllers.users.currentUser } returns ed
        open { AdminCampsitesScreen(it, controllers) }

        composeTestRule.onAllNodesWithTag("adminCampsiteItem").assertCountEquals(0)
    }

    /** Opens the image gallery with Pine Lake's photo and Ed's profile picture. */
    private fun openImages() {
        every { controllers.campsites.getAllCampsites() } returns listOf(pineLake)
        every { controllers.campsites.getCampsite("site-1") } returns pineLake
        coEvery { controllers.users.getAllUsers() } returns listOf(ed)
        coEvery { controllers.images.deleteImage(any()) } returns true
        open { AdminImagesScreen(it, controllers) }
    }

    @Test
    fun adminSeesCampsiteAndProfileImages() {
        openImages()

        composeTestRule.onAllNodesWithTag("adminImageItem").assertCountEquals(2)
        composeTestRule.onNodeWithText("Pine Lake #1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Ed").assertIsDisplayed()
    }

    @Test
    fun tabsSeparateCampsiteAndProfileImages() {
        openImages()

        tap("Campsites")
        composeTestRule.onAllNodesWithTag("adminImageItem").assertCountEquals(1)
        composeTestRule.onNodeWithText("Pine Lake #1").assertIsDisplayed()

        tap("Users")
        composeTestRule.onAllNodesWithTag("adminImageItem").assertCountEquals(1)
        composeTestRule.onNodeWithText("Ed").assertIsDisplayed()
    }

    @Test
    fun adminRemovesACampsitePhoto() {
        openImages()

        composeTestRule.onNodeWithText("Pine Lake #1").performClick()
        composeTestRule.onNodeWithText("Remove Image?").assertIsDisplayed()
        tap("Remove")

        verify { controllers.campsites.updateCampsite("site-1", pineLake.copy(imageIds = emptyList()), any()) }
        coVerify { controllers.images.deleteImage("img-site") }
    }

    @Test
    fun adminRemovesAProfilePicture() {
        openImages()

        composeTestRule.onNodeWithText("Ed").performClick()
        tap("Remove")

        coVerify { controllers.users.removeProfilePicture("user-1") }
        coVerify { controllers.images.deleteImage("img-ed") }
    }

    @Test
    fun cancellingKeepsTheImage() {
        openImages()

        composeTestRule.onNodeWithText("Ed").performClick()
        tap("Cancel")

        coVerify(exactly = 0) { controllers.images.deleteImage(any()) }
    }

    /** Opens the Messages tab of the admin logs with one owner-to-entrant message. */
    private fun openMessageLogs() {
        val repository = mockk<AdminLogRepository>()
        every { repository.observeNotificationLogsSince(any()) } returns emptyFlow()
        coEvery { repository.getMessageLogs() } returns listOf(
            AdminLog(
                id = "m-1",
                type = LogType.MESSAGE,
                senderId = "owner-1",
                senderName = "Olive",
                recipientIds = listOf("user-1"),
                recipientNames = mapOf("user-1" to "Ed"),
                content = "Gates open at 9",
                timestamp = 1_000L
            ),
            AdminLog(
                id = "m-2",
                type = LogType.MESSAGE,
                senderId = "owner-2",
                senderName = "Bram",
                recipientIds = listOf("user-2"),
                recipientNames = mapOf("user-2" to "Sam"),
                content = "Bring bug spray",
                timestamp = 2_000L
            )
        )
        every { controllers.adminLogs } returns AdminLogController(repository, InMemoryNotificationLogStore())
        every { controllers.users.userRepository.users } returns emptyList()
        every { controllers.campsites.campsites } returns emptyMap()
        open { AdminLogsScreen(it, controllers) }
        tap("Messages")
    }

    @Test
    fun adminReviewsMessagesOwnersSent() {
        openMessageLogs()

        composeTestRule.onNodeWithText("From: Olive").assertIsDisplayed()
        composeTestRule.onNodeWithText("To: Ed").assertIsDisplayed()
        composeTestRule.onNodeWithText("From: Bram").assertIsDisplayed()
    }

    @Test
    fun adminSearchesMessages() {
        openMessageLogs()

        composeTestRule.onNode(hasSetTextAction()).performTextInput("bug spray")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("From: Bram").assertIsDisplayed()
        composeTestRule.onAllNodes(hasText("From: Olive")).assertCountEquals(0)
    }
}
