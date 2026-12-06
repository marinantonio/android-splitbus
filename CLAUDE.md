# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this
repository.

Split Bus is a single-module (`:app`) Android app for Split, Croatia, public transport (package
`com.am.stbus`). It uses Kotlin, Jetpack Compose with Material 3, Navigation 3, Koin, Room, Retrofit
with kotlinx.serialization, Jsoup and SignalR. Dependency versions are in
`gradle/libs.versions.toml`.

## Commands

```bash
./gradlew assembleDebug              # debug build (applicationId com.am.stbus.dev)
./gradlew installDebug               # install on connected device/emulator
./gradlew buildRelease               # what CI runs on non-master branches (= buildReleasePreBundle)
./gradlew bundleRelease              # release AAB (CI on master → Play internal track)
./gradlew lint                       # Android lint
./gradlew testDebugUnitTest          # JVM unit tests
./gradlew testDebugUnitTest --tests "com.am.stbus.ExampleUnitTest"   # single test class
./gradlew connectedDebugAndroidTest  # instrumented tests (needs a device)
```

CI uses JDK 21 (matches `gradle/gradle-daemon-jvm.properties`). Real unit tests so far:
`BusStopCachedTest`, `BusStopRoutesTest`,
`RoutePathBuilderTest`, `PolylineCodecTest` and `GtfsRouteShapesParserTest`. The rest are the
template `ExampleUnitTest` and
`ExampleInstrumentedTest`.

## Secrets and build-time config

- `app/src/main/java/com/am/stbus/common/Secrets.kt` (holds `PROMET_KEY`, the Promet API auth key)
  and `app/google-services.json` are tracked files. CI overwrites them from GitHub secrets. Do not
  commit real values into them.
- The Google Maps API key comes from `local.properties` through the `secrets-gradle-plugin`. CI
  writes `local.properties` from a secret.

## Architecture

The layers are `presentation → ViewModel → use case → repository → data source`. Everything is wired
with Koin. The modules are in `common/di/` (`appModule`, `networkModule`, `repositoryModule`,
`useCaseModule`, `viewModelModule`) and are registered in `SplitBusApplication`. **Each new
repository, use case or ViewModel must be added to the matching Koin module by hand.** Nothing is
auto-wired.

### Data sources

1. **Promet Split REST API** (`data/services/ApiService.kt`, base URL `Constants.PROMET_API_URL`).
   The OkHttp interceptor in `NetworkModule` adds the required headers (`appuid`, `x-auth-key`,
   `x-tenant`). The JSON parser uses `ignoreUnknownKeys`. It provides the bus stop list, arrival
   times per stop, and live vehicles.
2. **SignalR hub** (`https://api.promet-split.hr/Fleet/hub/spatial`) for real-time vehicle positions
   on the map. It is provided as a Koin singleton `HubConnection` and used by
   `GetLiveVehiclesFromHubConnection` (also a `single`), which listens for `ReceiveVehicleData`.
    - The handler is registered once.
    - `start(owner)` and `stop(owner)` run one at a time, in call order, on the app
      `CoroutineScope`. Each step brings the connection to the desired state (`shouldBeConnected`),
      so repeated calls are harmless.
    - `stop()` from anyone other than the last `start()` owner is ignored, so an old map ViewModel
      being cleared can't disconnect a newly opened map.
    - **Don't start or stop the hub from `viewModelScope` in `onCleared()`/`onDispose`.** That scope
      is already cancelled there, which was the original "hub never reconnects" bug.
   - `GmapsRoutesScreen` drives it from the lifecycle: `ON_RESUME` → `viewModel.onResume()`
     (connect),
      `ON_PAUSE` and leaving the screen → `viewModel.onPause()` (disconnect).
3. **Scraped promet-split.hr HTML** for timetables. `TimetablesRepository` uses Jsoup to find the
   line's path in the "sve-linije" `<select>` by matching `BusLine.websiteTitle`, opens it, then
   parses `table.c-vozni-red__table`. Trogir and Šolta lines aren't on sve-linije, so for lines in
   `TROGIR_BUS_LINES`/`SOLTA_BUS_LINES` it searches their own area pages instead (`linesUrlFor()`).
   The match is `option:contains(websiteTitle)`: a case-insensitive substring match whose first
   hit wins. So `websiteTitle` must match **exactly one** option on its page (e.g. plain `"TROGIR"`
   used to hit line 37 first). A change in the website markup breaks timetables.
