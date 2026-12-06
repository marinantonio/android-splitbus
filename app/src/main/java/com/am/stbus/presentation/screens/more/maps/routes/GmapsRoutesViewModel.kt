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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.am.stbus.data.models.LiveVehicle
import com.am.stbus.data.models.busstop.BusRoute
import com.am.stbus.domain.usecases.gmaps.GetBusRouteUseCase
import com.am.stbus.domain.usecases.gmaps.GetLiveVehiclesFromHubConnection
import com.am.stbus.domain.usecases.gmaps.GetLiveVehiclesUseCase
import com.am.stbus.domain.usecases.gmaps.RefreshRouteShapesUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import timber.log.Timber

class GmapsRoutesViewModel(
    private val getLiveVehiclesUseCase: GetLiveVehiclesUseCase,
    private val getLiveVehiclesFromHubConnection: GetLiveVehiclesFromHubConnection,
    private val getBusRouteUseCase: GetBusRouteUseCase,
    private val refreshRouteShapesUseCase: RefreshRouteShapesUseCase
) : ViewModel() {

    // Autobusi po id-u. Hub salje jedan autobus po poruci, pa je azuriranje O(1) umjesto
    // trazenja po listi; citaju se samo u LiveBusMarkers, pa samo on rekomponira na svaki pomak.
    val vehicleData = mutableStateMapOf<Long, GmapsLiveBus>()

    var vehiclesLoading by mutableStateOf(true)
        private set

    // Odabrana linija (dodir na autobus ili otvoreno s detalja linije): na karti su samo njeni
    // autobusi, a X na oznaci linije vrati sve. Postavlja se odmah, prije nego se ruta ucita.
    var selectedLine by mutableStateOf<String?>(null)
        private set

    // Ruta odabrane linije; null dok se ucitava ili ako nije dostupna
    var selectedRoute by mutableStateOf<BusRoute?>(null)
        private set

    // Linija za koju ruta nije dostupna; ekran prikaze poruku i javi onRouteErrorShown()
    var routeError by mutableStateOf<String?>(null)
        private set

    private var routeJob: Job? = null

    init {
        // Oblici ruta (GTFS) se skidaju jednom mjesecno u pozadini, da budu spremni prije prvog dodira
        viewModelScope.launch {
            refreshRouteShapesUseCase.run()
        }
    }

    fun onBusClicked(busLine: String) {
        // Ponovni klik na autobus odabrane linije sakrije rutu i vrati sve autobuse
        if (selectedLine.equals(busLine.trim(), ignoreCase = true)) {
            clearSelectedRoute()
            return
        }
        selectLine(busLine, focusCamera = false)
    }

    private fun selectLine(busLine: String, focusCamera: Boolean) {
        val line = busLine.trim()
        selectedLine = line
        selectedRoute = null
        routeToFocus = null

        routeJob?.cancel()
        routeJob = viewModelScope.launch {
            getBusRouteUseCase.run(line)
                .onSuccess {
                    selectedRoute = it
                    if (focusCamera) {
                        routeToFocus = it
                    }
                }
                .onFailure {
                    // Filter autobusa ostaje; X na oznaci linije ga makne
                    Timber.w("Route for line $line not available: $it")
                    routeError = line
                }
        }
    }

    /** Je li autobus vidljiv: bez odabrane linije svi, inace samo autobusi te linije. */
    fun isVisible(bus: GmapsLiveBus): Boolean {
        val line = selectedLine ?: return true
        return bus.busLine.trim().equals(line, ignoreCase = true)
    }

    // Ruta na koju kamera treba skociti (otvoreno s detalja linije); ekran javi onRouteFocused()
    var routeToFocus by mutableStateOf<BusRoute?>(null)
        private set

    // Pocetna linija se odabere samo jednom, ne opet nakon rotacije ili ako ju je korisnik sakrio
    private var initialRouteHandled = false

    /** Karta otvorena s detalja linije: samo autobusi te linije, njena ruta i kamera na ruti. */
    fun showInitialRoute(routeName: String) {
        if (initialRouteHandled) return
        initialRouteHandled = true
        selectLine(routeName, focusCamera = true)
    }

    fun onRouteFocused() {
        routeToFocus = null
    }

    // X na oznaci linije: makni rutu i opet prikazi sve autobuse
    fun clearSelectedRoute() {
        routeJob?.cancel()
        selectedLine = null
        selectedRoute = null
        routeToFocus = null
    }

    fun onRouteErrorShown() {
        routeError = null
    }

    // Popis vozila (garazni broj -> linija); dohvaca se jednom, a hub se spaja na svaki resume
    private var liveVehicles: List<LiveVehicle>? = null

    private var resumed = false

    // stop() ne koristi viewModelScope (on je ovdje vec otkazan), pa se hub sigurno ugasi
    override fun onCleared() {
        getLiveVehiclesFromHubConnection.stop(owner = this)
        super.onCleared()
    }

    // Zove ekran na ON_RESUME (i odmah kad se otvori, jer je aplikacija tada vec resumed)
    fun onResume() {
        resumed = true
        val vehicles = liveVehicles
        if (vehicles != null) {
            startSocketHub(vehicles)
        } else {
            getLiveVehiclesAndStartSocketHub()
        }
    }

    // Zove ekran na ON_PAUSE i kad se ekran zatvori
    fun onPause() {
        resumed = false
        getLiveVehiclesFromHubConnection.stop(owner = this)
    }

    private fun getLiveVehiclesAndStartSocketHub() {
        viewModelScope.launch {
            getLiveVehiclesUseCase.run()
                .onSuccess {
                    liveVehicles = it
                    // Korisnik je mozda u medjuvremenu pauzirao aplikaciju
                    if (resumed) {
                        startSocketHub(it)
                    }
                }
                .onFailure {
                    vehiclesLoading = false
                    // todo: error; pokusat ce se opet na iducem resume-u
                    Timber.wtf("Error - $it")
                }
        }
    }

    private fun startSocketHub(listOfLiveVehicles: List<LiveVehicle>) {
        // Garazni broj -> linija, jednom; hub salje desetke poruka u sekundi
        val busLinesByGarageNumber = HashMap<String, String>(listOfLiveVehicles.size)
        listOfLiveVehicles.forEach { vehicle ->
            val garageNumber = vehicle.garageNumber ?: return@forEach
            // Prvi s istim garaznim brojem vrijedi, kao prije s firstOrNull
            busLinesByGarageNumber.getOrPut(garageNumber) { vehicle.name.orEmpty() }
        }

        getLiveVehiclesFromHubConnection.start(owner = this) { socketVehicle ->

            val busLine = busLinesByGarageNumber[socketVehicle.garageNumber].orEmpty()

            if (busLine.isNotBlank()) {
                val gmapsLiveBus = GmapsLiveBus(
                    id = socketVehicle.id,
                    busLine = busLine,
                    latitude = socketVehicle.latitude,
                    longitude = socketVehicle.longitude
                )

                // SignalR zove ovo na svom threadu; Compose state mijenjamo na main threadu
                viewModelScope.launch {
                    if (vehiclesLoading) {
                        vehiclesLoading = false
                    }
                    updateVehicle(gmapsLiveBus)
                }
            }
        }
    }


    private fun updateVehicle(gmapsLiveBus: GmapsLiveBus) {
        // Autobus koji stoji salje iste koordinate; bez promjene nema ni rekompozicije
        if (vehicleData[gmapsLiveBus.id] != gmapsLiveBus) {
            vehicleData[gmapsLiveBus.id] = gmapsLiveBus
        }
    }

    data class GmapsLiveBus(
        val id: Long,
        val busLine: String,
        val latitude: Double,
        val longitude: Double
    )
}