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

package com.am.stbus.data.models.busstop

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BusStop(
    @SerialName("id")
    val id: Int,
    @SerialName("name")
    val name: String?,
    @SerialName("geography")
    val busStopGeography: BusStopGeography?,
    @SerialName("routes")
    val busStopRoutes: List<BusStopRoute>?
)

// GeoJSON redoslijed: [longitude, latitude]
val BusStop.geoPoint: GeoPoint?
    get() {
        val coordinates = busStopGeography?.coordinates ?: return null
        val longitude = coordinates.getOrNull(0) ?: return null
        val latitude = coordinates.getOrNull(1) ?: return null
        return GeoPoint(latitude = latitude, longitude = longitude)
    }

/**
 * Nazivi linija koje prolaze stanicom, bez duplikata, prirodnim redom: 2, 2A, 3, 3A, 10, 39A.
 */
fun BusStop.routeNames(): List<String> {
    return busStopRoutes
        ?.mapNotNull { it.name?.trim()?.takeIf { name -> name.isNotEmpty() } }
        ?.distinct()
        ?.sortedWith(routeNameComparator)
        ?: emptyList()
}

fun BusStop.servesRoute(routeName: String): Boolean {
    return busStopRoutes?.any {
        it.name?.trim().equals(routeName.trim(), ignoreCase = true)
    } == true
}

// Prvo broj na pocetku naziva (3 < 10), pa ostatak (3 < 3A)
val routeNameComparator: Comparator<String> = compareBy<String> { name ->
    name.takeWhile { it.isDigit() }.toIntOrNull() ?: Int.MAX_VALUE
}.thenBy { it.dropWhile { char -> char.isDigit() } }

/**
 * Stanice s najvise linija prve. Sort je stabilan, pa stanice s istim brojem linija
 * ostaju abecedno kako ih vraca API.
 */
fun List<BusStop>.sortedByRouteCount(): List<BusStop> {
    // Broj linija racunamo jednom po stanici, ne pri svakoj usporedbi
    return map { busStop ->
        busStop to (busStop.busStopRoutes
            ?.mapNotNull { it.name?.trim()?.takeIf { name -> name.isNotEmpty() } }
            ?.distinct()
            ?.size ?: 0)
    }
        .sortedByDescending { it.second }
        .map { it.first }
}
