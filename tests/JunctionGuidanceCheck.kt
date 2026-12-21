package com.laluan.my
fun main(){
    val left=RouteJunction(.1,listOf(180,0,270,90),listOf(false,true,true,false),0,1)
    check(left.hasSideEntrance(true));check(!left.hasSideEntrance(false))
    val right=left.copy(allowed=listOf(false,true,false,true));check(right.hasSideEntrance(false));check(!right.hasSideEntrance(true))
    val entries=sideEntrancePositions(listOf(left,left.copy(atKm=.108),left.copy(atKm=.2),right.copy(atKm=.25)),0.0,.3,true)
    check(entries==listOf(.1,.2))
    val round=JunctionCountdown(.3,entries,3,.55,listOf(.38,.46))
    check(round.remaining(.0,5f)==5);check(round.remaining(.12,5f)==4);check(round.remaining(.22,5f)==3)
    check(!round.inside(.29));check(round.inside(.31));check(round.remaining(.31,5f)==3)
    check(round.remaining(.40,5f)==2);check(round.remaining(.48,5f)==1);check(round.fixedExit==3)
    check(round.remaining(.48,35f)==null);check(round.remaining(.58,5f)==null)
    check(round.copy(passingExits=null).remaining(.31,5f)==null)
    check(round.copy(passingExits=null).remaining(.12,5f)==4)
    check(JunctionCountdown(.3,entries).remaining(.22,5f)==1)
    println("PASS: same-side and legal-entry filtering, duplicate junction suppression, 5→4→3→2→1 transition, fixed exit, poor-GPS and incomplete-exit suppression")
}
