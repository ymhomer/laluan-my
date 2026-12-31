package com.laluan.my

import org.json.JSONArray
import org.json.JSONObject
import java.time.*
import kotlin.math.*

internal fun JSONObject.roadNodes():List<Long>{
    val nodes=optJSONObject("annotation")?.optJSONArray("nodes")?:return emptyList()
    return (0 until nodes.length()).map{nodes.optLong(it)}.filter{it>0}
}

internal fun JSONObject.paidSections(start:Double,km:Double):List<RoadSpan>{
    val items=optJSONArray("intersections")?:return emptyList()
    if(km<=0 || (0 until items.length()).none{items.optJSONObject(it)?.optJSONArray("classes")?.toString()?.contains("\"toll\"")==true})return emptyList()
    val coords=optJSONObject("geometry")?.optJSONArray("coordinates")?:return emptyList()
    if(coords.length()<2)return emptyList()
    val geometry=RouteProgress(List(coords.length()){coords.getJSONArray(it).let{p->GeoPoint(p.getDouble(1),p.getDouble(0))}})
    if(geometry.lengthKm<=0)return emptyList()
    val parts=mutableListOf<Pair<Double,Boolean>>()
    var at=0.0
    for(i in 0 until items.length()){
        val item=items.getJSONObject(i)
        val pos=item.optJSONArray("location")?:continue
        val match=geometry.project(GeoPoint(pos.optDouble(1),pos.optDouble(0)),at,geometry.lengthKm)?:continue
        if(match.distanceKm>.015)continue
        at=match.progressKm
        parts.add(start+km*at/geometry.lengthKm to (item.optJSONArray("classes")?.toString()?.contains("\"toll\"")==true))
    }
    parts.add(start+km to false)
    return parts.zipWithNext().mapNotNull{(a,b)->if(a.second && b.first>a.first)RoadSpan(a.first,b.first) else null}
}

internal data class RoadData(val limits:List<Pair<RoadSpan,Int>> = emptyList(),
    val elevated:List<RoadSpan> = emptyList(),val ahead:List<RoadNotice> = emptyList(),val districts:List<String> = emptyList(),
    val paid:List<RoadSpan> = emptyList())

private fun JSONObject.point():GeoPoint? = GeoPoint(optDouble("lat"),optDouble("lon")).takeIf{it.valid}

