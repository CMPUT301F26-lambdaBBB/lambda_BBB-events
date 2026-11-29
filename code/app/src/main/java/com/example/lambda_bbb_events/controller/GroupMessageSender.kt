package com.example.lambda_bbb_events.controller

import com.example.lambda_bbb_events.model.lottery.WaitlistEntry
import com.example.lambda_bbb_events.model.lottery.WaitlistStatus
import com.example.lambda_bbb_events.model.message.ConversationType
import com.example.lambda_bbb_events.model.repository.ConversationRepository
import com.example.lambda_bbb_events.model.repository.MessageRepository
import kotlin.coroutines.cancellation.CancellationException

/**
 * The outcome of sending one message to a group of entrants.
 *
 * @property sentCount How many entrants received the message.
 * @property failedEntrantIds Device IDs of the entrants it could not be sent to, such as those
 * whose messaging access to the owner has ended.
 */
data class GroupMessageResult(
    val sentCount: Int,
    val failedEntrantIds: List<String>
) {
    /**
     * A short summary for the owner, such as "Sent to 4 of 5 entrants. 1 could not be reached."
     *
     * @return The summary text.
     */
    fun summary(): String {
        val total = sentCount + failedEntrantIds.size
        if (failedEntrantIds.isEmpty()) return "Sent to ${entrants(total)}."
        return "Sent to $sentCount of ${entrants(total)}. " +
            "${failedEntrantIds.size} could not be reached."
    }

    /**
     * Writes [count] with the right form of "entrant".
     *
     * @param count The number of entrants.
     * @return For example "1 entrant" or "3 entrants".
     */
    private fun entrants(count: Int): String =
        if (count == 1) "1 entrant" else "$count entrants"
}

/**
 * Lets a campsite owner send one message to everyone on a lottery's waitlist.
 *
 * This is group messaging, not a group chat: the message is posted into each entrant's own
 * conversation with the owner, so replies stay private and each entrant's notification
 * settings, mutes and opt-out still apply.
 *
 * @param userController Identifies the signed-in owner.
 * @param conversationRepository Finds or creates each entrant's conversation with the owner.
 * @param messagesIn Gives the message repository for a conversation ID.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "As a campsite owner, I want to send notifications to entrants who have joined the
 *   waitlist for my campsite lottery."
 * - "That's what I was thinking make group chats possible. technically it doesn't need to be
 *   a group chat but a group messaging system."
 */
class GroupMessageSender(
    private val userController: UserController,
    private val conversationRepository: ConversationRepository = ConversationRepository(),
    private val messagesIn: (String) -> MessageRepository = { MessageRepository(it) }
) {

    /**
     * Sends [content] from the signed-in owner to every entrant in [entries] who can still
     * message them. Each entrant is messaged once even if they have several entries, and one
     * failure does not stop the rest.
     *
     * @param entries The lottery's waitlist entries.
     * @param content The message text.
     * @return How many entrants were messaged and which could not be.
     * @throws IllegalArgumentException If [content] is blank.
     */
    suspend fun sendToWaitlist(entries: List<WaitlistEntry>, content: String): GroupMessageResult {
        require(content.isNotBlank()) { "Message cannot be empty" }

        val ownerId = userController.user.deviceId
        val recipients = recipientsOf(entries)
        val failed = recipients.filterNot { entrantId -> trySend(ownerId, entrantId, content) }
        return GroupMessageResult(recipients.size - failed.size, failed)
    }

    /**
     * Sends [content] into the conversation between [ownerId] and [entrantId].
     *
     * @return `true` if the message was sent, `false` if it could not be.
     */
    private suspend fun trySend(ownerId: String, entrantId: String, content: String): Boolean =
        try {
            val conversationId = conversationRepository.createConversation(
                contactId = ownerId,
                type = ConversationType.OWNER,
                userId = entrantId
            )
            messagesIn(conversationId).sendMessage(content, ownerId)
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }

    companion object {
        /**
         * Entry statuses whose entrants can still message the owner, matching the messaging
         * access check in [MessageRepository].
         */
        val MESSAGEABLE_STATUSES = setOf(WaitlistStatus.IN_WAITLIST, WaitlistStatus.WON)

        /**
         * The distinct entrants in [entries] who can still be messaged.
         *
         * @param entries Waitlist entries to choose from.
         * @return Their device IDs, in waitlist order.
         */
        fun recipientsOf(entries: List<WaitlistEntry>): List<String> =
            entries.filter { it.status in MESSAGEABLE_STATUSES }
                .map { it.entrantId }
                .distinct()
    }
}
