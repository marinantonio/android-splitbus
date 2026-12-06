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

package com.am.stbus.data.services.gtfs

import com.am.stbus.data.models.busstop.GeoPoint
import java.io.BufferedReader
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile
import kotlin.math.cos
import kotlin.math.hypot

/**
 * Iz Prometovog GTFS paketa (zip) izvlaci oblike ruta po liniji.
 *
 * Cita samo routes.txt (id -> naziv linije), trips.txt (koliko voznji koristi koji oblik)
 * i shapes.txt (tocke oblika). Vozni redovi (stop_times.txt, ~8 MB) se preskacu.
 *
 * Linija ima vise oblika (smjerovi, varijante). Zadrzavamo one koje vozi barem
 * [MIN_TRIP_SHARE] voznji najcesceg oblika, da rijetke varijante (npr. odlazak
 * u garazu) ne crtaju cudne krakove. Oblici se pojednostave na [SIMPLIFY_TOLERANCE_METERS].
 */
object GtfsRouteShapesParser {

    const val MIN_TRIP_SHARE = 0.1
    const val SIMPLIFY_TOLERANCE_METERS = 3.0

    private const val METERS_PER_DEGREE = 111_320.0

    /** Naziv linije (velikim slovima, npr. "3A") -> oblici rute. */
    fun parse(zip: File): Map<String, List<List<GeoPoint>>> {
        ZipFile(zip).use { zipFile ->
            return parse { name ->
                zipFile.getEntry(name)?.let { zipFile.getInputStream(it) }
            }
        }
    }

    fun parse(openFile: (String) -> InputStream?): Map<String, List<List<GeoPoint>>> {
        val routeNames = HashMap<String, String>()
        readCsv(openFile, "routes.txt") { row ->
            val name = row["route_short_name"]?.trim()?.uppercase()
            val id = row["route_id"]
            if (!id.isNullOrEmpty() && !name.isNullOrEmpty()) routeNames[id] = name
        }

        // Linija -> (oblik -> broj voznji)
        val tripsPerShape = HashMap<String, HashMap<String, Int>>()
        readCsv(openFile, "trips.txt") { row ->
            val routeName = routeNames[row["route_id"]] ?: return@readCsv
            val shapeId = row["shape_id"]?.takeIf { it.isNotEmpty() } ?: return@readCsv
            val counts = tripsPerShape.getOrPut(routeName) { HashMap() }
            counts[shapeId] = (counts[shapeId] ?: 0) + 1
        }

        val selectedShapes = HashMap<String, MutableList<String>>() // oblik -> linije
        tripsPerShape.forEach { (routeName, counts) ->
            val maxTrips = counts.values.max()
            counts.filter { it.value >= maxTrips * MIN_TRIP_SHARE }
                .keys
                .sorted()
                .forEach { shapeId ->
                    selectedShapes.getOrPut(shapeId) { mutableListOf() }.add(routeName)
                }
        }

        // Oblik -> (redni broj, tocka)
        val shapePoints = HashMap<String, MutableList<Pair<Int, GeoPoint>>>()
        readCsv(openFile, "shapes.txt") { row ->
            val shapeId = row["shape_id"] ?: return@readCsv
            if (shapeId !in selectedShapes) return@readCsv
            val sequence = row["shape_pt_sequence"]?.toIntOrNull() ?: return@readCsv
            val latitude = row["shape_pt_lat"]?.toDoubleOrNull() ?: return@readCsv
            val longitude = row["shape_pt_lon"]?.toDoubleOrNull() ?: return@readCsv
            shapePoints.getOrPut(shapeId) { mutableListOf() }
                .add(sequence to GeoPoint(latitude = latitude, longitude = longitude))
        }

        val result = HashMap<String, MutableList<List<GeoPoint>>>()
        selectedShapes.keys.sorted().forEach { shapeId ->
            val points = shapePoints[shapeId]
                ?.sortedBy { it.first }
                ?.map { it.second }
                ?.takeIf { it.size >= 2 }
                ?: return@forEach
            val simplified = simplify(points, SIMPLIFY_TOLERANCE_METERS)
            selectedShapes.getValue(shapeId).forEach { routeName ->
                result.getOrPut(routeName) { mutableListOf() }.add(simplified)
            }
        }
        return result
    }

