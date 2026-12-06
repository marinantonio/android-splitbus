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

package com.am.stbus.presentation

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.am.stbus.data.models.BusLine
import com.am.stbus.data.models.busstop.BusStop
import com.am.stbus.data.services.static.findBusLinePerId
import com.am.stbus.domain.usecases.FavouritesRoomDbUseCase
import com.am.stbus.domain.usecases.stops.ObserveFavouriteBusStopsUseCase
import com.am.stbus.domain.usecases.stops.RefreshBusStopsUseCase
import kotlinx.coroutines.launch
import timber.log.Timber

class MainViewModel(
    private val favouritesRoomDbUseCase: FavouritesRoomDbUseCase,
    observeFavouriteBusStopsUseCase: ObserveFavouriteBusStopsUseCase,
    refreshBusStopsUseCase: RefreshBusStopsUseCase
) : ViewModel() {

    // Obje liste se same osvjeze iz Room Flow-ova kad se favoriti dodaju/brisu
    // ili kad se stanice osvjeze s API-ja
    var busStopFavourites by mutableStateOf<List<BusStop>>(emptyList())
        private set

    var busLinesFavourites by mutableStateOf<List<BusLine>>(emptyList())
        private set

    init {
        // TODO makni nakon mjerenja
        val start = SystemClock.elapsedRealtime()
        Timber.d("Timing - MainViewModel init")

        viewModelScope.launch {
            observeFavouriteBusStopsUseCase().collect {
                Timber.d("Timing - favourite stops: ${it.size} after ${SystemClock.elapsedRealtime() - start}ms")
                busStopFavourites = it
            }
        }

        viewModelScope.launch {
            favouritesRoomDbUseCase.observeAll().collect { favourites ->
                Timber.d("Timing - favourite items: ${favourites.size} after ${SystemClock.elapsedRealtime() - start}ms")
                busLinesFavourites = favourites
                    .filter { it.type == TYPE_BUS_LINE }
                    .mapNotNull { findBusLinePerId(it.id) }
            }
        }

        viewModelScope.launch {
            // Stanice s API-ja trebamo samo ako korisnik ima omiljene stanice
            // (npr. prvo pokretanje nakon azuriranja). Inace ih povuce ekran Stanica.
            if (favouritesRoomDbUseCase.getAllTimetable().any { it.type == TYPE_BUS_STOP }) {
                refreshBusStopsUseCase.run()
            }
        }
    }

    // Samo upis u bazu; liste se osvjeze same preko Flow-ova
    fun addBusStopToFavourites(busStop: BusStop) {
        viewModelScope.launch { favouritesRoomDbUseCase.add(busStop.id, TYPE_BUS_STOP) }
    }

    fun removeBusStopFromFavourites(busStop: BusStop) {
        viewModelScope.launch { favouritesRoomDbUseCase.remove(busStop.id, TYPE_BUS_STOP) }
    }

    fun addBusLineToFavourites(busLine: BusLine) {
        viewModelScope.launch { favouritesRoomDbUseCase.add(busLine.id, TYPE_BUS_LINE) }
    }

    fun removeBusLineFromFavourites(busLine: BusLine) {
        viewModelScope.launch { favouritesRoomDbUseCase.remove(busLine.id, TYPE_BUS_LINE) }
    }

    private companion object {
        const val TYPE_BUS_STOP = 0
        const val TYPE_BUS_LINE = 1
    }
}
