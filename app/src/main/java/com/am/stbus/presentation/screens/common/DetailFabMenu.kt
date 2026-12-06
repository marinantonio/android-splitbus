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

package com.am.stbus.presentation.screens.common

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.traversalIndex
import com.am.stbus.R

/** Boje FAB izbornika; svaki detalj ima svoju boju naglaska (stanice tertiary, linije secondary). */
data class DetailFabMenuColours(
    val container: Color,
    val onContainer: Color,
    val accent: Color,
    val onAccent: Color
) {
    companion object {
        @Composable
        fun tertiary() = DetailFabMenuColours(
            container = MaterialTheme.colorScheme.tertiaryContainer,
            onContainer = MaterialTheme.colorScheme.onTertiaryContainer,
            accent = MaterialTheme.colorScheme.tertiary,
            onAccent = MaterialTheme.colorScheme.onTertiary
        )

        @Composable
        fun secondary() = DetailFabMenuColours(
            container = MaterialTheme.colorScheme.secondaryContainer,
            onContainer = MaterialTheme.colorScheme.onSecondaryContainer,
            accent = MaterialTheme.colorScheme.secondary,
            onAccent = MaterialTheme.colorScheme.onSecondary
        )
    }
}

/**
 * FAB izbornik na detaljima stanice i linije: favoriti i otvaranje karte.
 * [onMapClicked] = null sakrije stavku karte (npr. linija bez broja).
 * Postaviti ga u Box (Alignment.BottomEnd); izbornik sam dodaje razmak od ruba.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DetailFabMenu(
    favourite: Boolean,
    onFavouriteClicked: () -> Unit,
    onMapClicked: (() -> Unit)?,
    colours: DetailFabMenuColours,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(false) }

    BackHandler(expanded) { expanded = false }

    val menuDescription = stringResource(R.string.detail_fab_menu)
    val stateText = stringResource(
        if (expanded) R.string.detail_fab_menu_expanded else R.string.detail_fab_menu_collapsed
    )

    FloatingActionButtonMenu(
        modifier = modifier,
        expanded = expanded,
        button = {
            ToggleFloatingActionButton(
                modifier = Modifier.semantics {
                    traversalIndex = -1f
                    stateDescription = stateText
                    contentDescription = menuDescription
                },
                checked = expanded,
                onCheckedChange = { expanded = !expanded },
                containerColor = ToggleFloatingActionButtonDefaults.containerColor(
                    initialColor = colours.container,
                    finalColor = colours.accent
                )
            ) {
                val imageVector by remember {
                    derivedStateOf {
                        // + kao u M3 Expressive smjernicama; kad se izbornik otvori postane X
                        if (checkedProgress > 0.5f) Icons.Filled.Close else Icons.Filled.Add
                    }
                }
                Icon(
                    painter = rememberVectorPainter(imageVector),
                    contentDescription = null,
                    modifier = Modifier.animateIcon(
                        checkedProgress = { checkedProgress },
                        color = ToggleFloatingActionButtonDefaults.iconColor(
                            initialColor = colours.onContainer,
                            finalColor = colours.onAccent
                        )
                    )
                )
            }
        }
    ) {
        FloatingActionButtonMenuItem(
            onClick = {
                expanded = false
                onFavouriteClicked()
            },
            icon = {
                Icon(
                    imageVector = if (favourite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = null
                )
            },
            text = {
                Text(
                    text = stringResource(
                        if (favourite) {
                            R.string.timetables_menu_remove_from_favourites
                        } else {
                            R.string.timetables_menu_add_to_favourites
                        }
                    )
                )
            },
            containerColor = colours.container,
            contentColor = colours.onContainer
        )

        if (onMapClicked != null) {
            FloatingActionButtonMenuItem(
                onClick = {
                    expanded = false
                    onMapClicked()
                },
                icon = {
                    Icon(imageVector = Icons.Outlined.Map, contentDescription = null)
                },
                text = { Text(text = stringResource(R.string.detail_fab_show_on_map)) },
                containerColor = colours.container,
                contentColor = colours.onContainer
            )
        }
    }
}
