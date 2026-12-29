package com.laluan.my

import java.time.*
import java.time.format.DateTimeFormatter
import org.json.JSONArray
import org.json.JSONObject

internal data class Station(val name:String,val district:String,val point:GeoPoint,val level:String,
                            val reading:LocalDateTime?,val metres:Double?)
internal data class Prediction(val district:String,val date:LocalDate,val slots:List<String>,val low:Int,val high:Int){
    fun period(hour:Int)=slots[when(hour){in 6..11->0;in 12..18->1;else->2}]
}
internal data class FloodBulletin(val area:String,val state:String,val start:LocalDateTime,val end:LocalDateTime)
internal val shortTime:DateTimeFormatter=DateTimeFormatter.ofPattern("dd/MM HH:mm")
private val formats=listOf("dd/MM/uuuu HH:mm","dd/MM/uuuu HH:mm:ss","uuuu-MM-dd HH:mm:ss","uuuu-MM-dd HH:mm")
    .map{DateTimeFormatter.ofPattern(it).withResolverStyle(java.time.format.ResolverStyle.STRICT)}+DateTimeFormatter.ISO_LOCAL_DATE_TIME
private fun stamp(raw:String):LocalDateTime?=if(raw.isBlank())null else formats.firstNotNullOfOrNull{runCatching{LocalDateTime.parse(raw,it)}.getOrNull()}
private fun JSONArray.rows()=(0 until length()).asSequence().mapNotNull{optJSONObject(it)}

internal fun stations(array:JSONArray):List<Station> = array.rows().mapNotNull{row->
    val p=GeoPoint(row.optDouble("c"),row.optDouble("d"))
    val name=row.optString("b").trim().take(90)
    val area=row.optString("e").trim().take(50)
    if(!p.valid || p.lat !in 0.5..7.6 || p.lon !in 98.0..120.2 || area.length<3 || name.isEmpty())return@mapNotNull null
    val status=row.optString("n")
    val height=row.optDouble("m").takeIf(Double::isFinite)
    val reading=if(status in setOf("Normal","Alert","Warning","Danger") && height!=null)stamp(row.optString("q")) else null
    Station(name,area,p,status,reading,height)
}.toList()

internal fun forecasts(array:JSONArray):List<Prediction> = array.rows().mapNotNull{row->
    val loc=row.optJSONObject("location")?:return@mapNotNull null
    if(!loc.optString("location_id").startsWith("Ds"))return@mapNotNull null
    val day=runCatching{LocalDate.parse(row.optString("date"))}.getOrNull()?:return@mapNotNull null
    val slots=listOf("morning","afternoon","night").map{row.optString(it+"_forecast").take(130)}
    val low=row.optLong("min_temp").toInt()
    val high=row.optLong("max_temp").toInt()
    if(low !in 1..50 || high !in low..55 || slots.any{it.isBlank()})return@mapNotNull null
    Prediction(loc.optString("location_name"),day,slots,low,high)
}.toList()

internal fun floodBulletins(array:JSONArray):List<FloodBulletin>{
    val visible=array.rows().filter{it.optString("hide")!="1"}.toList()
    val result=visible.groupBy{it.optString("POI")+"|"+it.optString("State")}.values.mapNotNull{group->
        val item=group.maxByOrNull{stamp(it.optString("MessageDT"))?:LocalDateTime.MIN}?:return@mapNotNull null
        if(item.optString("NotificationTypeCode") !in setOf("NT_2D","NT_UP","NT_7D"))return@mapNotNull null
        val from=stamp(item.optString("EstimatedDT"))?:return@mapNotNull null
        val until=stamp(item.optString("EstimatedEndDT"))?:return@mapNotNull null
        val area=item.optString("POI").take(160)
        if(area.isBlank() || until<=from)return@mapNotNull null
        FloodBulletin(area,item.optString("State").take(50),from,until)
    }
    require(visible.none{it.optString("NotificationTypeCode") in setOf("NT_2D","NT_UP","NT_7D")} ||
        result.isNotEmpty() || visible.any{it.optString("NotificationTypeCode") in setOf("NT_RC","NT_NF","NT_TM")})
    return result
}
internal fun Station.current(at:LocalDateTime)=reading!=null && !reading.isAfter(at) && !reading.isBefore(at.minusMinutes(45))
internal fun nearDistrict(point:GeoPoint,stations:List<Station>):String?{
    val close=stations.asSequence().filter{kotlin.math.abs(it.point.lat-point.lat)<.13 && kotlin.math.abs(it.point.lon-point.lon)<.13}
        .map{it.district to RouteProgress.distance(it.point,point)}.filter{it.second<=12}.sortedBy{it.second}.take(4).toList()
    val first=close.firstOrNull()?:return null
    return first.first.takeUnless{close.any{it.first!=first.first && it.second-first.second<1.5}}
}
internal fun mentionsArea(text:String,area:String)=area.length>=3 &&
    Regex("(?i)(?<![\\p{L}\\p{N}])"+Regex.escape(area)+"(?![\\p{L}\\p{N}])").containsMatchIn(text)
internal fun forecastLabel(text:String)=when{
    text.contains("ribut petir",true)->"Thunderstorms"
    text.contains("tiada hujan",true)->"No rain forecast"
    text.contains("hujan",true)->"Rain forecast"
    else->text
}

internal data class Tariff(val plaza:String,val sen:Int,val from:LocalDate,val until:LocalDate)
internal fun rates(data:JSONObject):List<Tariff>{
    require(data.optLong("schema")==1L && data.optString("currency")=="MYR" && data.optLong("class")==1L)
    val rows=data.optJSONArray("rates")?:error("Missing rates")
    require(rows.length() in 1..600)
    val list=rows.rows().map{r->
        val name=r.optString("plaza").trim()
        val sen=r.optLong("sen")
        val from=LocalDate.parse(r.optString("from"))
        val until=LocalDate.parse(r.optString("until"))
        require(name.length in 2..70 && sen in 1..50000 && until>=from)
        Tariff(name,sen.toInt(),from,until)
    }.toList()
    require(list.size==rows.length() && list.distinctBy{it.plaza.lowercase()}.size==list.size)
    return list
}
internal fun fareFor(table:List<Tariff>,plaza:String,date:LocalDate):String?{
    val name=plaza.lowercase().removePrefix("plaza tol ").removeSuffix(" toll plaza").trim()
    val row=table.singleOrNull{it.plaza.equals(name,true) && date in it.from..it.until}?:return null
    return "Class 1 · RM "+String.format(java.util.Locale.ROOT,"%.2f",row.sen/100.0)
}
