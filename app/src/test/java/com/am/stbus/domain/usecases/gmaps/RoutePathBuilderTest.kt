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

import com.am.stbus.data.models.busstop.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RoutePathBuilderTest {

    // ~500 m izmedju stanica, istok-zapad kroz Split
    private fun stopOnLine(index: Int) =
        GeoPoint(latitude = 43.51, longitude = 16.40 + index * 0.0062)

    @Test
    fun `no points gives empty path`() {
        assertTrue(RoutePathBuilder.build(emptyList()).isEmpty())
    }

    @Test
    fun `shuffled stops along a street are put back in order`() {
        val inOrder = (0 until 20).map { stopOnLine(it) }
        val shuffled = inOrder.shuffled(Random(42))

        val path = RoutePathBuilder.build(shuffled)

        // Smjer nije bitan, API ga ionako ne daje
        val longitudes = path.map { it.longitude }
        assertTrue(
            longitudes == longitudes.sorted() || longitudes == longitudes.sortedDescending()
        )
        assertEquals(20, path.size)
    }

    @Test
    fun `line goes through both stops of a pair, not between them`() {
        // Par stanica ~40 m razmaka (dva smjera), pa sljedeci par 500 m dalje
        val points = (0 until 5).flatMap { index ->
            val stop = stopOnLine(index)
            listOf(stop, stop.copy(latitude = stop.latitude + 0.00036))
        }

        val path = RoutePathBuilder.build(points.shuffled(Random(7)))

        // Svaka stanica je tocka na liniji (ranije je linija isla sredinom para)
        assertEquals(points.toSet(), path.toSet())
        assertEquals(10, path.size)

        // Parovi su spojeni u redoslijedu: linija ide uz ulicu, ne skace naprijed-natrag
        val longitudes = path.map { it.longitude }
        assertTrue(
            longitudes == longitudes.sorted() || longitudes == longitudes.sortedDescending()
        )
    }

    @Test
    fun `stops in a pair are ordered in the direction of travel`() {
        // Tri stanice ulijevo-udesno; srednja je par s malim pomakom duz ulice (~30 m)
        val left = stopOnLine(0)
        val right = stopOnLine(2)
        val middleWest = GeoPoint(latitude = 43.51, longitude = 16.40 + 0.0062 - 0.0002)
        val middleEast = GeoPoint(latitude = 43.5101, longitude = 16.40 + 0.0062 + 0.0002)

        val path = RoutePathBuilder.build(listOf(middleEast, right, left, middleWest))

        val westToEast = listOf(left, middleWest, middleEast, right)
        assertTrue(path == westToEast || path == westToEast.reversed())
    }

    @Test
    fun `stops far apart are not merged`() {
        val a = GeoPoint(43.51, 16.44)
        val b = GeoPoint(43.51, 16.4425) // ~200 m

        assertEquals(2, RoutePathBuilder.build(listOf(a, b)).size)
    }

    @Test
    fun `distance between two known points`() {
        // Jedan stupanj geografske sirine je ~111 km
        val distance = RoutePathBuilder.distanceMeters(GeoPoint(43.0, 16.4), GeoPoint(44.0, 16.4))
        assertEquals(111_320.0, distance, 1.0)
    }
}
