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

package com.am.stbus.presentation.screens.more.news

import org.threeten.bp.DateTimeException
import org.threeten.bp.LocalDate

sealed interface NewsDay {
    data object Today : NewsDay
    data object Yesterday : NewsDay

    // Datum kako pise na stranici, s velikim pocetnim slovom ("Nedjelja, 6.12.2026.")
    data class Other(val text: String) : NewsDay
}

private val DATE_REGEX = Regex("""(\d{1,2})\.\s*(\d{1,2})\.\s*(\d{4})""")

// Datum s popisa ("nedjelja, 6.12.2026.") pretvara u Danas/Jucer, inace ga ostavi kakav je
fun newsDay(date: String, today: LocalDate): NewsDay {
    val match = DATE_REGEX.find(date)
    val parsed = match?.let {
        try {
            val (day, month, year) = it.destructured
            LocalDate.of(year.toInt(), month.toInt(), day.toInt())
        } catch (exp: DateTimeException) {
            null
        }
    }
    return when (parsed) {
        today -> NewsDay.Today
        today.minusDays(1) -> NewsDay.Yesterday
        else -> NewsDay.Other(date.trim().replaceFirstChar { it.uppercase() })
    }
}

// "PDF · 552,15 KB"
fun attachmentMeta(fileType: String, size: String): String {
    return listOf(fileType.uppercase(), size)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
}
