package com.example.lambda_bbb_events.controller

import com.example.lambda_bbb_events.model.services.FallbackPlaceSearch
import com.example.lambda_bbb_events.model.services.ImageProcessor
import com.example.lambda_bbb_events.model.services.PlaceSearch
import com.example.lambda_bbb_events.controller.admin.AdminLogController
import com.example.lambda_bbb_events.controller.admin.AdminLotteryController
import com.example.lambda_bbb_events.controller.campsite.CampsiteController
import com.example.lambda_bbb_events.controller.lottery.LotteryController
import com.example.lambda_bbb_events.controller.lottery.WaitlistEntryController
import com.example.lambda_bbb_events.controller.messaging.MessageController
import com.example.lambda_bbb_events.controller.notification.MessageNotificationController
import com.example.lambda_bbb_events.controller.notification.NotificationController
import com.example.lambda_bbb_events.controller.notification.NotificationPreferenceController
import com.example.lambda_bbb_events.controller.reservation.ReservationController
import com.example.lambda_bbb_events.controller.review.ReviewController
import com.example.lambda_bbb_events.controller.review.ReviewReactionController
import com.example.lambda_bbb_events.controller.review.ReviewReplyController
import com.example.lambda_bbb_events.controller.user.UserController

/*
 * Holds every controller the app uses, so screens receive them as one object.
 *
 * Outstanding issues: None known.
 */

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
 * @property notifications Controller for notification operations.
 * @property messages Controller for messaging operations.
 * @property notificationPreferences Controller for notification preferences from individual messaging contacts
 * @property messageNotifications Controller for incoming android alerts for eligible incoming messages.
 * @property adminLogs Controller for administrative notification and message logs.
 * @property adminLotteries Controller for administrating lottery actions.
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
    val notificationPreferences: NotificationPreferenceController =
        NotificationPreferenceController(users),
    val messageNotifications: MessageNotificationController =
        MessageNotificationController(users),
    val adminLogs: AdminLogController = AdminLogController(),
    val adminLotteries: AdminLotteryController = AdminLotteryController()
)