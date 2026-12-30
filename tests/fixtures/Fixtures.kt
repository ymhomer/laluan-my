package com.laluan.my
import org.json.*
fun main(){
    val folder=java.io.File("patches")
    val raw=folder.resolve("fixture.json").readBytes()
    val sig=java.util.Base64.getDecoder().decode(folder.resolve("fixture.sig64").readText().trim())
    val tag="patch-b37-p001"
    val signed=PatchPolicy.manifest(raw,sig,tag)
    val meta=PatchPolicy.patch(signed,37,"ALPHA")!!
    val data=folder.resolve(meta.name).readBytes()
    check(PatchPolicy.decode(meta,data).tollMetres==750)
    check(PatchPolicy.patch(signed,36,"ALPHA")==null && PatchPolicy.patch(signed,38,"ALPHA")==null)
    check(PatchPolicy.patch(signed,37,"STABLE")==null)
    check(runCatching{PatchPolicy.manifest(raw,sig,"v0.9.3-alpha.2")}.isFailure)
    check(runCatching{PatchPolicy.manifest(raw+1,sig,tag)}.isFailure)
    check(runCatching{PatchPolicy.decode(meta,data.reversedArray())}.isFailure)
    listOf(String(data).replace("750","999"),String(data).replace("750","9999"),String(data).replace("labels","script")).forEachIndexed{i,test->
        val bytes=test.toByteArray()
        val r=runCatching{PatchPolicy.decode(meta.copy(bytes=bytes.size,hash=digest(bytes)),bytes)}
        check(r.isSuccess==(i==0))
    }
    println("PASS: patch signature, channel, build range, wrong tag, altered bytes, invalid parameters and unknown fields")
    val tmp=java.nio.file.Files.createTempDirectory("rebuild-test").toFile()
    try{
        val old=tmp.resolve("old").apply{writeText("ABCD")}
        val diff=tmp.resolve("delta").apply{writeText("[[0,0,2],[1,0,2],[0,2,2]]\nXY")}
        val out=tmp.resolve("result")
        rebuild(old,diff,out,6){}
        check(out.readText()=="ABXYCD")
        check(runCatching{rebuild(old,diff,out,6){error("Interrupted")}}.isFailure)
        check(runCatching{rebuild(old,diff,out,4){}}.isFailure)
        diff.writeText("[[0,-1,1]]\n")
        check(runCatching{rebuild(old,diff,out,1){}}.isFailure)
        println("PASS: APK reconstruction, cancellation, size bounds and invalid offset")
    }finally{tmp.deleteRecursively()}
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
    check(forward.ahead.last().distance>.21)
    val hidden=readRoads(elements,RouteProgress(path),ids,.0,hidden=setOf("n2"))
    check(hidden.ahead.none{it.type==Advisory.TOLL})
    val loop=readRoads(elements,RouteProgress(path),listOf(1,2,3,2,1).map(Int::toLong),.0)
    check(loop.ahead.isEmpty())
    val against=JSONArray(elements.toString().replace("\"toll_booth\"","\"toll_booth\",\"direction\":\"180\""))
    check(readRoads(against,RouteProgress(path),ids,.0).ahead.none{it.type==Advisory.TOLL})
    val device=JSONArray("""[{"type":"relation","id":7,"tags":{"type":"enforcement","enforcement":"maxspeed"},"members":[{"type":"node","role":"from","ref":1,"lat":3,"lon":101},{"type":"node","role":"device","ref":123,"lat":3.001,"lon":101.00003},{"type":"node","role":"to","ref":3,"lat":3.002,"lon":101}]}]""")
    check(readRoads(device,RouteProgress(path),ids,.0).ahead.single().distance in .105.. .115)
    check(readRoads(device,RouteProgress(path),ids,.0,hidden=setOf("r7")).ahead.isEmpty())
    println("PASS: directional plazas, repeated nodes, suppression, device and enforcement end distances")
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
    val request="No 532, Jln Jaya 2/26, 42000 Klang, Selangor"
    val parsed=PlaceSearch.address(request)!!
    check(PlaceSearch.address("No 532 Jln Jaya 2/26 Klang 42000 Selangor")==parsed)
    check(PlaceSearch.address("No 10-2, Jalan Jaya 26")?.house=="10-2")
    check(parsed.street=="jalan jaya 2/26" && parsed.house=="532" && parsed.state=="selangor" && parsed.city=="klang")
    check(PlaceSearch.match(request,"Jalan Jaya 2/26","Pontian, Johor","Road")==null)
    check(PlaceSearch.match("No 532, Jalan Jaya 26","Jalan Jaya 26","Pontian, Johor","Road")==3)
    check(PlaceSearch.match(request,"532, Jalan Jaya 2/26","Klang, Selangor","Address","532","42000")==1)
    check(PlaceSearch.match(request,"532, Jalan Jaya 2","Klang, Selangor","Address","532","42000")==null)
    check(PlaceSearch.match(request,"532, Jalan Jaya 2/26","Klang, Selangor","Address","532","43000")==null)
    val entries=mappedDoors(JSONArray("""[{"lat":3,"lon":101,"tags":{"addr:housenumber":"532","addr:street":"Jalan Jaya 26","entrance":"main"}},{"tags":{"addr:housenumber":"54"}},{"center":{"lat":3,"lon":101.01},"tags":{"addr:housenumber":"23A"}}]"""))
    check(entries.size==2 && entries.first().entry)
    val row=listOf(-4,-2,2,4).map{Door(GeoPoint(3.0+it*.00005,101.0),(532+it).toString(),"Jalan Jaya 26")}
    check(estimateDoor(532,row)?.estimated==true && estimateDoor(532,row.drop(1))==null)
    check(estimateDoor(532,row+row.first().copy(point=path.last()))==null)
    check(estimateDoor(532,row+entries.first())==null)
    check(estimateDoor(532,row.dropLast(1)+row.last().copy(street="Jalan Jaya 2/26"))==null)
    println("PASS: postcode and state conflicts, road fallback, numeric suffixes, entrance, and conservative interpolation")
    val now=java.time.LocalDateTime.parse("2026-12-30T09:00")
    val sensor=stations(JSONArray("""[{"b":"Test","c":"3.0000","d":"101","e":"Klang","n":"Warning","m":"4.12","q":"30/12/2026 08:30"}]""")).single()
    check(sensor.current(now) && !sensor.current(now.plusMinutes(16)) && !sensor.current(now.minusHours(1)))
    check(nearDistrict(path[0],listOf(sensor,sensor.copy(district="Other")))==null)
    val predictions=forecasts(JSONArray("""[{"location":{"location_id":"Ds001","location_name":"Klang"},"date":"2026-12-30","morning_forecast":"Hujan","afternoon_forecast":"Tiada hujan","night_forecast":"Ribut petir","min_temp":23,"max_temp":33}]"""))
    check(forecastLabel(predictions.single().period(14))=="No rain forecast")
    val bulletin="""{"POI":"Klang","State":"SEL","MessageDT":"2026-12-30 07:00","EstimatedDT":"2026-12-30 08:00","EstimatedEndDT":"2026-12-30 12:00","NotificationTypeCode":"NT_2D"}"""
    val floods=floodBulletins(JSONArray("["+bulletin+"]"))
    val revoked=bulletin.replace("NT_2D","NT_RC").replace("07:00","08:00")
    check(floodBulletins(JSONArray("["+bulletin+","+revoked+"]")).isEmpty())
    val samples=listOf(Triple("Current location",path.first(),now),Triple("Destination",path.last(),now.plusHours(4)))
    val local=localConditions(samples,now,listOf(sensor),predictions,listOf(WeatherItem(now,now.plusHours(2),"Warning","Klang")),floods,true)
    check(local.water.size==1 && local.zones[0].warning!=null && local.zones[0].flood!=null && local.zones[0].prediction!=null)
    check(local.zones.last().warning==null && local.zones.last().flood==null)
    check(localConditions(samples,now.plusHours(2),listOf(sensor),predictions,emptyList(),emptyList(),true).water.isEmpty())
    val notices=orderedAlerts(listOf(Advisory.RAIN,Advisory.TOLL,Advisory.PAID,Advisory.WATER,Advisory.FLOOD,Advisory.GPS).map{RoadNotice(it,.2)})
    check(notices.size==5 && notices.first().type==Advisory.GPS)
    check(tilesFor(4,notices).let{it.first.size==3 && it.second==2})
    check(tilesFor(1,notices).let{it.first.isEmpty() && it.second==5})
    println("PASS: station age, district ambiguity, ETA, warning, flood withdrawal, prioritised and compact tiles")
    val table=rates(JSONObject(java.io.File("app/src/main/assets/rates-my.json").readText()))
    val d=java.time.LocalDate.parse("2026-12-29")
    check(fareFor(table,"Plaza Tol Ijok",d)=="Class 1 · RM 2.50")
    check(fareFor(table,"Kundang Barat",d)=="Class 1 · RM 1.30")
    check(fareFor(table,"Eco Grandeur",d)=="Class 1 · RM 1.15")
    check(fareFor(table,"Unknown",d)==null && fareFor(table,"Ijok",d.minusYears(1))==null)
    check(table.size==7 && fareFor(table,"Plaza Tol Ijok",now.toLocalDate())=="Class 1 · RM 2.50")
    check(fareFor(table,"Other",now.toLocalDate())==null && fareFor(table,"Ijok",now.plusYears(30).toLocalDate())==null)
    check(readRoads(elements,RouteProgress(path),ids,.0,table).ahead.first().detail.contains("RM"))
    for((tag,expected) in listOf("construction" to Advisory.WORKS,"access" to Advisory.CLOSED)){
        val changed=JSONArray(elements.toString().replace("\"bridge\":\"yes\"","\""+tag+"\":\""+(if(tag=="access")"no" else "yes")+"\""))
        check(readRoads(changed,RouteProgress(path),ids,.0).ahead.any{it.type==expected})
        check(readRoads(changed,RouteProgress(path),listOf(9L,10L),.0).ahead.isEmpty())
    }
    println("PASS: rate table coverage and validity, works and access restrictions matched by route nodes")
}
