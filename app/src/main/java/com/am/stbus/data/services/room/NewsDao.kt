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
import com.am.stbus.data.models.roomdb.CacheInfo
import com.am.stbus.data.models.roomdb.NewsDetailCached
import com.am.stbus.data.models.roomdb.NewsListItemCached
import org.threeten.bp.ZonedDateTime

@Dao
interface NewsDao {

    @Query("SELECT * FROM NewsListItemCached ORDER BY position")
    suspend fun getNewsList(): List<NewsListItemCached>

    // Kad je popis zadnji put spremljen; null ako jos nikad
    @Query("SELECT storedAt FROM CacheInfo WHERE name = '${CacheInfo.NEWS_LIST}'")
    suspend fun getNewsListStoredAt(): ZonedDateTime?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCacheInfo(cacheInfo: CacheInfo)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNewsList(news: List<NewsListItemCached>)

    @Query("DELETE FROM NewsListItemCached")
    suspend fun deleteNewsList()

    // Sadrzaj cuvamo samo za obavijesti koje su jos na popisu, da se tablica ne puni zauvijek
    @Query("DELETE FROM NewsDetailCached WHERE url NOT IN (SELECT url FROM NewsListItemCached)")
    suspend fun deleteDetailsNotInList()

    @Transaction
    suspend fun replaceNewsList(news: List<NewsListItemCached>, storedAt: ZonedDateTime) {
        deleteNewsList()
        insertNewsList(news)
        deleteDetailsNotInList()
        insertCacheInfo(CacheInfo(name = CacheInfo.NEWS_LIST, storedAt = storedAt))
    }

    @Query("SELECT * FROM NewsDetailCached WHERE url = :url")
    suspend fun getNewsDetail(url: String): NewsDetailCached?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNewsDetail(newsDetail: NewsDetailCached)
}