internal fun readRoads(elements:JSONArray,route:RouteProgress,nodes:List<Long>,km:Double,tariffs:List<Tariff> = emptyList(),tolerance:Int=10,hidden:Set<String> = emptySet()):RoadData {
    val limits=mutableListOf<Pair<RoadSpan,Int>>()
    val elevated=mutableListOf<RoadSpan>()
    val paid=mutableListOf<RoadSpan>()
    val ahead=mutableListOf<RoadNotice>()
    val districts=mutableListOf<String>()
    val maxOffset=tolerance.coerceIn(5,15)/1000.0
    val indexByNode=mutableMapOf<Long,Int>()
    nodes.forEachIndexed{i,id->if(indexByNode.put(id,i)!=null)indexByNode[id]=-1}
    val next=mutableMapOf<Long,Long>()
    nodes.zipWithNext().forEach{(a,b)->if(next.put(a,b)!=null)next[a]=-1}
    for(i in 0 until elements.length()){
        val e=elements.optJSONObject(i)?:continue
        val t=e.optJSONObject("tags")?:continue
        val name=t.optString("name").take(60)
        when(e.optString("type")){
            "area"->if(name.length>3)districts.add(name.removePrefix("Daerah "))
            "way"->{
                val ids=e.optJSONArray("nodes")?:continue
                val line=e.optJSONArray("geometry")?:continue
                if(ids.length()!=line.length())continue
                val tags=t.keys().asSequence().associateWith{t.optString(it)}
                for(j in 1 until ids.length()){
                    val a=ids.optLong(j-1)
                    val b=ids.optLong(j)
                    if(a<=0 || b<=0 || indexByNode[a]==-1 || indexByNode[b]==-1)continue
                    val forward=next[a]==b
                    if(!forward && next[b]!=a)continue
                    if(!forward && tags["oneway"] in setOf("yes","1","true") || forward && tags["oneway"]=="-1")continue
                    val p=line.optJSONObject(if(forward)j-1 else j)?.point()?:continue
                    val q=line.optJSONObject(if(forward)j else j-1)?.point()?:continue
                    val left=route.project(p,km-.6,km+4)?:continue
                    val right=route.project(q,left.progressKm,km+4)?:continue
                    if(left.distanceKm>maxOffset || right.distanceKm>maxOffset || right.progressKm<=left.progressKm ||
                        abs(right.progressKm-left.progressKm-RouteProgress.distance(p,q))>.025)continue
                    val section=RoadSpan(left.progressKm,right.progressKm)
                    speedValue(tags,forward)?.let{limits.add(section to it)}
                    if(tags["bridge"]=="yes" || tags["tunnel"]=="yes" || (tags["layer"]?.toIntOrNull()?:0)!=0)elevated.add(section)
                    if(carToll(tags,false))paid.add(section)
                    val access=tags["motorcar"]?:tags["motor_vehicle"]?:tags["vehicle"]?:tags["access"]
                    if(access=="no")ahead.add(RoadNotice(Advisory.CLOSED,left.progressKm,"OSM"))
                    else if(tags["highway"]=="construction" || tags["construction"]?.let{it!="no"}==true)
                        ahead.add(RoadNotice(Advisory.WORKS,left.progressKm,"OSM"))
                }
            }
            "relation"->{
                // A camera bearing alone does not establish which carriageway is monitored.
                if(t.optString("type")!="enforcement" || e.optLong("id")<=0 || t.optString("disused")=="yes" ||
                    t.optString("abandoned")=="yes" || t.optString("enforcement:conditional").isNotBlank())continue
                val key="r"+e.optLong("id")
                if(key in hidden)continue
                val kind=when(t.optString("enforcement")){
                    "maxspeed"->Advisory.CAMERA
                    "traffic_signals","red_light_camera"->Advisory.RED
                    else->continue
                }
                val members=e.optJSONArray("members")?:continue
                val refs=(0 until members.length()).mapNotNull{members.optJSONObject(it)}.filter{it.optString("type")=="node"}
                val approach=refs.singleOrNull{it.optString("role")=="from"}?:continue
                val devices=refs.filter{it.optString("role")=="device"}
                if(devices.size!=1 || refs.size!=members.length() || refs.any{it.optLong("ref")<=0 || it.optString("role") !in setOf("device","from","to")} || refs.count{it.optString("role")=="to"}>1)continue
                val device=devices.single()
                val end=refs.singleOrNull{it.optString("role")=="to"}?:device
                val from=approach.optLong("ref")
                val to=end.optLong("ref")
                val start=indexByNode[from]?:continue
                if(start<0 || (indexByNode[to]?:-1)<=start)continue
                val a=route.project(approach.point()?:continue,km-.5,km+4)?:continue
                val b=route.project(end.point()?:continue,a.progressKm,km+4)?:continue
                if(a.distanceKm>maxOffset || b.distanceKm>maxOffset || b.progressKm-a.progressKm !in .001.. .6)continue
                // An enforcement approach can be hundreds of metres before the camera.
                if(indexByNode[device.optLong("ref")]==-1)continue
                val target=route.project(device.point()?:continue,a.progressKm,b.progressKm)?:continue
                if(target.distanceKm>maxOffset)continue
                ahead.add(RoadNotice(kind,target.progressKm,"OSM",key))
            }
            "node"->{
                val id=e.optLong("id")
                val key="n"+id
                if(key in hidden || id<=0 || (next[id]?:-1)<=0 || (t.optString("barrier")!="toll_booth" && t.optString("highway")!="toll_gantry"))continue
                if(t.optString("amenity")=="parking" || t.optString("parking").isNotBlank())continue
                if(!carToll(t.keys().asSequence().associateWith{t.optString(it)},true))continue
                val index=indexByNode[id]?:continue
                if(index<=0 || next[nodes[index-1]]!=id)continue
                val m=route.project(e.point()?:continue,km-.1,km+4)?:continue
                if(m.distanceKm>maxOffset)continue
                val direction=t.optString("direction")
                if(direction.isNotBlank()){
                    val degrees=direction.toDoubleOrNull()?.takeIf{it in 0.0..360.0}?:continue
                    val path=route.highlight(m.progressKm-.02,m.progressKm+.02)
                    if(path.size<2)continue
                    val first=path.first()
                    val last=path.last()
                    val bearing=Math.toDegrees(atan2((last.lon-first.lon)*cos(Math.toRadians(first.lat)),last.lat-first.lat))
                    if(directionGap(bearing,degrees)>45)continue
                }
                val plaza=e.point()?:continue
                val operator=t.optString("operator")
                val latar=plaza.lat in 3.20..3.40 && plaza.lon in 101.35..101.70 &&
                    (operator.isBlank() || operator.contains("LATAR",true) || operator.contains("Kuala Lumpur-Kuala Selangor",true))
                val rate=if(latar)fareFor(tariffs,name,malaysiaTime().toLocalDate()) else null
                ahead.add(RoadNotice(Advisory.TOLL,m.progressKm,rate?:name,key))
            }
        }
    }
    return RoadData(limits.sortedBy{it.first.start},elevated,ahead,districts.distinct(),paid)
}

