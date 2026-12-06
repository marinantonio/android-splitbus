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

package com.am.stbus.data.models.news

import kotlinx.serialization.Serializable

// Jedna obavijest s popisa na promet-split.hr/obavijesti
@Serializable
data class NewsListItem(
    val url: String,
    val title: String,
    // Kako pise na stranici, npr. "nedjelja, 6.12.2026."
    val date: String,
    // Samo neke obavijesti imaju sazetak na popisu
    val summary: String
)

// Sadrzaj obavijesti. Tijelo je HTML s promet-split.hr (apsolutni linkovi, bez slika),
// UI ga prikaze s AnnotatedString.fromHtml
@Serializable
data class NewsDetail(
    val title: String,
    val date: String,
    val html: String,
    val attachments: List<NewsAttachment>
)

// Dokument s dna obavijesti (a.c-article-document); otvara ga vanjski preglednik/PDF viewer
@Serializable
data class NewsAttachment(
    val title: String,
    val url: String,
    // Kako pise na stranici, npr. "pdf (552,15 KB)"
    val meta: String
)
