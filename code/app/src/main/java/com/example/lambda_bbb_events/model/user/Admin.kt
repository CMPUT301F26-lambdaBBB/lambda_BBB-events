package com.example.lambda_bbb_events.model.user

/*
 * Defines admin within the user model.
 *
 * Outstanding issues: None known.
 */

/**
 * Admins are users who can review logs and remove users, campsites, and images.
 *
 * @param deviceId The unique ID of the user's device.
 * @param name The user's real name, may be visible to other users.
 * @param email The user's email address, not visible to others.
 * @param phone The user's phone number, not visible to others.
 * @param profilePictureImageId The user's profile picture image ID.
 * @param notificationsEnabled Whether the user wants to receive notifications.
 */
class Admin(
    deviceId: String = "",
    name: String = "",
    email: String = "",
    phone: String = "",
    profilePictureImageId: String = "",
    notificationsEnabled: Boolean = true,
) : User(deviceId, name, email, phone, profilePictureImageId, UserRole.ADMIN, notificationsEnabled)