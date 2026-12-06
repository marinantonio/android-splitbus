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

package com.am.stbus.domain.repositories

import com.am.stbus.common.Constants.NETWORK_REQUEST_TIMEOUT
import com.am.stbus.common.Constants.PROMET_NOVOSTI_URL
import com.am.stbus.data.models.news.NewsAttachment
import com.am.stbus.data.models.news.NewsDetail
import com.am.stbus.data.models.news.NewsListItem
import com.am.stbus.data.models.roomdb.NewsDetailCached
import com.am.stbus.data.models.roomdb.toNewsListItem
import com.am.stbus.data.models.roomdb.toNewsListItemCached
import com.am.stbus.data.services.room.NewsDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.threeten.bp.ZonedDateTime
import java.io.IOException

/**
 * Obavijesti s promet-split.hr. Isti obrazac kao vozni redovi: lokalno (Room) i udaljeno (Jsoup),
 * a ViewModel odlucuje kad osvjeziti.
 */
class NewsRepository(
    private val newsDao: NewsDao
) {
    suspend fun getLocalNewsList(): Pair<List<NewsListItem>, ZonedDateTime?> {
        val storedAt = newsDao.getNewsListStoredAt()
        val news = newsDao.getNewsList().map { it.toNewsListItem() }
        return news to storedAt
    }

    // Baca iznimku za prazan popis, da ne pregazimo dobre podatke ako se stranica promijeni
    suspend fun getRemoteNewsList(): List<NewsListItem> {
        val document = getDocument(PROMET_NOVOSTI_URL)

        val news = document.select("article.c-article-card").mapNotNull { card ->
            val link = card.selectFirst("a.c-article-card__title-link, .c-article-card__title a")
                ?: return@mapNotNull null
            NewsListItem(
                url = link.absUrl("href"),
                title = link.text(),
                date = card.select(".c-article-card__date").text(),
                summary = card.select(".c-article-card__summary").text()
            )
        }
        if (news.isEmpty()) throw IOException("Empty news list")

        newsDao.replaceNewsList(
            news = news.mapIndexed { index, item -> item.toNewsListItemCached(index) },
            storedAt = ZonedDateTime.now()
        )
        return news
    }

    suspend fun getLocalNewsDetail(url: String): NewsDetailCached? {
        return newsDao.getNewsDetail(url)
    }

    suspend fun getRemoteNewsDetail(url: String): NewsDetail {
        val document = getDocument(url)

        // Novi predlozak, pa stari (EasyDNN)
        val body = document.selectFirst(".c-article-detail__body, .EDN_article_content")

        body?.select("img")?.remove()
        body?.select("a[href]")?.forEach {
            it.attr("href", encodeUrl(it.absUrl("href").ifBlank { it.attr("href") }))
        }

        val attachments = document.select("a.c-article-document").map {
            NewsAttachment(
                title = it.select(".c-article-document__title").text(),
                url = encodeUrl(it.absUrl("href")),
                meta = it.select(".c-article-document__meta").text()
            )
        }

        val newsDetail = NewsDetail(
            title = document.select(".c-article-detail__title").text(),
            date = document.select(".c-article-detail__date").text(),
            html = body?.html().orEmpty(),
            attachments = attachments
        )
        if (newsDetail.html.isBlank() && attachments.isEmpty()) {
            throw IOException("Empty news detail $url")
        }

        newsDao.insertNewsDetail(
            NewsDetailCached(
                url = url,
                newsDetail = newsDetail,
                storedAt = ZonedDateTime.now()
            )
        )
        return newsDetail
    }

    private suspend fun getDocument(url: String): Document = withContext(Dispatchers.IO) {
        Jsoup.connect(encodeUrl(url)).timeout(NETWORK_REQUEST_TIMEOUT).get()
    }

    // Promet ima razmake u putanjama (".../Vozni red za otok Soltu.pdf")
    private fun encodeUrl(url: String): String = url.trim().replace(" ", "%20")
}
