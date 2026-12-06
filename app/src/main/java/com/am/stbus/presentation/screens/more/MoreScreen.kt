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

package com.am.stbus.presentation.screens.more

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.am.stbus.R
import com.am.stbus.common.Constants.PROMET_URL
import com.am.stbus.common.utils.openPrometApp
import com.am.stbus.common.utils.openUrl
import com.am.stbus.common.utils.reportBug
import com.am.stbus.presentation.screens.common.AppBarScreen
import com.am.stbus.presentation.theme.AppTypography
import com.am.stbus.presentation.theme.SplitBusTheme

@Composable
fun MoreScreen(
    onNewsClicked: () -> Unit,
    onGmapsClicked: () -> Unit,
    onGmapsStopsClicked: () -> Unit,
    onAboutClicked: () -> Unit
) {
    val context = LocalContext.current

    AppBarScreen(
        title = stringResource(R.string.nav_more),
        titleColour = MaterialTheme.colorScheme.onBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            MoreCategoryHeader(
                title = stringResource(R.string.more_category_promet),
                colour = MaterialTheme.colorScheme.primary
            )
            MoreScreenRowItem(
                title = R.string.news_title,
                description = R.string.information_news_desc,
                showDivider = true,
                onClicked = onNewsClicked
            )
            MoreScreenRowItem(
                title = R.string.information_promet_web,
                description = R.string.information_promet_desc,
                showDivider = true,
                onClicked = { context.openUrl(PROMET_URL) }
            )
            MoreScreenRowItem(
                title = R.string.more_promet_app_title,
                description = R.string.more_promet_app_desc,
                showDivider = false,
                onClicked = { context.openPrometApp() }
            )

            MoreCategoryHeader(
                title = stringResource(R.string.more_category_maps),
                colour = MaterialTheme.colorScheme.tertiary
            )
            MoreScreenRowItem(
                title = R.string.information_gmaps_title,
                description = R.string.information_gmaps_desc,
                showDivider = true,
                onClicked = onGmapsClicked
            )
            MoreScreenRowItem(
                title = R.string.information_gmaps_stops_title,
                description = R.string.information_gmaps_stops_desc,
                showDivider = false,
                onClicked = onGmapsStopsClicked
            )

            MoreCategoryHeader(
                title = stringResource(R.string.more_category_app),
                colour = MaterialTheme.colorScheme.onBackground
            )
            MoreScreenRowItem(
                title = R.string.more_report_bug_title,
                description = R.string.more_report_bug_desc,
                showDivider = true,
                onClicked = { context.reportBug() }
            )
            MoreScreenRowItem(
                title = R.string.settings_about_title,
                description = R.string.more_about_desc,
                showDivider = false,
                onClicked = onAboutClicked
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

// Isti stil kao naslovi kategorija na Omiljenima (Stanice/Vozni redovi)
@Composable
private fun MoreCategoryHeader(
    title: String,
    colour: Color
) {
    Text(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        text = title,
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        style = MaterialTheme.typography.headlineSmall,
        color = colour
    )
}

@Composable
fun MoreScreenRowItem(
    title: Int,
    description: Int,
    showDivider: Boolean,
    onClicked: () -> Unit
) {
    Column(
        modifier = Modifier
            .clickable {
                onClicked()
            }
            .padding(horizontal = 16.dp)

    ) {
        Text(
            modifier = Modifier.padding(top = 10.dp),
            style = AppTypography.titleMedium,
            text = stringResource(title)
        )
        Text(
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            text = stringResource(description)
        )
        if (showDivider) {
            HorizontalDivider(thickness = 0.4.dp)
        }
    }
}


@Preview
@Composable
fun MoreScreenPreview() {
    SplitBusTheme {
        Column(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .fillMaxSize()
        ) {
            MoreScreen(
                onNewsClicked = {},
                onGmapsClicked = {},
                onGmapsStopsClicked = {},
                onAboutClicked = {}
            )
        }
    }
}
