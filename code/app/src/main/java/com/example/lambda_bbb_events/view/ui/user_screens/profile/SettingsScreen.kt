package com.example.lambda_bbb_events.view.ui.user_screens.profile


import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.lambda_bbb_events.controller.AppControllers
import com.example.lambda_bbb_events.view.ui.components.common.ScreenTitle
import com.example.lambda_bbb_events.view.ui.components.navigation.BottomNavigationBar
import com.example.lambda_bbb_events.view.ui.components.profile.ShowAlertDialog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import com.example.lambda_bbb_events.view.ui.components.common.ProfilePicture

/*
 * Displays more detailed account and app settings.
 *
 * Test tags: each row is "settings_<route>" (for example "settings_log_out"), and the
 * dialogs are "dialog_log_out" and "dialog_delete_account", with "_confirm" and "_cancel"
 * added for their buttons.
 *
 * Outstanding issues: None known.
 */

/**
 * Settings routes for account actions that are shown in the error colour,
 * matching the Logout icon on the profile screen.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "One thing is that in the edit profile screen vs settings screen the logout colour for icon
 *   is different. we want to make them the same also to set the same colour for delete account."
 */
private val DESTRUCTIVE_ROUTES = setOf("log_out", "delete_account")

/**
 * Displays user information and app settings.
 *
 * @param navController Handles navigation.
 * @param controllers Provides the current user.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Changed with the help of this AI tool (test tags for rows and dialogs).
 * Prompts:
 * - "Can you finish the to do in settings screen"
 */
@Composable
fun Settings(
    navController: NavController,
    controllers: AppControllers
) {
    val user = controllers.users.user
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showLogOutDialog by remember { mutableStateOf(false) }
    var accountError by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val settingsGroups = listOf(
        "APP PREFERENCES" to listOf(
            Triple("Notifications", Icons.Outlined.Notifications, "notif_toggle"),
            Triple("Appearance", Icons.Outlined.Brightness6, "theme_toggle")
        ),

        "ACCOUNT SETTINGS" to listOf(
            Triple("App Policies", Icons.Outlined.ContentPaste, "app_policy"),
            Triple("Edit Profile", Icons.Outlined.Edit, "edit_profile"),
            Triple("Log Out", Icons.AutoMirrored.Outlined.ExitToApp, "log_out"),
            Triple("Delete Account", Icons.Outlined.Delete, "delete_account")
        )
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            BottomNavigationBar(navController)
        }
    ) { innerPadding ->

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 520.dp) // screen max 520pixel
                    .fillMaxWidth()
                    .testTag("screen_settings"),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                item {
                    ScreenTitle(
                        title = "Settings",
                        navController = navController,
                        showNotifications = false,
                        showBack = true
                    )
                }

                // user info: profile picture, name and role
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = 16.dp,
                                vertical = 16.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProfilePicture(
                            imageId = user.profilePictureImageId,
                            size = 48.dp
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = user.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )

                            Text(
                                text = user.role.toString(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }

                // adds section header to each group (app preferences and account settings)
                settingsGroups.forEach { (sectionTitle, options) ->
                    item {
                        Text(
                            text = sectionTitle,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(
                                start = 16.dp,
                                top = 24.dp,
                                bottom = 10.dp
                            )
                        )
                    }

                    // per row entry, includes all necessary information and theme-ing + dividers
                    items(options) { (title, icon, route) ->
                        Column {
                            // whole row navigates to specific route per triple entry
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 60.dp)
                                    .testTag("settings_$route")
                                    .clickable {
                                        when (route) {
                                            "delete_account" -> {
                                                showDeleteDialog = true
                                            }
                                            "log_out" -> {
                                                showLogOutDialog = true
                                            }
                                            else -> {
                                                navController.navigate(route)
                                            }
                                        }
                                    }
                                    .padding(
                                        horizontal = 16.dp,
                                        vertical = 8.dp
                                    ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // vertical box houses the page icon, name and right arrow indicator
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .background(
                                            if (route in DESTRUCTIVE_ROUTES) {
                                                MaterialTheme.colorScheme.errorContainer
                                            } else {
                                                MaterialTheme.colorScheme.primaryContainer
                                            },
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                        tint = if (route in DESTRUCTIVE_ROUTES) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f)
                                )

                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                    }
                }
            }
        }
    }

    // Alert Prompts for both log out and delete account functions
    if (showDeleteDialog) {
        ShowAlertDialog(
            dialogLabel = "Delete Account? ",
            dialogCaption = "Are you sure?\nThis action cannot be undone.",
            confirmButton = {
                scope.launch { // starts coroutine so firebase deletion runs without freezing app
                    try {
                        // Delete the user's lotteries and archive their campsites first, so a
                        // failure leaves the account in place to retry instead of leaving them
                        // orphaned. Campsites are kept, inactive, for past bookings and records.
                        val ownerId = controllers.users.deviceId
                        controllers.lotteries.cancelLotteriesOfDeletedOwner(ownerId) { campsiteId ->
                            controllers.campsites.getCampsite(campsiteId)?.campsiteName
                        }
                        controllers.campsites.archiveCampsitesByOwner(ownerId)
                        if (controllers.users.deleteAccount()) {
                            showDeleteDialog = false
                        } else {
                            accountError = true
                        }
                    } catch (_: Exception) { // a failed execution is caught by catch
                        accountError = true
                    }
                }
            },
            confirmText = "Delete",
            dismissState = { showDeleteDialog = false },
            cancelText = "Cancel",
            modifier = Modifier,
            testTag = "dialog_delete_account"
        )
    }

    if (showLogOutDialog) {
        ShowAlertDialog(
            dialogLabel = "Log Out?",
            dialogCaption = "You can log back in with your email and phone number.",
            confirmButton = {
                showLogOutDialog = false
                // The app goes back to the welcome screen by itself
                controllers.users.logOut()
            },
            confirmText = "Log Out",
            dismissState = { showLogOutDialog = false },
            cancelText = "Cancel",
            modifier = Modifier,
            testTag = "dialog_log_out"
        )
    }

}
