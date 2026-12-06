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

package com.am.stbus.presentation.screens.stops


// Kratice koje ostaju velikim slovima (API vraca sve nazive velikim slovima)
private val BUS_STOP_ABBREVIATIONS = setOf(
    "HNK", "KBC", "FESB", "PMF", "HEP", "INA", "DES", "OŠ", "SŠ", "MUP", "HZZO", "ACI", "TTTS"
)

/**
 * "BAČIĆI 1" -> "Bačići 1", "SV.FRANE" -> "Sv.Frane", "HNK IZLAZ" -> "HNK Izlaz".
 * Rijeci s brojevima ("114.") i poznate kratice ostaju kako jesu.
 */
fun formatBusStopName(name: String?): String {
    if (name.isNullOrBlank()) return ""

    return name.trim().split(" ").joinToString(" ") { word ->
        when {
            word.any { it.isDigit() } -> word
            word.uppercase() in BUS_STOP_ABBREVIATIONS -> word.uppercase()
            else -> capitalizeWord(word)
        }
    }
}

// Veliko slovo na pocetku i nakon znakova poput '-', '.', '(' (npr. "SV.FRANE", "(ZAPAD)")
private fun capitalizeWord(word: String): String {
    val builder = StringBuilder(word.length)
    var previousIsLetter = false
    word.lowercase().forEach { char ->
        builder.append(if (char.isLetter() && !previousIsLetter) char.uppercaseChar() else char)
        previousIsLetter = char.isLetter()
    }
    return builder.toString()
}
