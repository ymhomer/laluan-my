package com.laluan.my

internal enum class PlaceAction { CHOOSE, NEXT, LAST, REPLACE, EDIT }
internal enum class GuidanceMode(val label:String) {
    FULL("Full guidance"), ALERTS("Alerts only"), SILENT("Silent");
    fun toggle(last:GuidanceMode) = if(this != SILENT) SILENT else last.takeUnless { it == SILENT } ?: FULL

    companion object {
        fun restore(value:String?, enabled:Boolean, media:String):GuidanceMode =
            entries.find { it.name == value } ?: if (!enabled || media=="Mute guidance") SILENT else FULL
    }
}

internal enum class Scope(val label:String) {
    ROUTE("Along route"), HERE("Near me"), DESTINATION("Near destination")
}

internal enum class Cue(val title:String, val enabled:Boolean=true) {
    START("Start navigation"), TURN("Upcoming turns",false), DEVIATION("Off route"),
    ROUTED("Route ready"), LOST("GPS unavailable"), FOUND("GPS recovered"),
    STOP("Arrived at stop"), ARRIVAL("Arrived"), FUEL("Fuel",false), SPEED("Check speed"), END("End navigation")
}

internal class CueGate {
    private val last=mutableMapOf<Cue,Long>()
    private var lastAny = -2000L
    fun allow(cue:Cue, time:Long):Boolean {
        if(time-lastAny<1200 && cue !in setOf(Cue.END,Cue.ARRIVAL,Cue.STOP)) return false
        val interval = when(cue) {
            Cue.FUEL -> 60000
            Cue.LOST,Cue.FOUND,Cue.DEVIATION -> 20000
            Cue.TURN -> 5000
            else -> 2000
        }
        if(last[cue]?.let { time-it < interval } == true) return false
        last[cue]=time
        lastAny=time
        return true
    }
}

internal fun <T> List<T>.moved(from:Int,to:Int):List<T> {
    if (from !in indices || to !in indices || from==to) return this
    return toMutableList().apply { add(to,removeAt(from)) }
}

internal fun <T> List<T>.withStop(stop:T,action:PlaceAction,index:Int=-1):List<T> = when(action) {
    PlaceAction.LAST -> this+stop
    PlaceAction.EDIT -> mapIndexed { i, old -> if(i==index) stop else old }
    else -> listOf(stop)+this
}

internal fun facilityTags(type:String) = when(type) {
    "Fuel" -> listOf("fuel")
    "EV charging" -> listOf("charging_station")
    "Food" -> listOf("restaurant","fast_food")
    "Parking" -> listOf("parking")
    "ATM" -> listOf("atm")
    "Pharmacy" -> listOf("pharmacy")
    "R&R" -> listOf("services","rest_area")
    else -> error("Unsupported category")
}


// A review is only valid while the driver and the itinerary are still near the calculation origin.
internal fun validTripEdit(token:Int,live:Int,generation:Long,liveGeneration:Long,age:Long,km:Double?) =
    token==live && generation==liveGeneration && age in 0..120000L &&
        km!=null && km.isFinite() && km>=0 && km<.25

// The final item is always the destination. Completed stops live in the trip trace.
internal data class Itinerary<T>(val stops:List<T>, val destination:T) {
    val visits get() = stops + destination
    fun appendDestination(next:T) = Itinerary(visits, next)
    fun replaceDestination(next:T) = Itinerary(stops, next)
    fun insertNext(next:T) = Itinerary(listOf(next)+stops, destination)
    companion object {
        fun <T> from(visits:List<T>):Itinerary<T>{
            require(visits.size in 1..6)
            return Itinerary(visits.dropLast(1),visits.last())
        }
    }
}
