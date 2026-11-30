
package com.example.lambda_bbb_events.view.ui.components.profile


import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

/*
Prompts an easy to call alert dialog for more consequential requests
 *
 * Outstanding issues: None known.
 */

/**
 * Displays a dialog with customizable text and actions.
 *
 * @param dialogLabel Dialog title.
 * @param dialogCaption Dialog message.
 * @param confirmButton Action when confirmed ( Should be enclosed in {} ).
 * @param confirmText Confirmation button label.
 * @param dismissState Action when dismissed ( Should be enclosed in {} ).
 * @param cancelText Cancellation button label.
 * @param modifier Modifier applied to function.
 * @param testTag Test tag for the dialog, or `null` for none. When set, the confirm and
 * cancel buttons are tagged "<testTag>_confirm" and "<testTag>_cancel".
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Changed with the help of this AI tool (added test tags).
 * Prompts:
 * - "Can you finish the to do in settings screen"
 */

@Composable
fun ShowAlertDialog(
    dialogLabel: String,
    dialogCaption: String,
    confirmButton: () -> Unit,
    confirmText: String,
    dismissState: () -> Unit,
    cancelText: String,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
        AlertDialog(
            modifier = modifier.taggedWith(testTag),
            containerColor = MaterialTheme.colorScheme.surface,
            // close dialog when the user taps outside the box in specific state.
            onDismissRequest = dismissState,
            title = { Text(dialogLabel) },
            text = { Text(dialogCaption) },
            confirmButton = {
                TextButton(
                    onClick = confirmButton,
                    modifier = Modifier.taggedWith(testTag?.let { "${it}_confirm" })
                ) { Text(confirmText, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(
                    onClick = dismissState,
                    modifier = Modifier.taggedWith(testTag?.let { "${it}_cancel" })
                ) {
                    Text(cancelText)
                }
            }
        )
}

/**
 * Adds a test tag to this modifier, or leaves it unchanged when [tag] is `null`.
 *
 * @param tag The test tag to add, or `null` for none.
 * @return The modifier with the tag added.
 */
private fun Modifier.taggedWith(tag: String?): Modifier =
    if (tag == null) this else this.testTag(tag)
