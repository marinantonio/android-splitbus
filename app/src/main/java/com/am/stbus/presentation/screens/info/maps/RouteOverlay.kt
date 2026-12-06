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

package com.am.stbus.presentation.screens.info.maps

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.am.stbus.R
import com.am.stbus.data.models.busstop.BusRoute
import com.am.stbus.data.models.busstop.BusStop
import com.am.stbus.data.models.busstop.GeoPoint
import com.am.stbus.data.models.busstop.geoPoint
import com.am.stbus.presentation.screens.stops.formatBusStopName
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.JointType
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.RoundCap
import com.google.maps.android.compose.GoogleMapComposable
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberUpdatedMarkerState
import kotlin.math.ceil

// Sredina Splita, pocetni polozaj obje karte
val SPLIT_CENTER = LatLng(43.50891, 16.43915)

fun GeoPoint.toLatLng() = LatLng(latitude, longitude)

/**
 * Tockica za stanicu na karti. Mora se pozvati unutar GoogleMap {} sadrzaja,
 * jer BitmapDescriptorFactory radi tek kad je karta inicijalizirana.
 */
@Composable
fun rememberDotIcon(
    fill: Color,
    stroke: Color,
    diameter: Dp,
    strokeWidth: Dp
): BitmapDescriptor {
    val density = LocalDensity.current
    return remember(fill, stroke, diameter, strokeWidth, density) {
        val diameterPx = with(density) { diameter.toPx() }
        val strokePx = with(density) { strokeWidth.toPx() }
        val sizePx = ceil(diameterPx).toInt()
        val radius = sizePx / 2f

        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        paint.color = stroke.toArgb()
        canvas.drawCircle(radius, radius, radius, paint)
        paint.color = fill.toArgb()
        canvas.drawCircle(radius, radius, radius - strokePx, paint)

        BitmapDescriptorFactory.fromBitmap(bitmap)
    }
}

// Tockica za stanicu na odabranoj ruti, iste boje kao oznake autobusa
@Composable
fun rememberRouteStopIcon(): BitmapDescriptor = rememberDotIcon(
    fill = MaterialTheme.colorScheme.primaryContainer,
    stroke = MaterialTheme.colorScheme.primary,
    diameter = 18.dp,
    strokeWidth = 3.5.dp
)

/**
 * Linija rute: zuta (primaryContainer, kao oznake autobusa) s tamnijim rubom (primary),
 * da se vidi na svijetloj i tamnoj karti. Jedna linija po smjeru/varijanti; svi rubovi su
 * ispod svih zutih linija (zIndex), pa se smjerovi koji dijele cestu lijepo spoje.
 */
@Composable
@GoogleMapComposable
fun BusRouteLine(route: BusRoute) {
    val density = LocalDensity.current
    val paths = remember(route) {
        route.paths.map { path -> path.map { it.toLatLng() } }.filter { it.size >= 2 }
    }

    val outlineWidth = with(density) { 7.dp.toPx() }
    val lineWidth = with(density) { 4.dp.toPx() }
    val outlineColour = MaterialTheme.colorScheme.primary
    val lineColour = MaterialTheme.colorScheme.primaryContainer

    paths.forEachIndexed { index, points ->
        key(index) {
            Polyline(
                points = points,
                color = outlineColour,
                width = outlineWidth,
                jointType = JointType.ROUND,
                startCap = RoundCap(),
                endCap = RoundCap(),
                zIndex = 1f
            )
            Polyline(
                points = points,
                color = lineColour,
                width = lineWidth,
                jointType = JointType.ROUND,
                startCap = RoundCap(),
                endCap = RoundCap(),
                zIndex = 2f
            )
        }
    }
}

/** Stanice rute kao tockice; dodir prikaze naziv stanice. */
@Composable
@GoogleMapComposable
fun BusRouteStops(route: BusRoute) {
    val icon = rememberRouteStopIcon()
    route.stops.forEach { busStop ->
        val position = busStop.geoPoint?.toLatLng() ?: return@forEach
        key(busStop.id) {
            Marker(
                state = rememberUpdatedMarkerState(position = position),
                icon = icon,
                anchor = Offset(0.5f, 0.5f),
                infoWindowAnchor = Offset(0.5f, 0.2f),
                title = formatBusStopName(busStop.name),
                zIndex = 1f
            )
        }
    }
}

/** Odabrane linije iznad karte; dodir na liniju je sakrije. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SelectedRoutesChips(
    routeNames: List<String>,
    onRemoveRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        routeNames.forEach { routeName ->
            InputChip(
                selected = true,
                onClick = { onRemoveRoute(routeName) },
                label = {
                    Text(
                        text = stringResource(R.string.gmaps_line_chip, routeName),
                        fontWeight = FontWeight.Bold
                    )
                },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.gmaps_hide_route),
                        modifier = Modifier.size(InputChipDefaults.IconSize)
                    )
                },
                colors = InputChipDefaults.inputChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    }
}

// Stanice svih ruta, svaka samo jednom (vise linija dijeli iste stanice)
fun List<BusRoute>.distinctStops(): List<BusStop> = flatMap { it.stops }.distinctBy { it.id }

/** Okvir cijele rute (linije i stanice), za pomicanje kamere na rutu. null = ruta nema tocaka. */
fun BusRoute.latLngBounds(): LatLngBounds? {
    val points =
        paths.flatten().map { it.toLatLng() } + stops.mapNotNull { it.geoPoint?.toLatLng() }
    if (points.isEmpty()) return null
    val builder = LatLngBounds.builder()
    points.forEach { builder.include(it) }
    return builder.build()
}
