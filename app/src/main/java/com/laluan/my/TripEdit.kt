package com.laluan.my

internal fun relativeDirection(bearing:Float,heading:Float?):String {
    if(heading==null)return "Destination"
    val delta=(bearing-heading+540f)%360f-180f
    return when {
        kotlin.math.abs(delta)<=45 -> "Ahead"
        kotlin.math.abs(delta)>=135 -> "Behind"
        delta>0 -> "Right"
        else -> "Left"
    }
}
