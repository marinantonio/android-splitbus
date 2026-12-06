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

package com.am.stbus.data.services.news

import com.am.stbus.data.models.news.NewsAttachment
import com.am.stbus.data.models.news.NewsAttachmentKind
import com.am.stbus.data.models.news.NewsBlock
import com.am.stbus.data.models.news.NewsDetail
import com.am.stbus.data.models.news.NewsListItem
import com.am.stbus.data.models.news.NewsSpan
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/**
 * Parsira obavijesti s promet-split.hr (EasyDNN news modul).
 *
 * Popis: `article.c-article-card` (naslov, datum, ponekad sazetak).
 * Detalj: `.c-article-detail__body` (stari predlozak `.EDN_article_content`) i privici
 * `a.c-article-document` (DocumentDownload.ashx, server ih salje kao octet-stream).
 *
 * Tijelo pretvaramo u blokove (odlomci, naslovi, natuknice) sa stilovima i linkovima,
 * da ga UI prikaze nativno umjesto u WebViewu.
 */
object PrometNewsParser {

    fun parseNewsList(document: Document): List<NewsListItem> {
        return document.select("article.c-article-card").mapNotNull { card ->
            val link = card.selectFirst("a.c-article-card__title-link")
                ?: card.selectFirst(".c-article-card__title a")
                ?: return@mapNotNull null
            val url = link.absUrl("href").ifBlank { return@mapNotNull null }
            NewsListItem(
                url = url,
                title = link.text(),
                date = card.selectFirst(".c-article-card__date")?.text().orEmpty(),
                summary = card.selectFirst(".c-article-card__summary")?.text().orEmpty()
            )
        }.distinctBy { it.url }
    }

    fun parseNewsDetail(document: Document): NewsDetail {
        val body = document.selectFirst(".c-article-detail__body")
            ?: document.selectFirst(".EDN_article_content")

        val blocks = mutableListOf<NewsBlock>()
        val images = mutableListOf<String>()
        if (body != null) {
            BlockCollector(blocks, images).collect(body)
        }

        val documents = document.select("a.c-article-document").mapNotNull { element ->
            val url = element.absUrl("href").ifBlank { return@mapNotNull null }
            val meta = element.selectFirst(".c-article-document__meta")?.text().orEmpty()
            // "pdf (552,15 KB)"
            val match = META_REGEX.find(meta)
            val iconType = element.selectFirst("svg[class*=icon-file-]")
                ?.classNames()
                ?.firstOrNull { it.startsWith("icon-file-") }
                ?.removePrefix("icon-file-")
            NewsAttachment(
                title = element.selectFirst(".c-article-document__title")?.text().orEmpty(),
                url = encodeUrl(url),
                fileType = (match?.groupValues?.get(1) ?: iconType ?: "").lowercase(),
                size = match?.groupValues?.get(2)?.trim().orEmpty()
            )
        }

        // Slike iz galerije/zaglavlja (stari i novi predlozak) i iz samog teksta
        val galleryImages =
            document.select(".c-article-detail [data-img]").map { it.absUrl("data-img") } +
                    document.select(".c-article-detail__head img").map { it.absUrl("src") }

        val imageAttachments = (galleryImages + images)
            .filter { it.isNotBlank() && !it.contains("placeholder") }
            .map { encodeUrl(it) }
            .distinct()
            .map { NewsAttachment(title = "", url = it, fileType = fileTypeFromUrl(it), size = "") }

        return NewsDetail(
            title = document.selectFirst(".c-article-detail__title")?.text().orEmpty(),
            date = document.selectFirst(".c-article-detail__date")?.text().orEmpty(),
            blocks = blocks,
            attachments = (documents + imageAttachments).distinctBy { it.url }
        )
    }

    /**
     * Linkovi na datoteke (PDF, slike, DocumentDownload.ashx) otvaraju se u aplikaciji,
     * ostali u pregledniku.
     */
    fun isDocumentUrl(url: String): Boolean {
        val lower = url.lowercase()
        if (lower.contains("documentdownload.ashx")) return true
        return fileTypeFromUrl(url) in DOCUMENT_EXTENSIONS
    }

    // Ekstenzija iz putanje (bez ?ver=...), npr. "pdf"
    fun fileTypeFromUrl(url: String): String {
        val path = url.substringBefore('?').substringBefore('#')
        val name = path.substringAfterLast('/')
        return if (name.contains('.')) name.substringAfterLast('.').lowercase() else ""
    }

