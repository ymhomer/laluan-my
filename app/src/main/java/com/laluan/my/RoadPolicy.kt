package com.laluan.my

import kotlin.math.*

internal fun turnDistance(km:Double):String {
    if(km<.015)return "Now"
    if(km>=.995)return String.format(java.util.Locale.ROOT,"%.1f km",km)
    val increment=if(km<.1)5 else 10
    return "${(km*1000/increment).roundToInt()*increment} m"
}

internal fun roadShield(raw:String):String? {
    val code=raw.trim().uppercase(java.util.Locale.ROOT).replace(" ","")
    return code.takeIf{it.matches(Regex("(?:FT|[A-Z]{0,2})[0-9]{1,4}(?:-[0-9]{1,2}|[A-Z])?"))}
}

internal data class RoadSpan(val start:Double,val end:Double) {
    operator fun contains(km:Double)=km>=start && km<end
}
internal enum class TollState(val title:String){
    PAID("Possible toll"), AVOIDED("Tolls avoided"), UNKNOWN("Tolls unverified")
}

internal fun preferRoute(costs:List<Pair<Double,TollState>>,preferred:Int,avoid:Boolean):Int {
    if(!avoid)return preferred
    val free=costs.indices.filter{costs[it].second==TollState.AVOIDED}.minByOrNull{costs[it].first}?:return preferred
    val quickest=costs.minOf{it.first}
    return if(costs[preferred].second==TollState.AVOIDED || costs[free].first>quickest+max(600.0,quickest*.5))preferred else free
}

internal fun directionGap(a:Double,b:Double)=abs((a-b+540)%360-180)

internal class RoadLock {
    private var inconsistent=0
    private var lastAt=0L
    fun reset(){inconsistent=0;lastAt=0}
    // A direction conflict needs sustained evidence. GPS cannot identify the deck by altitude alone.
    fun mismatch(at:Long,expected:Double?,actual:Float?,speed:Float?,accuracy:Float):Boolean {
        if(at<=lastAt)return inconsistent>=3
        if(at-lastAt>4500)inconsistent=0
        lastAt=at
        inconsistent=if(expected!=null && actual!=null && speed!=null && speed>5 && accuracy<=18 &&
            directionGap(expected,actual.toDouble())>105)inconsistent+1 else 0
        return inconsistent>=3
    }
}

internal class SpeedAlert {
    private var first=0L
    private var prior=0
    private var last=0L
    fun sample(at:Long,kmh:Double?,limit:Int?):Boolean {
        if(limit==null || kmh==null || kmh<=limit || at-last>3500 || limit!=prior){first=0L}
        last=at
        prior=limit?:0
        if(limit==null || kmh==null || kmh<=limit)return false
        if(first==0L)first=at
        return at-first>=3000
    }
}

internal fun speedValue(tags:Map<String,String>,forward:Boolean):Int? {
    // A conditional or lane-specific limit cannot be resolved from an ordinary GPS fix.
    if(tags.keys.any{it.startsWith("maxspeed:") && it !in setOf("maxspeed:forward","maxspeed:backward","maxspeed:type","maxspeed:source","maxspeed:hgv")})return null
    return (tags[if(forward)"maxspeed:forward" else "maxspeed:backward"]?:tags["maxspeed"])
        ?.removeSuffix("km/h")?.trim()?.toIntOrNull()?.takeIf{it in 5..130}
}

internal enum class Advisory(val title:String){
    SPEED("Check speed"), CAMERA("Speed camera"), RED("Red-light camera"), TOLL("Toll plaza"), PAID("Toll road ahead"),
    LIMIT("Speed limit ahead"), REST("R&R"), WEATHER("Weather warning"),
    GPS("GPS"), NETWORK("Network"), CLOSED("Mapped restriction"), WORKS("Roadworks"), WATER("Water level"),
    FLOOD("Flood forecast"), RAIN("Rain forecast"), PARKING("Parking")
}
internal data class RoadNotice(val type:Advisory,val distance:Double,val detail:String="",val sourceId:String="")
internal fun chooseNotice(busy:Boolean,items:List<RoadNotice>):RoadNotice? =
    if(busy)null else items.filter{it.distance>=0}.minWithOrNull(compareBy<RoadNotice>{it.type.ordinal}.thenBy{it.distance})

internal fun groupedParking(points:List<GeoPoint>,metres:Double):List<List<Int>> {
    val result=mutableListOf<MutableList<Int>>()
    points.forEachIndexed{i,p->
        val close=result.firstOrNull{RouteProgress.distance(p,points[it.first()])*1000<metres}
        if(close==null)result.add(mutableListOf(i)) else close.add(i)
    }
    return result
}

internal fun sameApproach(route:List<Long>,access:List<Long>):Boolean {
    if(access.size<3)return false
    val start=route.indexOf(access[0])
    if(start<0 || route.lastIndexOf(access[0])!=start)return false
    var shared=0
    while(shared<access.size && start+shared<route.size && access[shared]==route[start+shared])shared++
    if(shared<2 || shared>=access.size)return false
    val main=route.toHashSet()
    return access.drop(shared).none{it in main}
}


internal fun mergedSpans(parts:List<RoadSpan>):List<RoadSpan> {
    val spans=mutableListOf<RoadSpan>()
    for(part in parts.sortedBy{it.start}){
        if(part.end<=part.start)continue
        val last=spans.lastOrNull()
        if(last!=null && part.start<=last.end+.00001)spans[spans.lastIndex]=RoadSpan(last.start,max(part.end,last.end))
        else spans.add(part)
    }
    return spans
}

internal fun forwardOption(costs:List<Double>,reverse:List<Boolean>,preferred:Int):Int {
    if(!reverse[preferred])return preferred
    return costs.indices.filter{!reverse[it] && costs[it]<=costs[preferred]+min(120.0,costs[preferred]*.2)}
        .minByOrNull{costs[it]}?:preferred
}

// Reject uncertain evidence independently of the longer off-route rerouting grace period.
internal fun roadEvidence(offsetKm:Double,accuracy:Float,gap:Double?,complex:Boolean)=
    offsetKm in 0.0..(if(complex).010 else .015) &&
        accuracy in 0f..(if(complex)14f else 25f) && (gap==null || gap in 0.0..75.0)

internal fun carToll(tags:Map<String,String>,booth:Boolean):Boolean{
    if(tags.keys.any{(it.startsWith("toll:") || it.startsWith("access:") || it.startsWith("motorcar:")) &&
            (it.endsWith("conditional") || it.endsWith("forward") || it.endsWith("backward"))})return false
    if(tags["disused"]=="yes" || tags["abandoned"]=="yes" || tags["construction"]=="yes")return false
    val access=tags["motorcar"]?:tags["motor_vehicle"]?:tags["vehicle"]?:tags["access"]
    if(access in setOf("no","private"))return false
    val car=tags["toll:motorcar"]?:tags["toll:motor_vehicle"]?:tags["toll:vehicle"]?:tags["toll"]
    return car=="yes" || (booth && car==null && tags.keys.none{it.startsWith("toll:") && tags[it]=="yes"})
}
