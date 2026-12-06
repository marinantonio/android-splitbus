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

package com.am.stbus.domain.usecases.gmaps

import com.am.stbus.data.models.busstop.GeoPoint
import kotlin.math.cos
import kotlin.math.hypot

/**
 * Procjenjuje liniju rute iz stanica.
 *
 * API za svaku stanicu vraca samo koje linije njome prolaze, bez redoslijeda i smjera.
 * Zato:
 * 1. stanice blizu jedna drugoj (obicno par s dvije strane ceste) spojimo u jednu grupu,
 * 2. trazimo najkraci put koji prolazi kroz sredista grupa (nearest neighbour iz svake grupe,
 *    pa 2-opt i premjestanje pojedinih grupa dok se put skracuje),
 * 3. linija onda prolazi kroz svaku stvarnu stanicu grupe, poredane u smjeru voznje.
 *    Bez toga bi linija isla sredinom ceste izmedju para stanica i ne bi ih dodirivala.
 *
 * Za vecinu linija to izgleda kao prava ruta. Linije kojima smjerovi idu razlicitim ulicama
 * mogu imati poneki cik-cak, a linija ide ravno od stanice do stanice, ne po cesti.
 */
object RoutePathBuilder {

    // Stanice s dvije strane ceste su obicno do ~100 m udaljene
    const val MERGE_DISTANCE_METERS = 150.0

    private const val EPSILON = 1e-6

    // Zastita od beskonacne petlje; u praksi put se slozi u par desetaka prolaza
    private const val MAX_IMPROVEMENT_PASSES = 500

    fun build(
        points: List<GeoPoint>,
        mergeDistanceMeters: Double = MERGE_DISTANCE_METERS
    ): List<GeoPoint> {
        val clusters = mergeNearby(points, mergeDistanceMeters)
        val nodes = clusters.map { it.center }
        if (nodes.size < 3) return throughStops(clusters)

        val size = nodes.size
        val distances =
            Array(size) { i -> DoubleArray(size) { j -> distanceMeters(nodes[i], nodes[j]) } }

        val path = (0 until size)
            .map { start -> nearestNeighbourPath(start, distances) }
            .minBy { pathLength(it, distances) }

        var passes = 0
        while (passes < MAX_IMPROVEMENT_PASSES && (twoOpt(path, distances) || moveSingleNode(
                path,
                distances
            ))
        ) {
            passes++
        }

        return throughStops(path.map { clusters[it] })
    }

    /**
     * Put kroz stvarne stanice: unutar svake grupe stanice idu redom u smjeru od prethodne
     * prema sljedecoj grupi, pa linija dodirne svaku stanicu uz tek mali skok preko ceste.
     */
    private fun throughStops(orderedClusters: List<Cluster>): List<GeoPoint> {
        return orderedClusters.flatMapIndexed { index, cluster ->
            if (cluster.members.size == 1) return@flatMapIndexed cluster.members

            val center = cluster.center
            val from = orderedClusters.getOrNull(index - 1)?.center ?: center
            val to = orderedClusters.getOrNull(index + 1)?.center ?: center
            val longitudeScale = cos(Math.toRadians(center.latitude))
            val directionX = (to.longitude - from.longitude) * longitudeScale
            val directionY = to.latitude - from.latitude

            cluster.members.sortedBy { stop ->
                (stop.longitude - center.longitude) * longitudeScale * directionX +
                        (stop.latitude - center.latitude) * directionY
            }
        }
    }

    fun distanceMeters(a: GeoPoint, b: GeoPoint): Double {
        // Dovoljno tocno za udaljenosti unutar zupanije
        val latitudeRadians = Math.toRadians((a.latitude + b.latitude) / 2)
        val dx = (a.longitude - b.longitude) * cos(latitudeRadians)
        val dy = a.latitude - b.latitude
        return hypot(dx, dy) * METERS_PER_DEGREE
    }

    private const val METERS_PER_DEGREE = 111_320.0