4. **Room** (`common/room/AppDatabase.kt`, DB name `split-bus-db`, version `Constants.DB_VERSION`).
   Schemas are exported to `app/schemas/`. Migrations are defined inline in `AppModule.kt`, and the
   database falls back to a destructive migration. When you change an entity, bump `DB_VERSION` and
   add a migration there. **A missing migration silently wipes users' favourites** because of the
   destructive fallback. Write the migration's `CREATE TABLE` SQL to match the `createSql` in the
   generated `app/schemas/.../<version>.json` exactly, and commit that JSON. `Converters` stores
   `TimetableDetailData` as Gson JSON, `List<BusStopRoute>` with kotlinx.serialization (the model is
   `@Serializable`), and `ZonedDateTime` as ISO strings. Use ThreeTenABP (`org.threeten.bp`), not
   `java.time`, because minSdk is 24 (`java.time` needs 26).
5. **Static data** in `data/services/static/`. `BusLinesData.kt` hard-codes every line. Line titles
   are string resource IDs (`R.string.busXX`), and `websiteTitle` must exactly match the label on
   promet-split.hr for scraping to work. Bus stops are **not** static anymore. They come from the
   API (see below), and `BusStopsData.kt` is legacy.

### News (Obavijesti) and the More tab

The More (Ostalo) tab has three categories, styled like the Favourites headers: **Promet Split**
(`primary`): News, Promet web (opens `PROMET_URL` in the browser, no in-app WebView) and the Promet
Split app (`openPrometApp()`: launches
`hr.prometsplit.mobile`, else Google Play; the package is declared in the manifest `<queries>`);
**Maps** (`tertiary`): the two interactive maps; **App settings**
(`onBackground`): Report a bug (a `mailto:` to `DEVELOPER_EMAIL` with the app version and device,
`Context.reportBug()`, also used by `ErrorScreen`) and About (`AboutScreen`: version, description,
GitHub, developer card).
Intents for links and email go through `common/utils/ContextExtensions.kt`, which catches
`ActivityNotFoundException`.

News is scraped from `promet-split.hr/obavijesti` (only the first page, 10 items, no link to more)
with the same
local/remote pattern as timetables:

- **`NewsRepository`** holds all the Jsoup logic, like `TimetablesRepository` (the user wants it
  kept bare-minimum, as in 3.2.2; no separate parser). It reads the list (`article.c-article-card`)
  and the detail body (`.c-article-detail__body`, old template
  `.EDN_article_content`). The body is stored as HTML, with images removed and links made
  absolute, and the screen renders it with Compose's `AnnotatedString.fromHtml()`. Attachments are
  only the `a.c-article-document` links at the bottom of a notice (title + the site's meta text,
  e.g. "pdf (552,15 KB)"). Gallery and inline images are deliberately ignored. URLs on the site
  contain spaces, so `encodeUrl()` replaces them with `%20`.
- **Room (DB v4):** `NewsListItemCached` (with `position`, `storedAt` in `CacheInfo.NEWS_LIST`) and
  `NewsDetailCached` (`NewsDetail` as kotlinx JSON + `storedAt`). `replaceNewsList` also deletes
  details that are no longer on the list. The list refreshes in the background once it's a day old
  (`NEWS_LIST_REFRESH_HOURS`, chosen by the user), a detail after 24 hours
  (`NEWS_DETAIL_REFRESH_HOURS`). An empty
  parse result throws, so good cached data is never overwritten.
- **Attachments and links open externally** (`Context.openUrl()`: browser, which downloads the
  file for a PDF viewer). The user chose this deliberately; an in-app PDF/image viewer was built
  and removed as overkill, so don't bring it back without asking. `mailto:` links go to
  `sendEmail()`.

### Caching pattern (timetables)

`TimetablesDetailViewModel` loads the cached copy first with `GetLocalTimetableDetailDataUseCase`.
That use case marks the data `needsRefresh` once it is older than 3 days (`DOWNLOADED_RECENTLY`). If
there is no cached copy, or it needs a refresh, the ViewModel fetches remotely with
`GetRemoteTimetableDetailDataUseCase`, which writes the new data back to Room.

### Bus stops and favourites (Room is the source of truth)

