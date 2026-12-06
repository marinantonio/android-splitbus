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

package com.am.stbus.data.services.gtfs

import com.am.stbus.data.models.busstop.GeoPoint
import kotlin.math.roundToLong

/**
 * Google "encoded polyline" format (preciznost 1e-5 stupnja, ~1 m).
 * Oblik od par stotina tocaka stane u par KB teksta.
 */
object PolylineCodec {

    private const val PRECISION = 1e5

    fun encode(points: List<GeoPoint>): String {
        val builder = StringBuilder()
        var previousLatitude = 0L
        var previousLongitude = 0L
        points.forEach { point ->
            val latitude = (point.latitude * PRECISION).roundToLong()
            val longitude = (point.longitude * PRECISION).roundToLong()
            encodeValue(latitude - previousLatitude, builder)
            encodeValue(longitude - previousLongitude, builder)
            previousLatitude = latitude
            previousLongitude = longitude
        }
        return builder.toString()
    }

    fun decode(encoded: String): List<GeoPoint> {
        val points = ArrayList<GeoPoint>(encoded.length / 4)
        var index = 0
        var latitude = 0L
        var longitude = 0L
        while (index < encoded.length) {
            val latitudeResult = decodeValue(encoded, index)
            index = latitudeResult.second
            val longitudeResult = decodeValue(encoded, index)
            index = longitudeResult.second
            latitude += latitudeResult.first
            longitude += longitudeResult.first
            points.add(GeoPoint(latitude = latitude / PRECISION, longitude = longitude / PRECISION))
        }
        return points
    }

    private fun encodeValue(value: Long, builder: StringBuilder) {
        var shifted = if (value < 0) (value shl 1).inv() else value shl 1
        while (shifted >= 0x20) {
            builder.append(((0x20L or (shifted and 0x1f)) + 63).toInt().toChar())
            shifted = shifted shr 5
        }
        builder.append((shifted + 63).toInt().toChar())
    }

    // Vraca (vrijednost, indeks iza nje)
    private fun decodeValue(encoded: String, start: Int): Pair<Long, Int> {
        var index = start
        var result = 0L
        var shift = 0
        while (true) {
            val chunk = (encoded[index++].code - 63).toLong()
            result = result or ((chunk and 0x1f) shl shift)
            shift += 5
            if (chunk < 0x20) break
        }
        val value = if (result and 1L != 0L) (result shr 1).inv() else result shr 1
        return value to index
    }
}
