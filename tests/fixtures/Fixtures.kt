package com.laluan.my
import org.json.*
fun main(){
    val elements=JSONArray("""[
      {"type":"area","tags":{"name":"Daerah Klang"}},
      {"type":"way","nodes":[1,2,3],"geometry":[{"lat":3,"lon":101},{"lat":3.001,"lon":101},{"lat":3.002,"lon":101}],"tags":{"maxspeed:forward":"70","maxspeed:backward":"50","toll":"yes","bridge":"yes"}},
      {"type":"node","id":2,"lat":3.001,"lon":101,"tags":{"barrier":"toll_booth","name":"Plaza Tol Ijok"}},
      {"type":"node","id":2,"lat":3.001,"lon":101,"tags":{"highway":"speed_camera","direction":"180"}},
      {"type":"relation","tags":{"type":"enforcement","enforcement":"maxspeed"},"members":[{"type":"node","role":"from","ref":1,"lat":3,"lon":101},{"type":"node","role":"to","ref":3,"lat":3.002,"lon":101}]}
    ]""")
    val path=listOf(GeoPoint(3.0,101.0),GeoPoint(3.001,101.0),GeoPoint(3.002,101.0))
    val ids=JSONObject("""{"annotation":{"nodes":[1,2,3]}}""").roadNodes()
    val forward=readRoads(elements,RouteProgress(path),ids,.0)
    check(forward.limits.map{it.second}==listOf(70,70))
    check(forward.districts==listOf("Klang") && mergedSpans(forward.paid).size==1 && forward.elevated.size==2)
    check(forward.ahead.map{it.type}==listOf(Advisory.TOLL,Advisory.CAMERA))
    val reverse=readRoads(elements,RouteProgress(path.reversed()),ids.reversed(),.0)
    check(reverse.limits.map{it.second}==listOf(50,50))
    check(reverse.ahead.single().type==Advisory.TOLL)
    val other=readRoads(elements,RouteProgress(path),listOf(4L,5L,6L),.0)
    check(other.ahead.isEmpty() && other.limits.isEmpty() && other.paid.isEmpty())
    val step=JSONObject("""{"geometry":{"coordinates":[[101,3],[101,3.001],[101,3.002]]},"intersections":[{"location":[101,3],"classes":["toll"]},{"location":[101,3.001]}]}""")
    val section=step.paidSections(2.0,.2).single()
    check(section.start==2.0 && kotlin.math.abs(section.end-2.1)<.001)
    val alerts=JSONArray("""[{"valid_from":"2026-12-29T01:00:00","valid_to":"2026-12-29T04:00:00","heading_en":"Rain","text_en":"Klang","heading_bm":"Hujan","text_bm":"Klang"},{"valid_from":"bad"}]""")
    check(weatherItems(alerts,false).single().title=="Rain" && weatherItems(alerts,true).single().title=="Hujan")
    println("PASS: road JSON fixtures using JVM adapter, forward and reverse limits, unmatched deck, directed camera, toll bounds and weather")
}
