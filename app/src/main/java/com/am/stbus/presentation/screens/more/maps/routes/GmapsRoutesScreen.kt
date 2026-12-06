/*
 * MIT License
 *
 * Copyright (c) 2013 - 2026 Antonio Marin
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

package com.am.stbus.presentation.screens.more.maps.routes

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.am.stbus.R
import com.am.stbus.presentation.screens.common.AppBarScreen
import com.am.stbus.presentation.screens.more.maps.common.BusMarker
import com.am.stbus.presentation.screens.more.maps.common.BusRouteLine
import com.am.stbus.presentation.screens.more.maps.common.BusRouteStops
import com.am.stbus.presentation.screens.more.maps.common.LocationPermissionAction
import com.am.stbus.presentation.screens.more.maps.common.SPLIT_CENTER
import com.am.stbus.presentation.screens.more.maps.common.SelectedRoutesChips
import com.am.stbus.presentation.screens.more.maps.common.latLngBounds
import com.am.stbus.presentation.screens.more.maps.common.rememberBusIcons
import com.am.stbus.presentation.screens.more.maps.common.rememberLocationPermissionState
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.GoogleMapComposable
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GmapsRoutesScreen(
    viewModel: GmapsRoutesViewModel = koinViewModel(),
    // Linija odabrana na detalju linije (npr. "9"); null = karta otvorena s kartice Ostalo
    initialRouteName: String? = null,
    onBackClicked: () -> Unit
) {

    val context = LocalContext.current
    val resources = LocalResources.current

    val lifecycleOwner = LocalLifecycleOwner.current

    val locationPermission = rememberLocationPermissionState()

    // ON_RESUME: (re)connect the hub. ON_PAUSE: disconnect the hub. The observer also gets
    // ON_RESUME right away when added, so this is what starts the hub when the screen first opens.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.onResume()

                Lifecycle.Event.ON_PAUSE -> viewModel.onPause()

                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            // Leaving the screen (back or another tab) also disconnects
            viewModel.onPause()
        }
    }

    val routeError = viewModel.routeError
    LaunchedEffect(routeError) {
        if (routeError != null) {
            Toast.makeText(
                context,
                resources.getString(R.string.gmaps_route_not_available, routeError),
                Toast.LENGTH_SHORT
            ).show()
            viewModel.onRouteErrorShown()
        }
    }

    val pullToRefreshLoading = viewModel.vehiclesLoading

    val selectedLine = viewModel.selectedLine

    val selectedRoute = viewModel.selectedRoute

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(SPLIT_CENTER, 12f)
    }

    LaunchedEffect(initialRouteName) {
        initialRouteName?.let(viewModel::showInitialRoute)
    }

    // newLatLngBounds radi tek kad karta ima velicinu, zato cekamo onMapLoaded
    var mapLoaded by remember { mutableStateOf(false) }
    val routeToFocus = viewModel.routeToFocus
    val routePaddingPx = with(LocalDensity.current) { ROUTE_FOCUS_PADDING.roundToPx() }

    LaunchedEffect(routeToFocus, mapLoaded) {
        val route = routeToFocus ?: return@LaunchedEffect
        if (!mapLoaded) return@LaunchedEffect
        try {
            route.latLngBounds()?.let { bounds ->
                cameraPositionState.animate(
                    CameraUpdateFactory.newLatLngBounds(
                        bounds,
                        routePaddingPx
                    ), 600
                )
            }
        } finally {
            // I kad korisnik prekine animaciju, ne skaci opet na rutu
            viewModel.onRouteFocused()
        }
    }

    val uiSettings = remember(locationPermission.granted) {
        MapUiSettings(myLocationButtonEnabled = locationPermission.granted)
    }

    val properties = remember(locationPermission.granted) {
        MapProperties(isMyLocationEnabled = locationPermission.granted)
    }

    AppBarScreen(
        title = stringResource(R.string.information_gmaps_title),
        titleColour = MaterialTheme.colorScheme.tertiary,
        onBackClicked = onBackClicked,
        actions = {
            LocationPermissionAction(locationPermission)
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = cameraPositionState,
                uiSettings = uiSettings,
                properties = properties,
                onMapLoaded = { mapLoaded = true }
                // Dodir na kartu ne sakriva rutu; za to sluzi X na oznaci linije
            ) {
                if (selectedRoute != null) {
                    key(selectedRoute.name) {
                        BusRouteLine(route = selectedRoute)
                        BusRouteStops(route = selectedRoute)
                    }
                }

                LiveBusMarkers(viewModel = viewModel)
            }

            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 16.dp, start = 16.dp, end = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (pullToRefreshLoading) {
                    ContainedLoadingIndicator(
                        modifier = Modifier.requiredSize(
                            width = 48.dp,
                            height = 48.dp,
                        ),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        indicatorColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }

                // Oznaka se vidi odmah (i ako ruta nije dostupna), da X uvijek vrati sve autobuse
                if (selectedLine != null) {
                    SelectedRoutesChips(
                        routeNames = listOf(selectedLine),
                        onRemoveRoute = { viewModel.clearSelectedRoute() }
                    )
                }
            }
        }
    }
}

/**
 * Autobusi na karti. Zaseban composable jer se vozila mijenjaju vise puta u sekundi:
 * citaju se samo ovdje, pa se na svaki pomak rekomponira samo ovo, ne cijela karta i ruta.
 */
@Composable
@GoogleMapComposable
private fun LiveBusMarkers(viewModel: GmapsRoutesViewModel) {
    val vehicles = viewModel.vehicleData.values

    // Ikone za sve linije na karti (ne samo prikazane), da skidanje filtera ne crta ikone ponovno
    val busIcons = rememberBusIcons(vehicles.mapTo(HashSet()) { it.busLine })

    vehicles.forEach { vehicle ->
        // Uz odabranu liniju samo njeni autobusi
        if (!viewModel.isVisible(vehicle)) return@forEach
        key(vehicle.id) {
            BusMarker(
                state = rememberUpdatedMarkerState(
                    position = LatLng(vehicle.latitude, vehicle.longitude)
                ),
                icon = busIcons[vehicle.busLine],
                onClick = { viewModel.onBusClicked(vehicle.busLine) }
            )
        }
    }
}

// Razmak rute od ruba karte kad kamera skoci na nju (oznaka linije je gore)
private val ROUTE_FOCUS_PADDING = 64.dp