    // Promet ima razmake u putanjama (".../Vozni red za otok Soltu.pdf"), sto Uri i
    // HttpURLConnection ne prihvacaju. Postojece %xx ostavljamo kako jesu.
    fun encodeUrl(url: String): String {
        return url.trim()
            .replace(" ", "%20")
            .replace("\"", "%22")
            .replace("<", "%3C")
            .replace(">", "%3E")
    }

    // Promet za sve privitke salje application/octet-stream, pa vrstu odredimo po potpisu datoteke
    fun detectKind(header: ByteArray): NewsAttachmentKind {
        fun startsWith(vararg bytes: Int) =
            header.size >= bytes.size && bytes.indices.all { header[it] == bytes[it].toByte() }

        return when {
            startsWith(0x25, 0x50, 0x44, 0x46) -> NewsAttachmentKind.PDF // %PDF
            startsWith(0xFF, 0xD8, 0xFF) -> NewsAttachmentKind.IMAGE // JPEG
            startsWith(0x89, 0x50, 0x4E, 0x47) -> NewsAttachmentKind.IMAGE // PNG
            startsWith(0x47, 0x49, 0x46, 0x38) -> NewsAttachmentKind.IMAGE // GIF
            startsWith(0x42, 0x4D) -> NewsAttachmentKind.IMAGE // BMP
            header.size >= 12 && startsWith(0x52, 0x49, 0x46, 0x46) &&
                    String(header, 8, 4, Charsets.US_ASCII) == "WEBP" -> NewsAttachmentKind.IMAGE

            else -> NewsAttachmentKind.OTHER
        }
    }

    private val META_REGEX = Regex("""^\s*(\w+)\s*\((.+)\)\s*$""")

    private val DOCUMENT_EXTENSIONS = setOf(
        "pdf", "jpg", "jpeg", "png", "gif", "webp", "bmp",
        "doc", "docx", "xls", "xlsx", "ppt", "pptx", "zip"
    )

    private val BLOCK_CONTAINERS = setOf(
        "div", "section", "article", "blockquote", "center", "main", "figure", "header", "footer"
    )

    private val HEADINGS = setOf("h1", "h2", "h3", "h4", "h5", "h6")

    private class BlockCollector(
        private val blocks: MutableList<NewsBlock>,
        private val images: MutableList<String>
    ) {
        // Tekst koji stoji izravno u kontejneru, izvan <p>
        private val pending = mutableListOf<Node>()

        fun collect(container: Element) {
            container.childNodes().forEach { node ->
                if (node is Element) {
                    val tag = node.normalName()
                    when {
                        tag == "p" -> {
                            flush()
                            addBlock(NewsBlock::Paragraph, node)
                        }

                        tag in HEADINGS -> {
                            flush()
                            addBlock(NewsBlock::Heading, node)
                        }

                        tag == "ul" || tag == "ol" -> {
                            flush()
                            addList(node)
                        }

                        tag == "table" -> {
                            flush()
                            addTable(node)
                        }

                        tag == "img" -> {
                            flush()
                            images += node.absUrl("src")
                        }

                        tag in BLOCK_CONTAINERS -> {
                            flush()
                            collect(node)
                        }

                        else -> pending.add(node)
                    }
                } else {
                    pending.add(node)
                }
            }
            flush()
        }

        private fun flush() {
            if (pending.isEmpty()) return
            val spans = SpanBuilder(images).build(pending)
            pending.clear()
            if (spans.isNotEmpty()) blocks += NewsBlock.Paragraph(spans)
        }

        private fun addBlock(create: (List<NewsSpan>) -> NewsBlock, element: Element) {
            // <p> ponekad sadrzi <ul>/<div> (los HTML iz editora), pa njih obradimo kao blokove
            if (element.children()
                    .any { it.normalName() == "ul" || it.normalName() == "ol" || it.normalName() == "div" }
            ) {
                collect(element)
                return
            }
            val spans = SpanBuilder(images).build(element.childNodes())
            if (spans.isNotEmpty()) blocks += create(spans)
        }

        private fun addList(list: Element, depth: Int = 0) {
            val ordered = list.normalName() == "ol"
            var number = list.attr("start").toIntOrNull() ?: 1
            list.children().filter { it.normalName() == "li" }.forEach { item ->
                val nested =
                    item.children().filter { it.normalName() == "ul" || it.normalName() == "ol" }
                val spans = SpanBuilder(images).build(item.childNodes().filterNot { it in nested })
                if (spans.isNotEmpty()) {
                    val marker = when {
                        ordered -> "${number++}."
                        depth > 0 -> "◦"
                        else -> "•"
                    }
                    blocks += NewsBlock.Bullet(spans, marker)
                }
                nested.forEach { addList(it, depth + 1) }
            }
        }

        // Tablice su rijetke; svaki red postane odlomak s celijama odvojenim s " · "
        private fun addTable(table: Element) {
            table.select("tr").forEach { row ->
                val cells = row.select("td, th").map { SpanBuilder(images).build(it.childNodes()) }
                    .filter { it.isNotEmpty() }
                if (cells.isEmpty()) return@forEach
                val spans = cells.flatMapIndexed { index, cell ->
                    if (index == 0) cell else listOf(NewsSpan(" · ")) + cell
                }
                blocks += NewsBlock.Paragraph(spans)
            }
        }
    }

