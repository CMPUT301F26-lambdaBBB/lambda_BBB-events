package com.example.lambda_bbb_events.controller

import com.example.lambda_bbb_events.model.services.FallbackPlaceSearch
import com.example.lambda_bbb_events.model.services.ImageProcessor
import com.example.lambda_bbb_events.model.services.PlaceSearch

/**
 * Groups the application's controllers into a single container.
 *
 * Simplifies passing controllers between screens.
 *
 * @property users Controller for user operations.
 * @property campsites Controller for campsite operations.
 * @property lotteries Controller for lottery operations.
 * @property reservations Controller for reservation operations.
 * @property waitlistEntries Controller for waitlist operations.
 * @property images Service for image processing.
 * @property reviews Controller for campsite reviews.
 * @property reviewReplies Controller for the replies under reviews.
 * @property reviewReactions Controller for the emoji reactions to reviews.
 * @property places Searches for places by name.
 * @property messages Controller for messaging operations.
 * @property notificationPreferences Controller for notification preferences.
 * @property messageNotifications Controller for incoming message alerts.
 * @property adminLogs Controller for administrative notification and message logs.
 * @property adminLotteries Controller for admin-only lottery actions.
 */
class AppControllers(
    val users: UserController,
    val campsites: CampsiteController,
    val lotteries: LotteryController,
    val reservations: ReservationController,
    val waitlistEntries: WaitlistEntryController,
    val images: ImageProcessor,
    val reviews: ReviewController,
    val reviewReplies: ReviewReplyController = ReviewReplyController(),
    val reviewReactions: ReviewReactionController = ReviewReactionController(),
    val places: PlaceSearch = FallbackPlaceSearch(),
    val notifications: NotificationController,
    val messages: MessageController = MessageController(users),
    /** Manages preferences for notifications from individual messaging contacts. */
    val notificationPreferences: NotificationPreferenceController =
        NotificationPreferenceController(users),
    /** Posts Android notifications for eligible incoming messages. */
    val messageNotifications: MessageNotificationController =
        MessageNotificationController(users),
    val adminLogs: AdminLogController = AdminLogController(),
    /** Coordinates administrator actions for running lotteries. */
    val adminLotteries: AdminLotteryController = AdminLotteryController()
)