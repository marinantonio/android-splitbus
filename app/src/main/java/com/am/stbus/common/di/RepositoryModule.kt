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

import com.am.stbus.domain.repositories.BusStopsRepository
import com.am.stbus.domain.repositories.FavouritesRepository
import com.am.stbus.domain.repositories.NewsRepository
import com.am.stbus.domain.repositories.PrometApiRepository
import com.am.stbus.domain.repositories.RouteShapesRepository
import com.am.stbus.domain.repositories.TimetablesRepository
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val repositoryModule = module {

    single {
        PrometApiRepository(
            apiService = get()
        )
    }

    single {
        TimetablesRepository(
            timetableDetailDataCachedDao = get()
        )
    }

    single {
        BusStopsRepository(
            busStopCachedDao = get(),
            prometApiRepository = get()
        )
    }

    single {
        FavouritesRepository(
            favouriteItemDao = get()
        )
    }

    single {
        NewsRepository(
            newsDao = get(),
            cacheDir = androidContext().cacheDir
        )
    }

    single {
        RouteShapesRepository(
            prometApiRepository = get(),
            filesDir = androidContext().filesDir,
            cacheDir = androidContext().cacheDir,
            json = get(),
            appScope = get()
        )
    }

}
