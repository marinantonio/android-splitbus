/*
 * MIT License
 *
 * Copyright (c) 2013 - 2025 Antonio Marin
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

package com.am.stbus.domain.repositories

import com.am.stbus.data.models.BusStopArrival
import com.am.stbus.data.models.LiveVehicle
import com.am.stbus.data.models.busstop.BusStop
import com.am.stbus.data.models.gtfs.GtfsLatest
import com.am.stbus.data.services.ApiService
import okhttp3.ResponseBody
import retrofit2.Response

class PrometApiRepository(
    private val apiService: ApiService
) : ApiService {

    override suspend fun getAllBusStops(): Response<List<BusStop>> {
        return apiService.getAllBusStops()
    }

    override suspend fun getBusStopArrivals(busStopId: Int): Response<List<BusStopArrival>> {
        return apiService.getBusStopArrivals(busStopId = busStopId)
    }

    override suspend fun getLiveVehicles(): Response<List<LiveVehicle>> {
        return apiService.getLiveVehicles()
    }

    override suspend fun getLatestGtfs(): Response<GtfsLatest> {
        return apiService.getLatestGtfs()
    }

    override suspend fun downloadGtfs(id: String): Response<ResponseBody> {
        return apiService.downloadGtfs(id = id)
    }

}