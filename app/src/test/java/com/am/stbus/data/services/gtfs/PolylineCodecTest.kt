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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PolylineCodecTest {

    // Primjer iz Googleove dokumentacije za encoded polyline
    private val googlePoints = listOf(
        GeoPoint(38.5, -120.2),
        GeoPoint(40.7, -120.95),
        GeoPoint(43.252, -126.453)
    )
    private val googleEncoded = "_p~iF~ps|U_ulLnnqC_mqNvxq`@"

    @Test
    fun `encodes google example`() {
        assertEquals(googleEncoded, PolylineCodec.encode(googlePoints))
    }

    @Test
    fun `decodes google example`() {
        assertPointsEqual(googlePoints, PolylineCodec.decode(googleEncoded))
    }

    @Test
    fun `round trip keeps split coordinates to 1e5`() {
        val points = listOf(
            GeoPoint(43.508912, 16.439154),
            GeoPoint(43.511234, 16.441987),
            GeoPoint(43.497001, 16.402345),
            GeoPoint(43.530000, 16.500000)
        )
        assertPointsEqual(points, PolylineCodec.decode(PolylineCodec.encode(points)))
    }

    @Test
    fun `empty list round trip`() {
        assertEquals("", PolylineCodec.encode(emptyList()))
        assertTrue(PolylineCodec.decode("").isEmpty())
    }

    private fun assertPointsEqual(expected: List<GeoPoint>, actual: List<GeoPoint>) {
        assertEquals(expected.size, actual.size)
        expected.zip(actual).forEach { (e, a) ->
            assertEquals(e.latitude, a.latitude, 1e-5)
            assertEquals(e.longitude, a.longitude, 1e-5)
        }
    }
}
