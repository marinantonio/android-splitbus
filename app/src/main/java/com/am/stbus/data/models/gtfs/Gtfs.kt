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

package com.am.stbus.data.models.gtfs

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// GET gtfs/latest: id trenutnog GTFS paketa, za gtfs/download/{id}
@Serializable
data class GtfsLatest(
    @SerialName("id")
    val id: String?
)

/**
 * Sadrzaj datoteke route_shapes.json: oblici ruta izvuceni iz GTFS paketa.
 * [routes]: naziv linije ("9", "3A") -> oblici (Google encoded polyline), jedan po smjeru/varijanti.
 */
@Serializable
data class RouteShapesFile(
    @SerialName("feedId")
    val feedId: String,
    @SerialName("routes")
    val routes: Map<String, List<String>>
)
