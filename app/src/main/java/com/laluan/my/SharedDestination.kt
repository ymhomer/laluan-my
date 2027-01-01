package com.laluan.my

import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLDecoder
import java.util.Locale

/** Interprets user-shared location text and map links; never reads a maps page or place database. */
internal object SharedDestination {
    data class Result(val point: GeoPoint? = null, val label: String = "Shared location", val query: String? = null, val link: String? = null, val approximate: Boolean = false, val start: GeoPoint? = null, val startLabel: String? = null)
    private val decimal = Regex("(?<![\\d.])([+-]?\\d{1,2}(?:\\.\\d+)?)[,，]\\s*([+-]?\\d{1,3}(?:\\.\\d+)?)(?![\\d.])")
    private val dms = Regex("(\\d{1,3})\\s*[°º]\\s*(\\d{1,2})\\s*['′’]\\s*(\\d{1,2}(?:\\.\\d+)?)\\s*[\"″”]\\s*([NSEW])",RegexOption.IGNORE_CASE)
    private val urls = Regex("https://[^\\s<>]+",RegexOption.IGNORE_CASE)
    private val dataPoint = Regex("!3d(-?\\d+(?:\\.\\d+)?)!4d(-?\\d+(?:\\.\\d+)?)")
    private val cameraPoint = Regex("@(-?\\d+(?:\\.\\d+)?),(-?\\d+(?:\\.\\d+)?)")

