package com.laluan.my

import kotlin.math.abs

/** Intersection bearings are directed away from the junction, including the incoming arm. */
internal data class RouteJunction(
    val atKm: Double,
    val bearings: List<Int>,
    val allowed: List<Boolean>,
    val incoming: Int,
    val outgoing: Int
) {
    fun hasSideEntrance(left: Boolean): Boolean {
        if (bearings.size != allowed.size || incoming !in bearings.indices || outgoing !in bearings.indices) return false
        val heading = (bearings[incoming] + 180) % 360
        return bearings.indices.any { index ->
            if (index == incoming || index == outgoing || !allowed[index]) return@any false
            val turn = ((bearings[index] - heading + 540) % 360) - 180
            if (left) turn in -155..-25 else turn in 25..155
        }
    }
}

internal data class JunctionCountdown(
    val targetKm: Double,
    val approach: List<Double>?,
    val fixedExit: Int = 0,
    val exitKm: Double? = null,
    val passingExits: List<Double>? = null
) {
    fun inside(progressKm: Double): Boolean = exitKm?.let { progressKm >= targetKm && progressKm < it + .012 } == true

    fun remaining(progressKm: Double, accuracyMetres: Float): Int? {
        if (!accuracyMetres.isFinite() || accuracyMetres > 20 || accuracyMetres < 0) return null
        val margin = (accuracyMetres / 1000.0).coerceIn(.008, .020)
        if (fixedExit > 0) {
            if (exitKm != null && progressKm >= exitKm + .012) return null
            return if (inside(progressKm)) passingExits?.let { exits -> 1 + exits.count { it + margin >= progressKm } }
            else if(progressKm <= targetKm) approach?.let { fixedExit + it.count { position -> position + margin >= progressKm } }
            else null
        }
        if (progressKm > targetKm + .012) return null
        return approach?.let { 1 + it.count { position -> position + margin >= progressKm } }
    }
}

internal fun sideEntrancePositions(junctions: List<RouteJunction>, startKm: Double, endKm: Double, left: Boolean): List<Double> {
    val positions = mutableListOf<Double>()
    for (junction in junctions.sortedBy { it.atKm }) {
        if (junction.atKm <= startKm + .015 || junction.atKm >= endKm - .015 || !junction.hasSideEntrance(left)) continue
        if (positions.lastOrNull()?.let { abs(junction.atKm - it) < .018 } != true) positions.add(junction.atKm)
    }
    return positions
}