    /** Douglas-Peucker: izbaci tocke koje su manje od [toleranceMeters] od ravne linije. */
    fun simplify(points: List<GeoPoint>, toleranceMeters: Double): List<GeoPoint> {
        if (points.size < 3) return points
        val keep = BooleanArray(points.size)
        keep[0] = true
        keep[points.lastIndex] = true
        val stack = ArrayDeque<Pair<Int, Int>>()
        stack.addLast(0 to points.lastIndex)
        while (stack.isNotEmpty()) {
            val (start, end) = stack.removeLast()
            var maxDistance = 0.0
            var maxIndex = -1
            for (i in start + 1 until end) {
                val distance = distanceToSegmentMeters(points[i], points[start], points[end])
                if (distance > maxDistance) {
                    maxDistance = distance
                    maxIndex = i
                }
            }
            if (maxIndex != -1 && maxDistance > toleranceMeters) {
                keep[maxIndex] = true
                stack.addLast(start to maxIndex)
                stack.addLast(maxIndex to end)
            }
        }
        return points.filterIndexed { index, _ -> keep[index] }
    }

    private fun distanceToSegmentMeters(point: GeoPoint, start: GeoPoint, end: GeoPoint): Double {
        val scale = cos(Math.toRadians(start.latitude))
        val ax = start.longitude * scale
        val ay = start.latitude
        val dx = end.longitude * scale - ax
        val dy = end.latitude - ay
        val px = point.longitude * scale - ax
        val py = point.latitude - ay
        val lengthSquared = dx * dx + dy * dy
        val t = if (lengthSquared == 0.0) 0.0 else ((px * dx + py * dy) / lengthSquared).coerceIn(
            0.0,
            1.0
        )
        return hypot(px - t * dx, py - t * dy) * METERS_PER_DEGREE
    }

    private inline fun readCsv(
        openFile: (String) -> InputStream?,
        name: String,
        onRow: (Map<String, String>) -> Unit
    ) {
        val stream = openFile(name) ?: throw IllegalStateException("GTFS is missing $name")
        stream.bufferedReader(Charsets.UTF_8).use { reader ->
            val header = reader.readCsvLine()
                ?.map { it.removePrefix("\uFEFF").trim() }
                ?: return
            val row = HashMap<String, String>(header.size * 2)
            while (true) {
                val values = reader.readCsvLine() ?: break
                if (values.size == 1 && values[0].isEmpty()) continue
                row.clear()
                header.forEachIndexed { index, column ->
                    row[column] = values.getOrElse(index) { "" }
                }
                onRow(row)
            }
        }
    }

    // Jedan CSV redak; polja mogu biti u navodnicima (s zarezima i "" unutra)
    private fun BufferedReader.readCsvLine(): List<String>? {
        val line = readLine() ?: return null
        if ('"' !in line) return line.split(',')

        val values = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var text = line
        var index = 0
        while (true) {
            if (index >= text.length) {
                if (inQuotes) {
                    // Navodnici preko vise redaka
                    val next = readLine() ?: break
                    current.append('\n')
                    text = next
                    index = 0
                    continue
                }
                break
            }
            val char = text[index]
            when {
                inQuotes && char == '"' && index + 1 < text.length && text[index + 1] == '"' -> {
                    current.append('"')
                    index++
                }

                char == '"' -> inQuotes = !inQuotes
                char == ',' && !inQuotes -> {
                    values.add(current.toString())
                    current.clear()
                }

                else -> current.append(char)
            }
            index++
        }
        values.add(current.toString())
        return values
    }
}
