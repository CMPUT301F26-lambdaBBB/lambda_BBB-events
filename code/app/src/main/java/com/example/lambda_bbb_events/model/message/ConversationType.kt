package com.example.lambda_bbb_events.model.message

/*
 * The kinds of conversation: camper with campsite owner, or camper with admin.
 *
 * Outstanding issues: None known.
 */

/**
 * Defines the supported conversation types.
 */
enum class ConversationType {

    /**
     * Private conversation between a camper and
     * a campsite owner.
     */
    OWNER,

    /**
     * Private conversation between a camper and
     * one specific administrator.
     */
    ADMIN
}
