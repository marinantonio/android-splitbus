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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.am.stbus.data.models.BusLine
import com.am.stbus.data.models.busstop.BusStop
import com.am.stbus.domain.usecases.favourites.AddFavouriteUseCase
import com.am.stbus.domain.usecases.favourites.ObserveFavouriteBusLinesUseCase
import com.am.stbus.domain.usecases.favourites.ObserveFavouriteBusStopsUseCase
import com.am.stbus.domain.usecases.favourites.RemoveFavouriteUseCase
import kotlinx.coroutines.launch

class MainViewModel(
    private val observeFavouriteBusStopsUseCase: ObserveFavouriteBusStopsUseCase,
    private val observeFavouriteBusLinesUseCase: ObserveFavouriteBusLinesUseCase,
    private val addFavouriteUseCase: AddFavouriteUseCase,
    private val removeFavouriteUseCase: RemoveFavouriteUseCase
) : ViewModel() {

    var busStopFavourites by mutableStateOf<List<BusStop>>(emptyList())
        private set

    var busLinesFavourites by mutableStateOf<List<BusLine>>(emptyList())
        private set

    init {
        startObservingFavourites()
    }

    private fun startObservingFavourites() {
        viewModelScope.launch {
            observeFavouriteBusStopsUseCase.run().collect {
                busStopFavourites = it
            }
        }

        viewModelScope.launch {
            observeFavouriteBusLinesUseCase.run().collect {
                busLinesFavourites = it
            }
        }
    }

    fun addBusStopToFavourites(busStop: BusStop) {
        viewModelScope.launch {
            addFavouriteUseCase.run(busStop)
        }
    }

    fun removeBusStopFromFavourites(busStop: BusStop) {
        viewModelScope.launch {
            removeFavouriteUseCase.run(busStop)
        }
    }

    fun addBusLineToFavourites(busLine: BusLine) {
        viewModelScope.launch {
            addFavouriteUseCase.run(busLine)
        }
    }

    fun removeBusLineFromFavourites(busLine: BusLine) {
        viewModelScope.launch {
            removeFavouriteUseCase.run(busLine)
        }
    }
}
