package com.example.lambda_bbb_events.view.ui.components.logs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.example.lambda_bbb_events.controller.admin.LogPager

/*
 * Previous and Next buttons with the page number, for moving through notification log pages.
 *
 * Outstanding issues: None known.
 */

/**
 * Previous and Next buttons with the current page number, for moving through log pages.
 *
 * @param pager The pager whose pages are being shown.
 * @param modifier Modifier applied to the row.
 *
 * Reference:
 * Anthropic. (2026). Claude Code (Claude Opus 5.5) [Large language model].
 * https://claude.com/claude-code
 * Written with the help of this AI tool.
 * Prompts:
 * - "Because my worry is overwhelming the device with like 10000 logs."
 * - "We still want it to update live."
 */
@Composable
fun LogPageControls(
    pager: LogPager,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(
            onClick = pager::previous,
            enabled = pager.hasPrevious,
            modifier = Modifier.testTag("button_logs_previous")
        ) {
            Text("Previous")
        }

        Text(
            text = "Page ${pager.pageIndex + 1}",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.testTag("text_logs_page")
        )

        TextButton(
            onClick = pager::next,
            enabled = pager.hasNext,
            modifier = Modifier.testTag("button_logs_next")
        ) {
            Text("Next")
        }
    }
}
