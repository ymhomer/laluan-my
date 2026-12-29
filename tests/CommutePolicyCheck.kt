package com.laluan.my

import java.time.LocalDateTime

fun main(){
    val schedule=Schedule()
    val at=LocalDateTime.parse("2026-12-29T17:06")
    val home=GeoPoint(3.25,101.0)
    val office=GeoPoint(3.0,101.0)
    fun near(place:GeoPoint,metres:Double)=GeoPoint(place.lat+metres/111195.0,place.lon)
    val slot=checkNotNull(schedule.current(at))
    check(!slot.work)
    fun test(m:Float,p:GeoPoint?=near(office,200.0),age:Long=0L,used:String?=null,skip:Boolean=false,
             later:Boolean=false,nearOnly:Boolean=true)=
        departure(slot,home,office,p,m,age,nearOnly,skip,used,later)
    check(test(100f)==Departure.WAIT_AFTER_START)
    check(test(100f,age=15000)==Departure.WAIT_AFTER_START)
    check(test(100f,age=15001)==Departure.WAIT && test(1f,age=-1)==Departure.WAIT)
    check(test(0f)==Departure.READY && test(50f)==Departure.READY)
    check(test(50.1f)==Departure.WAIT_AFTER_START && test(150f).countdown)
    check(test(150.1f)==Departure.PREVIEW && test(500f)==Departure.PREVIEW)
    check(test(500.1f)==Departure.CONFIRM && test(1000f)==Departure.CONFIRM)
    check(test(1000.1f)==Departure.WAIT && test(Float.NaN)==Departure.WAIT && test(5f,null)==Departure.WAIT)
    check(test(10f,near(office,1499.0))==Departure.READY)
    check(test(100f,near(office,1550.0))==Departure.CONFIRM)
    check(test(100f,near(office,1601.0))==Departure.FAR)
    check(test(100f,near(office,1601.0),nearOnly=false).countdown)
    check(test(25f,near(home,280.0),nearOnly=false)==Departure.ARRIVED)
    check(test(100f,near(home,345.0),nearOnly=false)==Departure.CONFIRM)
    check(test(30f,used=slot.slot)==Departure.USED && test(30f,skip=true)==Departure.SKIPPED)
    check(test(30f,later=true)==Departure.LATER)
    val morning=schedule.current(at.withHour(8))!!
    check(departure(morning,home,office,home,100f,0L,true,false,slot.slot).countdown)
    check(departure(morning,home,office,office,100f,0L,true,false,null)==Departure.ARRIVED)
    check(schedule.current(at.withHour(15).withMinute(59))==null)
    check(schedule.current(at.withHour(16).withMinute(0))==slot)
    val timer=DepartureTimer()
    repeat(200){
        val now=it*30000L
        check(timer.remaining(slot.slot,now)==5)
        check(timer.remaining(slot.slot,now+4999)==1)
        check(timer.remaining(null,now+5000)==null)
        check(timer.remaining(slot.slot,now+10000)==5)
        check(timer.remaining(morning.slot,now+14999)==5)
        check(timer.remaining(morning.slot,now+19999)==0)
        check(timer.remaining(null,now+20000)==null)
    }
    check(typicalDeparture(schedule,false,listOf(at,at))==null)
    check(typicalDeparture(schedule,false,listOf(at,at.minusDays(1),at.minusDays(4).minusMinutes(20),at.withHour(7)))==1026)
    check(typicalDeparture(Schedule(days=127,morning=5),true,List(3){at.withHour(23).withMinute(57)})==1437)
    val motion=DepartureMotion()
    motion.reset(true)
    check(motion.waiting(office,0f,8f))
    check(motion.waiting(near(office,20.0),1.5f,10f))
    check(!motion.waiting(near(office,22.0),3.0f,10f))
    check(!motion.waiting(office,0f,10f))
    motion.reset(true)
    check(motion.waiting(office,null,15f))
    check(!motion.waiting(near(office,58.0),null,15f))
    motion.reset(false)
    check(!motion.waiting(office,null,10f))
    println("PASS: quiet departure while stationary, walking, moving and missing speed")
    println("PASS: departure accuracy bands, 17:06 at 100 m, proximity, slots, schedule, countdown interruptions and local medians")
}
