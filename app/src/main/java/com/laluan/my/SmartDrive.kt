package com.laluan.my

import java.time.LocalDateTime
import kotlin.math.*

internal data class Commute(val work:Boolean,val slot:String,val centre:LocalDateTime)
internal data class Schedule(val days:Int=31,val morning:Int=480,val evening:Int=1020,val window:Int=60){
    fun candidates(now:LocalDateTime)=(-1L..7L).flatMap { shift ->
        val day=now.toLocalDate().plusDays(shift)
        if(days and (1 shl (day.dayOfWeek.value-1))==0) emptyList()
        else listOf(true,false).map { work ->
            Commute(work,"$day-"+if(work)"work" else "home",day.atStartOfDay().plusMinutes((if(work)morning else evening).toLong()))
        }
    }
    fun current(now:LocalDateTime):Commute? = candidates(now).filter {
        !now.isBefore(it.centre.minusMinutes(window.toLong())) && now.isBefore(it.centre.plusMinutes(window.toLong()+1))
    }.singleOrNull() // Overlapping windows must not guess a destination.
    fun eligible(now:LocalDateTime,home:GeoPoint?,work:GeoPoint?,gps:GeoPoint?,nearOnly:Boolean,skip:String?,used:String?):Commute?{
        val trip=current(now)?:return null
        if(home==null || work==null || gps==null || !gps.valid || !home.valid || !work.valid ||
            now.toLocalDate().toString()==skip || used==trip.slot)return null
        val to=if(trip.work)work else home
        val from=if(trip.work)home else work
        if(RouteProgress.distance(gps,to)<.30 || (nearOnly && RouteProgress.distance(gps,from)>.75))return null
        return trip
    }
}

internal fun visualTurn(type:String,symbol:String,exit:Int):String{
    val side=when(symbol){"↰","↖","sharp-left"->"left";"↱","↗","sharp-right"->"right";else->""}
    if(symbol=="↶")return "U-turn"
    if(symbol=="⟳")return if(exit>0)"Exit" else if(type.startsWith("exit",true))"Exit" else "Roundabout"
    val verb=when(type.lowercase()){
        "fork"->"Keep";"off ramp"->"Exit";"merge"->"Merge";"on ramp"->"Ramp";else->""
    }
    if(verb.isNotEmpty())return if(side.isEmpty())verb else "$verb $side"
    return when(symbol){
        "↰"->"Left";"↱"->"Right";"↖"->"Slight left";"↗"->"Slight right"
        "sharp-left"->"Sharp left";"sharp-right"->"Sharp right";"◆"->"Arriving";else->"Straight"
    }
}

internal data class JunctionRisk(val dense:Boolean=false,val complex:Boolean=false,val learned:Boolean=false)
internal fun junctionRisk(entrances:List<Double>?,at:Double,nextGap:Double?,fork:Boolean,learned:Boolean):JunctionRisk{
    val near=entrances.orEmpty().count { at-it in .012.. .105 }
    val dense=near>=2 || entrances.orEmpty().any{at-it in .012.. .055} || (nextGap!=null && nextGap in .005.. .070)
    return JunctionRisk(dense,dense || fork || learned || near>0 || (nextGap!=null && nextGap in .005.. .14),learned)
}

internal fun missedKey(point:GeoPoint,approach:Double,symbol:String):String =
    "${(point.lat*10000).roundToInt()}_${(point.lon*10000).roundToInt()}_${(approach/45).roundToInt().mod(8)}_$symbol"

internal fun heading(a:GeoPoint,b:GeoPoint):Double {
    val dy=b.lat-a.lat
    val dx=(b.lon-a.lon)*cos(Math.toRadians(a.lat))
    return (Math.toDegrees(atan2(dx,dy))+360)%360
}

