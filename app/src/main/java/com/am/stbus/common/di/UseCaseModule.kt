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

package com.am.stbus.common.di

import com.am.stbus.domain.usecases.favourites.AddFavouriteUseCase
import com.am.stbus.domain.usecases.favourites.ObserveFavouriteBusLinesUseCase
import com.am.stbus.domain.usecases.favourites.ObserveFavouriteBusStopsUseCase
import com.am.stbus.domain.usecases.favourites.RemoveFavouriteUseCase
import com.am.stbus.domain.usecases.gmaps.GetBusRouteUseCase
import com.am.stbus.domain.usecases.gmaps.GetLiveVehiclesFromHubConnection
import com.am.stbus.domain.usecases.gmaps.GetLiveVehiclesUseCase
import com.am.stbus.domain.usecases.gmaps.RefreshRouteShapesUseCase
import com.am.stbus.domain.usecases.news.GetLocalNewsDetailUseCase
import com.am.stbus.domain.usecases.news.GetLocalNewsListUseCase
import com.am.stbus.domain.usecases.news.GetNewsAttachmentUseCase
import com.am.stbus.domain.usecases.news.GetRemoteNewsDetailUseCase
import com.am.stbus.domain.usecases.news.GetRemoteNewsListUseCase
import com.am.stbus.domain.usecases.stops.GetBusStopArrivalsUseCase
import com.am.stbus.domain.usecases.stops.GetBusStopsUseCase
import com.am.stbus.domain.usecases.stops.RefreshBusStopsUseCase
import com.am.stbus.domain.usecases.timetables.GetLocalTimetableDetailDataUseCase
import com.am.stbus.domain.usecases.timetables.GetRemoteTimetableDetailDataUseCase
import org.koin.dsl.module

val useCaseModule = module {

    single {
        ObserveFavouriteBusStopsUseCase(
            busStopsRepository = get()
        )
    }

    single {
        ObserveFavouriteBusLinesUseCase(
            favouritesRepository = get()
        )
    }

    single {
        AddFavouriteUseCase(
            favouritesRepository = get()
        )
    }

    single {
        RemoveFavouriteUseCase(
            favouritesRepository = get()
        )
    }

    single {
        GetBusStopsUseCase(
            busStopsRepository = get()
        )
    }

    single {
        RefreshBusStopsUseCase(
            busStopsRepository = get()
        )
    }

    single {
        GetBusStopArrivalsUseCase(
            prometApiRepository = get()
        )
    }

    single {
        GetLiveVehiclesUseCase(
            prometApiRepository = get()
        )
    }

    single {
        GetBusRouteUseCase(
            busStopsRepository = get(),
            routeShapesRepository = get()
        )
    }

    single {
        RefreshRouteShapesUseCase(
            routeShapesRepository = get()
        )
    }

    single {
        GetLiveVehiclesFromHubConnection(
            hubConnection = get(),
            appScope = get()
        )
    }

    single {
        GetLocalTimetableDetailDataUseCase(
            timetablesRepository = get()
        )
    }

    single {
        GetRemoteTimetableDetailDataUseCase(
            timetablesRepository = get()
        )
    }

    single {
        GetLocalNewsListUseCase(
            newsRepository = get()
        )
    }

    single {
        GetRemoteNewsListUseCase(
            newsRepository = get()
        )
    }

    single {
        GetLocalNewsDetailUseCase(
            newsRepository = get()
        )
    }

    single {
        GetRemoteNewsDetailUseCase(
            newsRepository = get()
        )
    }

    single {
        GetNewsAttachmentUseCase(
            newsRepository = get()
        )
    }

}
