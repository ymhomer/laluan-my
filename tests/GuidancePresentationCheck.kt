package com.laluan.my
fun main(){
    val turns=listOf(UpcomingTurn(.3,.3,"↰"),UpcomingTurn(.38,.38,"↱"),UpcomingTurn(.4,.4,"↰"),UpcomingTurn(.85,.95,"⟳",3),UpcomingTurn(.97,.97,"↰"),UpcomingTurn(1.02,1.02,"↱"))
    val previews=previewTurns(turns,.3,0.0)
    check(previews.size==4 && previews[2].exit==3)
    check(kotlin.math.abs(previews[0].intervalKm-.08)<1e-8 && kotlin.math.abs(previews[1].intervalKm-.02)<1e-8 && kotlin.math.abs(previews[3].intervalKm-.02)<1e-8)
    check(previewTurns(turns,.95,.6).map{it.symbol}==listOf("↰","↱"))
    val gate=ArrivalConfirmation()
    fun fix(at:Long,speed:Float?=1f,accuracy:Float=5f)=gate.update(at,.02,.02,.02,accuracy,speed)
    check(!fix(1000));check(!fix(3000));check(!fix(3000));check(fix(6000));check(!fix(7000,5f));check(!fix(9000));check(!fix(14000));check(!fix(15000,null));check(!fix(16000,1f,25f));gate.reset()
    val path=listOf(GeoPoint(3.0,101.0),GeoPoint(3.0002,101.0))
    check(destinationSide(path,GeoPoint(3.0002,100.9998))=="Left")
    check(destinationSide(path,GeoPoint(3.0002,101.0002))=="Right")
    check(destinationSide(path,GeoPoint(3.0002,101.0))==null)
    println("PASS: upcoming interval, route horizon, roundabout exit boundary, arrival dwell, stale/poor/fast/no-speed fixes, destination side")
}