    private class SpanBuilder(private val images: MutableList<String>) {
        private val spans = mutableListOf<NewsSpan>()

        fun build(nodes: List<Node>): List<NewsSpan> {
            nodes.forEach { append(it, NewsSpan("")) }
            return normalise(spans)
        }

        private fun append(node: Node, style: NewsSpan) {
            when (node) {
                is TextNode -> spans += style.copy(text = node.wholeText)
                is Element -> {
                    when (val tag = node.normalName()) {
                        "br" -> spans += style.copy(text = "\n")
                        "img" -> images += node.absUrl("src")
                        "script", "style" -> Unit
                        else -> {
                            val childStyle = when (tag) {
                                "b", "strong" -> style.copy(bold = true)
                                "i", "em" -> style.copy(italic = true)
                                "u" -> style.copy(underline = true)
                                "a" -> {
                                    val href = node.absUrl("href").ifBlank { node.attr("href") }
                                    if (href.isBlank() || href.startsWith("#") || href.startsWith("javascript")) {
                                        style
                                    } else {
                                        style.copy(url = encodeUrl(href))
                                    }
                                }

                                else -> style
                            }
                            node.childNodes().forEach { append(it, childStyle) }
                        }
                    }
                }
            }
        }

        // HTML razmaci: &nbsp;, visestruki razmaci i prelasci reda postaju jedan razmak,
        // osim <br> (\n). Prazni odlomci (<p>&nbsp;</p>) nestanu.
        private fun normalise(raw: List<NewsSpan>): List<NewsSpan> {
            val result = mutableListOf<NewsSpan>()
            var lastChar: Char? = null
            raw.forEach { span ->
                val isBreak = span.text == "\n"
                var text = if (isBreak) {
                    "\n"
                } else {
                    span.text.replace('\u00A0', ' ').replace(WHITESPACE, " ")
                }
                if (!isBreak && (lastChar == null || lastChar == ' ' || lastChar == '\n')) {
                    text = text.trimStart(' ')
                }
                if (isBreak) {
                    // Razmak prije prelaska reda nema smisla
                    if (lastChar == ' ' && result.isNotEmpty()) {
                        val last = result.removeAt(result.lastIndex)
                        val trimmed = last.text.trimEnd(' ')
                        if (trimmed.isNotEmpty()) result += last.copy(text = trimmed)
                    }
                    // Ne pocinjemo odlomak s <br> i ne slazemo vise od jednog praznog reda
                    if (result.isEmpty() || result.joinToString("") { it.text }.endsWith("\n\n")) {
                        return@forEach
                    }
                }
                if (text.isEmpty()) return@forEach
                val previous = result.lastOrNull()
                if (previous != null && previous.copy(text = "") == span.copy(text = "")) {
                    result[result.lastIndex] = previous.copy(text = previous.text + text)
                } else {
                    result += span.copy(text = text)
                }
                lastChar = text.last()
            }
            // Makni razmake i prelaske reda s kraja
            while (result.isNotEmpty()) {
                val last = result.last()
                val trimmed = last.text.trimEnd(' ', '\n')
                if (trimmed.isEmpty()) {
                    result.removeAt(result.lastIndex)
                } else {
                    result[result.lastIndex] = last.copy(text = trimmed)
                    break
                }
            }
            return if (result.all { it.text.isBlank() }) emptyList() else result
        }

        companion object {
            private val WHITESPACE = Regex("\\s+")
        }
    }
}
