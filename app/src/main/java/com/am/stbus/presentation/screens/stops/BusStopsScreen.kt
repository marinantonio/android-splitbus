/*
 * MIT License
 *
 * Copyright (c) 2013 - 2025 Antonio Marin
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package com.am.stbus.presentation.screens.stops

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.am.stbus.R
import com.am.stbus.data.models.busstop.BusStop
import com.am.stbus.presentation.screens.common.AppBarScreen
import com.am.stbus.presentation.screens.common.ErrorScreen
import com.am.stbus.presentation.screens.common.LoadingScreen
import com.am.stbus.presentation.theme.AppTypography
import com.am.stbus.presentation.theme.SplitBusTheme
import org.koin.androidx.compose.koinViewModel

@Composable
fun BusStopsScreen(
    viewModel: BusStopsViewModel = koinViewModel(),
    onBusStopClicked: (BusStop) -> Unit
) {

    val loading = viewModel.fullScreenLoading

    val busStops = viewModel.busStops

    var isSearching by remember { mutableStateOf(false) }

    var query by remember { mutableStateOf("") }

    val displayedStops = remember(busStops, query, isSearching) {
        if (query.isBlank()) busStops
        else busStops.filter { stop ->
            val matchesName = stop.name?.contains(query, ignoreCase = true) == true
            val matchesRoute = stop.busStopRoutes?.any { r ->
                r.name?.contains(
                    query,
                    ignoreCase = true
                ) == true
            } == true
            matchesName || matchesRoute
        }
    }

    AppBarScreen(
        title = stringResource(R.string.nav_bus_stops),
        titleColour = MaterialTheme.colorScheme.tertiary,
        titleContent = if (isSearching) {
            {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    textStyle = AppTypography.titleMedium, //MaterialTheme.typography.bodyMedium,
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = "Search",
                            style = AppTypography.titleMedium
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else null,
        actions = {
            IconButton(onClick = {
                if (isSearching) {
                    query = ""
                    isSearching = false
                } else {
                    isSearching = true
                }
            }) {
                Icon(
                    imageVector = if (isSearching) Icons.Default.Close else Icons.Default.Search,
                    contentDescription = "Search",
                    tint = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    ) {
        if (loading) {
            LoadingScreen()
        } else if (viewModel.error) {
            // Prvo pokretanje bez interneta / API greska
            ErrorScreen(stringResource(R.string.nav_bus_stops))
        } else {
            // Dok se stanice citaju iz baze lista je prazna, pa je ekran samo prazan
            LazyColumn(
                modifier = Modifier.fillMaxSize()
            ) {
                items(displayedStops) { busStop ->
                    BusStopItemView(
                        busStop = busStop,
                        onBusStopClicked = onBusStopClicked
                    )
                }
            }
        }
    }
}

@Composable
fun BusStopItemView(
    busStop: BusStop,
    onBusStopClicked: (BusStop) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onBusStopClicked(busStop)
            }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(text = formatBusStopName(busStop.name))
    }
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 0.4.dp
    )
}

@Preview
@Composable
fun BusStopArrivalsListScreenPreview() {
    SplitBusTheme {
        BusStopsScreen {}
    }
}