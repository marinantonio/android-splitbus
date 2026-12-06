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

import com.am.stbus.presentation.MainViewModel
import com.am.stbus.presentation.screens.more.MoreScreenViewModel
import com.am.stbus.presentation.screens.more.maps.GmapsScreenViewModel
import com.am.stbus.presentation.screens.more.maps.GmapsStopsViewModel
import com.am.stbus.presentation.screens.more.news.NewsDetailViewModel
import com.am.stbus.presentation.screens.more.news.NewsListViewModel
import com.am.stbus.presentation.screens.more.news.attachment.NewsAttachmentViewModel
import com.am.stbus.presentation.screens.stops.BusStopsViewModel
import com.am.stbus.presentation.screens.stops.detail.BusStopArrivalsDetailViewModel
import com.am.stbus.presentation.screens.timetables.detail.TimetablesDetailViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val viewModelModule = module {

    viewModel {
        MainViewModel(
            observeFavouriteBusStopsUseCase = get(),
            observeFavouriteBusLinesUseCase = get(),
            addFavouriteUseCase = get(),
            removeFavouriteUseCase = get()
        )
    }

    viewModel {
        BusStopsViewModel(
            getBusStopsUseCase = get(),
            refreshBusStopsUseCase = get()
        )
    }

    viewModel {
        BusStopArrivalsDetailViewModel(
            getDeparturesUseCase = get()
        )
    }

    viewModel {
        TimetablesDetailViewModel(
            getLocalTimetableDetailDataUseCase = get(),
            getRemoteTimetableDetailDataUseCase = get()
        )
    }

    viewModel {
        GmapsScreenViewModel(
            getLiveVehiclesUseCase = get(),
            getLiveVehiclesFromHubConnection = get(),
            getBusRouteUseCase = get(),
            refreshRouteShapesUseCase = get()
        )
    }

    viewModel {
        GmapsStopsViewModel(
            getBusStopsUseCase = get(),
            refreshBusStopsUseCase = get(),
            getBusRouteUseCase = get(),
            refreshRouteShapesUseCase = get()
        )
    }

    viewModel {
        MoreScreenViewModel()
    }

    viewModel {
        NewsListViewModel(
            getLocalNewsListUseCase = get(),
            getRemoteNewsListUseCase = get()
        )
    }

    viewModel { (url: String) ->
        NewsDetailViewModel(
            url = url,
            getLocalNewsDetailUseCase = get(),
            getRemoteNewsDetailUseCase = get()
        )
    }

    viewModel { (url: String) ->
        NewsAttachmentViewModel(
            url = url,
            getNewsAttachmentUseCase = get()
        )
    }
}
