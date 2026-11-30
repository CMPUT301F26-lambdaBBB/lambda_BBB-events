package com.example.lambda_bbb_events.ui.account

import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lambda_bbb_events.controller.messaging.MessageController
import com.example.lambda_bbb_events.model.message.Message
import com.example.lambda_bbb_events.view.ui.user_screens.notification.ChatScreen
import com.example.lambda_bbb_events.view.ui.user_screens.profile.AppPoliciesScreen
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/*
 * UI tests for chatting with a campsite owner and reading the app policy (US 01.11.01,
 * 01.14.01, 02.12.01).
 *
 * Outstanding issues: None known.
 */

/**
 * Tests the chat screen campers and campsite owners use to message each other, and the app
 * policy screen. The message controller is mocked, so nothing is sent to the database; sending
 * against Firestore is tested in MessageControllerFirestoreTest.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "Okay implement the missing tests."
 */
@RunWith(AndroidJUnit4::class)
class ChatAndPolicyScreensUITest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val messages = mockk<MessageController>(relaxed = true)
    private val fromOwner = Message(messageId = "m-1", content = "Gates open at 9", senderId = "owner-1", recipientId = "user-1")
    private val fromCamper = Message(messageId = "m-2", content = "Is there firewood?", senderId = "user-1", recipientId = "owner-1")

    /** Opens the camper's chat with the owner showing [shown], where sending is [canSend]. */
    private fun openChat(shown: List<Message>, canSend: Boolean = true) {
        every { messages.messages } returns shown
        every { messages.canDelete(any()) } answers { firstArg<Message>().senderId == "user-1" }
        composeTestRule.setContent {
            ChatScreen(
                conversationId = "owner_user-1_owner-1",
                title = "Olive",
                subtitle = "Pine Lake",
                currentUserId = "user-1",
                messageController = messages,
                navController = rememberNavController(),
                canSend = canSend
            )
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun openingTheChatLoadsTheConversation() {
        openChat(listOf(fromOwner, fromCamper))

        verify { messages.openConversation("owner_user-1_owner-1") }
        composeTestRule.onNodeWithText("Olive").assertIsDisplayed()
        composeTestRule.onNodeWithText("Gates open at 9").assertIsDisplayed()
        composeTestRule.onNodeWithText("Is there firewood?").assertIsDisplayed()
    }

    @Test
    fun emptyChatSaysSo() {
        openChat(emptyList())

        composeTestRule.onNodeWithText("No messages yet").assertIsDisplayed()
    }

    @Test
    fun camperSendsAMessage() {
        openChat(emptyList())

        composeTestRule.onNode(hasSetTextAction()).performTextInput("  Can I bring a dog?  ")
        composeTestRule.onNodeWithContentDescription("Send message").performClick()
        composeTestRule.waitForIdle()

        coVerify { messages.sendMessage("Can I bring a dog?") }
    }

    @Test
    fun failedSendIsExplained() {
        coEvery { messages.sendMessage(any()) } throws IllegalStateException("The lottery enrollment or reservation has ended")
        openChat(emptyList())

        composeTestRule.onNode(hasSetTextAction()).performTextInput("Hello?")
        composeTestRule.onNodeWithContentDescription("Send message").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasText("Failed to send message", substring = true)).assertIsDisplayed()
    }

    @Test
    fun readOnlyChatHasNoMessageBox() {
        openChat(listOf(fromOwner), canSend = false)

        composeTestRule.onNodeWithText("This conversation is read-only.").assertIsDisplayed()
        composeTestRule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().let { assert(it.isEmpty()) }
    }

    @Test
    fun camperDeletesTheirOwnMessage() {
        openChat(listOf(fromCamper))

        composeTestRule.onNodeWithText("Is there firewood?").performTouchInput { longClick() }
        composeTestRule.onNodeWithText("Delete message?").assertIsDisplayed()
        composeTestRule.onNode(hasText("Delete") and hasClickAction()).performClick()
        composeTestRule.waitForIdle()

        coVerify { messages.deleteMessage("m-2") }
    }

    @Test
    fun appPolicyShowsTheRulesAndAcceptGoesBack() {
        composeTestRule.setContent {
            val navController = rememberNavController()
            NavHost(navController, startDestination = "home") {
                composable("home") { Text("Home screen") }
                composable("policy") { AppPoliciesScreen(navController) }
            }
            LaunchedEffect(Unit) { navController.navigate("policy") }
        }

        composeTestRule.onNodeWithText("3. Lottery and Reservation Rules").assertIsDisplayed()
        composeTestRule.onNodeWithText("9. Policy Updates").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("button_accept_policy").performScrollTo().performClick()

        composeTestRule.onNodeWithText("Home screen").assertIsDisplayed()
    }
}
