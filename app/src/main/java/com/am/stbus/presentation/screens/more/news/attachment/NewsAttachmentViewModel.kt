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
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.am.stbus.data.models.news.NewsAttachmentKind
import com.am.stbus.domain.usecases.news.GetNewsAttachmentUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File

sealed interface AttachmentState {
    data object Loading : AttachmentState
    data class Pdf(val document: PdfDocument) : AttachmentState
    data class Image(val bitmap: ImageBitmap) : AttachmentState

    // Skinuto, ali ne znamo prikazati (Word, Excel, pokvaren PDF...)
    data object Unsupported : AttachmentState

    // Skidanje nije uspjelo
    data object Error : AttachmentState
}

class NewsAttachmentViewModel(
    private val url: String,
    private val getNewsAttachmentUseCase: GetNewsAttachmentUseCase
) : ViewModel() {

    var state by mutableStateOf<AttachmentState>(AttachmentState.Loading)
        private set

    init {
        load()
    }

    fun load() {
        state = AttachmentState.Loading
        viewModelScope.launch {
            getNewsAttachmentUseCase.run(url)
                .onSuccess { attachment ->
                    state = when (attachment.kind) {
                        NewsAttachmentKind.PDF -> openPdf(attachment.file)
                        NewsAttachmentKind.IMAGE -> decodeImage(attachment.file)
                        NewsAttachmentKind.OTHER -> AttachmentState.Unsupported
                    }
                }
                .onFailure {
                    Timber.w(it, "Attachment download failed")
                    state = AttachmentState.Error
                }
        }
    }

    private suspend fun openPdf(file: File): AttachmentState {
        return try {
            AttachmentState.Pdf(PdfDocument.open(file))
        } catch (exp: Exception) {
            // Zasticen ili pokvaren PDF: nudimo preglednik umjesto rusenja
            Timber.w(exp, "Can't open PDF")
            AttachmentState.Unsupported
        }
    }

    private suspend fun decodeImage(file: File): AttachmentState = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            var sampleSize = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > MAX_IMAGE_SIDE_PX) {
                sampleSize *= 2
            }
            val bitmap: Bitmap? = BitmapFactory.decodeFile(
                file.path,
                BitmapFactory.Options().apply { inSampleSize = sampleSize }
            )
            bitmap?.let { AttachmentState.Image(it.asImageBitmap()) } ?: AttachmentState.Unsupported
        } catch (exp: Exception) {
            Timber.w(exp, "Can't decode image")
            AttachmentState.Unsupported
        } catch (exp: OutOfMemoryError) {
            Timber.w(exp, "Image too large")
            AttachmentState.Unsupported
        }
    }

    override fun onCleared() {
        (state as? AttachmentState.Pdf)?.document?.close()
        super.onCleared()
    }

    companion object {
        private const val MAX_IMAGE_SIDE_PX = 2048
    }
}
