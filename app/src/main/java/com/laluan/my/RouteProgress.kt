package com.laluan.my

import kotlin.math.*

internal data class GeoPoint(val lat: Double, val lon: Double) {
    val valid get() = lat in -85.051129..85.051129 && lon in -180.0..180.0
}

/** Project a fix onto the portion of the route reachable since the previous fix. */
internal class RouteProgress(private val points: List<GeoPoint>) {
    data class Projection(val point: GeoPoint, val distanceKm: Double, val progressKm: Double)
    private val cumulative = DoubleArray(points.size)
    init {
        require(points.size >= 2 && points.all { it.valid })
        for (i in 1 until points.size) {
            cumulative[i] = cumulative[i - 1] + distance(points[i - 1], points[i])
        }
    }
    val lengthKm: Double get() = cumulative.last()

    fun project(point: GeoPoint, fromKm: Double, toKm: Double): Projection? {
        if (!point.valid || !fromKm.isFinite() || !toKm.isFinite()) return null
        if(lengthKm == 0.0)return Projection(points.first(), distance(point,points.first()), 0.0)
        val lower = fromKm.coerceIn(0.0, lengthKm)
        val upper = toKm.coerceIn(lower, lengthKm)
        val cosLat = cos(Math.toRadians(point.lat))
        val scale = 111.195
        var best: Projection? = null
        // Start one segment before the insertion point so an exact boundary still matches.
        val found = cumulative.binarySearch(lower)
        val first = if (found >= 0) found else -found - 1
        for (i in (first - 1).coerceAtLeast(0) until points.lastIndex) {
            if (cumulative[i] > upper) break
            val start = cumulative[i]
            val end = cumulative[i + 1]
            if (end < lower || start > upper || end <= start) continue
            val a = points[i]
            val b = points[i + 1]
            val ax = (a.lon - point.lon) * scale * cosLat
            val ay = (a.lat - point.lat) * scale
            val dx = (b.lon - a.lon) * scale * cosLat
            val dy = (b.lat - a.lat) * scale
            val square = dx * dx + dy * dy
            if (square == 0.0) continue
            val fraction = (-(ax * dx + ay * dy) / square).coerceIn(
                ((lower - start) / (end - start)).coerceIn(0.0, 1.0),
                ((upper - start) / (end - start)).coerceIn(0.0, 1.0)
            )
            val candidate = Projection(
                GeoPoint(a.lat + fraction * (b.lat - a.lat), a.lon + fraction * (b.lon - a.lon)),
                hypot(ax + fraction * dx, ay + fraction * dy),
                start + fraction * (end - start)
            )
            if (best == null || candidate.distanceKm < best.distanceKm) best = candidate
        }
        return best
    }

    fun upcomingSignals(signals:List<GeoPoint>,progressKm:Double):List<Pair<GeoPoint,Double>> =
        signals.mapNotNull { point ->
            val match=project(point,progressKm-.2,progressKm+2.5)
            if(match!=null && match.distanceKm<=.022 && match.progressKm>progressKm+.010)
                point to (match.progressKm-progressKm)
            else null
        }.sortedBy{it.second}

    /** Clip the final segment too, including long sparse motorway segments. */
    fun highlight(from:Double,to:Double):List<GeoPoint> {
        if(to<=from || from>=lengthKm)return emptyList()
        val section=remainingPath(from.coerceAtLeast(0.0),to-from.coerceAtLeast(0.0))
        if(to>=lengthKm || section.size<2)return section
        val end=remainingPath(to,0.0).first()
        return section.dropLast(1)+end
    }

    fun remainingPath(progressKm: Double, horizonKm: Double = Double.POSITIVE_INFINITY): List<GeoPoint> {
        val position = progressKm.coerceIn(0.0,lengthKm)
        val index = cumulative.binarySearch(position).let {
            if(it>=0) it.coerceAtMost(points.lastIndex-1) else (-it-2).coerceAtLeast(0)
        }
        val start = points[index]
        val end = points[index+1]
        val segment = cumulative[index+1]-cumulative[index]
        val fraction = if(segment>0) ((position-cumulative[index])/segment).coerceIn(0.0,1.0) else 0.0
        val current = GeoPoint(start.lat+(end.lat-start.lat)*fraction,start.lon+(end.lon-start.lon)*fraction)
        val limit = position + horizonKm
        val last = if (limit >= lengthKm) points.lastIndex else {
            val at = cumulative.binarySearch(limit)
            (if (at >= 0) at else -at - 1).coerceIn(index + 1, points.lastIndex)
        }
        return buildList(last - index + 1) {
            add(current)
            addAll(points.subList(index + 1, last + 1))
        }
    }

    companion object {
        fun distance(a: GeoPoint, b: GeoPoint): Double {
            val dLat = Math.toRadians(b.lat - a.lat)
            val dLon = Math.toRadians(b.lon - a.lon)
            val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a.lat)) *
                cos(Math.toRadians(b.lat)) * sin(dLon / 2).pow(2)
            return 6371 * 2 * asin(sqrt(h.coerceIn(0.0, 1.0)))
        }

        fun remainingSeconds(progressKm: Double, steps: List<TravelStep>): Double =
            steps.sumOf { step ->
                if (step.distanceKm <= 0) 0.0
                else step.seconds * ((step.endKm - progressKm) / step.distanceKm).coerceIn(0.0, 1.0)
            }
    }
}

internal data class TravelStep(val endKm: Double, val distanceKm: Double, val seconds: Double)

/** Hold a single implausible jump until a distinct nearby reading confirms relocation. */
internal class FixContinuity {
    private data class Fix(val point: GeoPoint, val ms: Long, val accuracy: Float)
    private var last: Fix? = null
    private var pending: Fix? = null

    fun accept(point: GeoPoint, ms: Long, accuracy: Float): Boolean {
        if (!point.valid || ms <= 0L || accuracy !in 0f..40f) return false
        val previous = last
        if (ms <= maxOf(previous?.ms ?: 0L, pending?.ms ?: 0L)) return false
        fun reachable(from: Fix): Boolean {
            val elapsed = ms - from.ms
            val tolerance = (accuracy + from.accuracy) / 1000.0 + .025
            return elapsed > 15_000L || RouteProgress.distance(from.point, point) <= (elapsed / 1000.0) * .065 + tolerance
        }
        val candidate = Fix(point, ms, accuracy)
        if (previous != null && !reachable(previous) && pending?.let(::reachable) != true) {
            pending = candidate
            return false
        }
        pending = null
        last = candidate
        return true
    }
}