internal fun malaysiaTime():LocalDateTime=LocalDateTime.now(ZoneId.of("Asia/Kuala_Lumpur"))
internal data class WeatherItem(val from:LocalDateTime,val until:LocalDateTime,val title:String,val text:String,
    val landText:String?=text,val issued:LocalDateTime?=null,val bmTitle:String="",val bmText:String=""){
    fun localized(malay:Boolean)=if(malay && bmTitle.isNotBlank() && bmText.isNotBlank())copy(title=bmTitle,text=bmText) else this
}
private val numbered=Regex("""(?:^|\s)\d{1,2}\)\s+""")
private val expiry=Regex("""(?i)\buntil\s+(\d{1,2}):(\d{2})\s*(AM|PM)\s*;\s*\w+,\s*(\d{1,2} \w+ \d{4})""")
private val dateFormat=java.time.format.DateTimeFormatter.ofPattern("d MMMM uuuu",java.util.Locale.ENGLISH)
    .withResolverStyle(java.time.format.ResolverStyle.STRICT)
private fun sections(text:String)=numbered.split(text).map{it.trim()}.filter{it.isNotEmpty()}
private fun sectionEnd(text:String):LocalDateTime?{
    val m=expiry.findAll(text).singleOrNull()?.groupValues?:return null
    return runCatching{
        val h=m[1].toInt()
        require(h in 1..12)
        LocalDate.parse(m[4],dateFormat).atTime(h%12+(if(m[3].equals("PM",true))12 else 0),m[2].toInt())
    }.getOrNull()
}
internal fun weatherItems(items:JSONArray,malay:Boolean):List<WeatherItem>{
    return (0 until items.length()).mapNotNull{ i->
        val o=items.optJSONObject(i)?:return@mapNotNull null
        val from=runCatching{LocalDateTime.parse(o.optString("valid_from"))}.getOrNull()?:return@mapNotNull null
        val until=runCatching{LocalDateTime.parse(o.optString("valid_to"))}.getOrNull()?:return@mapNotNull null
        val issued=runCatching{LocalDateTime.parse(o.optJSONObject("warning_issue")?.optString("issued"))}.getOrNull()
        val title=o.optString("heading_en").take(140)
        val text=o.optString("text_en").trim()
        if(title.isBlank() || title.equals("No Advisory",true) || text.isBlank() || from>=until)return@mapNotNull null
        val parts=sections(text)
        // MET may repeat the whole bulletin under every validity window.
        val selected=when{
            parts.size>1->parts.indices.filter{sectionEnd(parts[it])==until}
            expiry.containsMatchIn(text) && sectionEnd(text)!=until->emptyList()
            else->parts.indices.toList()
        }
        val segment=selected.joinToString(" "){parts[it]}
        val marine=Regex("""(?i)\b(seas?|marine|waters|shipping|nautical|cyclone|tsunami)\b""")
        val land=segment.takeIf{it.isNotBlank() && !marine.containsMatchIn(title+" "+it)}
        val bm=o.optString("text_bm")
        val bmParts=sections(bm)
        val bmText=if(parts.size==bmParts.size && selected.isNotEmpty())selected.joinToString(" "){bmParts[it]} else bm
        WeatherItem(from,until,title,segment.ifEmpty{text}.take(3500),land,issued,
            o.optString("heading_bm").take(140),bmText.take(3500)).localized(malay)
    }.distinct().sortedByDescending{it.issued}
}
internal fun RoadData.nextLimit(at:Double,current:Int):Pair<RoadSpan,Int>?{
    var end=at
    for((span,value) in limits){
        if(span.end<=at)continue
        if(span.start>end+.005 || span.start-at>.30)return null
        if(value!=current){
            if(span.start-at<.03 || span.start<end-.001 || limits.any{(s,v)->v!=value && span.start in s})return null
            return span to value
        }
        end=maxOf(end,span.end)
    }
    return null
}
