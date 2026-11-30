package com.example.lambda_bbb_events.model.message

import com.google.firebase.Timestamp
/*
 * Defines messages exchanged between users, campsite owners, and administrators.
 *
 * Outstanding issues: None known.
 */

//Reference:
//Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
//https://claude.com/claude-code
//The deleted property, canBeDeletedBy, and DELETED_TEXT were written with the help of this AI tool.
//Prompts:
//- "Also please clean up a database and offer a way for users to delete messages with a message
//   deleted plus. Show also that messages are active."
//- "So to clarify I want to allow users and admins to remove messages."

/**
 * Represents a message exchanged between users, campsite
 * owners, and administrators.
 *
 * @property messageId Unique identifier of the message.
 * @property content Text content of the message.
 * @property senderId Unique identifier of the sender.
 * @property recipientId Unique identifier of the recipient.
 * @property timestamp Timestamp indicating when the message
 *                     was sent.
 * @property deleted Whether the message was deleted. A deleted
 *                   message keeps its place in the conversation,
 *                   but its content is removed.
 */
class Message(
    val messageId: String = "",
    val content: String = "",
    val senderId: String = "",
    val recipientId: String = "",
    var timestamp: Timestamp = Timestamp.now(),
    val deleted: Boolean = false
) {

    /**
     * Whether [personId] may delete this message: its sender can, and so can
     * administrators, as long as it has not already been deleted.
     *
     * @param personId Device ID of the person asking to delete the message.
     * @param isAdmin Whether that person is an administrator.
     * @return `true` if the person is allowed to delete message, `false` if otherwise.
     */
    fun canBeDeletedBy(personId: String, isAdmin: Boolean): Boolean {
        return !deleted && personId.isNotBlank() && (senderId == personId || isAdmin)
    }

//    Reference:
//    Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
//    https://claude.com/claude-code
//    Written with the help of this AI tool.
//    Prompts:
//    - "Can you combine the message timestamps because it's a bit weird to put it in multiple
//       places for the same time."
    /**
     * Whether this message is part of the same group as [other], so only one of them needs
     * to show the time: they have the same sender and were sent in the same minute.
     *
     * @param other A message next to this one in the conversation.
     * @return `true` if both messages have same sender and were sent same minute, `false` if otherwise.
     */
    fun isGroupedWith(other: Message): Boolean {
        return senderId == other.senderId &&
                timestamp.seconds / SECONDS_PER_MINUTE == other.timestamp.seconds / SECONDS_PER_MINUTE
    }

    companion object {

        private const val SECONDS_PER_MINUTE = 60L

        /** Shown in place of a deleted message, in the chat and the conversation preview. */
        const val DELETED_TEXT = "Message deleted"
    }
}