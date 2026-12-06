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

import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.am.stbus.common.room.AppDatabase
import com.am.stbus.data.services.ApiService
import com.am.stbus.data.services.room.BusStopCachedDao
import com.am.stbus.data.services.room.FavouriteItemDao
import com.am.stbus.data.services.room.NewsDao
import com.am.stbus.data.services.room.TimetableDetailDataCachedDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module
import retrofit2.Retrofit

val appModule = module {

    // Scope za cijelu aplikaciju (spajanje/odspajanje SignalR huba)
    single<CoroutineScope> {
        CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }

    single<ApiService> {
        get<Retrofit>().create(ApiService::class.java)
    }

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `TimetableDetailDataCached` (" +
                        "`websiteTitle` TEXT NOT NULL, " +
                        "`timetableDetailData` TEXT NOT NULL, " +
                        "`storedAt` TEXT NOT NULL, " +
                        "PRIMARY KEY(`websiteTitle`))"
            )
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `BusStopCached` (" +
                        "`id` INTEGER NOT NULL, " +
                        "`name` TEXT, " +
                        "`latitude` REAL, " +
                        "`longitude` REAL, " +
                        "`routes` TEXT, " +
                        "`position` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
            )
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `CacheInfo` (" +
                        "`name` TEXT NOT NULL, " +
                        "`storedAt` TEXT NOT NULL, " +
                        "PRIMARY KEY(`name`))"
            )
        }
    }

    // 4.2.0: obavijesti (popis + sadrzaj); SQL mora odgovarati app/schemas/.../4.json
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `NewsListItemCached` (" +
                        "`url` TEXT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "`summary` TEXT NOT NULL, " +
                        "`position` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`url`))"
            )
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `NewsDetailCached` (" +
                        "`url` TEXT NOT NULL, " +
                        "`newsDetail` TEXT NOT NULL, " +
                        "`storedAt` TEXT NOT NULL, " +
                        "PRIMARY KEY(`url`))"
            )
        }
    }

    single<AppDatabase> {
        Room.databaseBuilder(
            androidContext(),
            AppDatabase::class.java, "split-bus-db"
        )
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }

    single<FavouriteItemDao> {
        get<AppDatabase>().favouriteItemDao()
    }

    single<TimetableDetailDataCachedDao> {
        get<AppDatabase>().timetableDetailDataCachedDao()
    }

    single<BusStopCachedDao> {
        get<AppDatabase>().busStopCachedDao()
    }

    single<NewsDao> {
        get<AppDatabase>().newsDao()
    }


}