The full stop list (about 1500 stops) comes from `ApiService.getAllBusStops()`. It is cached in the
Room table `BusStopCached` (DB v3), with each row's API `position` (to keep the original order).
Coordinates are stored as plain `latitude`/`longitude` REAL columns, not the API's GeoJSON. That
avoids JSON decoding and lets map features query an area in SQL. `toBusStopCached()`/`toBusStop()`
convert, and **GeoJSON `coordinates` is `[longitude, latitude]`** (covered by `BusStopCachedTest`).
When the cache was saved lives once in the `CacheInfo` table (`name` = `CacheInfo.BUS_STOPS`,
`storedAt`), **not on every stop row**. Parsing a `ZonedDateTime` for each of ~1500 rows was a
measured part of a ~800ms read. `replaceAllBusStops(busStops, storedAt)` writes both in one
transaction.

The user chose deliberately: **favourites are reactive (`Flow` in DAO and repository, collected into
`mutableStateOf` in `MainViewModel`), while the Stanice list is a plain `suspend` load**, because
Flow was overkill for a list that changes once a month. Don't put Compose state in the data layer,
and don't expose `Flow`/`StateFlow` to screens.

- **`BusStopCachedDao`:**
    - `suspend getAllBusStops()` returns all stops (ordered by `position`).
    - `observeFavouriteBusStops()` is a `Flow` that JOINs `FavouriteItem` (type 0), ordered by
      `uid`. It reads only the 2–3 favourite rows, which is why stop favourites are as fast as line
      favourites. Room re-emits it whenever either table changes.
- **`BusStopsRepository`** (Koin `single`):
    - `suspend getAllBusStops()` decodes and sorts (`sortedByRouteCount`) on `Dispatchers.Default`,
      then keeps the list in memory (`cachedBusStops`, only when non-empty). A memory hit returns
      without suspending.
    - `favouriteBusStops: Flow<List<BusStop>>`.
    - `refreshIfStale(): Boolean`, behind a `Mutex`, returns `false` if `storedAt` is less than 30
      days old (`BUS_STOPS_REFRESH_DAYS`). Otherwise it fetches, calls `replaceAllBusStops` (one
      transaction), clears the memory cache and returns `true`. It throws on a non-2xx response or
      an empty list, so good data is never overwritten.
- **Use cases:** `GetBusStopsUseCase` and `RefreshBusStopsUseCase` follow the `Result` convention.
  Favourites use cases are in `domain/usecases/favourites/`, one action each:
  `ObserveFavouriteBusStopsUseCase` and `ObserveFavouriteBusLinesUseCase` (`run()` returns a `Flow`
  of ready models), `AddFavouriteUseCase` and `RemoveFavouriteUseCase` (`run(busStop)` /
  `run(busLine)` → `Result<Unit>`). Stops come from `BusStopsRepository.favouriteBusStops`; the rest
  goes through `FavouritesRepository` (Koin `single`, owns `FavouriteItemDao`, `favouriteBusLines`
  and add/remove). The `FavouriteItem` type constants live only in `FavouritesRepository`.
- **`BusStopsViewModel`** (`loadBusStops()` in `init`): read local → if empty, show the loader →
  `refreshBusStopsUseCase.run()` → on success read again (Home may have just stored the stops; if
  nothing changed it's a memory hit). UI rules, chosen by the user:
    - **Full-screen loader only when nothing is cached and the API is being called.**
    - A Room read shows a blank list, not a loader.
    - Data older than 30 days is shown immediately and refreshed silently in the background.
    - `ErrorScreen` appears only when the API fails *and* nothing is cached.
    - A failed refresh keeps the old data and doesn't touch `storedAt`.
- **Instant tab return:** the load runs on `viewModelScope` (Main.immediate), and the repository's
  memory hit doesn't suspend, so a recreated ViewModel has the stops before the first frame.
- **Stop names are shown exactly as the API sends them (ALL CAPS).** This is deliberate; a
  title-case formatter (`formatBusStopName`) was tried and removed, so don't bring it back without
  asking.
- **`sortedByRouteCount()`** (in `data/models/busstop/BusStop.kt`) orders stops by the number of
  distinct routes, descending. The sort is stable, so ties keep the API's alphabetical order.

### Interactive maps (`presentation/screens/more/maps/`)

There are two maps on the More (Ostalo) tab:

- **Live buses** (`GmapsRoutesScreen`): SignalR vehicles. Tapping a bus selects its line
  (`selectedLine`).
  From then on, only that line's buses are drawn (`isVisible`), plus its route and a chip. Opening
  from timetable detail does the same. Only the chip's X (or tapping a bus of that line again)
  clears the selection and shows all buses again. Tapping the map deliberately doesn't. The chip
  comes from `selectedLine`, not `selectedRoute`, so it appears at once and stays even if the route
  can't be loaded. That way X can always bring all buses back. On the Stops map, a map tap only
  closes the stop popup; selected lines stay.
- **Stops** (`GmapsStopsScreen`): no hub. Stops are drawn only inside the visible camera bounds and
  at zoom ≥ 12.5, plus all stops of selected routes, because ~1500 markers are too many. Tapping a
  stop opens `BusStopPopupOverlay`: a Compose copy of the 3.2.2 popup (`snippet_gmaps_stanica.xml`),
  with the name in large caps and the lines as "3, 6, 18" in the old colours. It is drawn as a
  normal Compose layer over the map and pinned to the stop with `projection.toScreenLocation()`. The
  position is read in the placement phase, so panning only moves it. **Don't use maps-compose info
  windows** (`MarkerInfoWindow`/`MarkerInfoWindowContent`). They render the Compose content into a
  bitmap through a briefly attached `ComposeView`, and in this project that came out empty (a tiny
  bubble, then nothing). Marker `onClick` returns `true` so Google's own info window never opens.
  Tapping the popup opens a checkbox dialog, and checked lines are drawn at once.

**Route lines come from Promet's GTFS feed** (`gtfs/latest` → `{id}`, then `gtfs/download/{id}`, a ~
5 MB zip; plain `gtfs/download` returns 500). `GET stop` only lists `{id, name}` routes per stop,
with both directions merged, so it can't give a route's order. `GetBusRouteUseCase` (a `single`)
returns a `BusRoute`: the line's stops (from the stop list, matched by route name) plus `paths`, one
polyline per direction/variant.

