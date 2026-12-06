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

package com.am.stbus.presentation.screens.more.maps.stops

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.am.stbus.R
import com.am.stbus.data.models.busstop.BusStop
import com.am.stbus.data.models.busstop.geoPoint
import com.am.stbus.data.models.busstop.routeNames
import com.am.stbus.presentation.screens.common.AppBarScreen
import com.am.stbus.presentation.screens.common.ErrorScreen
import com.am.stbus.presentation.screens.common.LoadingScreen
import com.am.stbus.presentation.screens.more.maps.common.BusRouteLine
import com.am.stbus.presentation.screens.more.maps.common.BusStopPopupOverlay
import com.am.stbus.presentation.screens.more.maps.common.LocationPermissionAction
import com.am.stbus.presentation.screens.more.maps.common.SPLIT_CENTER
import com.am.stbus.presentation.screens.more.maps.common.SelectedRoutesChips
import com.am.stbus.presentation.screens.more.maps.common.distinctStops
import com.am.stbus.presentation.screens.more.maps.common.rememberDotIcon
import com.am.stbus.presentation.screens.more.maps.common.rememberLocationPermissionState
import com.am.stbus.presentation.screens.more.maps.common.rememberRouteStopIcon
import com.am.stbus.presentation.screens.more.maps.common.toLatLng
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

// Ispod ovog zooma bi na ekranu bilo previse stanica (~1500), pa ih ne crtamo
private const val MIN_STOPS_ZOOM = 12.5f

private const val INITIAL_ZOOM = 13.5f

// Zoom kad se karta otvori na stanici s detalja stanice
private const val FOCUS_STOP_ZOOM = 16.5f

@Composable
fun GmapsStopsScreen(
    viewModel: GmapsStopsViewModel = koinViewModel(),
    // Stanica s detalja stanice: karta se otvori na njoj s otvorenim popupom; null = s kartice Ostalo
    focusBusStop: BusStop? = null,
    onBackClicked: () -> Unit
) {
    val context = LocalContext.current
    val resources = LocalResources.current

    LaunchedEffect(focusBusStop) {
        focusBusStop?.let(viewModel::showInitialStop)
    }

    val locationPermission = rememberLocationPermissionState()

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

    AppBarScreen(
        title = stringResource(R.string.information_gmaps_stops_title),
        titleColour = MaterialTheme.colorScheme.tertiary,
        onBackClicked = onBackClicked,
        actions = {
            LocationPermissionAction(locationPermission)
        }
    ) {
        when {
            viewModel.fullScreenLoading -> LoadingScreen()
            // Prvo pokretanje bez interneta / API greska
            viewModel.error -> ErrorScreen(stringResource(R.string.nav_bus_stops))
            else -> StopsMap(
                viewModel = viewModel,
                locationPermissionGranted = locationPermission.granted,
                initialFocus = focusBusStop?.geoPoint?.toLatLng()
            )
        }
    }

    viewModel.routeDialogStop?.let { busStop ->
        RouteSelectionDialog(
            busStop = busStop,
            checkedRouteNames = viewModel.checkedRouteNames,
            onRouteChecked = viewModel::onRouteChecked,
            onDismiss = viewModel::closeRouteDialog
        )
    }
}

