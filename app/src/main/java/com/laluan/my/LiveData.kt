package com.laluan.my

import java.time.*
import java.time.format.DateTimeFormatter
import org.json.JSONArray
import org.json.JSONObject

internal data class Station(val name:String,val district:String,val point:GeoPoint,val level:String,
                            val reading:LocalDateTime?,val metres:Double?,val state:String="")
internal data class Prediction(val district:String,val date:LocalDate,val slots:List<String>,val low:Int,val high:Int){
    // MET gives day periods, not hour-by-hour measurements. Do not use tonight for pre-dawn.
    fun slot(hour:Int)=when(hour){in 6..11->0;in 12..18->1;in 19..23->2;else->null}
    fun period(hour:Int)=slot(hour)?.let{slots[it]}.orEmpty()
}
internal data class FloodBulletin(val area:String,val state:String,val start:LocalDateTime,val end:LocalDateTime)
internal val shortTime:DateTimeFormatter=DateTimeFormatter.ofPattern("dd/MM HH:mm")
private val formats=listOf("dd/MM/uuuu HH:mm","dd/MM/uuuu HH:mm:ss","uuuu-MM-dd HH:mm:ss","uuuu-MM-dd HH:mm")
    .map{DateTimeFormatter.ofPattern(it).withResolverStyle(java.time.format.ResolverStyle.STRICT)}+DateTimeFormatter.ISO_LOCAL_DATE_TIME
private fun stamp(raw:String):LocalDateTime?=if(raw.isBlank())null else formats.firstNotNullOfOrNull{runCatching{LocalDateTime.parse(raw,it)}.getOrNull()}
private fun JSONArray.rows()=(0 until length()).asSequence().mapNotNull{optJSONObject(it)}

private val testStation=Regex("""(?i)\b(mockup|tapak pengujian|proof of concept|stesen ujian|test station)\b""")
internal fun stations(array:JSONArray):List<Station> = array.rows().mapNotNull{row->
    val p=GeoPoint(row.optDouble("c"),row.optDouble("d"))
    val name=row.optString("b").trim().take(90)
    if(testStation.containsMatchIn(name))return@mapNotNull null
    val state=row.optString("f").trim().uppercase().removePrefix("WILAYAH PERSEKUTUAN ")
    val area=canonicalArea(row.optString("e").trim().take(50),state)
    if(!p.valid || p.lat !in 0.5..7.6 || p.lon !in 98.0..120.2 || area.length<3 || name.isEmpty())return@mapNotNull null
    val status=row.optString("n")
    val height=row.optDouble("m").takeIf{it.isFinite() && it != -9999.0}
    val reading=if(status in setOf("Normal","Alert","Warning","Danger") && height!=null)stamp(row.optString("q")) else null
    Station(name,area,p,status,reading,height,state)
}.toList()

internal fun forecasts(array:JSONArray):List<Prediction> = array.rows().mapNotNull{row->
    val loc=row.optJSONObject("location")?:return@mapNotNull null
    if(!loc.optString("location_id").startsWith("Ds"))return@mapNotNull null
    val day=runCatching{LocalDate.parse(row.optString("date"))}.getOrNull()?:return@mapNotNull null
    val slots=listOf("morning","afternoon","night").map{row.optString(it+"_forecast").take(130)}
    val low=row.optString("min_temp").toIntOrNull()?:return@mapNotNull null
    val high=row.optString("max_temp").toIntOrNull()?:return@mapNotNull null
    if(low !in 1..50 || high !in low..55 || slots.any{it.isBlank() || it=="null"} || loc.optString("location_name").isBlank())return@mapNotNull null
    Prediction(loc.optString("location_name"),day,slots,low,high)
}.toList()