- **`RouteShapesRepository`** (Koin `single`). The user chose **not to store shapes in Room**. They
  live in one file, `filesDir/route_shapes.json`
  (`{feedId, routes: {"3A": [encoded polyline, …]}}`, ~240 KB).
    - `refreshIfStale()` runs on the app scope behind a `Mutex`, so leaving the map doesn't abort a
      download. If the file is younger than 30 days (`ROUTE_SHAPES_REFRESH_DAYS`, the file's
      `lastModified`), it does nothing. Otherwise it asks `gtfs/latest`. The same feed id only
      touches the file's date. A new id downloads the zip to `cacheDir`, parses it, writes
      atomically (tmp + rename) and deletes the zip. A failure keeps the old file.
    - Both map ViewModels call `RefreshRouteShapesUseCase` in `init` as a silent prefetch.
      `getRouteShapes()` downloads first if there is no file yet.
- **`GtfsRouteShapesParser`** reads only `routes.txt`, `trips.txt` and `shapes.txt` (it skips the ~8
  MB `stop_times.txt`). It keys lines by `route_short_name` in upper case. It keeps the shapes used
  by at least 10% of the trips of the line's most used shape, which drops rare depot variants. Then
  it simplifies with Douglas–Peucker at 3 m. GTFS stop ids are GUIDs, unrelated to the API stop ids.
- **Fallback: `RoutePathBuilder`** *infers* a line from its stops when the line isn't in GTFS (40
  and 196–202 at the time of writing) or shapes can't be downloaded. The result is
  `estimated = true`. Estimates caused by an error aren't cached, so the next tap retries GTFS. The
  inference works like this:
    1. It merges stops less than 150 m apart (opposite sides of the street).
    2. It finds the shortest open path through the group centres: nearest neighbour from every
       start, then 2-opt and single-node moves.
    3. The line then passes through **every real stop** of each group, sorted along the direction
       from the previous group to the next.

  Estimates are straight segments and can pick a wrong order. For example, line 9 went to 114.
  Brigada instead of Velebitska Kocunar, which is why GTFS was added.

**Map performance (keep these when editing):**

- Live vehicles are a `mutableStateMapOf` keyed by id, and an update with the same coordinates is
  skipped.
- They are read only inside `LiveBusMarkers`, so hub updates recompose just the bus markers, not the
  route or the screen.
- Bus icons come from `rememberBusIcons`, which renders one Compose bitmap per line number. **Don't
  go back to `MarkerComposable` per bus**, which renders a separate `ComposeView` for every vehicle.
  The icon can't be drawn with a plain `Paint` because the app font is a downloadable Google Font.
- The Stops map reads `cameraPositionState.isMoving` through `snapshotFlow`, not in composition, so
  panning doesn't recompose hundreds of stop markers.

Route style is shared in `RouteOverlay.kt`: each path is a `primaryContainer` line with a `primary`
outline (same yellow as `BusMarker`). The outlines sit under all the yellow lines, so directions
sharing a road merge cleanly. Stops are yellow dot markers.

