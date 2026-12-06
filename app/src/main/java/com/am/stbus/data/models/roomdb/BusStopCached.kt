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

package com.am.stbus.data.models.roomdb

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.am.stbus.data.models.busstop.BusStop
import com.am.stbus.data.models.busstop.BusStopGeography
import com.am.stbus.data.models.busstop.BusStopRoute

@Entity
data class BusStopCached(
    @PrimaryKey val id: Int,
    @ColumnInfo(name = "name") val name: String?,
    // Koordinate kao obicni stupci (ne GeoJSON), bez JSON dekodiranja i za upite po
    // podrucju na karti (WHERE latitude BETWEEN ... AND longitude BETWEEN ...)
    @ColumnInfo(name = "latitude") val latitude: Double?,
    @ColumnInfo(name = "longitude") val longitude: Double?,
    @ColumnInfo(name = "routes") val routes: List<BusStopRoute>?,
    // Redoslijed iz API-ja, da lista izgleda isto i nakon citanja iz baze
    @ColumnInfo(name = "position") val position: Int
)

fun BusStopCached.toBusStop() = BusStop(
    id = id,
    name = name,
    busStopGeography = if (latitude != null && longitude != null) {
        // GeoJSON redoslijed: [longitude, latitude]
        BusStopGeography(type = "Point", coordinates = listOf(longitude, latitude))
    } else {
        null
    },
    busStopRoutes = routes
)

fun BusStop.toBusStopCached(position: Int) = BusStopCached(
    id = id,
    name = name,
    // GeoJSON redoslijed: [longitude, latitude]
    latitude = busStopGeography?.coordinates?.getOrNull(1),
    longitude = busStopGeography?.coordinates?.getOrNull(0),
    routes = busStopRoutes,
    position = position
)
