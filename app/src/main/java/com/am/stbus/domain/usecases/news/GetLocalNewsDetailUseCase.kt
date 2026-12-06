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

package com.am.stbus.domain.usecases.news

import com.am.stbus.common.Constants.NEWS_DETAIL_REFRESH_HOURS
import com.am.stbus.data.models.news.NewsDetail
import com.am.stbus.domain.repositories.NewsRepository
import org.threeten.bp.ZonedDateTime

data class NewsDetailWithNeedsRefresh(
    val newsDetail: NewsDetail,
    val needsRefresh: Boolean
)

class GetLocalNewsDetailUseCase(
    private val newsRepository: NewsRepository
) {
    suspend fun run(url: String): Result<NewsDetailWithNeedsRefresh> {
        return try {
            val cached = newsRepository.getLocalNewsDetail(url)
            if (cached == null) {
                Result.failure(Exception("No cached news detail"))
            } else {
                Result.success(
                    NewsDetailWithNeedsRefresh(
                        newsDetail = cached.newsDetail,
                        needsRefresh = cached.storedAt.plusHours(NEWS_DETAIL_REFRESH_HOURS)
                            .isBefore(ZonedDateTime.now())
                    )
                )
            }
        } catch (exp: Exception) {
            Result.failure(exp)
        }
    }
}
