package com.laluan.my
fun main(){
    val left=RouteJunction(.1,listOf(180,0,270,90),listOf(false,true,true,false),0,1)
    check(left.hasSideEntrance(true));check(!left.hasSideEntrance(false))
    val right=left.copy(allowed=listOf(false,true,false,true));check(right.hasSideEntrance(false));check(!right.hasSideEntrance(true))
    val entries=sideEntrancePositions(listOf(left,left.copy(atKm=.108),left.copy(atKm=.2),right.copy(atKm=.25)),0.0,.3,true)
    check(entries==listOf(.1,.2))
    val round=JunctionContext(.3,entries,.55)
    check(!round.inside(.29) && round.inside(.31) && !round.inside(.58))
    check(!JunctionContext(.3,entries).inside(.3))
    check(junctionRisk(entries,.24,null,false,false).dense)
    println("PASS: legal entrances, duplicate suppression, dense approaches and roundabout boundaries")
}
