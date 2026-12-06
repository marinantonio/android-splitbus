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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.am.stbus.data.models.busstop.BusRoute
import com.am.stbus.data.models.busstop.BusStop
import com.am.stbus.data.models.busstop.geoPoint
import com.am.stbus.domain.usecases.gmaps.GetBusRouteUseCase
import com.am.stbus.domain.usecases.gmaps.RefreshRouteShapesUseCase
import com.am.stbus.domain.usecases.stops.GetBusStopsUseCase
import com.am.stbus.domain.usecases.stops.RefreshBusStopsUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import timber.log.Timber

class GmapsStopsViewModel(
    private val getBusStopsUseCase: GetBusStopsUseCase,
    private val refreshBusStopsUseCase: RefreshBusStopsUseCase,
    private val getBusRouteUseCase: GetBusRouteUseCase,
    private val refreshRouteShapesUseCase: RefreshRouteShapesUseCase
) : ViewModel() {

    // Samo stanice s koordinatama
    var busStops by mutableStateOf<List<BusStop>>(emptyList())
        private set

    // Full screen loading samo kad nema nista u bazi i cekamo API (isto kao tab Stanice)
    var fullScreenLoading by mutableStateOf(false)
        private set

    // API nije uspio, a nemamo stanica u bazi
    var error by mutableStateOf(false)
        private set

    // Kvacice u dijalogu; mijenjaju se odmah, a ruta se doda u selectedRoutes kad se izracuna
    var checkedRouteNames by mutableStateOf<Set<String>>(emptySet())
        private set

    // Rute prikazane na karti, redom kojim su odabrane
    var selectedRoutes by mutableStateOf<List<BusRoute>>(emptyList())
        private set

    // Stanica ciji je popup otvoren; null = nema popupa
    var popupStop by mutableStateOf<BusStop?>(null)
        private set

    // Stanica cije su linije u dijalogu s kvacicama; null = dijalog zatvoren
    var routeDialogStop by mutableStateOf<BusStop?>(null)
        private set

    // Linija za koju ruta nije dostupna; ekran prikaze poruku i javi onRouteErrorShown()
    var routeError by mutableStateOf<String?>(null)
        private set

    private val routeJobs = mutableMapOf<String, Job>()

    init {
        viewModelScope.launch {
            loadBusStops()
        }
        // Oblici ruta (GTFS) se skidaju jednom mjesecno u pozadini, da budu spremni prije prvog dodira
        viewModelScope.launch {
            refreshRouteShapesUseCase.run()
        }
    }

    private suspend fun loadBusStops() {
        getBusStopsUseCase.run().onSuccess { showBusStops(it) }

        if (busStops.isEmpty()) {
            fullScreenLoading = true
        }

        // Ne radi nista ako su stanice mladje od mjesec dana; inace osvjezi u pozadini
        refreshBusStopsUseCase.run()
            .onSuccess {
                getBusStopsUseCase.run().onSuccess { showBusStops(it) }
            }
            .onFailure {
                error = busStops.isEmpty()
            }

        fullScreenLoading = false
    }

    private fun showBusStops(allBusStops: List<BusStop>) {
        busStops = allBusStops.filter { it.geoPoint != null }
    }

    // Dodir na stanicu na karti
    fun showPopup(busStop: BusStop) {
        popupStop = busStop
    }

    // Pocetna stanica se otvori samo jednom, ne opet nakon rotacije ili ako je korisnik zatvorio popup
    private var initialStopHandled = false

    /** Karta otvorena s detalja stanice: odmah otvori njen popup (kamera vec krece na stanici). */
    fun showInitialStop(busStop: BusStop) {
        if (initialStopHandled) return
        initialStopHandled = true
        popupStop = busStop
    }

    // Dodir na praznu kartu
    fun hidePopup() {
        popupStop = null
    }

    // Dodir na popup stanice
    fun openRouteDialog(busStop: BusStop) {
        routeDialogStop = busStop
    }

    fun closeRouteDialog() {
        routeDialogStop = null
    }

    fun onRouteChecked(routeName: String, checked: Boolean) {
        if (checked) showRoute(routeName) else hideRoute(routeName)
    }

    fun hideRoute(routeName: String) {
        checkedRouteNames = checkedRouteNames - routeName
        routeJobs.remove(routeName)?.cancel()
        selectedRoutes = selectedRoutes.filterNot { it.name == routeName }
    }

    private fun showRoute(routeName: String) {
        if (routeName in checkedRouteNames) return
        checkedRouteNames = checkedRouteNames + routeName

        routeJobs[routeName] = viewModelScope.launch {
            getBusRouteUseCase.run(routeName)
                .onSuccess { route ->
                    if (selectedRoutes.none { it.name == routeName }) {
                        selectedRoutes = selectedRoutes + route
                    }
                }
                .onFailure {
                    Timber.w("Route for line $routeName not available: $it")
                    checkedRouteNames = checkedRouteNames - routeName
                    routeError = routeName
                }
            routeJobs.remove(routeName)
        }
    }

    fun onRouteErrorShown() {
        routeError = null
    }
}
