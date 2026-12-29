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

internal data class JunctionContext(
    val targetKm:Double,
    val approach:List<Double>,
    val exitKm:Double?=null
) {
    fun inside(progressKm:Double)=exitKm!=null && progressKm>=targetKm && progressKm<exitKm+.012
}

internal fun sideEntrancePositions(junctions: List<RouteJunction>, startKm: Double, endKm: Double, left: Boolean): List<Double> {
    val positions = mutableListOf<Double>()
    for (junction in junctions.sortedBy { it.atKm }) {
        if (junction.atKm <= startKm + .015 || junction.atKm >= endKm - .015 || !junction.hasSideEntrance(left)) continue
        if (positions.lastOrNull()?.let { abs(junction.atKm - it) < .018 } != true) positions.add(junction.atKm)
    }
    return positions
}
