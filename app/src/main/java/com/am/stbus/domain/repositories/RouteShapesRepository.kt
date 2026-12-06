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

package com.am.stbus.domain.repositories

import com.am.stbus.common.Constants.ROUTE_SHAPES_REFRESH_DAYS
import com.am.stbus.data.models.busstop.GeoPoint
import com.am.stbus.data.models.gtfs.RouteShapesFile
import com.am.stbus.data.services.gtfs.GtfsRouteShapesParser
import com.am.stbus.data.services.gtfs.PolylineCodec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Oblici ruta iz Prometovog GTFS paketa. Koin single.
 *
 * Nije u Roomu: rezultat je jedna datoteka files/route_shapes.json (~240 KB, encoded polyline
 * po obliku). Starost datoteke (lastModified) odredjuje kad provjeriti ima li novi paket.
 *
 * - [refreshIfStale]: ako je datoteka starija od [ROUTE_SHAPES_REFRESH_DAYS] (ili je nema), pita
 *   gtfs/latest. Isti paket = samo osvjezi datum datoteke; novi = skine zip (~5 MB), izvuce
 *   oblike i spremi. Radi na app scope-u, pa ga izlazak s karte ne prekine usred skidanja.
 * - [getRouteShapes]: oblici linije iz memorije/datoteke; ako datoteke nema, prvo je skine.
 */
class RouteShapesRepository(
    private val prometApiRepository: PrometApiRepository,
    private val filesDir: File,
    private val cacheDir: File,
    private val json: Json,
    private val appScope: CoroutineScope
) {

    private val shapesFile get() = File(filesDir, SHAPES_FILE_NAME)

    // Naziv linije (velikim slovima) -> oblici; nova mapa nakon svakog osvjezavanja
    @Volatile
    private var cachedShapes: Map<String, List<List<GeoPoint>>>? = null

    @Volatile
    private var cachedFeedId: String? = null

    private val mutex = Mutex()

    /**
     * Oblici rute za liniju (npr. "9"). Prazna lista = linije nema u GTFS-u.
     * Baca iznimku ako oblika jos nema, a skidanje ne uspije (npr. bez interneta).
     */
    suspend fun getRouteShapes(routeName: String): List<List<GeoPoint>> {
        val shapes = cachedShapes ?: loadShapes()
        return shapes[routeName.trim().uppercase()] ?: emptyList()
    }

    /** Ista mapa dok se oblici ne osvjeze; GetBusRouteUseCase po njoj zna kad izracunati rute ponovno. */
    fun currentShapesVersion(): Any? = cachedShapes

    /**
     * true = spremljeni su novi oblici. false = postojeci su svjezi ili je paket isti.
     * Baca iznimku ako API ili obrada ne uspiju; stara datoteka (ako postoji) ostaje.
     */
    suspend fun refreshIfStale(): Boolean {
        // async na app scope-u: otkazivanje pozivatelja (ViewModel) ne prekida skidanje
        return appScope.async(Dispatchers.IO) {
            mutex.withLock { refreshIfStaleLocked() }
        }.await()
    }

    private suspend fun loadShapes(): Map<String, List<List<GeoPoint>>> {
        cachedShapes?.let { return it }
        if (!shapesFile.exists()) {
            refreshIfStale()
        }
        return appScope.async(Dispatchers.IO) {
            mutex.withLock { cachedShapes ?: readShapesFile() }
        }.await()
    }

    private suspend fun refreshIfStaleLocked(): Boolean {
        val file = shapesFile
        val maxAgeMillis = TimeUnit.DAYS.toMillis(ROUTE_SHAPES_REFRESH_DAYS)
        if (file.exists() && System.currentTimeMillis() - file.lastModified() < maxAgeMillis) {
            return false
        }

        val latestResponse = prometApiRepository.getLatestGtfs()
        if (!latestResponse.isSuccessful) {
            throw Exception("getLatestGtfs failed with code ${latestResponse.code()}")
        }
        val feedId = latestResponse.body()?.id?.takeIf { it.isNotBlank() }
            ?: throw Exception("getLatestGtfs returned no id")

        if (file.exists() && storedFeedId() == feedId) {
            // Promet nije objavio novi paket; provjeri opet za mjesec dana
            file.setLastModified(System.currentTimeMillis())
            Timber.d("Route shapes: GTFS unchanged")
            return false
        }

        val zip = File(cacheDir, ZIP_FILE_NAME)
        try {
            downloadGtfs(feedId, zip)
            val shapes = withContext(Dispatchers.Default) { GtfsRouteShapesParser.parse(zip) }
            if (shapes.isEmpty()) {
                throw Exception("GTFS contained no route shapes")
            }
            writeShapesFile(feedId, shapes)
            cachedShapes = shapes
            cachedFeedId = feedId
            Timber.d("Route shapes: stored ${shapes.size} lines")
            return true
        } finally {
            zip.delete()
        }
    }

    private suspend fun downloadGtfs(feedId: String, target: File) {
        val response = prometApiRepository.downloadGtfs(feedId)
        val body = response.body()
        if (!response.isSuccessful || body == null) {
            throw Exception("downloadGtfs failed with code ${response.code()}")
        }
        body.use {
            it.byteStream().use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
        }
    }

    private fun storedFeedId(): String? {
        cachedFeedId?.let { return it }
        return readFile()?.feedId
    }

    private fun readShapesFile(): Map<String, List<List<GeoPoint>>> {
        val stored = readFile() ?: throw Exception("Route shapes are not available")
        val shapes =
            stored.routes.mapValues { (_, encoded) -> encoded.map { PolylineCodec.decode(it) } }
        cachedShapes = shapes
        cachedFeedId = stored.feedId
        return shapes
    }

    private fun readFile(): RouteShapesFile? {
        val file = shapesFile
        if (!file.exists()) return null
        return try {
            json.decodeFromString(RouteShapesFile.serializer(), file.readText())
        } catch (exp: Exception) {
            // Ostecena datoteka: obrisi je, pa ce se oblici skinuti ponovno
            Timber.w("Route shapes file unreadable: $exp")
            file.delete()
            null
        }
    }

    private fun writeShapesFile(feedId: String, shapes: Map<String, List<List<GeoPoint>>>) {
        val content = RouteShapesFile(
            feedId = feedId,
            routes = shapes.mapValues { (_, paths) -> paths.map { PolylineCodec.encode(it) } }
        )
        // Prvo u privremenu datoteku pa rename, da prekid ne ostavi pola datoteke
        val temp = File(filesDir, "$SHAPES_FILE_NAME.tmp")
        temp.writeText(json.encodeToString(RouteShapesFile.serializer(), content))
        if (!temp.renameTo(shapesFile)) {
            temp.delete()
            throw Exception("Could not save route shapes")
        }
    }

    private companion object {
        const val SHAPES_FILE_NAME = "route_shapes.json"
        const val ZIP_FILE_NAME = "gtfs.zip"
    }
}