internal fun floodBulletins(array:JSONArray):List<FloodBulletin>{
    val visible=array.rows().filter{it.optString("hide").lowercase() !in setOf("1","true")}.toList()
    require(array.rows().count()==array.length())
    val active=setOf("NT_2D","NT_UP","NT_7D")
    val cancelled=setOf("NT_RC","NT_NF","NT_TM")
    require(visible.all{it.optString("NotificationTypeCode").isNotBlank()})
    val result=visible.groupBy{(it.optString("POI").trim()+"|"+it.optString("State").trim()).lowercase()}.values.mapNotNull{group->
        if(group.any{it.optString("NotificationTypeCode") in cancelled && stamp(it.optString("MessageDT"))==null})return@mapNotNull null
        val last=group.mapNotNull{stamp(it.optString("MessageDT"))}.maxOrNull()?:return@mapNotNull null
        val latest=group.filter{stamp(it.optString("MessageDT"))==last}
        if(latest.any{it.optString("NotificationTypeCode") !in active})return@mapNotNull null
        val item=latest.first()
        val from=stamp(item.optString("EstimatedDT"))?:return@mapNotNull null
        val until=stamp(item.optString("EstimatedEndDT"))?:return@mapNotNull null
        val area=item.optString("POI").take(160)
        if(area.isBlank() || until<=from)return@mapNotNull null
        FloodBulletin(area,item.optString("State").take(50),from,until)
    }
    require(visible.none{it.optString("NotificationTypeCode") in active} ||
        result.isNotEmpty() || visible.any{it.optString("NotificationTypeCode") in cancelled})
    return result
}
internal fun Station.current(at:LocalDateTime)=reading!=null && !reading.isAfter(at) && !reading.isBefore(at.minusMinutes(45))
private fun canonicalArea(area:String,state:String)=when(area.lowercase()){
    "cameron highlands"->"Tanah Tinggi Cameron"
    "timur laut pulau pinang"->"Timur Laut"
    "barat daya pulau pinang"->"Barat Daya"
    "larut matang dan selama"->"Larut, Matang Dan Selama"
    "pulau langkawi"->"Langkawi"
    "kangar","padang besar","arau"->if(state=="PERLIS")"Perlis" else area
    else->area
}
internal fun nearStation(point:GeoPoint,stations:List<Station>):Station?{
    val close=stations.asSequence().filter{kotlin.math.abs(it.point.lat-point.lat)<.13 && kotlin.math.abs(it.point.lon-point.lon)<.13}
        .map{it to RouteProgress.distance(it.point,point)}.filter{it.second<=13.5}.toList()
    val first=close.minByOrNull{it.second}?:return null
    if(first.second>12)return null
    return first.first.takeUnless{close.any{(station,km)->km-first.second<1.5 &&
        (!station.district.equals(first.first.district,true) || station.state!=first.first.state)}}
}
internal fun nearDistrict(point:GeoPoint,stations:List<Station>)=nearStation(point,stations)?.district
internal fun mentionsArea(text:String,area:String)=area.length>=3 &&
    Regex("(?i)(?<![\\p{L}\\p{N}])"+Regex.escape(area)+"(?![\\p{L}\\p{N}])").containsMatchIn(text)
internal fun forecastLabel(text:String)=when{
    text.startsWith("ribut petir",true)->"Thunderstorms"
    text.equals("tiada hujan",true)->"No rain forecast"
    text.startsWith("hujan",true)->"Rain forecast"
    text.equals("Mendung",true)->"Overcast"
    text.equals("Berangin",true)->"Windy"
    else->text
}

// Keep the coverage qualifier. An unknown phrase stays in the source language.
internal fun forecastTerms(text:String):List<String>{
    val label=forecastLabel(text)
    if(label!="Thunderstorms" && label!="Rain forecast")return listOf(label)
    val tail=text.lowercase().removePrefix("ribut petir").removePrefix("hujan").trim()
    val coverage=when(tail.substringBefore(" di kawasan ")){
        ""->null
        "di satu dua tempat"->"Isolated"
        "di beberapa tempat"->"Scattered"
        "di kebanyakan tempat"->"Most areas"
        "menyeluruh"->"Widespread"
        else->return listOf(text)
    }
    val area=when(tail.substringAfter(" di kawasan ","")){
        ""->null
        "pantai"->"Coastal areas"
        "pedalaman"->"Inland areas"
        else->return listOf(text)
    }
    return listOfNotNull(label,coverage,area)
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
