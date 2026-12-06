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

package com.am.stbus.presentation.screens.more.news.attachment

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File

/**
 * PDF prikazan u aplikaciji preko PdfRenderera (API 21+), da ne ovisimo o tome ima li korisnik
 * aplikaciju za PDF. PdfRenderer smije imati otvorenu samo jednu stranicu i nije thread-safe,
 * pa sve ide kroz jedan serijski dispatcher.
 *
 * open() baca iznimku za pokvaren ili zasticen PDF, a ViewModel tada nudi otvaranje u pregledniku.
 */
class PdfDocument private constructor(
    private val fileDescriptor: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
    // sirina / visina svake stranice, da lista ima tocne visine prije renderiranja
    val pageAspectRatios: List<Float>
) {
    private var closed = false

    val pageCount: Int get() = pageAspectRatios.size

    // null ako je dokument zatvoren ili renderiranje ne uspije
    suspend fun renderPage(index: Int, widthPx: Int): Bitmap? = withContext(pdfDispatcher) {
        if (closed || index !in 0 until pageCount || widthPx <= 0) return@withContext null
        try {
            renderer.openPage(index).use { page ->
                val width = widthPx.coerceAtMost(MAX_PAGE_WIDTH_PX)
                val height = (width / pageAspectRatios[index]).toInt().coerceAtLeast(1)
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                // PDF stranice su prozirne, a tekst crn, pa podloga mora biti bijela i u tamnoj temi
                bitmap.eraseColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap
            }
        } catch (exp: Exception) {
            Timber.w(exp, "PDF page render failed")
            null
        }
    }

    // Zove se iz onCleared(), kad je viewModelScope vec otkazan, pa ne smije ovisiti o njemu
    fun close() {
        CoroutineScope(pdfDispatcher + NonCancellable).launch {
            if (closed) return@launch
            closed = true
            try {
                renderer.close()
                fileDescriptor.close()
            } catch (exp: Exception) {
                Timber.w(exp, "PDF close failed")
            }
        }
    }

    companion object {
        // A4 na 1600px je ~14 MB po stranici; dovoljno ostro i za zoom
        private const val MAX_PAGE_WIDTH_PX = 1600

        @OptIn(ExperimentalCoroutinesApi::class)
        private val pdfDispatcher = Dispatchers.IO.limitedParallelism(1)

        suspend fun open(file: File): PdfDocument = withContext(pdfDispatcher) {
            val fileDescriptor =
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            try {
                val renderer = PdfRenderer(fileDescriptor)
                try {
                    val ratios = (0 until renderer.pageCount).map { index ->
                        renderer.openPage(index).use { page ->
                            if (page.height > 0) page.width.toFloat() / page.height else 1f / 1.414f
                        }
                    }
                    if (ratios.isEmpty()) throw IllegalStateException("PDF has no pages")
                    PdfDocument(fileDescriptor, renderer, ratios)
                } catch (exp: Exception) {
                    renderer.close()
                    throw exp
                }
            } catch (exp: Exception) {
                fileDescriptor.close()
                throw exp
            }
        }
    }
}
