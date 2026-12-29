package com.laluan.my

import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.abs

fun main() {
    val start=GeoPoint(3.0,101.0)
    val close=start.copy(lat=3.0001)
    val jump=start.copy(lat=3.02)
    val filter=FixContinuity()
    check(filter.accept(start,1000,5f))
    check(!filter.accept(jump,2000,5f))
    check(!filter.accept(jump,2000,5f))
    check(filter.accept(close,3000,5f))
    check(!filter.accept(jump,4000,5f))
    check(filter.accept(jump,5000,5f))
    check(filter.accept(start,21000,5f))
    check(!filter.accept(close,20500,5f))
    check(!filter.accept(close,22000,Float.NaN))
    check(!filter.accept(start.copy(lat=Double.NaN),23000,2f))
    println("PASS: GPS jumps, delayed fixes, duplicate readings, relocation and outages")

    val track=TripTrace()
    track.started=123L
    track.savedKey="test"
    track.add(start,1000,5f,0f)
    track.add(close,2000,5f,10f)
    track.stops.add(close)
    track.arrival=ArrivalMark("A & B <Mall> 🚗",close,999L,track.distanceKm)
    val saved=track.snapshot("Parking",60)
    val loaded=TripTrace().apply{restore(saved)}
    loaded.add(jump,4000,3f,10f)
    loaded.add(start,4500,Float.NaN,10f)
    check(loaded.distanceKm==track.distanceKm && loaded.arrival==track.arrival)
    check(loaded.savedKey==track.savedKey && loaded.started==123L && loaded.stops==track.stops)
    val final=checkNotNull(loaded.summary("Parking",75,true,jump))
    check(final.segments.map{it.size}==listOf(2,1) && saved.segments.size==1)
    Locale.setDefault(Locale.FRANCE)
    val xml=DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(final.toGpx().byteInputStream())
    check(xml.getElementsByTagName("trkseg").length==2)
    check(xml.getElementsByTagName("trkpt").length==3)
    check(xml.getElementsByTagName("wpt").length==3)
    check(xml.getElementsByTagName("trkpt").item(0).attributes.getNamedItem("lat").nodeValue=="3.0000000")
    check(xml.getElementsByTagName("trk").item(0).textContent.contains(final.destination))
    println("PASS: trace recovery, marker, gap, immutable snapshot and XML GPX round trip")

    val points=List(100001){ GeoPoint(3.0,101.0+it*.00005) }
    val road=RouteProgress(points)
    var maxSize=0
    for (index in 0..100000 step 10) {
        val expected=road.lengthKm*(index/100000.0)
        val actual=checkNotNull(road.project(points[index],expected-.10,expected+.15))
        check(abs(actual.progressKm-expected)<.00001)
        val ahead=road.remainingPath(actual.progressKm,6.0)
        check(ahead.size in 2..1100)
        maxSize=maxOf(maxSize,ahead.size)
        check(RouteProgress.distance(points[index],ahead.first())<.00001)
    }
    check(road.remainingPath(0.0).size==points.size)
    check(road.project(start.copy(lon=200.0),0.0,1.0)==null)
    check(RouteProgress(listOf(start,start)).project(start,0.0,1.0)?.distanceKm==0.0)
    check(runCatching{ RouteProgress(listOf(start,GeoPoint(100.0,0.0))) }.isFailure)
    println("PASS: 10001 projections on 100001 vertices, largest follow path $maxSize, full overview and collapsed geometry")
    // Compare the bounded lookup against a full segment scan over looping geometry.
    val rng=kotlin.random.Random(29)
    val curved=buildList {
        add(start)
        repeat(300){
            val p=last()
            add(if(it%13==0)p else GeoPoint(p.lat+rng.nextDouble(-.001,.001),p.lon+rng.nextDouble(-.001,.001)))
        }
    }
    val index=RouteProgress(curved)
    val segments=curved.zipWithNext { a,b -> RouteProgress(listOf(a,b)) }
    repeat(500){
        val lower=rng.nextDouble(0.0,index.lengthKm)
        val upper=(lower+rng.nextDouble(.001,2.0)).coerceAtMost(index.lengthKm)
        val fix=curved.random(rng)
        var at=0.0
        var reference=Double.MAX_VALUE
        for(segment in segments){
            val end=at+segment.lengthKm
            if(segment.lengthKm>0 && end>=lower && at<=upper){
                val projection=checkNotNull(segment.project(fix,lower-at,upper-at))
                reference=minOf(reference,projection.distanceKm)
            }
            at=end
        }
        val optimized=checkNotNull(index.project(fix,lower,upper))
        check(abs(reference-optimized.distanceKm)<1e-8)
        check(optimized.progressKm in (lower-1e-8)..(upper+1e-8))
    }
    println("PASS: 500 deterministic bounded matches versus exhaustive segment search with repeated points")

    check(duplicateVisit(listOf(start, jump, start.copy(lat=3.00002))))
    check(!duplicateVisit(listOf(start, close, jump)))
    check(!containsLink("Jalan Besar, Klang"))
    check(containsLink("Look https://example.com/map"))
    check(containsLink("geo:3,101"))
    check(SharedDestination.parse("https://maps.app.goo.gl/fgRW4wKboLW4pFkx5?g_st=ac")?.link!=null)
    for (language in Language.names.keys.drop(1)) {
        for (key in listOf("Test voice","Route again","Search trips","Export GPX","Restoring trip")) {
            check(Language.text(language,key)!=key){"Missing $language for $key"}
        }
        check(Language.instruction(language,"In 100 metres, Turn left").contains("100"))
    }
    println("PASS: nearby duplicates, map links and new actions in five languages")
}
