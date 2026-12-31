package com.laluan.my

import org.json.JSONArray

internal data class Door(val point:GeoPoint,val number:String,val street:String,val postcode:String="",
                         val area:String="",val entry:Boolean=false,val estimated:Boolean=false)

internal fun mappedDoors(elements:JSONArray):List<Door> =
    (0 until elements.length()).mapNotNull{i->
        val obj=elements.optJSONObject(i)?:return@mapNotNull null
        val tags=obj.optJSONObject("tags")?:return@mapNotNull null
        val number=tags.optString("addr:housenumber").trim()
        if(!number.matches(Regex("[0-9]{1,6}[a-zA-Z]?(?:[-/][0-9A-Za-z]{1,5})?")))return@mapNotNull null
        val centre=obj.optJSONObject("center")?:obj
        val point=GeoPoint(centre.optDouble("lat"),centre.optDouble("lon"))
        if(!point.valid)return@mapNotNull null
        val entry=tags.optString("entrance") in setOf("yes","main","staircase") &&
            tags.optString("access") !in setOf("no","private")
        Door(point,number,tags.optString("addr:street"),tags.optString("addr:postcode"),
            listOf("suburb","city","district","state").map{tags.optString("addr:"+it)}.filter{it.isNotBlank()}.joinToString(", "),entry)
    }.sortedByDescending{it.entry}

// Estimate only a single missing unit within a short, consistently numbered row.
internal fun estimateDoor(target:Int,points:List<Door>):Door? {
    if(target !in 5..Int.MAX_VALUE-4 || points.any{it.number.toIntOrNull()==target})return null
    val row=listOf(-4,-2,2,4).map{delta->
        val matches=points.filter{it.number.toIntOrNull()==target+delta}
        val point=matches.firstOrNull()?:return null
        if(matches.any{RouteProgress.distance(it.point,point.point)>.012})return null
        point
    }
    if(row.any{it.street.isBlank()} || row.map{PlaceSearch.normalizedQuery(it.street)}.distinct().size!=1 ||
        row.map{it.postcode}.distinct().size!=1 || row.map{it.area}.distinct().size!=1)return null
    val (a,b,c,d)=row.map{it.point}
    val whole=RouteProgress.distance(a,d)
    if(whole !in .018.. .125)return null
    val spacing=whole/4
    val length=listOf(RouteProgress.distance(a,b),RouteProgress.distance(b,c)/2,RouteProgress.distance(c,d))
    if(length.any{it/spacing !in .80..1.20} || length.sum()+length[1]>whole*1.018)return null
    return row[1].copy(point=GeoPoint((b.lat+c.lat)/2,(b.lon+c.lon)/2),number=target.toString(),entry=false,estimated=true)
}