    private fun coord(lat: Double?, lon: Double?): GeoPoint? {
        if (lat == null || lon == null || !lat.isFinite() || !lon.isFinite() || lat !in -85.0..85.0 || lon !in -180.0..180.0) return null
        return GeoPoint(lat,lon)
    }
    private fun numberPair(value: String): GeoPoint? {
        val match=decimal.find(value)?:return null
        return coord(match.groupValues[1].toDoubleOrNull(),match.groupValues[2].toDoubleOrNull())
    }
    private fun degreesPoint(text:String):GeoPoint?{
        var lat:Double?=null
        var lon:Double?=null
        for(match in dms.findAll(text)){
            val degree=match.groupValues[1].toDouble()
            val minute=match.groupValues[2].toDouble()
            val second=match.groupValues[3].toDouble()
            if(minute>=60 || second>=60)continue
            val direction=match.groupValues[4].uppercase(Locale.ROOT)
            val signed=(degree+minute/60+second/3600)*(if(direction in listOf("S","W"))-1 else 1)
            if(direction in listOf("N","S"))lat=signed else lon=signed
        }
        return coord(lat,lon)
    }
    private fun decoded(value: String)=try{URLDecoder.decode(value,"UTF-8")}catch(_:Exception){value}
    private fun queryParams(uri:URI):Map<String,String> =
        uri.rawQuery.orEmpty().split('&').mapNotNull{pair->
            val split=pair.split('=',limit=2)
            if(split.size==2)decoded(split[0]) to decoded(split[1]) else null
        }.toMap()
    private fun allowed(uri:URI):Boolean{
        val host=uri.host?.lowercase(Locale.ROOT)?:return false
        if(uri.scheme!="https" || uri.userInfo!=null || uri.port !in listOf(-1,443))return false
        return when(host){
            "maps.app.goo.gl"->true
            "goo.gl"->uri.path.orEmpty().startsWith("/maps/")
            "google.com","www.google.com","google.com.my","www.google.com.my"->uri.path.orEmpty().startsWith("/maps")
            "maps.google.com","maps.google.com.my"->true
            else->false
        }
    }
    private fun geographic(value:String):Result?{
        if(!value.startsWith("geo:",true))return null
        val body=value.substringAfter(':')
        val base=body.substringBefore('?').substringBefore(';')
        val query=body.substringAfter("q=","").substringBefore('&').let(::decoded)
        val target=numberPair(query)
        if(target!=null)return Result(point=target,label="Shared coordinates")
        if(query.isNotBlank())return Result(query=query,label=query.take(100))
        val point=numberPair(base)?:return null
        return Result(point=point,label="Shared coordinates")
    }
    fun appearsToBeLocation(value:String):Boolean =
        value.startsWith("geo:",true)||urls.find(value)?.value?.let{runCatching{allowed(URI(it.trimEnd('.',')',']')))}.getOrDefault(false)}==true||dms.containsMatchIn(value)
    fun parse(text:String):Result?{
        val clean=text.trim().take(4096)
        if(clean.isBlank())return null
        geographic(clean)?.let{return it}
        val textWithoutLinks=urls.replace(clean,"").trim()
        val title=textWithoutLinks.lineSequence().map{it.trim()}.firstOrNull{it.isNotBlank()&&!dms.containsMatchIn(it)&&numberPair(it)==null&&PlusCode.parse(it)==null}?.take(100)
        val label=title?:"Shared coordinates"
        degreesPoint(textWithoutLinks)?.let{return Result(point=it,label=label)}
        numberPair(textWithoutLinks)?.let{return Result(point=it,label=label)}
        for(line in textWithoutLinks.lines()){
            val code=PlusCode.parse(line.trim())?:continue
            return if(code.full)Result(point=PlusCode.decode(code.code),label=code.code)else Result(query=line.trim(),label=code.code)
        }
        for(match in urls.findAll(clean)){
            val link=match.value.trimEnd('.',')',']')
            val uri=runCatching{URI(link)}.getOrNull()?:continue
            if(!allowed(uri))continue
            parseUrl(uri,title)?.let{return it}
            if(uri.host in listOf("goo.gl","maps.app.goo.gl"))return Result(label=title?:"Shared map link",query=title,link=uri.toASCIIString())
        }
        return if(textWithoutLinks.isNotBlank()&&textWithoutLinks.length<=250&&urls.find(clean)==null)Result(label=textWithoutLinks.take(100),query=textWithoutLinks.replace('\n',' ')) else null
    }
    private fun parseUrl(uri:URI,title:String?=null):Result?{
        if(!allowed(uri))return null
        val params=queryParams(uri)
        val path=decoded(uri.rawPath.orEmpty())
        val isDirections=path.startsWith("/maps/dir")
        val q=params["destination"]?:params["query"]?:params["q"]?:params["daddr"]
        if (isDirections) {
            val parts = path.substringAfter("/maps/dir/", "").split('/').takeWhile { !it.startsWith("data=") && !it.startsWith("@") }
            val points = dataPoint.findAll(path).mapNotNull {
                coord(it.groupValues[1].toDoubleOrNull(),it.groupValues[2].toDoubleOrNull())
            }.toList()
            if (parts.size == 2 && points.size == 2 && parts.none { it.isBlank() }) {
                return Result(point=points.last(), label=parts.last().take(100),
                    start=points.first(), startLabel=parts.first().take(100))
            }
            if (params["waypoints"].isNullOrBlank() && q!=null) {
                val start = params["origin"]?.let(::numberPair)
                val end = numberPair(q)
                if (start!=null && end!=null) return Result(point=end,label=q.take(100),start=start,startLabel=params["origin"])
            }
        }
        if(q!=null){
            val point=numberPair(q)?:degreesPoint(q)
            if(point!=null)return Result(point=point,label=title?:"Shared coordinates")
            val code=PlusCode.parse(q)
            if(code?.full==true)return Result(point=PlusCode.decode(code.code),label=title?:code.code)
            if(isDirections)return Result(label=title?:q.take(100),query=q)
        }
        val name=path.substringAfter("/place/","").substringBefore('/').replace('+',' ').takeIf{it.isNotBlank()}
        val textLabel=title?:name?:q?.take(100)?:"Shared location"
        if(!isDirections){
            val points=dataPoint.findAll(decoded(uri.toASCIIString())).mapNotNull{
                coord(it.groupValues[1].toDoubleOrNull(),it.groupValues[2].toDoubleOrNull())
            }.distinct().toList()
            if(points.size==1)return Result(point=points.first(),label=textLabel)
            if(points.size>1)return Result(label=textLabel,query=name?:q?:title)
            val namedCoordinates=name?.let{numberPair(it)?:degreesPoint(it)}
            if(namedCoordinates!=null)return Result(point=namedCoordinates,label=textLabel)
            val camera=cameraPoint.find(path)?.let{coord(it.groupValues[1].toDoubleOrNull(),it.groupValues[2].toDoubleOrNull())}
                ?:params["ll"]?.let(::numberPair)?:params["center"]?.let(::numberPair)
            if(camera!=null)return Result(point=camera,label=textLabel,approximate=true)
        }
        return if(!q.isNullOrBlank()||!name.isNullOrBlank())Result(label=textLabel,query=q?:name)else null
    }

    /** Follows only explicit HTTPS map redirects from a user-shared shortened link. */
    fun expand(result:Result):Result?{
        val link=result.link?:return result
        var current=runCatching{URI(link)}.getOrNull()?:return null
        repeat(6){
            if(!allowed(current))return null
            parseUrl(current,result.query)?.let{return it}
            val connection=URL(current.toASCIIString()).openConnection() as HttpURLConnection
            connection.instanceFollowRedirects=false;connection.connectTimeout=7000;connection.readTimeout=7000
            connection.setRequestProperty("User-Agent","LaluanMY/0.9.4-alpha.1")
            try{
                if(connection.responseCode !in 300..399)return null
                val next=connection.getHeaderField("Location")?:return null
                current=current.resolve(next)
            }finally{connection.disconnect()}
        }
        return parseUrl(current,result.query)
    }
}
