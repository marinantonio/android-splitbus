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

package com.am.stbus.presentation.screens.more.news.detail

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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Description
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.am.stbus.R
import com.am.stbus.common.utils.openUrl
import com.am.stbus.common.utils.sendEmail
import com.am.stbus.common.utils.shareText
import com.am.stbus.data.models.news.NewsAttachment
import com.am.stbus.data.models.news.NewsDetail
import com.am.stbus.presentation.screens.common.AppBarScreen
import com.am.stbus.presentation.screens.common.LoadingScreen
import com.am.stbus.presentation.screens.more.news.common.NewsDateLabel
import com.am.stbus.presentation.screens.more.news.common.NewsMessageView
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NewsDetailScreen(
    url: String,
    title: String,
    date: String,
    viewModel: NewsDetailViewModel = koinViewModel(key = url) { parametersOf(url) },
    onBackClicked: () -> Unit
) {
    val context = LocalContext.current
    val pullToRefreshState = rememberPullToRefreshState()
    val pullToRefreshLoading = viewModel.pullToRefreshLoading
    val newsDetail = viewModel.newsDetail

    // Linkove i privitke (PDF...) otvara vanjski preglednik/PDF viewer
    val onLinkClicked: (String) -> Unit = { link ->
        if (link.startsWith("mailto:", ignoreCase = true)) {
            context.sendEmail(
                to = link.substringAfter(':').substringBefore('?'),
                subject = newsDetail?.title ?: title
            )
        } else {
            context.openUrl(link)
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
                    onLinkClicked = onLinkClicked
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
    onLinkClicked: (String) -> Unit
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

        item {
            NewsBody(html = newsDetail.html, onLinkClicked = onLinkClicked)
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
            itemsIndexed(newsDetail.attachments) { _, attachment ->
                AttachmentCard(
                    attachment = attachment,
                    onClick = { onLinkClicked(attachment.url) }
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
private fun NewsBody(
    html: String,
    onLinkClicked: (String) -> Unit
) {
    val currentOnLinkClicked by rememberUpdatedState(onLinkClicked)
    // Linkovi plavi (tertiary), kao i ostali "otvori nesto" elementi
    val linkColour = MaterialTheme.colorScheme.tertiary
    val text = remember(html, linkColour) {
        AnnotatedString.fromHtml(
            htmlString = html,
            linkStyles = TextLinkStyles(
                style = SpanStyle(color = linkColour, textDecoration = TextDecoration.Underline)
            ),
            linkInteractionListener = { link ->
                (link as? LinkAnnotation.Url)?.let { currentOnLinkClicked(it.url) }
            }
        )
    }
    Text(
        modifier = Modifier.padding(bottom = 14.dp),
        text = text,
        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp)
    )
}

@Composable
private fun AttachmentCard(
    attachment: NewsAttachment,
    onClick: () -> Unit
) {
    val icon: ImageVector = if (attachment.meta.startsWith("pdf", ignoreCase = true)) {
        Icons.Rounded.PictureAsPdf
    } else {
        Icons.Rounded.Description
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
                    text = attachment.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2
                )
                if (attachment.meta.isNotEmpty()) {
                    Text(
                        text = attachment.meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