    private fun mergeNearby(points: List<GeoPoint>, mergeDistanceMeters: Double): List<Cluster> {
        val clusters = mutableListOf<Cluster>()
        points.forEach { point ->
            val cluster =
                clusters.firstOrNull { distanceMeters(it.center, point) < mergeDistanceMeters }
            if (cluster != null) {
                cluster.add(point)
            } else {
                clusters.add(Cluster(point))
            }
        }
        return clusters
    }

    private class Cluster(first: GeoPoint) {
        private var latitudeSum = first.latitude
        private var longitudeSum = first.longitude
        private var count = 1

        val members = mutableListOf(first)

        var center = first
            private set

        fun add(point: GeoPoint) {
            members.add(point)
            latitudeSum += point.latitude
            longitudeSum += point.longitude
            count++
            center = GeoPoint(latitude = latitudeSum / count, longitude = longitudeSum / count)
        }
    }

    private fun nearestNeighbourPath(start: Int, distances: Array<DoubleArray>): MutableList<Int> {
        val size = distances.size
        val visited = BooleanArray(size)
        val path = ArrayList<Int>(size)
        var current = start
        visited[current] = true
        path.add(current)
        repeat(size - 1) {
            var next = -1
            for (candidate in 0 until size) {
                if (!visited[candidate] &&
                    (next == -1 || distances[current][candidate] < distances[current][next])
                ) {
                    next = candidate
                }
            }
            visited[next] = true
            path.add(next)
            current = next
        }
        return path
    }

    private fun pathLength(path: List<Int>, distances: Array<DoubleArray>): Double {
        var length = 0.0
        for (i in 0 until path.size - 1) {
            length += distances[path[i]][path[i + 1]]
        }
        return length
    }

    /** Okrene dio puta [i..k] ako se put time skrati. Put je otvoren (ne vraca se na pocetak). */
    private fun twoOpt(path: MutableList<Int>, distances: Array<DoubleArray>): Boolean {
        val last = path.size - 1
        for (i in 0 until last) {
            for (k in i + 1..last) {
                if (i == 0 && k == last) continue

                val before = if (i > 0) path[i - 1] else -1
                val after = if (k < last) path[k + 1] else -1

                val oldLength = (if (before >= 0) distances[before][path[i]] else 0.0) +
                        (if (after >= 0) distances[path[k]][after] else 0.0)
                val newLength = (if (before >= 0) distances[before][path[k]] else 0.0) +
                        (if (after >= 0) distances[path[i]][after] else 0.0)

                if (newLength < oldLength - EPSILON) {
                    path.subList(i, k + 1).reverse()
                    return true
                }
            }
        }
        return false
    }

    /** Premjesti jednu tocku na drugo mjesto u putu ako se put time skrati. */
    private fun moveSingleNode(path: MutableList<Int>, distances: Array<DoubleArray>): Boolean {
        val last = path.size - 1
        for (i in 0..last) {
            val node = path[i]
            val previous = if (i > 0) path[i - 1] else -1
            val next = if (i < last) path[i + 1] else -1

            val removalGain = when {
                previous >= 0 && next >= 0 ->
                    distances[previous][node] + distances[node][next] - distances[previous][next]

                previous >= 0 -> distances[previous][node]
                next >= 0 -> distances[node][next]
                else -> 0.0
            }

            val rest = path.toMutableList().apply { removeAt(i) }
            for (j in 0..rest.size) {
                val left = if (j > 0) rest[j - 1] else -1
                val right = if (j < rest.size) rest[j] else -1

                val insertCost = when {
                    left >= 0 && right >= 0 ->
                        distances[left][node] + distances[node][right] - distances[left][right]

                    left >= 0 -> distances[left][node]
                    right >= 0 -> distances[node][right]
                    else -> 0.0
                }

                if (insertCost < removalGain - EPSILON) {
                    rest.add(j, node)
                    path.clear()
                    path.addAll(rest)
                    return true
                }
            }
        }
        return false
    }
}
