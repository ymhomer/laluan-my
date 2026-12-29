package com.laluan.my

import kotlin.math.roundToInt

internal data class FuelAccess(val km:Double, val side:String?, val exit:Boolean)
internal data class FuelHint(val name:String, val access:FuelAccess, val detour:Int, val distance:String)

internal fun fuelDistance(km:Double, uncertain:Boolean=false):String {
    val value = if (km >= 1) String.format(java.util.Locale.US,"%.1f km",km)
        else "${(km*100).roundToInt()*10} m"
    return if(uncertain) "~$value" else value
}

internal fun stationBrand(name:String):String? {
    val words=name.lowercase(java.util.Locale.ROOT).split(Regex("[^a-z]+"))
    return listOf("petronas","shell","petron","caltex").firstOrNull{it in words}
}

/** Follow the routed approach until it leaves the current road. Reject reverse approaches. */
internal fun fuelAccess(route:RouteProgress, progress:Double, approach:List<GeoPoint>, station:GeoPoint,
                        exit:Boolean):FuelAccess? {
    if(approach.size<2 || RouteProgress.distance(approach.last(),station)>.035)return null
    val leg=RouteProgress(approach)
    val projected=route.project(station,progress-.10,progress+15)?:return null
    if(projected.progressKm<=progress || projected.distanceKm>.25)return null
    var last=progress
    var side:String?=null
    var diverged=false
    val steps=(leg.lengthKm/.012).roundToInt().coerceIn(1,1500)
    for(i in 0..steps){
        val sample=leg.remainingPath(leg.lengthKm*i/steps,0.0).first()
        val match=route.project(sample,last-.08,last+.15)?:return null
        if(match.progressKm<last-.022)return null
        if(match.distanceKm>.023){
            if(i==0 || projected.progressKm-last>.35)return null
            diverged=true
            val road=route.remainingPath((last-.08).coerceAtLeast(0.0),0.0)
            val before=road.first()
            val after=route.remainingPath(last+.035,0.0).first()
            side=destinationSide(listOf(before,after),sample)
            // Refine the action point to the last shared vertex, not the station centroid.
            val split=approach.asSequence().mapNotNull{route.project(it,last-.19,last+.015)}
                .filter{it.distanceKm<.004 && it.progressKm<=last+.012}.maxByOrNull{it.progressKm}
            if(split==null || last-split.progressKm>.18)return null
            last=split.progressKm
            break
        }
        last=maxOf(last,match.progressKm)
    }
    if(!diverged || side==null || leg.lengthKm-(last-progress)>(if(exit)1.5 else .45))return null
    if(last<=progress || last>progress+15)return null
    return FuelAccess(last,side,exit)
}
