package com.laluan.my

import java.time.LocalDateTime

internal data class DistrictForecast(val section:String,val district:String,val whenAt:LocalDateTime,
                                     val prediction:Prediction?,val warning:WeatherItem?,val flood:FloodBulletin?)
internal data class LocalConditions(val zones:List<DistrictForecast> = emptyList(),
                                    val water:List<Pair<Station,Double>> = emptyList())

// Location stays on the device. The nearest unambiguous monitoring district is a forecast proxy.
internal fun localConditions(samples:List<Triple<String,GeoPoint,LocalDateTime>>,now:LocalDateTime,
                             stations:List<Station>,forecasts:List<Prediction>,warnings:List<WeatherItem>,
                             floods:List<FloodBulletin>,showWater:Boolean):LocalConditions{
    val zones=samples.mapNotNull{(label,point,time)->
        val area=nearDistrict(point,stations)?:return@mapNotNull null
        val day=forecasts.firstOrNull{it.date==time.toLocalDate() && it.district.equals(area,true)}
        val warning=warnings.firstOrNull{it.from<=time && time<it.until && mentionsArea(it.text,area)}
        val flood=floods.firstOrNull{it.start<=time && time<it.end && mentionsArea(it.area,area)}
        DistrictForecast(label,area,time,day,warning,flood)
    }
    val here=samples.firstOrNull{it.first=="Current location"}?.second
    val water=if(!showWater || here==null)emptyList() else stations.asSequence()
        .filter{it.level in setOf("Alert","Warning","Danger") && it.current(now)}
        .map{it to RouteProgress.distance(here,it.point)}.filter{it.second<=5.0}
        .sortedWith(compareBy<Pair<Station,Double>>{when(it.first.level){"Danger"->0;"Warning"->1;else->2}}.thenBy{it.second})
        .toList()
    return LocalConditions(zones,water)
}

internal fun priority(type:Advisory)=when(type){
    Advisory.GPS,Advisory.NETWORK->0
    Advisory.CLOSED,Advisory.FLOOD->1
    Advisory.SPEED,Advisory.RED,Advisory.CAMERA->2
    Advisory.WATER,Advisory.WEATHER->3
    Advisory.LIMIT,Advisory.TOLL,Advisory.PAID->4
    Advisory.WORKS,Advisory.REST,Advisory.PARKING,Advisory.RAIN->5
}
internal fun orderedAlerts(notices:List<RoadNotice>):List<RoadNotice> =
    notices.filter{it.distance.isFinite() && it.distance>=0}
        .sortedWith(compareBy<RoadNotice>{priority(it.type)}.thenBy{it.distance})
        .distinctBy{if(it.type==Advisory.PAID)Advisory.TOLL else it.type}
internal fun tilesFor(available:Int,notices:List<RoadNotice>):Pair<List<RoadNotice>,Int>{
    val capacity=available.coerceIn(1,4)
    val count=if(notices.size>capacity)capacity-1 else minOf(3,capacity)
    val selected=notices.take(count)
    return selected to (notices.size-selected.size)
}
