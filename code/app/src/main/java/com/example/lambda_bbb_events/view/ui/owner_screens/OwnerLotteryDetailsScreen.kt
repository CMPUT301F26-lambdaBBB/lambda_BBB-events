package com.example.lambda_bbb_events.view.ui.owner_screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.lambda_bbb_events.controller.AppControllers
import com.example.lambda_bbb_events.controller.lottery.LotteryFilter
import com.example.lambda_bbb_events.controller.lottery.LotteryPhase
import com.example.lambda_bbb_events.model.lottery.Lottery
import com.example.lambda_bbb_events.model.lottery.WaitlistEntry
import com.example.lambda_bbb_events.view.ui.components.common.ScreenTitle
import com.example.lambda_bbb_events.view.ui.components.lottery.EntryStatusPill
import com.example.lambda_bbb_events.view.ui.components.lottery.OwnerLotteryCard
import com.example.lambda_bbb_events.view.ui.components.lottery.formatSingleDate
import com.example.lambda_bbb_events.view.ui.components.messaging.WaitlistMessageButton
import com.example.lambda_bbb_events.controller.messaging.GroupMessageSender
import kotlinx.coroutines.launch
import com.example.lambda_bbb_events.view.ui.components.navigation.rememberBackAction

/*
 * Screen showing an owner one lottery and the entrants on its waitlist, where they can message
 * the waitlist.
 *
 * Outstanding issues: Refreshing reloads the lottery, every entry and every entrant's name.
 */

/**
 * Displays a lottery and the list of entrants who joined its waitlist.
 *
 * Each entrant has info about their name, number of guests, when they joined, and the
 * state of their entry.
 *
 * @param navController Controls screen navigation.
 * @param controllers The controllers for the app.
 * @param lotteryId The ID of the lottery.
 */
@Composable
fun OwnerLotteryDetailsScreen(
    navController: NavController,
    controllers: AppControllers,
    lotteryId: String
) {
    val goBack = rememberBackAction(navController)

    var lottery by remember { mutableStateOf<Lottery?>(null) }
    var entries by remember { mutableStateOf<List<WaitlistEntry>>(emptyList()) }
    var names by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var isLoading by remember { mutableStateOf(true) }
    var reloadCount by remember { mutableIntStateOf(0) } // changing it loads everything again, terrible but it works i guess

    var showDeleteDialog by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }
    var deleteErrorMessage by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()

    LaunchedEffect(lotteryId, reloadCount) {
        val loadedLottery = controllers.lotteries.getLottery(lotteryId)

        if (loadedLottery != null) {
            val loadedEntries = controllers.waitlistEntries.getEntriesForLottery(lotteryId)
            val loadedNames = mutableMapOf<String, String>()

            for (entry in loadedEntries) {
                loadedNames[entry.entrantId] = controllers.users.getUserName(entry.entrantId)
            }

            entries = loadedEntries
            names = loadedNames
        }

        lottery = loadedLottery
        isLoading = false
    }

    val currentLottery = lottery

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTitle(
            title = "Lottery Details",
            navController = navController,
            showBack = true
        )

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary
                )
            }
        } else if (currentLottery == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Lottery not found",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            val campsiteId = currentLottery.campsiteIds.firstOrNull() ?: ""

            // get lottery number
            val allLotteries = controllers.lotteries.getLotteriesForCampsite(
                campsiteId,
                LotteryFilter.ALL
            )
            var lotteryNumber = 0
            for (i in allLotteries.indices) {
                if (allLotteries[i].lotteryId == currentLottery.lotteryId) {
                    lotteryNumber = i + 1
                }
            }

            val lotteryPhase = controllers.lotteries.getPhase(currentLottery)

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    OwnerLotteryCard(
                        lotteryNumber = lotteryNumber,
                        lottery = currentLottery,
                        phase = controllers.lotteries.getPhase(currentLottery),
                        controllers = controllers,
                        onClick = {}
                    )
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (lotteryPhase == LotteryPhase.WAITING_FOR_OWNERS) {
                            Text(
                                text = "Waiting for the other owners to accept this lottery.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (lotteryPhase == LotteryPhase.UPCOMING || lotteryPhase == LotteryPhase.REGISTRATION_OPEN) {
                            Text(
                                text = "Winners are drawn after registration ends on " +
                                        "${formatSingleDate(currentLottery.registrationEnd)}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    OutlinedButton(
                        onClick = {
                            navController.navigate("edit_lottery/${currentLottery.lotteryId}")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Edit Lottery")
                    }
                }

                item {
                    OutlinedButton(
                        onClick = { showDeleteDialog = true },
                        enabled = !isDeleting,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isDeleting) "Deleting..." else "Delete Lottery")
                    }
                }

                if (deleteErrorMessage != null) {
                    item {
                        Text(
                            text = deleteErrorMessage ?: "",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                item {
                    HorizontalDivider()
                    Spacer(Modifier.height(12.dp))

                    val waitlistTitle = if (currentLottery.waitlistCapacity == null) {
                        "Waitlist (${entries.size})"
                    } else {
                        "Waitlist (${entries.size} / ${currentLottery.waitlistCapacity})"
                    }

                    Text(
                        text = waitlistTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                if (entries.isNotEmpty()) {
                    item {
                        val campsiteId = currentLottery.campsiteIds.firstOrNull().orEmpty()
                        WaitlistMessageButton(
                            entries = entries,
                            sender = remember { GroupMessageSender(controllers.users) },
                            campsiteId = campsiteId,
                            campsiteName = controllers.campsites.getCampsite(campsiteId)?.campsiteName.orEmpty()
                        )
                    }
                }

                if (entries.isEmpty()) {
                    item {
                        Text(
                            text = "Nobody has joined this lottery yet.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(entries) { entry ->
                    EntrantRow(
                        name = names[entry.entrantId] ?: "Unknown user",
                        entry = entry
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(50.dp))
                }
            }
        }
    }

    if (showDeleteDialog && currentLottery != null) {
        AlertDialog(
            onDismissRequest = {
                if (!isDeleting) {
                    showDeleteDialog = false
                }
            },
            title = {
                Text("Delete Lottery?")
            },
            text = {
                Text(
                    "Are you sure you want to delete this lottery? " +
                            "Everyone on its waitlist will lose their entry. " +
                            "This can't be undone."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = {
                        isDeleting = true
                        deleteErrorMessage = null

                        scope.launch {
                            try {
                                controllers.lotteries.deleteLottery(currentLottery)

                                showDeleteDialog = false
                                goBack()
                            } catch (e: Exception) {
                                deleteErrorMessage = e.message ?: "Failed to delete lottery."
                                showDeleteDialog = false
                            } finally {
                                isDeleting = false
                            }
                        }
                    }
                ) {
                    Text(
                        text = "Delete",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = { showDeleteDialog = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

}

/**
 * Displays info of an entrant on the waitlist including their name, number of guests,
 * the day they joined, and the status of their entry.
 *
 * @param name The entrant's name.
 * @param entry The entrant's waitlist entry.
 */
@Composable
private fun EntrantRow(name: String, entry: WaitlistEntry) {
    val rowShape = RoundedCornerShape(12.dp)
    val guestWord = if (entry.numberOfGuests == 1) "guest" else "guests"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, rowShape)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${entry.numberOfGuests} $guestWord  |  Joined ${formatSingleDate(entry.joinedAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        EntryStatusPill(entry.status)
    }
}