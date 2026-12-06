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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.am.stbus.data.models.news.NewsListItem
import com.am.stbus.domain.usecases.news.GetLocalNewsListUseCase
import com.am.stbus.domain.usecases.news.GetRemoteNewsListUseCase
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Kao vozni red: prvo spremljeni popis, a s Prometa samo ako ga nema ili je stariji od
 * NEWS_LIST_REFRESH_HOURS (dan). Neuspjelo osvjezavanje zadrzi stari popis.
 */
class NewsListViewModel(
    private val getLocalNewsListUseCase: GetLocalNewsListUseCase,
    private val getRemoteNewsListUseCase: GetRemoteNewsListUseCase
) : ViewModel() {

    var news by mutableStateOf<List<NewsListItem>>(emptyList())
        private set

    // Puni loader samo kad nemamo nista spremljeno
    var fullScreenLoading by mutableStateOf(true)
        private set

    var pullToRefreshLoading by mutableStateOf(false)
        private set

    // Greska samo kad Promet ne odgovara, a nemamo nista spremljeno
    var error by mutableStateOf(false)
        private set

    init {
        loadNews()
    }

    private fun loadNews() {
        viewModelScope.launch {
            getLocalNewsListUseCase.run()
                .onSuccess {
                    news = it.news
                    fullScreenLoading = false
                    if (it.needsRefresh) refresh(pullToRefresh = true)
                }
                .onFailure {
                    refresh(pullToRefresh = false)
                }
        }
    }

    fun refresh(pullToRefresh: Boolean) {
        if (pullToRefresh) {
            pullToRefreshLoading = true
        } else {
            fullScreenLoading = true
            error = false
        }
        viewModelScope.launch {
            getRemoteNewsListUseCase.run()
                .onSuccess {
                    news = it
                    error = false
                }
                .onFailure {
                    Timber.w(it, "News list refresh failed")
                    error = news.isEmpty()
                }
            fullScreenLoading = false
            pullToRefreshLoading = false
        }
    }
}
