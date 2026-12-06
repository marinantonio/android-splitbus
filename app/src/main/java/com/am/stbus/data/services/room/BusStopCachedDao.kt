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

package com.am.stbus.data.services.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.am.stbus.data.models.roomdb.BusStopCached
import com.am.stbus.data.models.roomdb.CacheInfo
import kotlinx.coroutines.flow.Flow
import org.threeten.bp.ZonedDateTime

@Dao
interface BusStopCachedDao {

    @Query("SELECT * FROM BusStopCached ORDER BY position")
    suspend fun getAllBusStops(): List<BusStopCached>

    // Samo omiljene stanice (2-3 reda), redoslijedom kojim ih je korisnik dodao.
    // Emitira i kad se promijene favoriti, jer Room prati obje tablice.
    @Query(
        """
        SELECT b.* FROM BusStopCached b
        INNER JOIN FavouriteItem f ON f.id = b.id AND f.type = 0
        ORDER BY f.uid
        """
    )
    fun observeFavouriteBusStops(): Flow<List<BusStopCached>>

    @Query("SELECT EXISTS(SELECT 1 FROM FavouriteItem WHERE type = 0)")
    suspend fun hasFavouriteBusStops(): Boolean

    // Kad su stanice zadnji put spremljene; null ako jos nisu nikad
    @Query("SELECT storedAt FROM CacheInfo WHERE name = '${CacheInfo.BUS_STOPS}'")
    suspend fun getStoredAt(): ZonedDateTime?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCacheInfo(cacheInfo: CacheInfo)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBusStops(busStops: List<BusStopCached>)

    @Query("DELETE FROM BusStopCached")
    suspend fun deleteAllBusStops()

    // Brise stare i sprema nove u jednoj transakciji, tako da se maknu i stanice koje vise ne postoje
    // storedAt ide u istu transakciju, da stanice i datum ne mogu biti razliciti
    @Transaction
    suspend fun replaceAllBusStops(busStops: List<BusStopCached>, storedAt: ZonedDateTime) {
        deleteAllBusStops()
        insertBusStops(busStops)
        insertCacheInfo(CacheInfo(name = CacheInfo.BUS_STOPS, storedAt = storedAt))
    }
}
