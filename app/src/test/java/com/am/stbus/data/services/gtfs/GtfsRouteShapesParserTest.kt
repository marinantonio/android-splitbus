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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.InputStream

class GtfsRouteShapesParserTest {

    private fun gtfs(files: Map<String, String>): (String) -> InputStream? =
        { name -> files[name]?.byteInputStream(Charsets.UTF_8) }

    // Ravna linija istok-zapad, tocke ~80 m razmaka
    private fun straightShape(shapeId: String, latitude: Double, count: Int = 5): String =
        (1..count).joinToString("\n") { i ->
            "$shapeId,$latitude,${16.40 + i * 0.001},$i"
        }

    private val routes = """
        |route_id,agency_id,route_short_name,route_long_name,route_type
        |r9,1,9,"Velebitska - Kocunar, Sucidar",3
        |r3a,1,3a,Lokva - Duilovo,3
        |r40,1,40,Nema voznji,3
    """.trimMargin()

    private val trips = buildString {
        appendLine("route_id,service_id,trip_id,shape_id")
        repeat(20) { appendLine("r9,s,t9a$it,s9a") }    // glavni smjer
        repeat(18) { appendLine("r9,s,t9b$it,s9b") }    // drugi smjer
        repeat(1) { appendLine("r9,s,t9g$it,s9garage") } // rijetka varijanta (5%)
        repeat(4) { appendLine("r3a,s,t3$it,s3a") }
    }

    private val shapes = listOf(
        "shape_id,shape_pt_lat,shape_pt_lon,shape_pt_sequence",
        straightShape("s9a", 43.51),
        straightShape("s9b", 43.52),
        straightShape("s9garage", 43.53),
        straightShape("s3a", 43.54),
        straightShape("unused", 43.55)
    ).joinToString("\n")

    @Test
    fun `keeps frequent shapes per line and drops rare variants`() {
        val result = GtfsRouteShapesParser.parse(
            gtfs(mapOf("routes.txt" to routes, "trips.txt" to trips, "shapes.txt" to shapes))
        )

        assertEquals(setOf("9", "3A"), result.keys)
        assertEquals(2, result.getValue("9").size)
        assertEquals(1, result.getValue("3A").size)
        assertTrue(result.getValue("9").none { path -> path.any { it.latitude == 43.53 } })
        assertNull(result["40"])
    }

    @Test
    fun `orders points by sequence and simplifies straight lines`() {
        val shuffled = """
            |shape_id,shape_pt_lat,shape_pt_lon,shape_pt_sequence
            |s3a,43.54,16.404,4
            |s3a,43.54,16.401,1
            |s3a,43.54,16.403,3
            |s3a,43.54,16.402,2
        """.trimMargin()
        val result = GtfsRouteShapesParser.parse(
            gtfs(mapOf("routes.txt" to routes, "trips.txt" to trips, "shapes.txt" to shuffled))
        )

        val path = result.getValue("3A").single()
        assertEquals(listOf(16.401, 16.404), path.map { it.longitude })
    }

    @Test
    fun `handles byte order mark, quotes and column order`() {
        val bomRoutes = "﻿route_short_name,route_id\n\"3A\",\"r3a\"\n"
        val reorderedTrips = "shape_id,trip_id,route_id\ns3a,t1,r3a\n\n"
        val result = GtfsRouteShapesParser.parse(
            gtfs(
                mapOf(
                    "routes.txt" to bomRoutes,
                    "trips.txt" to reorderedTrips,
                    "shapes.txt" to shapes
                )
            )
        )

        assertEquals(setOf("3A"), result.keys)
    }

    @Test(expected = IllegalStateException::class)
    fun `missing file throws`() {
        GtfsRouteShapesParser.parse(gtfs(mapOf("routes.txt" to routes, "trips.txt" to trips)))
    }

    @Test
    fun `simplify keeps corners`() {
        val corner = listOf(
            GeoPoint(43.510, 16.400),
            GeoPoint(43.510, 16.401),
            GeoPoint(43.510, 16.402), // kut
            GeoPoint(43.511, 16.402),
            GeoPoint(43.512, 16.402)
        )
        val simplified = GtfsRouteShapesParser.simplify(corner, 3.0)

        assertEquals(listOf(corner[0], corner[2], corner[4]), simplified)
    }

    @Test
    fun `simplify keeps small wiggles above tolerance`() {
        // ~11 m od ravne linije
        val wiggle = listOf(
            GeoPoint(43.5100, 16.400),
            GeoPoint(43.5101, 16.401),
            GeoPoint(43.5100, 16.402)
        )
        assertEquals(3, GtfsRouteShapesParser.simplify(wiggle, 3.0).size)
        assertFalse(GtfsRouteShapesParser.simplify(wiggle, 20.0).size == 3)
    }
}
