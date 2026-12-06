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

package com.am.stbus.domain.usecases.gmaps

import com.am.stbus.data.models.busstop.BusRoute
import com.am.stbus.data.models.busstop.BusStop
import com.am.stbus.data.models.busstop.geoPoint
import com.am.stbus.data.models.busstop.servesRoute
import com.am.stbus.domain.repositories.BusStopsRepository
import com.am.stbus.domain.repositories.RouteShapesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException

/**
 * Ruta linije (npr. "3A"): stanice iz spremljenog popisa stanica, a linija iz sluzbenih
 * GTFS oblika (RouteShapesRepository). Ako linije nema u GTFS-u (npr. 40, 196-202) ili se
 * oblici ne mogu skinuti, linija se procijeni iz stanica (RoutePathBuilder).
 *
 * Koin single: rute ostaju u memoriji dok se ne osvjeze stanice ili oblici.
 * Procijenjene rute zbog greske se ne pamte, da sljedeci dodir proba GTFS ponovno.
 */
class GetBusRouteUseCase(
    private val busStopsRepository: BusStopsRepository,
    private val routeShapesRepository: RouteShapesRepository
) {

    private val cachedRoutes = ConcurrentHashMap<String, BusRoute>()

    // Stanice i oblici iz kojih su rute izracunate; repozitoriji vracaju nove tek nakon osvjezavanja
    @Volatile
    private var cachedRoutesSource: List<BusStop>? = null

    @Volatile
    private var cachedShapesSource: Any? = null

    suspend fun run(routeName: String): Result<BusRoute> {
        return try {
            Result.success(getBusRoute(routeName.trim()))
        } catch (exp: CancellationException) {
            throw exp
        } catch (exp: Exception) {
            Result.failure(exp)
        }
    }

    private suspend fun getBusRoute(routeName: String): BusRoute {
        var busStops = busStopsRepository.getAllBusStops()

        // Karta je mozda otvorena prije nego su stanice ikad spremljene
        if (busStops.isEmpty() && busStopsRepository.refreshIfStale()) {
            busStops = busStopsRepository.getAllBusStops()
        }

        val shapesVersion = routeShapesRepository.currentShapesVersion()
        if (busStops !== cachedRoutesSource || shapesVersion !== cachedShapesSource) {
            cachedRoutes.clear()
            cachedRoutesSource = busStops
            cachedShapesSource = shapesVersion
        }

        val key = routeName.uppercase()
        cachedRoutes[key]?.let { return it }

        val routeStops = busStops.filter { it.geoPoint != null && it.servesRoute(routeName) }
        if (routeStops.isEmpty()) {
            throw Exception("No bus stops for route $routeName")
        }

        val shapes = try {
            routeShapesRepository.getRouteShapes(routeName)
        } catch (exp: CancellationException) {
            throw exp
        } catch (exp: Exception) {
            Timber.w("Route shapes not available, estimating line $routeName: $exp")
            null
        }

        if (!shapes.isNullOrEmpty()) {
            return BusRoute(
                name = routeName,
                stops = routeStops,
                paths = shapes,
                estimated = false
            ).also {
                cachedRoutes[key] = it
            }
        }

        val path = withContext(Dispatchers.Default) {
            RoutePathBuilder.build(routeStops.mapNotNull { it.geoPoint })
        }
        val route =
            BusRoute(name = routeName, stops = routeStops, paths = listOf(path), estimated = true)

        // Linije nema u GTFS-u: procjena je konacna. Greska (npr. bez interneta): probaj opet iduci put.
        if (shapes != null) {
            cachedRoutes[key] = route
        }
        return route
    }
}
