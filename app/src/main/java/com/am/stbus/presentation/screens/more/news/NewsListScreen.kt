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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.am.stbus.R
import com.am.stbus.common.Constants.PROMET_NOVOSTI_URL
import com.am.stbus.common.utils.openUrl
import com.am.stbus.data.models.news.NewsListItem
import com.am.stbus.presentation.screens.common.AppBarScreen
import com.am.stbus.presentation.screens.common.LoadingScreen
import com.am.stbus.presentation.screens.more.news.common.NewsDateLabel
import com.am.stbus.presentation.screens.more.news.common.NewsMessageView
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NewsListScreen(
    viewModel: NewsListViewModel = koinViewModel(),
    onNewsClicked: (NewsListItem) -> Unit,
    onBackClicked: () -> Unit
) {
    val context = LocalContext.current
    val pullToRefreshState = rememberPullToRefreshState()
    val pullToRefreshLoading = viewModel.pullToRefreshLoading

    AppBarScreen(
        title = stringResource(R.string.news_title),
        titleColour = MaterialTheme.colorScheme.primary,
        onBackClicked = onBackClicked
    ) {
        when {
            viewModel.fullScreenLoading -> LoadingScreen()

            viewModel.error -> NewsMessageView(
                title = stringResource(R.string.news_error_title),
                description = stringResource(R.string.news_error_desc),
                onRetry = { viewModel.refresh(pullToRefresh = false) },
                onOpenInBrowser = { context.openUrl(PROMET_NOVOSTI_URL) }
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
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    val news = viewModel.news
                    itemsIndexed(news, key = { _, newsItem -> newsItem.url }) { index, newsItem ->
                        NewsListItemView(
                            newsItem = newsItem,
                            showDivider = index < news.lastIndex,
                            onNewsClicked = onNewsClicked
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                    }
                }
            }
        }
    }
}

@Composable
private fun NewsListItemView(
    newsItem: NewsListItem,
    showDivider: Boolean,
    onNewsClicked: (NewsListItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onNewsClicked(newsItem) }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        NewsDateLabel(date = newsItem.date)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = newsItem.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        if (newsItem.summary.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = newsItem.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
    if (showDivider) {
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            thickness = 0.4.dp
        )
    }
}
