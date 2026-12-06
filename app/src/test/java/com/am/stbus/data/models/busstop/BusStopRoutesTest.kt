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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BusStopRoutesTest {

    private fun busStop(vararg routes: String?) = BusStop(
        id = 1,
        name = "HNK",
        busStopGeography = BusStopGeography(type = "Point", coordinates = listOf(16.4402, 43.5089)),
        busStopRoutes = routes.mapIndexed { index, name -> BusStopRoute(id = index, name = name) }
    )

    @Test
    fun `route names are distinct and in natural order`() {
        val stop = busStop("10", "3A", "5", " 3 ", "3", "39A", "2A", null, "")
        assertEquals(listOf("2A", "3", "3A", "5", "10", "39A"), stop.routeNames())
    }

    @Test
    fun `no routes gives empty list`() {
        assertTrue(busStop().copy(busStopRoutes = null).routeNames().isEmpty())
    }

    @Test
    fun `serves route ignores case and spaces`() {
        val stop = busStop("3A", "5")
        assertTrue(stop.servesRoute("3a"))
        assertTrue(stop.servesRoute(" 5 "))
        assertFalse(stop.servesRoute("3"))
    }

    @Test
    fun `geo point reads GeoJSON longitude, latitude order`() {
        val point = busStop("3").geoPoint!!
        assertEquals(43.5089, point.latitude, 0.0)
        assertEquals(16.4402, point.longitude, 0.0)
    }

    @Test
    fun `geo point is null without coordinates`() {
        assertNull(busStop("3").copy(busStopGeography = null).geoPoint)
        assertNull(
            busStop("3").copy(
                busStopGeography = BusStopGeography(type = "Point", coordinates = listOf(16.44))
            ).geoPoint
        )
    }
}
