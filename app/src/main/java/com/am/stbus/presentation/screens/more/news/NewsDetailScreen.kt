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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.am.stbus.R
import com.am.stbus.common.utils.openUrl
import com.am.stbus.common.utils.sendEmail
import com.am.stbus.common.utils.shareText
import com.am.stbus.data.models.news.NewsAttachment
import com.am.stbus.data.models.news.NewsBlock
import com.am.stbus.data.models.news.NewsDetail
import com.am.stbus.data.models.news.NewsSpan
import com.am.stbus.data.services.news.PrometNewsParser
import com.am.stbus.presentation.screens.common.AppBarScreen
import com.am.stbus.presentation.screens.common.LoadingScreen
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NewsDetailScreen(
    url: String,
    title: String,
    date: String,
    viewModel: NewsDetailViewModel = koinViewModel(key = url) { parametersOf(url) },
    // Privitak (PDF/slika) otvaramo u aplikaciji
    onAttachmentClicked: (url: String, title: String) -> Unit,
    onBackClicked: () -> Unit
) {
    val context = LocalContext.current
    val pullToRefreshState = rememberPullToRefreshState()
    val pullToRefreshLoading = viewModel.pullToRefreshLoading
    val newsDetail = viewModel.newsDetail
    val imageTitle = stringResource(R.string.news_attachment_image)

    val onLinkClicked: (String) -> Unit = { link ->
        when {
            link.startsWith("mailto:", ignoreCase = true) -> context.sendEmail(
                to = link.substringAfter(':').substringBefore('?'),
                subject = newsDetail?.title ?: title
            )

            PrometNewsParser.isDocumentUrl(link) -> onAttachmentClicked(
                link,
                link.substringBefore('?').substringAfterLast('/').replace("%20", " ")
            )

            else -> context.openUrl(link)
        }
    }

    AppBarScreen(
        title = stringResource(R.string.news_title),
        titleColour = MaterialTheme.colorScheme.primary,
        onBackClicked = onBackClicked,
        actions = {
            IconButton(onClick = {
                context.shareText(subject = newsDetail?.title ?: title, text = url)
            }) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = stringResource(R.string.news_share),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = { context.openUrl(url) }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = stringResource(R.string.news_open_in_browser),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    ) {
        when {
            viewModel.fullScreenLoading -> LoadingScreen()

            newsDetail == null -> NewsMessageView(
                title = stringResource(R.string.news_error_title),
                description = stringResource(R.string.news_error_desc),
                onRetry = { viewModel.refresh(pullToRefresh = false) },
                onOpenInBrowser = { context.openUrl(url) }
            )

            else -> PullToRefreshBox(
                modifier = Modifier.fillMaxSize(),
                isRefreshing = pullToRefreshLoading,
                state = pullToRefreshState,
                onRefresh = { viewModel.refresh(pullToRefresh = true) },
                indicator = {
                    PullToRefreshDefaults.LoadingIndicator(
                        modifier = Modifier.align(Alignment.TopCenter),
                        state = pullToRefreshState,
                        isRefreshing = pullToRefreshLoading,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            ) {
                NewsDetailContent(
                    newsDetail = newsDetail,
                    fallbackTitle = title,
                    fallbackDate = date,
                    imageTitle = imageTitle,
                    onLinkClicked = onLinkClicked,
                    onAttachmentClicked = onAttachmentClicked
                )
            }
        }
    }
}

@Composable
private fun NewsDetailContent(
    newsDetail: NewsDetail,
    fallbackTitle: String,
    fallbackDate: String,
    imageTitle: String,
    onLinkClicked: (String) -> Unit,
    onAttachmentClicked: (url: String, title: String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp)
    ) {
        item {
            NewsDateLabel(
                modifier = Modifier.padding(top = 8.dp),
                // Na popisu je datum s danom u tjednu, pa njega radije prikazemo
                date = fallbackDate.ifBlank { newsDetail.date }
            )
            Text(
                modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
                text = newsDetail.title.ifBlank { fallbackTitle },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold
            )
        }

        itemsIndexed(newsDetail.blocks) { _, block ->
            NewsBlockView(block = block, onLinkClicked = onLinkClicked)
        }

        if (newsDetail.attachments.isNotEmpty()) {
            item {
                Text(
                    modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
                    text = stringResource(R.string.news_attachments),
                    style = MaterialTheme.typography.headlineSmall,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            var imageNumber = 0
            val titles = newsDetail.attachments.map {
                it.title.ifBlank { "$imageTitle ${++imageNumber}" }
            }
            itemsIndexed(newsDetail.attachments) { index, attachment ->
                AttachmentCard(
                    attachment = attachment,
                    title = titles[index],
                    onClick = { onAttachmentClicked(attachment.url, titles[index]) }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
            Spacer(modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }
    }
}

@Composable
private fun NewsBlockView(
    block: NewsBlock,
    onLinkClicked: (String) -> Unit
) {
    val bodyStyle = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp)
    when (block) {
        is NewsBlock.Paragraph -> Text(
            modifier = Modifier.padding(bottom = 14.dp),
            text = rememberNewsText(block.spans, onLinkClicked),
            style = bodyStyle
        )

        is NewsBlock.Heading -> Text(
            modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
            text = rememberNewsText(block.spans, onLinkClicked),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        is NewsBlock.Bullet -> Row(modifier = Modifier.padding(bottom = 8.dp)) {
            Text(
                modifier = Modifier.width(if (block.marker.length > 1) 32.dp else 22.dp),
                text = block.marker,
                style = bodyStyle,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = rememberNewsText(block.spans, onLinkClicked),
                style = bodyStyle
            )
        }
    }
}

@Composable
private fun rememberNewsText(
    spans: List<NewsSpan>,
    onLinkClicked: (String) -> Unit
): AnnotatedString {
    // Linkovi plavi (tertiary), kao i ostali "otvori nesto" elementi
    val linkColour = MaterialTheme.colorScheme.tertiary
    return remember(spans, linkColour) {
        buildAnnotatedString {
            spans.forEach { span ->
                val start = length
                append(span.text)
                val style = SpanStyle(
                    fontWeight = if (span.bold) FontWeight.SemiBold else null,
                    fontStyle = if (span.italic) FontStyle.Italic else null,
                    textDecoration = if (span.underline) TextDecoration.Underline else null
                )
                addStyle(style, start, length)
                span.url?.let { link ->
                    addLink(
                        LinkAnnotation.Clickable(
                            tag = link,
                            styles = TextLinkStyles(
                                style = SpanStyle(
                                    color = linkColour,
                                    textDecoration = TextDecoration.Underline
                                )
                            ),
                            linkInteractionListener = { onLinkClicked(link) }
                        ),
                        start,
                        length
                    )
                }
            }
        }
    }
}

@Composable
private fun AttachmentCard(
    attachment: NewsAttachment,
    title: String,
    onClick: () -> Unit
) {
    val fileType = attachment.fileType.ifBlank { PrometNewsParser.fileTypeFromUrl(attachment.url) }
    val icon: ImageVector = when (fileType) {
        "pdf" -> Icons.Rounded.PictureAsPdf
        "jpg", "jpeg", "png", "gif", "webp", "bmp" -> Icons.Rounded.Image
        else -> Icons.Rounded.Description
    }
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2
                )
                val meta = attachmentMeta(fileType, attachment.size)
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
