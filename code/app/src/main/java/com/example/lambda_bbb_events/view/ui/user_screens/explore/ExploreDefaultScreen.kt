package com.example.lambda_bbb_events.view.ui.user_screens.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.lambda_bbb_events.controller.AppControllers
import com.example.lambda_bbb_events.view.ui.components.navigation.BottomNavigationBar
import com.example.lambda_bbb_events.view.ui.components.filter.HomeCampsiteFilter
import com.example.lambda_bbb_events.view.ui.components.common.ScreenTitle
import com.example.lambda_bbb_events.view.ui.components.common.SearchBar
import com.example.lambda_bbb_events.view.ui.components.campsite.VerticalCampsiteCard

/*
 * The Explore screen's list view of campsites, with search and filters.
 *
 * Outstanding issues: None known.
 */

/**
 * Displays the campsite exploration screen.
 *
 * Allows users to search, filter, and browse campsites.
 * Selecting a campsite opens its details screen.
 *
 * @param navController Handles screen navigation.
 * @param controllers Manages campsite searches and filters.
 */
@Composable
fun ExploreDefaultScreen(
    navController: NavController,
    controllers: AppControllers
) {
    var query by remember {
        mutableStateOf(controllers.campsites.searchQuery)
    }

    var openFilter by remember {
        mutableStateOf(false)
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
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            ScreenTitle(
                title = "Explore",
                navController = navController
            )

            // Search bar and QR scanner.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SearchBar(
                    label = "Search Campsites",
                    placeholder = "Search campsites...",
                    query = query,
                    onQueryChange = {
                        query = it
                        controllers.campsites.search(it)
                    },
                    onSearch = {
                        controllers.campsites.search(query)
                    },
                    modifier = Modifier.weight(1f)
                )

                IconButton(
                    onClick = {
                        navController.navigate("qr_scanner")
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = "QR Scanner",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Filter button.
            AssistChip(
                onClick = {
                    openFilter = true
                },
                label = {
                    Text(
                        text = "Filters",
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.FilterAlt,
                        contentDescription = "Filter"
                    )
                },
                shape = RoundedCornerShape(100.dp),
                colors = AssistChipDefaults.assistChipColors(
                    containerColor =
                        MaterialTheme.colorScheme.primaryContainer,
                    labelColor =
                        MaterialTheme.colorScheme.onPrimaryContainer,
                    leadingIconContentColor =
                        MaterialTheme.colorScheme.onPrimaryContainer
                ),
                border = AssistChipDefaults.assistChipBorder(
                    enabled = true,
                    borderColor =
                        MaterialTheme.colorScheme.outlineVariant
                )
            )

            Spacer(modifier = Modifier.height(2.dp))

            // Campsite search results.
            val results = controllers.campsites.getSearchResults()

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(results) { campsite ->

                    VerticalCampsiteCard(
                        campsite = campsite,
                        onClick = {
                            navController.navigate(
                                "campsite_details/${campsite.campsiteId}"
                            )
                        }
                    )
                }
            }
        }
    }

    // Campsite filter dialog.
    if (openFilter) {
        HomeCampsiteFilter(
            campsiteController = controllers.campsites,
            onDismiss = {
                openFilter = false
            },
            onShowResults = {
                openFilter = false
            }
        )
    }
}