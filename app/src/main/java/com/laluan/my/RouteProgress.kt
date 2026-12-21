package com.laluan.my

import kotlin.math.*

internal data class GeoPoint(val lat: Double, val lon: Double)

/** Project a fix onto the portion of the route reachable since the previous fix. */
internal class RouteProgress(private val points: List<GeoPoint>) {
    data class Projection(val point: GeoPoint, val distanceKm: Double, val progressKm: Double)
    private val cumulative = DoubleArray(points.size)
    init {
        require(points.size >= 2)
        for (i in 1 until points.size) {
            cumulative[i] = cumulative[i - 1] + distance(points[i - 1], points[i])
        }
    }
    val lengthKm: Double get() = cumulative.last()

    fun project(point: GeoPoint, fromKm: Double, toKm: Double): Projection? {
        val lower = fromKm.coerceIn(0.0, lengthKm)
        val upper = toKm.coerceIn(lower, lengthKm)
        val cosLat = cos(Math.toRadians(point.lat))
        val scale = 111.195
        var best: Projection? = null
        for (i in 0 until points.lastIndex) {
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

    fun remainingPath(progressKm: Double): List<GeoPoint> {
        val position = progressKm.coerceIn(0.0,lengthKm)
        val index = cumulative.binarySearch(position).let {
            if(it>=0) it.coerceAtMost(points.lastIndex-1) else (-it-2).coerceAtLeast(0)
        }
        val start = points[index]
        val end = points[index+1]
        val segment = cumulative[index+1]-cumulative[index]
        val fraction = if(segment>0) ((position-cumulative[index])/segment).coerceIn(0.0,1.0) else 0.0
        val current = GeoPoint(start.lat+(end.lat-start.lat)*fraction,start.lon+(end.lon-start.lon)*fraction)
        return listOf(current)+points.subList(index+1,points.size)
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
