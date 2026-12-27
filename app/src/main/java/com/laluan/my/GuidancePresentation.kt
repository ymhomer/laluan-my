package com.laluan.my

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot

internal data class UpcomingTurn(val atKm:Double,val boundaryKm:Double,val symbol:String,val exit:Int=0)
internal data class TurnPreview(val symbol:String,val exit:Int,val intervalKm:Double)

/** Distances are measured between visible maneuvers, after the current maneuver. */
internal fun previewTurns(turns:List<UpcomingTurn>,currentBoundaryKm:Double,progressKm:Double):List<TurnPreview>{
    var previous=currentBoundaryKm
    val result=mutableListOf<TurnPreview>()
    for(turn in turns){
        if(turn.atKm<=previous+.005 || turn.atKm>progressKm+1.0)continue
        result.add(TurnPreview(turn.symbol,turn.exit,(turn.atKm-previous).coerceAtLeast(0.0)))
        previous=turn.boundaryKm
        if(result.size==4)break
    }
    return result
}

/** Moving arrival records a milestone. A stationary fix sequence can confirm arrival at manual finish. */
internal class ArrivalMarkerGate {
    private var last=0L
    private var count=0
    fun reset(){last=0;count=0}
    fun update(at:Long, remaining:Double, endpoint:Double, target:Double, accuracy:Float):Boolean {
        if(at<=0 || remaining !in 0.0..0.080 || endpoint !in 0.0..0.075 ||
            target !in 0.0..0.105 || accuracy !in 0f..20f){
            reset()
            return false
        }
        if(at<=last)return false
        if(at-last>4000)count=0
        last=at
        return ++count>=2
    }
}

/** Require multiple distinct precise, slow fixes near both the destination and routed endpoint. */
internal class ArrivalConfirmation {
    private var firstAt=0L
    private var lastAt=0L
    private var count=0
    fun reset(){firstAt=0;lastAt=0;count=0}
    fun update(at:Long,remainingKm:Double,endpointKm:Double,destinationKm:Double,accuracy:Float,speed:Float?):Boolean{
        val valid=at>0 && remainingKm<=.035 && endpointKm<=.045 && destinationKm<=.060 && accuracy.isFinite() && accuracy in 0f..15f && speed!=null&&speed.isFinite()&&speed in 0f..0.83f
        if(!valid){reset();return false}
        if(at<=lastAt)return false
        if(lastAt==0L || at-lastAt>4000L){firstAt=at;count=0}
        lastAt=at;count++
        return count>=3 && at-firstAt>=5000L
    }
}

/** Infer side only where a saved destination is clearly offset from the final approach. */
internal fun destinationSide(path:List<GeoPoint>,destination:GeoPoint):String?{
    val end=path.lastOrNull()?:return null
    val start=path.asReversed().drop(1).firstOrNull{RouteProgress.distance(it,end) in 0.012..0.15}?:return null
    val scale=111.195*cos(Math.toRadians(end.lat))
    val dx=(end.lon-start.lon)*scale;val dy=(end.lat-start.lat)*111.195
    val lateral=(dx*(destination.lat-end.lat)*111.195-dy*(destination.lon-end.lon)*scale)/hypot(dx,dy)
    if(!lateral.isFinite()||abs(lateral) !in 0.006..0.060 || RouteProgress.distance(end,destination)>.080)return null
    return if(lateral>0)"Left" else "Right"
}
