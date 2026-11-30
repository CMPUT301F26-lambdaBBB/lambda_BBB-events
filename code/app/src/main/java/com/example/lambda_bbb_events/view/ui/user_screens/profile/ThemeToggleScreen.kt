package com.example.lambda_bbb_events.view.ui.user_screens.profile

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.lambda_bbb_events.controller.AppControllers
import com.example.lambda_bbb_events.view.ui.components.common.ScreenTitle
import com.example.lambda_bbb_events.view.ui.components.navigation.BottomNavigationBar
import com.example.lambda_bbb_events.view.ui.components.profile.ChoiceToggle
/*
Provides togglable buttons to switch between light mode, dark mode, and Android's setting
 *
 * Outstanding issues: None known.
 */

/**
 * Displays togglable appearance settings for switching themes: light, dark,
 * or System, which follows Android's dark mode setting.
 *
 * @param navController Handles navigation.
 * @param controllers Application controllers.
 * @param darkTheme The theme the user picked: `true` for dark, `false` for light,
 * or `null` to follow Android's setting.
 * @param onDarkThemeChange Updates the app theme with the picked option.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Changed with the help of this AI tool (added the System option).
 * Prompts:
 * - "And then add a third button to the settings as system settings."
 */
@Composable
fun Theme_Toggle(
    navController: NavController,
    controllers: AppControllers,
    darkTheme: Boolean?,
    onDarkThemeChange: (Boolean?) -> Unit
) {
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
                .testTag("screen_appearance"), // test to see if dark mode function works
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ScreenTitle(
                title = "Appearance",
                navController = navController,
                showNotifications = false,
                showBack = true
            )

            Spacer(modifier = Modifier.height(24.dp))
            ChoiceToggle(
                options = listOf(false to "Light", true to "Dark", null to "System"),
                selected = darkTheme,
                onSelect = onDarkThemeChange,
                optionPadding = 20.dp,
                modifier = Modifier.testTag("toggle_theme")
            )
        }
    }
}
