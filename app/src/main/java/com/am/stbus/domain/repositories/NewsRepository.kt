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
import com.am.stbus.data.models.news.NewsAttachmentKind
import com.am.stbus.data.models.news.NewsDetail
import com.am.stbus.data.models.news.NewsListItem
import com.am.stbus.data.models.roomdb.NewsDetailCached
import com.am.stbus.data.models.roomdb.toNewsListItem
import com.am.stbus.data.models.roomdb.toNewsListItemCached
import com.am.stbus.data.services.news.PrometNewsParser
import com.am.stbus.data.services.room.NewsDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.threeten.bp.ZonedDateTime
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * Obavijesti s promet-split.hr. Isti obrazac kao vozni redovi: lokalno (Room) i udaljeno (Jsoup),
 * a ViewModel odlucuje kad osvjeziti.
 */
class NewsRepository(
    private val newsDao: NewsDao,
    private val cacheDir: File
) {

    // Prazan popis ako jos nista nije spremljeno
    suspend fun getLocalNewsList(): Pair<List<NewsListItem>, ZonedDateTime?> {
        val storedAt = newsDao.getNewsListStoredAt()
        val news = newsDao.getNewsList().map { it.toNewsListItem() }
        return news to storedAt
    }

    // Baca iznimku za prazan popis, da ne pregazimo dobre podatke ako se stranica promijeni
    suspend fun getRemoteNewsList(): List<NewsListItem> {
        val news = withContext(Dispatchers.IO) {
            val document = Jsoup.connect(PROMET_NOVOSTI_URL)
                .timeout(NETWORK_REQUEST_TIMEOUT)
                .get()
            PrometNewsParser.parseNewsList(document)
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
        val newsDetail = withContext(Dispatchers.IO) {
            val document = Jsoup.connect(PrometNewsParser.encodeUrl(url))
                .timeout(NETWORK_REQUEST_TIMEOUT)
                .get()
            PrometNewsParser.parseNewsDetail(document)
        }
        if (newsDetail.blocks.isEmpty() && newsDetail.attachments.isEmpty()) {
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

    /**
     * Skida privitak u cacheDir (ili vrati vec skinuti) i odredi je li PDF ili slika.
     * Promet sve privitke salje kao application/octet-stream s Content-Disposition: attachment,
     * zato ih ne prepustamo WebViewu/pregledniku nego ih prikazemo sami.
     */
    suspend fun getAttachment(url: String): Pair<File, NewsAttachmentKind> =
        withContext(Dispatchers.IO) {
            val directory = File(cacheDir, ATTACHMENTS_DIR).apply { mkdirs() }
            val file = File(directory, sha1(url))

            if (!file.exists() || file.length() == 0L) {
                val tmp = File(directory, "${file.name}.tmp")
                try {
                    val response = Jsoup.connect(PrometNewsParser.encodeUrl(url))
                        .timeout(NETWORK_REQUEST_TIMEOUT)
                        .ignoreContentType(true)
                        .maxBodySize(MAX_ATTACHMENT_BYTES)
                        .execute()
                    response.bodyStream().use { input ->
                        tmp.outputStream().use { output -> input.copyTo(output) }
                    }
                    if (tmp.length() == 0L) throw IOException("Empty attachment $url")
                    if (!tmp.renameTo(file)) throw IOException("Can't save attachment $url")
                } finally {
                    tmp.delete()
                }
                trimAttachments(directory)
            }

            val header = ByteArray(HEADER_BYTES)
            val read = file.inputStream().use { it.read(header) }
            file to PrometNewsParser.detectKind(header.copyOf(maxOf(read, 0)))
        }

    // Cuvamo samo zadnjih nekoliko privitaka
    private fun trimAttachments(directory: File) {
        directory.listFiles()
            ?.sortedByDescending { it.lastModified() }
            ?.drop(MAX_CACHED_ATTACHMENTS)
            ?.forEach { it.delete() }
    }

    private fun sha1(value: String): String {
        return MessageDigest.getInstance("SHA-1")
            .digest(value.toByteArray())
            .joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val ATTACHMENTS_DIR = "news_attachments"
        private const val MAX_CACHED_ATTACHMENTS = 10
        private const val MAX_ATTACHMENT_BYTES = 50 * 1024 * 1024
        private const val HEADER_BYTES = 16
    }
}
