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

package com.am.stbus.domain.repositories

import com.am.stbus.data.models.BusLine
import com.am.stbus.data.models.busstop.BusStop
import com.am.stbus.data.models.roomdb.FavouriteItem
import com.am.stbus.data.services.room.FavouriteItemDao
import com.am.stbus.data.services.static.findBusLinePerId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Favoriti u bazi su samo (id, type). Ovdje se zna to kodiranje; van izlaze gotovi modeli.
 * Omiljene stanice cita BusStopsRepository (JOIN sa spremljenim stanicama).
 */
class FavouritesRepository(
    private val favouriteItemDao: FavouriteItemDao
) {

    // Linije su staticke, pa se id samo mapira na objekt iz BusLinesData.
    // Emitira ponovno pri svakom dodavanju/brisanju favorita.
    val favouriteBusLines: Flow<List<BusLine>> = favouriteItemDao.observeAll()
        .map { favourites ->
            favourites
                .filter { it.type == TYPE_BUS_LINE }
                .mapNotNull { findBusLinePerId(it.id) }
        }

    suspend fun addBusStop(busStop: BusStop) = add(busStop.id, TYPE_BUS_STOP)

    suspend fun removeBusStop(busStop: BusStop) = favouriteItemDao.delete(busStop.id, TYPE_BUS_STOP)

    suspend fun addBusLine(busLine: BusLine) = add(busLine.id, TYPE_BUS_LINE)

    suspend fun removeBusLine(busLine: BusLine) = favouriteItemDao.delete(busLine.id, TYPE_BUS_LINE)

    private suspend fun add(id: Int, type: Int) {
        favouriteItemDao.insert(FavouriteItem(id = id, type = type))
    }

    private companion object {
        const val TYPE_BUS_STOP = 0
        const val TYPE_BUS_LINE = 1
    }
}
