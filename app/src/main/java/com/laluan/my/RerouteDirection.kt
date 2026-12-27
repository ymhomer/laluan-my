package com.laluan.my

import kotlin.math.roundToInt

/** Limit only the departure segment. Stops and destination remain unrestricted. */
internal fun rerouteDirection(
    bearing: Float?, speed: Float?, accuracy: Float, ageNanos: Long,
    bearingAccuracy: Float?, stopCount: Int
): String {
    if (bearing == null || bearing !in 0f..360f || speed == null || !speed.isFinite() || speed < 3f ||
        accuracy !in 0f..25f || ageNanos !in 0L..5_000_000_000L ||
        (bearingAccuracy != null && bearingAccuracy !in 0f..35f)) return ""
    val heading = bearing.roundToInt() % 360
    return "&bearings=$heading,45" + ";".repeat(stopCount + 1)
}
