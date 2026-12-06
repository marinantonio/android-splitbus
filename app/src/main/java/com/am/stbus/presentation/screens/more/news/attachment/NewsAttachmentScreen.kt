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

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.am.stbus.R
import com.am.stbus.common.utils.openUrl
import com.am.stbus.presentation.screens.common.AppBarScreen
import com.am.stbus.presentation.screens.common.LoadingScreen
import com.am.stbus.presentation.screens.more.news.NewsMessageView
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Privitak obavijesti (PDF ili slika) prikazan u aplikaciji.
 * Sve ostalo (ili ako ne uspije) nudi otvaranje u pregledniku, nikad ne rusi aplikaciju.
 */
@Composable
fun NewsAttachmentScreen(
    url: String,
    title: String,
    viewModel: NewsAttachmentViewModel = koinViewModel(key = url) { parametersOf(url) },
    onBackClicked: () -> Unit
) {
    val context = LocalContext.current

    AppBarScreen(
        title = title,
        titleColour = MaterialTheme.colorScheme.primary,
        onBackClicked = onBackClicked,
        actions = {
            IconButton(onClick = { context.openUrl(url) }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = stringResource(R.string.news_open_in_browser),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    ) {
        when (val state = viewModel.state) {
            AttachmentState.Loading -> LoadingScreen()

            is AttachmentState.Pdf -> PdfPages(document = state.document)

            is AttachmentState.Image -> ZoomableImage(bitmap = state.bitmap, title = title)

            AttachmentState.Unsupported -> NewsMessageView(
                icon = Icons.Rounded.InsertDriveFile,
                title = stringResource(R.string.news_attachment_unsupported_title),
                description = stringResource(R.string.news_attachment_unsupported_desc),
                onRetry = null,
                onOpenInBrowser = { context.openUrl(url) }
            )

            AttachmentState.Error -> NewsMessageView(
                title = stringResource(R.string.news_attachment_error_title),
                description = stringResource(R.string.news_error_desc),
                onRetry = { viewModel.load() },
                onOpenInBrowser = { context.openUrl(url) }
            )
        }
    }
}

@Composable
private fun PdfPages(document: PdfDocument) {
    val zoomState = rememberZoomState()
    val listState = rememberLazyListState()
    var widthPx by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .onSizeChanged { widthPx = it.width }
            .zoomGestures(zoomState) { overflow -> listState.dispatchRawDelta(-overflow) }
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .zoomContent(zoomState),
            state = listState,
            contentPadding = PaddingValues(
                start = 8.dp,
                end = 8.dp,
                top = 8.dp,
                bottom = 8.dp + WindowInsets.navigationBars.asPaddingValues()
                    .calculateBottomPadding()
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(document.pageCount) { index ->
                PdfPage(document = document, index = index, widthPx = widthPx)
            }
        }
    }
}

@Composable
private fun PdfPage(document: PdfDocument, index: Int, widthPx: Int) {
    // Renderiramo u 1.5x sirini ekrana, da zoom ne bude previse mutan
    val bitmap by produceState<ImageBitmap?>(initialValue = null, document, index, widthPx) {
        value = document.renderPage(index, (widthPx * 1.5f).toInt())?.asImageBitmap()
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(document.pageAspectRatios[index])
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        val page = bitmap
        if (page != null) {
            Image(
                modifier = Modifier.fillMaxSize(),
                bitmap = page,
                contentDescription = null,
                contentScale = ContentScale.FillBounds
            )
        } else {
            CircularProgressIndicator(
                modifier = Modifier.size(32.dp),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun ZoomableImage(bitmap: ImageBitmap, title: String) {
    val zoomState = rememberZoomState()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .zoomGestures(zoomState),
        contentAlignment = Alignment.Center
    ) {
        Image(
            modifier = Modifier
                .fillMaxSize()
                .zoomContent(zoomState),
            bitmap = bitmap,
            contentDescription = title,
            contentScale = ContentScale.Fit
        )
    }
}
