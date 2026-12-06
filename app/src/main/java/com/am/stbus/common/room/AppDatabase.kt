/*
 * MIT License
 *
 * Copyright (c) 2024 Antonio Marin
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

package com.am.stbus.common.room

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.am.stbus.common.Constants.DB_VERSION
import com.am.stbus.data.models.roomdb.BusStopCached
import com.am.stbus.data.models.roomdb.CacheInfo
import com.am.stbus.data.models.roomdb.FavouriteItem
import com.am.stbus.data.models.roomdb.NewsDetailCached
import com.am.stbus.data.models.roomdb.NewsListItemCached
import com.am.stbus.data.models.roomdb.TimetableDetailDataCached
import com.am.stbus.data.services.room.BusStopCachedDao
import com.am.stbus.data.services.room.FavouriteItemDao
import com.am.stbus.data.services.room.NewsDao
import com.am.stbus.data.services.room.TimetableDetailDataCachedDao

@Database(
    entities = [
        FavouriteItem::class,
        TimetableDetailDataCached::class,
        BusStopCached::class,
        CacheInfo::class,
        NewsListItemCached::class,
        NewsDetailCached::class
    ],
    version = DB_VERSION
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favouriteItemDao(): FavouriteItemDao
    abstract fun timetableDetailDataCachedDao(): TimetableDetailDataCachedDao
    abstract fun busStopCachedDao(): BusStopCachedDao
    abstract fun newsDao(): NewsDao
}
