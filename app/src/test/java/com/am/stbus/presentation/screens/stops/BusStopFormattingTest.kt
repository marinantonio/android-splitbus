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

package com.am.stbus.presentation.screens.stops

import com.am.stbus.data.models.busstop.BusStop
import com.am.stbus.data.models.busstop.BusStopRoute
import com.am.stbus.data.models.busstop.sortedByRouteCount
import org.junit.Assert.assertEquals
import org.junit.Test

class BusStopFormattingTest {

    @Test
    fun `name is title cased`() {
        assertEquals("Bačići 1", formatBusStopName("BAČIĆI 1"))
        assertEquals(
            "Badanj Željeznička Stanica 2",
            formatBusStopName("BADANJ ŽELJEZNIČKA STANICA 2")
        )
    }

    @Test
    fun `numbers and separators are kept`() {
        assertEquals(
            "114. Brigade - Ravne Njive 2",
            formatBusStopName("114. BRIGADE - RAVNE NJIVE 2")
        )
        assertEquals("Sv.Frane", formatBusStopName("SV.FRANE"))
    }

    @Test
    fun `abbreviations stay upper case`() {
        assertEquals("HNK Izlaz", formatBusStopName("HNK IZLAZ"))
        assertEquals("KBC Firule", formatBusStopName("KBC FIRULE"))
    }

    @Test
    fun `blank name returns empty string`() {
        assertEquals("", formatBusStopName(null))
        assertEquals("", formatBusStopName("  "))
    }

    @Test
    fun `stops with more routes come first, ties keep original order`() {
        fun stop(id: Int, vararg routes: String) = BusStop(
            id = id,
            name = null,
            busStopGeography = null,
            busStopRoutes = routes.map { BusStopRoute(id = null, name = it) }
        )

        val stops = listOf(
            stop(1, "3"),
            stop(2, "3", "6", "21"),
            stop(3, "8", "8"), // duplikat se broji jednom
            stop(4),
            stop(5, "12")
        )

        assertEquals(listOf(2, 1, 3, 5, 4), stops.sortedByRouteCount().map { it.id })
    }
}