@Composable
private fun StopsMap(
    viewModel: GmapsStopsViewModel,
    locationPermissionGranted: Boolean,
    initialFocus: LatLng?
) {
    val busStops = viewModel.busStops
    val selectedRoutes = viewModel.selectedRoutes
    val popupStop = viewModel.popupStop

    val coroutineScope = rememberCoroutineScope()

    // Pocetni polozaj se koristi samo prvi put; nakon rotacije kamera ostaje gdje je bila
    val cameraPositionState = rememberCameraPositionState {
        position = if (initialFocus != null) {
            CameraPosition.fromLatLngZoom(initialFocus, FOCUS_STOP_ZOOM)
        } else {
            CameraPosition.fromLatLngZoom(SPLIT_CENTER, INITIAL_ZOOM)
        }
    }

    // Vidljivi dio karte, osvjezava se kad se kamera zaustavi
    var visibleBounds by remember { mutableStateOf<LatLngBounds?>(null) }
    var zoom by remember { mutableFloatStateOf(cameraPositionState.position.zoom) }

    // isMoving se cita u snapshotFlow, ne u kompoziciji: inace bi svaki pocetak i kraj
    // pomicanja rekomponirao cijelu kartu sa stotinama stanica
    LaunchedEffect(cameraPositionState) {
        snapshotFlow { cameraPositionState.isMoving }
            .filter { moving -> !moving }
            .collect {
                cameraPositionState.projection?.visibleRegion?.latLngBounds?.let {
                    visibleBounds = it
                }
                zoom = cameraPositionState.position.zoom
            }
    }

    val routeStopIds = remember(selectedRoutes) {
        selectedRoutes.distinctStops().map { it.id }.toSet()
    }

    // Stanice u vidljivom dijelu karte + stanice odabranih ruta i stanica s popupom
    // (one se vide i kad je karta udaljena)
    val shownStops = remember(busStops, visibleBounds, zoom, selectedRoutes, popupStop) {
        val bounds = visibleBounds
        val inView = if (bounds != null && zoom >= MIN_STOPS_ZOOM) {
            busStops.filter { busStop ->
                busStop.geoPoint?.let { bounds.contains(it.toLatLng()) } == true
            }
        } else {
            emptyList()
        }
        (listOfNotNull(popupStop) + selectedRoutes.distinctStops() + inView).distinctBy { it.id }
    }

    val uiSettings = remember(locationPermissionGranted) {
        MapUiSettings(myLocationButtonEnabled = locationPermissionGranted)
    }

    val properties = remember(locationPermissionGranted) {
        MapProperties(isMyLocationEnabled = locationPermissionGranted)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            uiSettings = uiSettings,
            properties = properties,
            onMapLoaded = {
                cameraPositionState.projection?.visibleRegion?.latLngBounds?.let {
                    visibleBounds = it
                }
            },
            // Dodir na praznu kartu zatvori popup
            onMapClick = { viewModel.hidePopup() }
        ) {
            val stopIcon = rememberDotIcon(
                fill = Color.White,
                stroke = Color(0xFF3C4043),
                diameter = 18.dp,
                strokeWidth = 3.5.dp
            )
            val routeStopIcon = rememberRouteStopIcon()

            selectedRoutes.forEach { route ->
                key(route.name) {
                    BusRouteLine(route = route)
                }
            }

            shownStops.forEach { busStop ->
                val position = busStop.geoPoint?.toLatLng() ?: return@forEach
                val onRoute = busStop.id in routeStopIds
                key(busStop.id) {
                    Marker(
                        state = rememberUpdatedMarkerState(position = position),
                        icon = if (onRoute) routeStopIcon else stopIcon,
                        anchor = Offset(0.5f, 0.5f),
                        zIndex = if (onRoute) 1f else 0f,
                        onClick = {
                            viewModel.showPopup(busStop)
                            coroutineScope.launch {
                                cameraPositionState.animate(
                                    CameraUpdateFactory.newLatLng(position),
                                    300
                                )
                            }
                            // true = bez Googleovog info prozora, popup crtamo sami (BusStopPopupOverlay)
                            true
                        }
                    )
                }
            }
        }

        popupStop?.geoPoint?.let { point ->
            key(popupStop.id) {
                val routeNames = remember { popupStop.routeNames() }
                BusStopPopupOverlay(
                    cameraPositionState = cameraPositionState,
                    position = point.toLatLng(),
                    title = popupStop.name ?: "",
                    routeNames = routeNames,
                    onClick = {
                        if (routeNames.isNotEmpty()) {
                            viewModel.openRouteDialog(popupStop)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 16.dp, start = 16.dp, end = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (selectedRoutes.isNotEmpty()) {
                SelectedRoutesChips(
                    routeNames = selectedRoutes.map { it.name },
                    onRemoveRoute = viewModel::hideRoute
                )
            }

            if (visibleBounds != null && zoom < MIN_STOPS_ZOOM) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 2.dp,
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.gmaps_zoom_in_for_stops),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

/** Dijalog s kvacicama za linije stanice; odabrane rute se odmah crtaju na karti. */
@Composable
private fun RouteSelectionDialog(
    busStop: BusStop,
    checkedRouteNames: Set<String>,
    onRouteChecked: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val routeNames = remember(busStop) { busStop.routeNames() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(text = stringResource(R.string.gmaps_select_title))
                Text(
                    text = busStop.name ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                routeNames.forEach { routeName ->
                    val checked = routeName in checkedRouteNames
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = checked,
                                role = Role.Checkbox,
                                onValueChange = { onRouteChecked(routeName, it) }
                            )
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = checked, onCheckedChange = null)
                        Text(
                            text = stringResource(R.string.gmaps_line_chip, routeName),
                            modifier = Modifier.padding(start = 12.dp),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.information_gmaps_route_selector_popup_close))
            }
        }
    )
}
