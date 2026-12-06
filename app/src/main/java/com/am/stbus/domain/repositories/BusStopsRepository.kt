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

import com.am.stbus.common.Constants.BUS_STOPS_REFRESH_DAYS
import com.am.stbus.data.models.busstop.BusStop
import com.am.stbus.data.models.busstop.sortedByRouteCount
import com.am.stbus.data.models.roomdb.toBusStop
import com.am.stbus.data.models.roomdb.toBusStopCached
import com.am.stbus.data.services.room.BusStopCachedDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.threeten.bp.ZonedDateTime
import timber.log.Timber
import kotlin.coroutines.cancellation.CancellationException

class BusStopsRepository(
    private val busStopCachedDao: BusStopCachedDao,
    private val prometApiRepository: PrometApiRepository
) {

    // Stanice u memoriji, da povratak na tab Stanice bude odmah.
    // Brise se kad se stanice osvjeze s API-ja.
    @Volatile
    private var cachedBusStops: List<BusStop>? = null

    // Cita samo omiljene stanice (JOIN s FavouriteItem), zato su favoriti brzi.
    // JOIN ne vraca nista dok stanice nisu u bazi (npr. prvo pokretanje nakon azuriranja),
    // pa ih uz to povucemo s API-ja ako korisnik ima omiljene stanice. Osvjezavanje ide
    // paralelno, da favoriti iz baze ne cekaju mrezu; kad se stanice spreme, Room ponovno emitira.
    val favouriteBusStops: Flow<List<BusStop>> = channelFlow {
        launch { refreshForFavourites() }
        busStopCachedDao.observeFavouriteBusStops().collect { rows ->
            send(rows.map { it.toBusStop() })
        }
    }

    // Mutex: ako Pocetna i Stanice traze osvjezavanje u isto vrijeme, API se zove samo jednom
    private val refreshMutex = Mutex()

    /**
     * Sve stanice iz baze, sortirane po broju linija. Prazna lista = jos nema spremljenih.
     * Iz memorije se vraca bez suspendiranja, pa ViewModel ima listu prije prvog frame-a.
     */
    suspend fun getAllBusStops(): List<BusStop> {
        cachedBusStops?.let { return it }

        val busStops = withContext(Dispatchers.Default) {
            busStopCachedDao.getAllBusStops().map { it.toBusStop() }.sortedByRouteCount()
        }

        if (busStops.isNotEmpty()) {
            cachedBusStops = busStops
        }
        return busStops
    }

    /**
     * Povlaci stanice s API-ja ako ih nema u bazi ili su starije od [BUS_STOPS_REFRESH_DAYS].
     * Vraca true ako su spremljene nove stanice, false ako su postojece jos svjeze.
     */
    suspend fun refreshIfStale(): Boolean = refreshMutex.withLock {
        val storedAt = busStopCachedDao.getStoredAt()
        if (storedAt != null &&
            storedAt.plusDays(BUS_STOPS_REFRESH_DAYS).isAfter(ZonedDateTime.now())
        ) {
            return@withLock false
        }

        fetchAndStoreBusStops()
        cachedBusStops = null
        true
    }

    private suspend fun refreshForFavourites() {
        try {
            if (busStopCachedDao.hasFavouriteBusStops()) {
                refreshIfStale()
            }
        } catch (exp: CancellationException) {
            throw exp
        } catch (exp: Exception) {
            Timber.wtf(exp, "refreshIfStale for favourites failed")
        }
    }

    private suspend fun fetchAndStoreBusStops() {
        val response = prometApiRepository.getAllBusStops()

        if (!response.isSuccessful) {
            throw Exception("getAllBusStops failed with code ${response.code()}")
        }

        val busStops = response.body()

        // Prazan odgovor ne spremamo, inace bi obrisali dobre podatke iz baze
        if (busStops.isNullOrEmpty()) {
            throw Exception("getAllBusStops returned no bus stops")
        }

        busStopCachedDao.replaceAllBusStops(
            busStops = busStops.mapIndexed { index, busStop ->
                busStop.toBusStopCached(position = index)
            },
            storedAt = ZonedDateTime.now()
        )
    }
}
