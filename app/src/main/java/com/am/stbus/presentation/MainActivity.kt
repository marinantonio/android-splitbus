package com.am.stbus.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.rounded.DepartureBoard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.am.stbus.R
import com.am.stbus.data.models.BusLine
import com.am.stbus.data.models.busstop.BusStop
import com.am.stbus.presentation.screens.home.HomeScreen
import com.am.stbus.presentation.screens.more.MoreScreen
import com.am.stbus.presentation.screens.more.about.AboutScreen
import com.am.stbus.presentation.screens.more.maps.GmapsScreen
import com.am.stbus.presentation.screens.more.maps.GmapsStopsScreen
import com.am.stbus.presentation.screens.more.news.NewsDetailScreen
import com.am.stbus.presentation.screens.more.news.NewsListScreen
import com.am.stbus.presentation.screens.more.news.attachment.NewsAttachmentScreen
import com.am.stbus.presentation.screens.more.prometweb.PrometWebScreen
import com.am.stbus.presentation.screens.stops.BusStopsScreen
import com.am.stbus.presentation.screens.stops.detail.BusStopArrivalsDetailScreen
import com.am.stbus.presentation.screens.timetables.TimetablesScreen
import com.am.stbus.presentation.screens.timetables.detail.TimetablesDetailScreen
import com.am.stbus.presentation.theme.SplitBusTheme
import kotlinx.serialization.Serializable
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModel()

    @OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {

            SplitBusTheme {

                // Recommended: use rememberNavBackStack for persistent state
                val backStack = rememberNavBackStack(HomeScreenKey)

                val bottomBarVisible = TOP_LEVEL_ROUTES.map { it.navKey }.contains(backStack.last())

                val busStopFavourites = viewModel.busStopFavourites

                val busLinesFavourites = viewModel.busLinesFavourites

                Scaffold(
                    bottomBar = {
                        if (bottomBarVisible) {
                            Column {
                                HorizontalDivider(
                                    thickness = 0.8.dp,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)
                                )
                                NavigationBar(
                                    containerColor = Color.Transparent
                                ) {
                                    TOP_LEVEL_ROUTES.forEach { topLevelRoute ->

                                        val isSelected = topLevelRoute.navKey == backStack.last()

                                        NavigationBarItem(
                                            selected = isSelected,
                                            onClick = {
                                                backStack.add(topLevelRoute.navKey)
                                                // Keep only the home screen and the current selection
                                                if (backStack.size > 2) {
                                                    backStack.removeAt(1)
                                                }
                                            },
                                            icon = {
                                                Icon(
                                                    imageVector = topLevelRoute.icon,
                                                    contentDescription = null
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = stringResource(topLevelRoute.title),
                                                    textAlign = TextAlign.Center,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->

                    val bottomPadding = innerPadding.calculateBottomPadding()

                    NavDisplay(
                        modifier = Modifier.padding(
                            bottom =
                                if (bottomBarVisible) {
                                    bottomPadding
                                } else {
                                    0.dp
                                }
                        ),
                        entryDecorators = listOf(
                            rememberSaveableStateHolderNavEntryDecorator(),
                            rememberViewModelStoreNavEntryDecorator()
                        ),
                        backStack = backStack,
                        onBack = { backStack.removeLastOrNull() },
                        entryProvider = entryProvider {
                            entry<HomeScreenKey> {
                                HomeScreen(
                                    busStopFavourites = busStopFavourites,
                                    busLinesFavourites = busLinesFavourites,
                                    onBusStopClicked = { busStop ->
                                        backStack.add(BusStopArrivalsDetailScreenKey(busStop))
                                    },
                                    onBusLineClicked = { busLine ->
                                        backStack.add(TimetableDetailScreenKey(busLine))
                                    }
                                )
                            }
                            entry<BusStopsScreenKey> {
                                BusStopsScreen {
                                    backStack.add(BusStopArrivalsDetailScreenKey(it))
                                }
                            }
                            entry<BusStopArrivalsDetailScreenKey> {
                                val favourite = busStopFavourites.any { favourite ->
                                    favourite.id == it.busStop.id
                                }
                                BusStopArrivalsDetailScreen(
                                    busStop = it.busStop,
                                    favourite = favourite,
                                    onFavouriteClicked = { busStop ->
                                        if (favourite) {
                                            viewModel.removeBusStopFromFavourites(busStop)
                                        } else {
                                            viewModel.addBusStopToFavourites(busStop)
                                        }
                                    },
                                    onMapClicked = { busStop ->
                                        backStack.add(GmapsStopsScreenKey(focusBusStop = busStop))
                                    },
                                    onBackClicked = {
                                        backStack.removeLastOrNull()
                                    }
                                )
                            }
                            entry<TimetablesListScreenKey> {
                                TimetablesScreen {
                                    backStack.add(TimetableDetailScreenKey(it))
                                }
                            }
                            entry<TimetableDetailScreenKey> {
                                val favourite = busLinesFavourites.contains(it.busLine)
                                TimetablesDetailScreen(
                                    navBarPadding = bottomPadding,
                                    busLine = it.busLine,
                                    favourite = favourite,
                                    onFavouriteClicked = { busLine ->
                                        if (favourite) {
                                            viewModel.removeBusLineFromFavourites(busLine)
                                        } else {
                                            viewModel.addBusLineToFavourites(busLine)
                                        }
                                    },
                                    onMapClicked = { busLine ->
                                        backStack.add(GmapsScreenKey(routeName = busLine.number))
                                    },
                                    onBackClicked = {
                                        backStack.removeLastOrNull()
                                    }
                                )
                            }
                            entry<MoreScreenKey> {
                                MoreScreen(
                                    onNewsClicked = {
                                        backStack.add(NewsListScreenKey)
                                    },
                                    onPrometWebClicked = {
                                        backStack.add(PrometWebScreenKey)
                                    },
                                    onGmapsClicked = {
                                        backStack.add(GmapsScreenKey())
                                    },
                                    onGmapsStopsClicked = {
                                        backStack.add(GmapsStopsScreenKey())
                                    },
                                    onAboutClicked = {
                                        backStack.add(AboutScreenKey)
                                    }
                                )
                            }
                            entry<NewsListScreenKey> {
                                NewsListScreen(
                                    onNewsClicked = { newsItem ->
                                        backStack.add(
                                            NewsDetailScreenKey(
                                                url = newsItem.url,
                                                title = newsItem.title,
                                                date = newsItem.date
                                            )
                                        )
                                    },
                                    onBackClicked = {
                                        backStack.removeLastOrNull()
                                    }
                                )
                            }
                            entry<NewsDetailScreenKey> {
                                NewsDetailScreen(
                                    url = it.url,
                                    title = it.title,
                                    date = it.date,
                                    onAttachmentClicked = { url, title ->
                                        backStack.add(
                                            NewsAttachmentScreenKey(
                                                url = url,
                                                title = title
                                            )
                                        )
                                    },
                                    onBackClicked = {
                                        backStack.removeLastOrNull()
                                    }
                                )
                            }
                            entry<NewsAttachmentScreenKey> {
                                NewsAttachmentScreen(
                                    url = it.url,
                                    title = it.title,
                                    onBackClicked = {
                                        backStack.removeLastOrNull()
                                    }
                                )
                            }
                            entry<AboutScreenKey> {
                                AboutScreen {
                                    backStack.removeLastOrNull()
                                }
                            }
                            entry<GmapsScreenKey> {
                                GmapsScreen(
                                    initialRouteName = it.routeName,
                                    onBackClicked = {
                                        backStack.removeLastOrNull()
                                    }
                                )
                            }
                            entry<GmapsStopsScreenKey> {
                                GmapsStopsScreen(
                                    focusBusStop = it.focusBusStop,
                                    onBackClicked = {
                                        backStack.removeLastOrNull()
                                    }
                                )
                            }
                            entry<PrometWebScreenKey> {
                                PrometWebScreen {
                                    backStack.removeLastOrNull()
                                }
                            }

                        }
                    )
                }
            }
        }
    }
}

// Bottom Bar
private sealed interface BottomBarRoutes {
    val icon: ImageVector
    val navKey: NavKey
    val title: Int
}

private data object Home : BottomBarRoutes {
    override val icon = Icons.Default.Home
    override val navKey: NavKey = HomeScreenKey
    override val title: Int = R.string.nav_favourites
}

private data object BusStops : BottomBarRoutes {
    override val icon = Icons.Rounded.DepartureBoard
    override val navKey: NavKey = BusStopsScreenKey
    override val title: Int = R.string.nav_bus_stops
}

private data object TimetablesList : BottomBarRoutes {
    override val icon = Icons.Default.DirectionsBus
    override val navKey: NavKey = TimetablesListScreenKey
    override val title: Int = R.string.nav_timetables
}

private data object More : BottomBarRoutes {
    override val icon = Icons.Default.MoreHoriz
    override val navKey: NavKey = MoreScreenKey
    override val title: Int = R.string.nav_more
}

private val TOP_LEVEL_ROUTES: List<BottomBarRoutes> =
    listOf(Home, BusStops, TimetablesList, More)


@Serializable
data object HomeScreenKey : NavKey

@Serializable
data object BusStopsScreenKey : NavKey

@Serializable
data object TimetablesListScreenKey : NavKey

@Serializable
data object MoreScreenKey : NavKey

// routeName: linija koja se odmah prikaze (s detalja linije); null = otvoreno s kartice Ostalo
@Serializable
data class GmapsScreenKey(val routeName: String? = null) : NavKey

// focusBusStop: stanica na kojoj se karta otvori s popupom (s detalja stanice); null = s kartice Ostalo
@Serializable
data class GmapsStopsScreenKey(val focusBusStop: BusStop? = null) : NavKey

@Serializable
data object PrometWebScreenKey : NavKey

@Serializable
data object NewsListScreenKey : NavKey

// title/date s popisa, da detalj ima naslov i datum s danom u tjednu
@Serializable
data class NewsDetailScreenKey(val url: String, val title: String, val date: String) : NavKey

// Privitak obavijesti (PDF/slika) koji prikazujemo u aplikaciji
@Serializable
data class NewsAttachmentScreenKey(val url: String, val title: String) : NavKey

@Serializable
data object AboutScreenKey : NavKey


@Serializable
data class TimetableDetailScreenKey(val busLine: BusLine) : NavKey

@Serializable
data class BusStopArrivalsDetailScreenKey(val busStop: BusStop) : NavKey