internal class TurnPrompts {
    private var stopped=0L
    private var previous=0L
    private var resumed=false
    private var restartUsed=false
    private var speed:Double?=null
    fun reset(){
        stopped=0L;previous=0L;resumed=false;restartUsed=false;speed=null
    }
    fun interrupt(){stopped=0L;previous=0L;resumed=false;speed=null}
    fun sample(at:Long,metres:Double,mps:Double?,precise:Boolean):Boolean{
        if(!precise || mps==null || !mps.isFinite() || mps<0){interrupt();return false}
        if(at<=previous)return false
        if(at-previous>4000L)interrupt()
        previous=at
        speed=speed?.let{it*.65+mps*.35}?:mps
        if(metres !in 10.0..80.0){stopped=0;resumed=false;return false}
        if(mps<.55){
            if(stopped==0L)stopped=at
            if(at-stopped>=5000L)resumed=true
        }else if(!resumed)stopped=0
        if(resumed && mps>=1.65 && !restartUsed){
            restartUsed=true;resumed=false;return true
        }
        return false
    }
    fun stage(d:Double,adaptive:Boolean,complex:Boolean):Int {
        val v=speed
        val fixed=!adaptive || v==null
        val far=if(fixed)350.0 else (v!!*(if(complex)22 else 18)).coerceIn(100.0,800.0)
        val mid=if(fixed)100.0 else (v!!*8).coerceIn(45.0,270.0)
        val close=if(fixed)25.0 else (v!!*2.7).coerceIn(15.0,80.0)
        return when{d<=close->3;d<=mid->2;d<=far->1;else->0}
    }
}

internal data class Lens(val zoom:Double,val tilt:Double)
internal class RoadCamera {
    private var lens:Lens?=null
    private var stamp=0L
    private var lastNear=0L
    fun reset(){lens=null;stamp=0;lastNear=0}
    fun aim(time:Long,speed:Double,metres:Double,risk:JunctionRisk,accuracy:Double,parking:Boolean,
            zoomEnabled:Boolean,angleEnabled:Boolean,fitLimit:Double):Lens{
        val old=lens
        val reliable=accuracy in 0.0..20.0
        val close=metres<=max(105.0,speed*8)
        val prepare=metres<=max(250.0,speed*14)
        val desired=when{
            !reliable->Lens(min(16.0,old?.zoom?:16.0),35.0)
            parking && speed<6->Lens(18.35,14.0)
            close && risk.dense->Lens(if(metres<55 && speed<10)18.95 else 18.4,15.0)
            prepare && risk.complex->Lens(17.8,24.0)
            prepare->Lens(if(close)17.45 else 17.0,30.0)
            speed>22 && metres>500->Lens(15.1,47.0)
            else->Lens(16.35,40.0)
        }
        if(close && reliable)lastNear=time
        val hold=old!=null && time-lastNear in 0..2600L && lastNear>0 && reliable && !close
        val target=if(hold)old!! else desired
        val z=if(zoomEnabled)target.zoom else 16.35
        val t=if(angleEnabled)target.tilt else 43.0
        val dt=((time-stamp)/1000.0).coerceIn(0.0,1.5)
        val instant=old==null || time-stamp>6000
        val level=if(instant)z else old!!.zoom+(z-old.zoom).coerceIn(-dt*.78,dt*1.15)
        val angle=if(instant)t else old!!.tilt+(t-old.tilt).coerceIn(-dt*14,dt*14)
        stamp=time
        return Lens(if(zoomEnabled && prepare && !parking)min(level,fitLimit) else level,angle).also{lens=it}
    }
}

// A stopped vehicle is only a candidate after the final arrival milestone.
internal class ParkDetector {
    var drove=false
        private set
    private var anchor:GeoPoint?=null
    private var best:GeoPoint?=null
    private var precision=Double.MAX_VALUE
    private var since=0L
    private var last=0L
    private var moving=0
    var departed=false
        private set
    fun reset(travelled:Boolean=false){drove=travelled;departed=false;moving=0;last=0;gap()}
    fun gap(){anchor=null;best=null;precision=Double.MAX_VALUE;since=0;moving=0;departed=false}
    fun sample(p:GeoPoint,time:Long,mps:Double?,accuracy:Double,arrived:Boolean):GeoPoint?{
        if(time<=last)return null
        if(time-last>5500)gap()
        last=time
        if(!p.valid || accuracy !in 0.0..18.0 || mps==null || !mps.isFinite() || mps<0){gap();return null}
        moving=if(mps>=3.5)moving+1 else 0
        departed=moving>=3
        if(departed)drove=true
        if(!arrived || !drove || mps>.75){anchor=null;since=0;best=null;precision=Double.MAX_VALUE;return null}
        if(anchor==null || RouteProgress.distance(anchor!!,p)>.018){anchor=p;since=time;precision=Double.MAX_VALUE}
        if(accuracy<precision){best=p;precision=accuracy}
        return best?.takeIf{time-since>=60000}
    }
}
