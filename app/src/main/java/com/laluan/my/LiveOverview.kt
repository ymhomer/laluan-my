package com.laluan.my

import java.time.LocalDateTime

internal data class DistrictForecast(val section:String,val district:String,val whenAt:LocalDateTime,
                                     val prediction:Prediction?,val warning:WeatherItem?,val flood:FloodBulletin?,
                                     val otherWarnings:List<WeatherItem> = emptyList())
internal data class LocalConditions(val zones:List<DistrictForecast> = emptyList(),
                                    val water:List<Pair<Station,Double>> = emptyList())

private val excluded=Regex("""(?i)\b(except|excluding|withdrawn|cancelled|canceled|no longer|kecuali|ditamatkan)\b""")
private fun WeatherItem.covers(station:Station):Boolean{
    val text=landText?:return false
    if(excluded.containsMatchIn(text))return false
    val area=station.district
    val state=station.state
    return text.split('•').any{part->
        val segment=part.substringBefore(" until ").substringBefore(" within the period").trim()
        val scope=segment.substringBefore('(').substringBefore(':')
        val stateMatches=state.isBlank() || mentionsArea(scope,state) ||
            (state=="PULAU PINANG" && mentionsArea(scope,"Penang")) ||
            (state=="NEGERI SEMBILAN" && mentionsArea(scope,"N. Sembilan"))
        val district=mentionsArea(segment,area) && !(area.equals("Klang",true) &&
            !mentionsArea(segment.replace(Regex("(?i)Hulu Klang"),""),area))
        stateMatches && (district || (state.isNotBlank() && '(' !in segment && ':' !in segment &&
            (segment.equals(state,true) || segment.endsWith(" of "+state,true))))
    }
}
private fun FloodBulletin.covers(station:Station):Boolean{
    if(!mentionsArea(area,station.district) || excluded.containsMatchIn(area))return false
    if(state.isBlank() || station.state.isBlank())return true
    val codes=mapOf("SEL" to "SELANGOR","JHR" to "JOHOR","PHG" to "PAHANG","PRK" to "PERAK",
        "KDH" to "KEDAH","NSN" to "NEGERI SEMBILAN","PNG" to "PULAU PINANG","SBH" to "SABAH",
        "SWK" to "SARAWAK","TRG" to "TERENGGANU","KTN" to "KELANTAN","MLK" to "MELAKA","PLS" to "PERLIS")
    return (codes[state.uppercase()]?:state).equals(station.state,true)
}

// Location stays on the device. The nearest unambiguous monitoring district is a forecast proxy.
internal fun localConditions(samples:List<Triple<String,GeoPoint,LocalDateTime>>,now:LocalDateTime,
                             stations:List<Station>,forecasts:List<Prediction>,warnings:List<WeatherItem>,
                             floods:List<FloodBulletin>,showWater:Boolean):LocalConditions{
    val zones=samples.mapNotNull{(label,point,time)->
        val station=nearStation(point,stations)?:return@mapNotNull null
        val area=station.district
        val day=forecasts.singleOrNull{it.date==time.toLocalDate() && it.district.equals(area,true)}
        val matches=warnings.filter{it.from<=time && time<it.until && (it.issued==null || it.issued<=now) && it.covers(station)}
            .sortedByDescending{it.issued}.distinctBy{it.title}
        val flood=floods.firstOrNull{it.start<=time && time<it.end && it.covers(station)}
        DistrictForecast(label,area,time,day,matches.firstOrNull(),flood,matches.drop(1))
    }
    val here=samples.firstOrNull{it.first=="Current location"}?.second
    val water=if(!showWater || here==null)emptyList() else stations.asSequence()
        .filter{it.level in setOf("Alert","Warning","Danger") && it.current(now)}
        .map{it to RouteProgress.distance(here,it.point)}.filter{it.second<=5.0}
        .sortedWith(compareBy<Pair<Station,Double>>{when(it.first.level){"Danger"->0;"Warning"->1;else->2}}.thenBy{it.second})
        .distinctBy{it.first.name.lowercase() to it.first.district.lowercase()}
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

// The midpoint by distance can fall well before or after half the trip duration.
internal fun midpointSeconds(duration:Double,progressFraction:Double,km:Double,steps:List<TravelStep>):Long{
    if(steps.isEmpty() || km<=0.0)return (duration/2).toLong()
    val at=km*(1+progressFraction.coerceIn(0.0,1.0))/2
    return (duration-RouteProgress.remainingSeconds(at,steps)).coerceIn(0.0,duration).toLong()
}
