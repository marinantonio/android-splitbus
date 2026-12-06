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

package com.am.stbus.presentation.screens.stops

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.am.stbus.data.models.busstop.BusStop
import com.am.stbus.domain.usecases.stops.GetBusStopsUseCase
import com.am.stbus.domain.usecases.stops.RefreshBusStopsUseCase
import kotlinx.coroutines.launch

class BusStopsViewModel(
    private val getBusStopsUseCase: GetBusStopsUseCase,
    private val refreshBusStopsUseCase: RefreshBusStopsUseCase
) : ViewModel() {

    // Prazna lista dok se baza cita; ekran je tada samo prazan
    var busStops by mutableStateOf<List<BusStop>>(emptyList())
        private set

    // Full screen loading samo kad nema nista u bazi i cekamo API
    var fullScreenLoading by mutableStateOf(false)
        private set

    // API nije uspio, a nemamo stanica u bazi
    var error by mutableStateOf(false)
        private set

    init {
        // viewModelScope je Main.immediate, a stanice iz memorije se vracaju bez suspendiranja,
        // pa je kod povratka na tab lista tu prije prvog frame-a
        viewModelScope.launch {
            loadBusStops()
        }
    }

    private suspend fun loadBusStops() {
        getBusStopsUseCase.run().onSuccess { busStops = it }

        if (busStops.isEmpty()) {
            fullScreenLoading = true
        }

        // Ne radi nista ako su stanice mladje od mjesec dana; inace osvjezi u pozadini
        refreshBusStopsUseCase.run()
            .onSuccess {
                // Ponovno citanje i kad nismo mi osvjezili: Pocetna je mozda upravo spremila stanice.
                // Ako se nista nije promijenilo, ovo je iz memorije.
                getBusStopsUseCase.run().onSuccess { busStops = it }
            }
            .onFailure {
                // Stare stanice (ako postoje) ostaju na ekranu
                error = busStops.isEmpty()
            }

        fullScreenLoading = false
    }
}
