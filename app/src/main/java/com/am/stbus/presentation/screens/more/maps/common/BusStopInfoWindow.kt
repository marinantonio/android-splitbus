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

package com.am.stbus.presentation.screens.more.maps.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.am.stbus.R
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.CameraPositionState

// Boje iz starog popupa (snippet_gmaps_stanica.xml, verzija 3.2.2)
private val PopupBackgroundLight = Color(0xFFFFFFFF)
private val PopupTitleLight = Color(0xFF181818)
private val PopupLinesLight = Color(0xFF2A5176)

private val PopupBackgroundDark = Color(0xFF090B0E)
private val PopupTitleDark = Color(0xFFFFFFFF)
private val PopupLinesDark = Color(0xFFC9BC1F)

/**
 * Popup iznad stanice na karti, obican Compose sloj iznad GoogleMap-a (ne Googleov info prozor).
 *
 * maps-compose info prozore (MarkerInfoWindow/MarkerInfoWindowContent) renderira u bitmapu
 * preko privremeno zakacenog ComposeView-a, a to je ovdje ispadalo prazno. Zato popup
 * crtamo sami i postavljamo ga na poziciju stanice na ekranu (projection.toScreenLocation).
 * Polozaj se cita u fazi postavljanja, pa pomicanje karte samo premjesti popup, bez rekompozicije.
 */
@Composable
fun BusStopPopupOverlay(
    cameraPositionState: CameraPositionState,
    position: LatLng,
    title: String,
    routeNames: List<String>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Razmak izmedju vrha strelice i sredine tockice stanice
    val gapPx = with(LocalDensity.current) { POPUP_GAP.roundToPx() }

    Box(modifier = modifier.clipToBounds()) {
        BusStopInfoWindow(
            title = title,
            routeNames = routeNames,
            modifier = Modifier
                .layout { measurable, constraints ->
                    val placeable =
                        measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    layout(placeable.width, placeable.height) {
                        // Citanje pozicije kamere ovdje = novo postavljanje na svaki pomak karte
                        cameraPositionState.position
                        val point = cameraPositionState.projection?.toScreenLocation(position)
                        if (point != null) {
                            placeable.place(
                                x = point.x - placeable.width / 2,
                                y = point.y - placeable.height - gapPx
                            )
                        }
                    }
                }
                .clickable(onClick = onClick)
        )
    }
}

private val POPUP_GAP = 8.dp

/** Izgled popupa: naziv velikim slovima i linije ispod ("3, 6, 18"), kao u verziji 3.2.2. */
@Composable
fun BusStopInfoWindow(
    title: String,
    routeNames: List<String>,
    modifier: Modifier = Modifier
) {
    val darkTheme = isSystemInDarkTheme()
    val backgroundColour = if (darkTheme) PopupBackgroundDark else PopupBackgroundLight
    val titleColour = if (darkTheme) PopupTitleDark else PopupTitleLight
    val linesColour = if (darkTheme) PopupLinesDark else PopupLinesLight
    val borderColour = if (darkTheme) PopupLinesDark else Color(0x33000000)

    val shape = RoundedCornerShape(8.dp)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .width(160.dp)
                .shadow(4.dp, shape)
                .background(backgroundColour, shape)
                .border(1.dp, borderColour, shape)
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title.uppercase(),
                color = titleColour,
                fontSize = 22.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (routeNames.isEmpty()) {
                    stringResource(R.string.gmaps_stop_no_lines)
                } else {
                    routeNames.joinToString(", ")
                },
                modifier = Modifier.padding(top = 8.dp),
                color = linesColour,
                fontSize = 19.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }

        // Strelica prema stanici
        Canvas(
            modifier = Modifier
                .offset(y = (-1).dp)
                .size(width = 16.dp, height = 8.dp)
        ) {
            val path = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width / 2f, size.height)
                close()
            }
            drawPath(path, color = backgroundColour)
        }
    }
}

@Preview
@Composable
fun BusStopInfoWindowPreview() {
    BusStopInfoWindow(
        title = "Hnk izlaz",
        routeNames = listOf("3", "6", "18", "40")
    )
}
