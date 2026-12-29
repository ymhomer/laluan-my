package com.laluan.my

import java.time.LocalDateTime

/** Only READY and WAIT_AFTER_START may advance an automatic countdown. */
internal enum class Departure(val label:String) {
    OFF("Auto-start is off"),
    SETUP("Set Home and Work in Saved places."),
    OUTSIDE("Outside commute hours"),
    SKIPPED("Skip today"),
    USED("Commute already handled"),
    LATER("Remind me later"),
    BUSY("Another trip is pending"),
    PERMISSION("Allow precise location"),
    WAIT("Waiting for a fresh location"),
    ARRIVED("You are near your destination"),
    FAR("Outside the departure area"),
    CONFIRM("Confirm departure"),
    PREVIEW("Preview only"),
    WAIT_AFTER_START("Start and wait for GPS"),
    READY("Ready to depart");

    val countdown get() = this==READY || this==WAIT_AFTER_START
    val preview get() = countdown || this==PREVIEW
}

internal fun departure(
    trip:Commute?, home:GeoPoint?, work:GeoPoint?, fix:GeoPoint?, accuracy:Float,
    age:Long, nearOnly:Boolean, skipped:Boolean, used:String?, deferred:Boolean=false
):Departure {
    if(home?.valid!=true || work?.valid!=true)return Departure.SETUP
    if(skipped)return Departure.SKIPPED
    if(trip==null)return Departure.OUTSIDE
    if(trip.slot==used)return Departure.USED
    if(deferred)return Departure.LATER
    if(fix?.valid!=true || age !in 0..15_000L || accuracy !in 0f..1000f)return Departure.WAIT
    val to=RouteProgress.distance(fix,if(trip.work)work else home)*1000
    if(to<300)return Departure.ARRIVED
    val from=RouteProgress.distance(fix,if(trip.work)home else work)*1000
    if(nearOnly && from>1500+accuracy)return Departure.FAR
    // Uncertainty overlapping either boundary requires an explicit choice.
    if((nearOnly && from>1500) || to<300+accuracy || accuracy>500)return Departure.CONFIRM
    if(accuracy>150)return Departure.PREVIEW
    if(accuracy>50)return Departure.WAIT_AFTER_START
    return Departure.READY
}

/** Use monotonic time. A lost fix, pause or a different slot requires a full new countdown. */
internal class DepartureTimer {
    private var slot:String?=null
    private var since=0L
    fun remaining(key:String?,now:Long):Int? {
        if(slot!=key){slot=key;since=now}
        if(key==null)return null
        return 5-((now-since).coerceIn(0,5000)/1000).toInt()
    }
}

// Median of recent, completed trips to the same saved destination. Never changes the schedule.
internal fun typicalDeparture(schedule:Schedule,work:Boolean,dates:List<LocalDateTime>):Int? {
    val centre=if(work)schedule.morning else schedule.evening
    val samples=dates.sortedDescending().filter {
        schedule.days and (1 shl it.dayOfWeek.ordinal)!=0
    }.map { ((it.hour*60+it.minute-centre+2160)%1440)-720 }
        .filter { it in -120..120 }.take(12).sorted()
    if(samples.size<3)return null
    return (centre+1440+(samples[(samples.size-1)/2]+samples[samples.size/2])/2)%1440
}

// The route stays visible when stopped. Do not repeatedly speak or reroute while walking to a car.
internal class DepartureMotion {
    private var armed=false
    private var first:GeoPoint?=null
    fun reset(enabled:Boolean){armed=enabled;first=null}
    fun waiting(point:GeoPoint,speed:Float?,accuracy:Float):Boolean {
        if(!armed)return false
        val origin=first ?: point.also{first=it}
        val metres=RouteProgress.distance(origin,point)*1000
        if((speed!=null && speed>=2.2f) || metres>=maxOf(45.0,accuracy*2.0))armed=false
        return armed
    }
}
