
package com.example.lambda_bbb_events.view.ui.components.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
Provides togglable buttons to be re-used throughout the app to switch between options
 *
 * Outstanding issues: None known.
 */

/**
 * Displays an On/Off toggle.
 *
 * @param isOn Whether the toggle is enabled.
 * @param onToggle Called when an option is selected.
 * @param modifier Modifier applied to the toggle.
 * @param onText Displayed Text on "True" button.
 * @param offText Displayed Text on "False" button.
 */
@Composable
fun ToggleButton(
    isOn: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onText: String,
    offText: String,
) {
    ChoiceToggle(
        options = listOf(true to onText, false to offText),
        selected = isOn,
        onSelect = onToggle,
        modifier = modifier
    )
}

/**
 * Displays a pill-shaped row of options where exactly one is selected.
 * The selected option is highlighted and shows a check mark.
 *
 * @param options Each option's value and the text shown on its button, in display order.
 * @param selected The value of the selected option.
 * @param onSelect Called with an option's value when it is tapped.
 * @param modifier Modifier applied to the row.
 * @param optionPadding Horizontal padding inside each option; smaller fits more options.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Changed with the help of this AI tool (generalized from two options to any number).
 * Prompts:
 * - "And then add a third button to the settings as system settings."
 */
@Composable
fun <T> ChoiceToggle(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    optionPadding: Dp = 28.dp
) {
    val shape = RoundedCornerShape(50)

    Row(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEach { (value, title) ->
            ChoiceOption(
                title = title,
                isSelected = selected == value,
                onClick = { onSelect(value) },
                shape = shape,
                horizontalPadding = optionPadding
            )
        }
    }
}

/**
 * Displays one option of a [ChoiceToggle].
 *
 * @param title The text shown on the option.
 * @param isSelected Whether this option is the selected one.
 * @param onClick Called when the option is tapped.
 * @param shape The shape of the option's highlight.
 * @param horizontalPadding Horizontal padding inside the option.
 */
@Composable
private fun ChoiceOption(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    shape: Shape,
    horizontalPadding: Dp
) {
    Row(
        modifier = Modifier
            .clip(shape)
            .background(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer
                else Color.Transparent
            )
            .selectable(
                selected = isSelected,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = horizontalPadding, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(modifier = Modifier.width(4.dp))
        }

        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected)
                MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface
        )
    }
}
