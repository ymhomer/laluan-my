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

internal fun duplicateVisit(points:List<GeoPoint>):Boolean =
    points.indices.any { i -> (0 until i).any { j -> RouteProgress.distance(points[i],points[j]) < .010 } }

private val linkPattern=Regex("""(?i)(?:[a-z][a-z0-9+.-]*://|\bwww\.|\bmaps\.app\.goo\.gl/|\bgeo:)""")
internal fun containsLink(query:String)=linkPattern.containsMatchIn(query)