### Use case convention

Use cases are classes with a `suspend fun run(...)` that returns `kotlin.Result<T>`. They wrap
Retrofit `Response` and exceptions into `Result.success`/`Result.failure`. ViewModels call them
inside `viewModelScope`, usually on `Dispatchers.IO`, and expose Compose state (`mutableStateOf`).
Observing use cases (favourites) return `Flow` instead.

### Navigation

All navigation is in `presentation/MainActivity.kt` and uses Navigation 3:

- Routes are `@Serializable` `NavKey` objects/classes at the bottom of the file. Detail keys carry
  the whole model (`BusLine`, `BusStop`), so those models must stay `@Serializable`.
- `TOP_LEVEL_ROUTES` defines the bottom bar (Favourites/Home, Bus stops, Timetables, More). The bar
  is visible only on top-level routes. Switching tabs keeps the back stack at `[Home, current]`.
- `rememberViewModelStoreNavEntryDecorator()` scopes ViewModels to each nav entry. Switching tabs
  removes the previous tab's entry, so **each tab's ViewModel is recreated, and its `init` runs
  again, every time the tab is opened**. Pushing a detail screen and going back keeps it. Keep
  `init` cheap, and keep data that should outlive a tab switch in a singleton repository.
- Screens receive callbacks such as `onBackClicked` and `onBusLineClicked` and never touch the back
  stack directly.
- The map keys take optional arguments. `GmapsScreenKey(routeName)` opens Live buses with that
  line's route selected and the camera fitted to it. `GmapsStopsScreenKey(focusBusStop)` opens
  Stops zoomed in on that stop with its popup open. More passes no arguments. The ViewModels apply
  the argument once (`showInitialRoute`/`showInitialStop`), so it isn't reapplied after rotation or
  after the user hides it.
- **Detail screens** (`BusStopArrivalsDetailScreen`, `TimetablesDetailScreen`) have no app-bar
  heart. They use `DetailFabMenu` (`screens/common/`, an M3 Expressive `FloatingActionButtonMenu`)
  with two items: add/remove favourite and "Show on map". The map item is hidden for a stop without
  coordinates or a line with an empty `number`. Scrolling content ends with a spacer (`FAB_SPACE`)
  so the FAB doesn't cover the last row.

### Favourites

`MainViewModel` is activity-scoped and holds the favourite lists for the whole app. They are passed
into Home and the detail screens. Room `FavouriteItem` rows store `(id, type)`: `type = 0` is a bus
stop and `type = 1` is a bus line.

- Both lists are `mutableStateOf` filled from Room `Flow`s.
    - Bus stops come from `observeFavouriteBusStops()` (the JOIN).
    - Bus lines come from `FavouriteItemDao.observeAll()`, mapped to the static lists.
- **Add and remove only write to `FavouriteItem`.** The lists update on their own, so never change
  them by hand.
- Bus stop IDs are the Promet API stop IDs, the same ones older app versions stored. On the first
  launch after an update, the JOIN returns nothing until stops are cached. So
  `BusStopsRepository.favouriteBusStops` (a `channelFlow`) also runs `refreshIfStale()`, at the same
  time as the DB read, when the user has any bus stop favourite (`hasFavouriteBusStops()`). The JOIN
  fills in once the refresh saves the stops. `MainViewModel` only collects.
- **Compare bus stops by `id`, not by equality**, because a refreshed `BusStop` (for example with
  changed routes) is a different object. Bus lines can use `contains()` because the static objects
  never change.

## Conventions

- UI strings are in `res/values/strings.xml` (default) and `res/values-hr/strings.xml` (Croatian).
  Add new strings to both.
- Code comments, the README, commit messages and PR titles are mostly in Croatian (e.g.
  `Verzija 4.1.1 - Razni manji ispravci`).
- Logging uses Timber. Release builds plant `ProductionTree`, which reports to Crashlytics. Don't
  log whole lists such as bus stops. Timber's `DebugTree` splits long messages into many logcat
  lines, which looks like the code ran many times. Log sizes or flags instead.
- List rows are deliberately plain. `BusStopItemView` is a single-line name row, used on Stanice and
  Favourites. `BusLineItemView` has the line number in a 48dp left column. A redesign that added a
  left icon and a line-number subtitle to stop rows (plus a shared row composable) was tried and
  rejected, so don't bring it back without asking.
- Debug builds use the `.dev` applicationId suffix, so debug and release can be installed side by
  side.
