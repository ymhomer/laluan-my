package com.laluan.my

internal fun closeEnough(usual:Double,fastest:Double):Boolean =
    usual-fastest <= 180.0 && usual <= fastest*1.15

/** Match actual tracks to current alternatives, preserving direction and order. */
internal fun usualRoute(records:List<TripSummary>,key:String,origin:GeoPoint,paths:List<List<GeoPoint>>):Int {
    val recent=records.asSequence().filter { trip ->
        trip.arrived && trip.savedKey==key && trip.stops.isEmpty() &&
            trip.segments.firstOrNull()?.firstOrNull()?.let{RouteProgress.distance(origin,it)<=.5}==true
    }.take(5).toList()
    if(recent.size<3)return -1
    val routes=paths.map(::RouteProgress)
    val votes=IntArray(paths.size)
    for(trip in recent){
        val points=trip.segments.flatten()
        if(points.size<3)continue
        val samples=List(minOf(64,points.size)){i->points[i*points.lastIndex/(minOf(64,points.size)-1)]}
        val scores=routes.map { route ->
            var progress=0.0
            var error=0.0
            for(point in samples){
                val match=route.project(point,progress-.03,route.lengthKm)?:continue
                progress=maxOf(progress,match.progressKm)
                error+=match.distanceKm.coerceAtMost(.5)
            }
            error/samples.size
        }
        val best=scores.indices.minByOrNull{scores[it]}?:continue
        if(scores[best]<.08 && scores.indices.none{it!=best && scores[it]-scores[best]<.008})votes[best]++
    }
    return votes.indexOfFirst{it>=3}
}
