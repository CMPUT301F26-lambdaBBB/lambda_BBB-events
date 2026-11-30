package com.example.lambda_bbb_events.view.ui.user_screens.profile

import android.Manifest
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.navigation.NavController
import com.example.lambda_bbb_events.controller.AppControllers
import com.example.lambda_bbb_events.view.ui.components.common.ScreenTitle
import com.example.lambda_bbb_events.view.ui.components.common.quickToast
import com.example.lambda_bbb_events.view.ui.components.navigation.BottomNavigationBar
import com.example.lambda_bbb_events.view.ui.components.profile.ToggleButton
import kotlinx.coroutines.launch

/*
 * Screen where the user opts in to or out of notifications.
 *
 * Outstanding issues: None known.
 */

/**
 * Lets the signed-in user opt in to or out of notifications (US 01.10.01).
 *
 * Disabling always saves the opt-out. Enabling first asks Android for notification permission
 * when the app does not have it yet, and only saves the opt-in once it is granted.
 *
 * @param navController Handles navigation.
 * @param controllers Application controllers.
 */
@Composable
fun Notification_Toggle(
    navController: NavController,
    controllers: AppControllers,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isToggled by remember {
        mutableStateOf(
            controllers.users.currentUser?.notificationsEnabled == true &&
                systemAllowsNotifications(context)
        )
    }

    val saveChoice: (Boolean) -> Unit = { enabled ->
        scope.launch {
            controllers.users.setAllowNotifications(enabled)
            isToggled = enabled
            quickToast(context, choiceSavedMessage(enabled))
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) saveChoice(true) else showTurnOnInSettingsToast(context)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            BottomNavigationBar(navController)
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("screen_notification_settings"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ScreenTitle(
                title = "Notification Settings",
                navController = navController,
                showNotifications = false,
                showBack = true
            )

            Spacer(modifier = Modifier.height(24.dp))
            ToggleButton(
                isOn = isToggled,
                onToggle = { enabled ->
                    if (enabled && !systemAllowsNotifications(context)) {
                        askForNotificationPermission(context, permissionLauncher)
                    } else {
                        saveChoice(enabled)
                    }
                },
                onText = "Enable",
                offText = "Disable",
                modifier = Modifier.testTag("toggle_notifications")
            )
        }
    }
}

/**
 * Checks whether Android lets this app post notifications.
 *
 * @param context Context used to reach the notification service.
 * @return `true` if notifications are allowed in Android settings.
 */
private fun systemAllowsNotifications(context: Context): Boolean =
    NotificationManagerCompat.from(context).areNotificationsEnabled()

/**
 * Shows Android's notification permission prompt where it exists (Android 13 and newer).
 * Older versions have no prompt, so the user is told to turn notifications on in settings.
 *
 * @param context Context used to show the fallback message.
 * @param permissionLauncher Launcher for the notification permission prompt.
 */
private fun askForNotificationPermission(
    context: Context,
    permissionLauncher: ManagedActivityResultLauncher<String, Boolean>
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    } else {
        showTurnOnInSettingsToast(context)
    }
}

/**
 * Tells the user that notifications must be turned on in Android settings first.
 *
 * @param context Context used to show the message.
 */
private fun showTurnOnInSettingsToast(context: Context) {
    quickToast(
        context,
        "Turn on notifications in Android settings and try again!",
        Toast.LENGTH_LONG
    )
}

/**
 * The confirmation shown after the user's choice is saved.
 *
 * @param enabled `true` if notifications were turned on.
 * @return The message to show.
 */
private fun choiceSavedMessage(enabled: Boolean): String =
    if (enabled) "App notifications enabled!" else "App notifications disabled!"
