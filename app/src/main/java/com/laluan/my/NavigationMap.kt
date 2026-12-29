package com.laluan.my

import android.content.Context
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.os.Bundle
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.*
import org.maplibre.android.style.sources.GeoJsonSource
import kotlin.math.roundToInt

/** Owns the MapLibre view and its lifecycle; route state remains in the trip controller. */
internal data class MapManeuver(val point:GeoPoint,val symbol:String,val exit:Int=0)

internal class NavigationMap(context: Context) : FrameLayout(context) {
    private val view: MapView
    private var renderer: MapLibreMap? = null
    private var loadedStyle: Style? = null
    private val lifecycle:MapLifecycle
    private val closed get()=lifecycle.closed
    private val paused get()=!lifecycle.resumed
    private var stylePending=false
    private var overlaysPending=false
    private val styleTimeout=Runnable {
        if(!paused && loadedStyle==null && status=="Loading map")status="Map unavailable · retry"
    }
    private var desiredCamera = CameraPosition.Builder().target(LatLng(3.035,101.445)).zoom(12.0).build()
    private var pendingFit: List<GeoPoint>? = null
    private var followPerspective = false
    private var drivingTop=0
    private var drivingBottom=0
    private var drivingLeft=0
    private var drivingLevel=16.0
    private var drivingTilt=43.0
    fun fitLimit(latitude:Double,metres:Double):Double {
        val density=resources.displayMetrics.density
        val availableHeight=(height-drivingTop-drivingBottom).coerceAtLeast(0)/density
        val availableWidth=(width-drivingLeft).coerceAtLeast(0)/density
        val usable=kotlin.math.min(availableHeight*.58,availableWidth*.43)-22
        if(usable<20)return 15.0
        // MapLibre world width is 512 logical pixels at zoom zero.
        return kotlin.math.log2(78271.5*kotlin.math.cos(Math.toRadians(latitude))*usable/(metres+18)).coerceIn(11.0,19.0)
    }
    fun setDrivingInsets(top:Int?=null,bottom:Int?=null,left:Int?=null){
        val old=Triple(drivingTop,drivingBottom,drivingLeft)
        drivingTop=top?:drivingTop;drivingBottom=bottom?:drivingBottom;drivingLeft=left?:drivingLeft
        if(old!=Triple(drivingTop,drivingBottom,drivingLeft) && driving && followPerspective)applyDrivingCamera(false)
    }
    private var sheetWidth=0f
    private var sheetHeight=0f
    private var sheetRight=false
    fun setSheetInsets(widthFraction:Float,heightFraction:Float,right:Boolean){
        if(sheetWidth==widthFraction && sheetHeight==heightFraction && right==sheetRight)return
        sheetWidth=widthFraction
        sheetHeight=heightFraction
        sheetRight=right
        if(driving && followPerspective && !closed)applyDrivingCamera(false)
    }
    private fun applyDrivingCamera(animate:Boolean){
        val point=desiredCamera.target?:return
        val h=height.coerceAtLeast(1).toDouble()
        val w=width.coerceAtLeast(1).toDouble()
        val landscape=w>h*1.2
        val top=if(sheetWidth>0 || sheetHeight>.65f)0.0 else drivingTop.toDouble().coerceIn(0.0,h*.30)
        val bottom=if(sheetHeight>0)h*sheetHeight else drivingBottom.toDouble().coerceIn(0.0,h*.30)
        val left=if(sheetWidth>0)if(sheetRight)0.0 else w*sheetWidth else drivingLeft.toDouble().coerceIn(0.0,w*.45)
        val extra=(h-top-bottom)*(if(landscape).32 else .30)
        val right=if(sheetWidth>0)if(sheetRight)w*sheetWidth else 0.0 else if(landscape)(resources.displayMetrics.density*55).toDouble().coerceAtMost(w*.13)else 0.0
        val compact=height/resources.displayMetrics.density<330f
        val level=(drivingLevel-(if(compact).45 else 0.0)-(if(landscape).15 else 0.0)).coerceIn(5.0,19.0)
        applyCamera(CameraPosition.Builder().target(point).zoom(level).bearing(desiredCamera.bearing).tilt(if(compact)minOf(34.0,drivingTilt) else drivingTilt).padding(left,top+extra,right,bottom).build(),animate)
    }
    private var lastRenderedRoute: List<GeoPoint>? = null
    private var lastRenderedFuture: List<GeoPoint>? = null
    private var lastRenderedPosition: GeoPoint? = null
    private var lastRenderedDestination: GeoPoint? = null
    var status by mutableStateOf("Loading map")
        private set
    var center by mutableStateOf(GeoPoint(3.035,101.445))
        private set
    val zoom: Int get() = (renderer?.cameraPosition?.zoom ?: desiredCamera.zoom).roundToInt()
    var gps: GeoPoint? = null
    var destination: GeoPoint? = null
    var route: List<GeoPoint> by mutableStateOf(emptyList())
    var remainingRoute: List<GeoPoint>? = null
    var guidancePosition: GeoPoint? = null
    var routeUncertain = false
    var approach: Pair<GeoPoint,GeoPoint>? = null
    var driving = false
    var courseBearing: Float? = null
    var onPointSelected: ((GeoPoint)->Unit)? = null
    var onInteraction: (() -> Unit)? = null
    var onViewportIdle: ((GeoPoint,Int)->Unit)?=null
    private var signalLocations=emptyList<GeoPoint>()
    private var highlightedSignals=emptyList<GeoPoint>()
    private var upcomingManeuvers=emptyList<MapManeuver>()


    data class PersonalMarker(val id:String,val point:GeoPoint,val kind:String)
    private var personalMarkers=emptyList<PersonalMarker>()
    var onPersonalMarker:((String)->Unit)?=null
    private var dayStyle=ComponentUpdates.defaults.day
    private var nightStyle=ComponentUpdates.defaults.night
    fun setStyleSources(day:String,night:String){
        if(dayStyle==day && nightStyle==night)return
        dayStyle=day;nightStyle=night;loadStyle()
    }
    fun setPersonalMarkers(markers:List<PersonalMarker>){
        if(markers==personalMarkers)return
        personalMarkers=markers;renderPersonal()
    }
    private fun renderPersonal(){
        if(paused)return
        val style=loadedStyle?:return
        val points=JSONArray()
        if(!driving && summary==null && sharedStart==null)personalMarkers.forEach{marker->
            if(zoom<11 && marker.kind!="park")return@forEach
            points.put(JSONObject(point(marker.point)).put("properties",JSONObject().put("id",marker.id).put("kind",marker.kind)))
        }
        style.getSourceAs<GeoJsonSource>("personal")?.setGeoJson(JSONObject().put("type","FeatureCollection").put("features",points).toString())
    }
    private fun personalIcon(kind:String):Bitmap{
        val bitmap=createBitmap(64,64,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(bitmap)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color=Color.WHITE;canvas.drawCircle(32f,32f,30f,paint)
        paint.color=when(kind){"park"->Color.rgb(89,63,171);"home"->Color.rgb(21,101,192);"work"->Color.rgb(29,118,110);"favorite"->Color.rgb(184,126,22);else->Color.rgb(104,119,132)}
        canvas.drawCircle(32f,32f,26f,paint)
        paint.color=Color.WHITE;paint.strokeWidth=4f;paint.strokeCap=Paint.Cap.ROUND
        when(kind){
            "park"->{paint.textSize=41f;paint.isFakeBoldText=true;paint.textAlign=Paint.Align.CENTER;canvas.drawText("P",32f,46f,paint)}
            "home"->{val roof=Path().apply{moveTo(14f,31f);lineTo(32f,15f);lineTo(50f,31f);close()};canvas.drawPath(roof,paint);canvas.drawRect(20f,30f,44f,46f,paint);paint.color=Color.rgb(21,101,192);canvas.drawRect(29f,36f,35f,46f,paint)}
            "work"->{canvas.drawRoundRect(14f,25f,50f,46f,4f,4f,paint);paint.style=Paint.Style.STROKE;canvas.drawRoundRect(25f,18f,39f,30f,3f,3f,paint)}
            "favorite"->{val star=Path();for(i in 0..9){val a=Math.PI*i/5-Math.PI/2;val r=if(i%2==0)18f else 8f;val x=(32+r*kotlin.math.cos(a)).toFloat();val y=(32+r*kotlin.math.sin(a)).toFloat();if(i==0)star.moveTo(x,y)else star.lineTo(x,y)};star.close();canvas.drawPath(star,paint)}
            else->{paint.style=Paint.Style.STROKE;canvas.drawCircle(32f,32f,16f,paint);canvas.drawLine(32f,32f,32f,22f,paint);canvas.drawLine(32f,32f,40f,36f,paint)}
        }
        return bitmap
    }
    private var sharedStart: GeoPoint? = null
    fun showSharedStart(start:GeoPoint?){
        sharedStart=start
        renderHistory()
        renderRoute()
    }
    private var summary: TripSummary? = null
    var onEmptyClick:(()->Unit)?=null
    var onAlternativeClick:((Int)->Unit)?=null
    private var alternatives=emptyMap<Int,List<GeoPoint>>()
    fun setAlternatives(paths:Map<Int,List<GeoPoint>>){
        if(alternatives==paths)return
        alternatives=paths
        renderAlternatives()
    }
    private fun renderAlternatives(){
        if(paused){overlaysPending=true;return}
        val source=loadedStyle?.getSourceAs<GeoJsonSource>("alternatives")?:return
        val features=JSONArray()
        alternatives.forEach{(index,path)->
            val coordinates=JSONArray()
            path.forEach{coordinates.put(coord(it))}
            features.put(JSONObject().put("type","Feature")
                .put("properties",JSONObject().put("option",index.toString()))
                .put("geometry",JSONObject().put("type","LineString").put("coordinates",coordinates)))
        }
        source.setGeoJson(JSONObject().put("type","FeatureCollection").put("features",features).toString())
    }
    var onResultClick:((Int)->Unit)?=null
    var tollSegments=emptyList<RoadSpan>()
    var tollTracker:RouteProgress?=null
    var tollProgress=0.0
    private var doorPoints=emptyList<Door>()
    fun numbers(points:List<Door>){
        if(doorPoints==points)return
        doorPoints=points
        loadedStyle?.let(::drawNumbers)
    }
    private fun drawNumbers(style:Style){
        val features=JSONArray()
        doorPoints.forEach{d->
            val label=JSONObject().put("number",d.number)
            features.put(JSONObject(point(d.point)).put("properties",label))
        }
        style.getSourceAs<GeoJsonSource>("doors")?.setGeoJson(JSONObject().put("type","FeatureCollection").put("features",features).toString())
    }
    private var renderedPaid=""
    private var cachedPaid:List<RoadSpan>?=null
    private var cachedTracker:RouteProgress?=null
    private var cachedStart=-1.0
    private var cachedEnd=-1.0
    private var bays=emptyList<GeoPoint>()
    private var groups=emptyList<List<Int>>()
    private var bayZoom=-1
    var onParkingClick:((GeoPoint)->Unit)?=null
    private var pinRevision=0

    fun parking(points:List<GeoPoint>){
        if(bays==points)return
        bays=points
        bayZoom=-1
        drawParking()
    }
    private fun drawParking(){
        val style=loadedStyle?:return
        if(paused || bayZoom==zoom)return
        bayZoom=zoom
        val metres=if(zoom>=19)0.0 else (36.0*156543.0/(1 shl zoom.coerceIn(0,22))).coerceIn(6.0,700.0)
        pinRevision++
        groups=groupedParking(bays,metres)
        val items=JSONArray()
        groups.forEachIndexed{i,group->
            val props=JSONObject().put("revision",pinRevision.toString()).put("group",i.toString()).put("label",if(group.size==1)"P" else "P"+group.size)
            items.put(JSONObject(point(bays[group.first()])).put("properties",props))
        }
        style.getSourceAs<GeoJsonSource>("parking")?.setGeoJson(JSONObject().put("type","FeatureCollection").put("features",items).toString())
    }
    private fun drawPaid(style:Style){
        val routeIndex=tollTracker
        val visible=routeIndex!=null && summary==null && route.isNotEmpty() && !routeUncertain
        val from=if(driving && visible)tollProgress else 0.0
        val until=if(!visible)0.0 else if(driving && followPerspective)from+6 else routeIndex!!.lengthKm
        if(cachedTracker===routeIndex && cachedPaid===tollSegments && cachedStart==from && cachedEnd==until)return
        cachedPaid=tollSegments
        cachedTracker=routeIndex
        cachedStart=from
        cachedEnd=until
        val lines=JSONArray()
        if(routeIndex!=null && visible){
            for(span in tollSegments){
                if(span.end<=from || span.start>=until)continue
                val section=routeIndex.highlight(maxOf(from,span.start),minOf(until,span.end))
                if(section.size>=2)lines.put(JSONArray().apply{section.forEach{put(coord(it))}})
            }
        }
        val data=if(lines.length()==0)emptyFeatures() else feature("MultiLineString",lines)
        if(data!=renderedPaid){
            style.getSourceAs<GeoJsonSource>("tolls")?.setGeoJson(data)
            renderedPaid=data
        }
    }

    private var resultPoints=emptyList<GeoPoint>()
    private var highlighted=-1

    fun setResults(points:List<GeoPoint>,selected:Int){
        if(resultPoints==points && highlighted==selected)return
        resultPoints=points
        highlighted=selected
        renderResults()
    }

    private fun renderResults(){
        if(paused){overlaysPending=true;return}
        val style=loadedStyle?:return
        val features=JSONArray()
        resultPoints.forEachIndexed{index,location->
            val properties=JSONObject().put("id",index.toString()).put("label",(index+1).toString())
            features.put(JSONObject(point(location)).put("properties",properties))
        }
        style.getSourceAs<GeoJsonSource>("results")?.setGeoJson(
            JSONObject().put("type","FeatureCollection").put("features",features).toString())
        style.getSourceAs<GeoJsonSource>("selected-result")?.setGeoJson(point(resultPoints.getOrNull(highlighted)))
    }

    var onArrivalClick: (() -> Unit)? = null
    private var liveMark: ArrivalMark? = null
    fun showArrival(mark:ArrivalMark?){
        liveMark=mark
        renderHistory()
    }
    private fun summaryPoints(trip:TripSummary)=trip.segments.flatten()+trip.stops+listOfNotNull(trip.arrival?.point,trip.finish)

    private fun tuneNight(style: Style) {
        fun fill(id: String, color: String) {
            style.getLayerAs<org.maplibre.android.style.layers.FillLayer>(id)?.setProperties(fillColor(color))
        }
        style.getLayerAs<org.maplibre.android.style.layers.BackgroundLayer>("background")?.setProperties(backgroundColor("#182B3D"))
        fill("water","#163E58")
        fill("landuse_residential","#203448")
        fill("landcover_wood","#21453F")
        fill("landuse_park","#27504B")
        fill("building","#2A4053")
        val roads = mapOf("highway_path" to "#506779", "highway_minor" to "#526B81",
            "highway_major_casing" to "#233746", "highway_major_inner" to "#8297A7",
            "highway_major_subtle" to "#60798E", "highway_motorway_casing" to "#233746",
            "highway_motorway_inner" to "#B5A279", "highway_motorway_subtle" to "#887D69")
        roads.forEach { (id,color) -> style.getLayerAs<LineLayer>(id)?.setProperties(lineColor(color)) }
        style.layers.filterIsInstance<SymbolLayer>().filter { it.id.startsWith("place_") || it.id.startsWith("highway_name") }
            .forEach { it.setProperties(textColor("#DCEBFA"), textHaloColor("#172738"), textHaloWidth(1.4f)) }
    }

    fun showSummary(trip: TripSummary?) {
        summary = trip
        renderPersonal()
        renderRoute()
        renderHistory()
        if (trip != null) fit(summaryPoints(trip))
        else {
            pendingFit = null
            gps?.let { focus(it,14) }
        }
    }

    private var plannedStops=emptyList<GeoPoint>()
    fun setPlannedStops(points:List<GeoPoint>){
        if(points==plannedStops)return
        plannedStops=points
        renderHistory()
    }

    private fun renderHistory() {
        if(paused){overlaysPending=true;return}
        val style = loadedStyle ?: return
        val trip = summary
        val mark=if(trip!=null)trip.arrival else liveMark
        style.getSourceAs<GeoJsonSource>("arrival-flag")?.setGeoJson(point(mark?.point))
        val paths = JSONArray()
        trip?.segments?.filter { it.size >= 2 }?.forEach { segment ->
            paths.put(JSONArray().apply { segment.forEach { put(coord(it)) } })
        }
        style.getSourceAs<GeoJsonSource>("history")?.setGeoJson(
            if (paths.length() == 0) emptyFeatures() else feature("MultiLineString",paths))
        val stops = JSONArray()
        (trip?.stops ?: plannedStops).forEachIndexed { index, location ->
            stops.put(JSONObject(point(location)).put("properties",JSONObject().put("sequence",(index+1).toString())))
        }
        style.getSourceAs<GeoJsonSource>("history-stops")?.setGeoJson(
            JSONObject().put("type","FeatureCollection").put("features",stops).toString())
        style.getSourceAs<GeoJsonSource>("history-start")?.setGeoJson(point(sharedStart ?: trip?.segments?.firstOrNull()?.firstOrNull()))
        style.getSourceAs<GeoJsonSource>("history-end")?.setGeoJson(point(trip?.finish ?: trip?.segments?.lastOrNull()?.lastOrNull()))
    }

    private var nightMode=false
    fun setNightMode(enabled:Boolean){
        if(nightMode==enabled)return
        nightMode=enabled
        loadStyle()
    }
    init {
        isFocusable=false
        descendantFocusability=FOCUS_BLOCK_DESCENDANTS
        MapLibre.getInstance(context)
        try{org.maplibre.android.offline.OfflineManager.getInstance(context).setMaximumAmbientCacheSize(96L*1024*1024,null)}catch(_:Exception){}

        view=MapView(context)
        lifecycle=MapLifecycle(view::onStart,::resumeView,view::onPause,view::onStop,view::onDestroy)
        addView(view,LayoutParams(-1,-1))
        view.onCreate(null)
        view.addOnDidFailLoadingMapListener { if(!closed && loadedStyle==null)status="Map unavailable · retry" }
        view.getMapAsync { map ->
            if(closed)return@getMapAsync
            renderer=map
            map.uiSettings.isCompassEnabled=false
            map.uiSettings.isLogoEnabled=false
            map.uiSettings.isAttributionEnabled=false // Shared Compose credit and map information sheet.
            map.addOnMapClickListener { coordinate ->
                if(loadedStyle==null)return@addOnMapClickListener false
                val screen=map.projection.toScreenLocation(coordinate)
                val pad=resources.displayMetrics.density*14
                val bounds=android.graphics.RectF(screen.x-pad,screen.y-pad,screen.x+pad,screen.y+pad)
                if(map.queryRenderedFeatures(bounds,"arrival-marker").isNotEmpty()){
                    onArrivalClick?.invoke()
                    return@addOnMapClickListener true
                }
                if(bays.isNotEmpty() && resultPoints.isEmpty()){
                    val group=map.queryRenderedFeatures(bounds,"parking-dots").firstOrNull()
                        ?.takeIf{it.getStringProperty("revision")==pinRevision.toString()}?.getStringProperty("group")?.toIntOrNull()?.let{groups.getOrNull(it)}
                    if(group!=null){
                        if(group.size>1 && zoom<20)focus(bays[group.first()],minOf(20,zoom+2))
                        else onParkingClick?.invoke(bays[group.first()])
                        return@addOnMapClickListener true
                    }
                }
                val result=map.queryRenderedFeatures(bounds,"result-dots").firstOrNull()?.getStringProperty("id")?.toIntOrNull()
                if(result!=null){
                    onResultClick?.invoke(result)
                    return@addOnMapClickListener true
                }
                if(alternatives.isNotEmpty() && map.queryRenderedFeatures(screen,"future-line").isEmpty()){
                    val hits=map.queryRenderedFeatures(bounds,"alternative-line")
                        .mapNotNull{it.getStringProperty("option")?.toIntOrNull()}.distinct()
                    val index=hits.singleOrNull()
                    if(index!=null && index in alternatives){
                        onAlternativeClick?.invoke(index)
                        return@addOnMapClickListener true
                    }
                }
                val hits=map.queryRenderedFeatures(map.projection.toScreenLocation(coordinate),"personal-park","personal-home","personal-work","personal-favorite","personal-recent")
                val id=hits.firstOrNull()?.getStringProperty("id")
                if(id!=null){onPersonalMarker?.invoke(id);true}else{onEmptyClick?.invoke();false}
            }
            map.addOnMapLongClickListener { point ->
                onPointSelected?.invoke(GeoPoint(point.latitude,point.longitude))
                true
            }
            map.addOnCameraMoveStartedListener { reason ->
                if(reason==MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE){followPerspective=false;onInteraction?.invoke();renderRoute()}
            }
            map.addOnCameraIdleListener {
                if(paused)return@addOnCameraIdleListener
                map.cameraPosition.target?.let{center=GeoPoint(it.latitude,it.longitude);if(!followPerspective)desiredCamera=map.cameraPosition;onViewportIdle?.invoke(center,zoom);renderPersonal();drawParking()}
            }
            if(!paused)map.moveCamera(CameraUpdateFactory.newCameraPosition(desiredCamera))
            loadStyle()
        }
    }
    private var styleRequest=0L
    private fun loadStyle(){
        if(closed)return
        val request=++styleRequest
        if(paused){stylePending=true;return}
        val map=renderer?:return
        stylePending=false
        removeCallbacks(styleTimeout)
        postDelayed(styleTimeout,15000L)
        status="Loading map";loadedStyle=null
        map.setStyle(Style.Builder().fromUri(if(nightMode)nightStyle else dayStyle)) { style ->
            if(closed || request!=styleRequest)return@setStyle
            if (nightMode) tuneNight(style)
            listOf("doors","parking","tolls","alternatives","arrival-flag","history","history-start","history-stops","history-end","trip","future","position","destination","signals","signals-ahead","personal","maneuvers","primary-turn","turn-stroke","results","selected-result").forEach { style.addSource(GeoJsonSource(it,emptyFeatures())) }
            style.addLayer(LineLayer("alternative-casing","alternatives").withProperties(
                lineColor(if(nightMode)"#10263D" else "#FFFFFF"),lineWidth(9f),
                lineCap(Property.LINE_CAP_ROUND),lineJoin(Property.LINE_JOIN_ROUND)))
            style.addLayer(LineLayer("alternative-line","alternatives").withProperties(
                lineColor(if(nightMode)"#A797DE" else "#7867AC"),lineWidth(5f),
                lineCap(Property.LINE_CAP_ROUND),lineJoin(Property.LINE_JOIN_ROUND)))
            style.addLayer(LineLayer("trip-line","trip").withProperties(lineColor(Color.rgb(151,166,178)),lineWidth(5f),lineCap(Property.LINE_CAP_ROUND),lineJoin(Property.LINE_JOIN_ROUND)))
            style.addLayer(LineLayer("future-outline","future").withProperties(lineColor(if(nightMode) Color.rgb(17,42,58) else Color.WHITE),lineWidth(11f),lineCap(Property.LINE_CAP_ROUND),lineJoin(Property.LINE_JOIN_ROUND)))
            style.addLayer(LineLayer("future-line","future").withProperties(lineColor(Color.rgb(21,101,192)),lineWidth(7f),lineCap(Property.LINE_CAP_ROUND),lineJoin(Property.LINE_JOIN_ROUND)))
            style.addLayer(LineLayer("toll-line","tolls").withProperties(lineColor("#9543D4"),lineWidth(7f),lineCap(Property.LINE_CAP_ROUND),lineJoin(Property.LINE_JOIN_ROUND)))
            style.addLayer(LineLayer("turn-edge","turn-stroke").withProperties(lineColor(Color.WHITE),lineWidth(12f),lineCap(Property.LINE_CAP_ROUND),lineJoin(Property.LINE_JOIN_ROUND)))
            style.addLayer(LineLayer("turn-core","turn-stroke").withProperties(lineColor("#008DDC"),lineWidth(8f),lineCap(Property.LINE_CAP_ROUND),lineJoin(Property.LINE_JOIN_ROUND)))
            style.addLayer(SymbolLayer("turn-chevrons","turn-stroke").withProperties(
                symbolPlacement(Property.SYMBOL_PLACEMENT_LINE),symbolSpacing(80f),textField("›"),textSize(18f),
                textColor(Color.WHITE),textKeepUpright(false),textAllowOverlap(true),textIgnorePlacement(true)))
            style.addLayer(CircleLayer("destination-dot","destination").withProperties(circleColor(Color.rgb(220,70,64)),circleRadius(8f),circleStrokeColor(Color.WHITE),circleStrokeWidth(3f)))
            style.addLayer(CircleLayer("position-halo","position").withProperties(circleColor(Color.rgb(21,101,192)),circleRadius(17f),circleOpacity(.17f)))
            style.addImage("signal-neutral",signalIcon(false))
            style.addImage("signal-highlight",signalIcon(true))
            style.addLayer(SymbolLayer("signal-points","signals").withProperties(iconImage("signal-neutral"),iconSize(.65f),iconAllowOverlap(false)))
            style.addLayer(SymbolLayer("signal-ahead-points","signals-ahead").withProperties(iconImage("signal-highlight"),iconSize(.85f),iconAllowOverlap(true)))
            listOf("↰","↱","↖","↗","↶","⟳","sharp-left","sharp-right").forEach{symbol->style.addImage("maneuver-$symbol",maneuverIcon(symbol))}
            style.addLayer(SymbolLayer("maneuver-points","maneuvers").withProperties(iconImage(org.maplibre.android.style.expressions.Expression.get("icon")),iconSize(.72f),iconAllowOverlap(false),iconPitchAlignment(Property.ICON_PITCH_ALIGNMENT_VIEWPORT)))
            style.addLayer(CircleLayer("turn-halo","primary-turn").withProperties(circleColor("#FFBF47"),circleRadius(0f),circleOpacity(.78f)))
            style.addLayer(SymbolLayer("primary-arrow","primary-turn").withProperties(iconImage(org.maplibre.android.style.expressions.Expression.get("icon")),
                iconAllowOverlap(true),iconIgnorePlacement(true),iconPitchAlignment(Property.ICON_PITCH_ALIGNMENT_VIEWPORT)))
            listOf("recent","favorite","work","home","park").forEach{kind->
                style.addImage("personal-$kind-icon",personalIcon(kind))
                val layer=SymbolLayer("personal-$kind","personal").withProperties(iconImage("personal-$kind-icon"),iconSize(if(kind=="park").82f else .65f),iconAllowOverlap(kind=="park"))
                layer.setFilter(org.maplibre.android.style.expressions.Expression.eq(org.maplibre.android.style.expressions.Expression.get("kind"),org.maplibre.android.style.expressions.Expression.literal(kind)))
                style.addLayer(layer)
            }
            style.addLayer(LineLayer("history-line","history").withProperties(
                lineColor(if(nightMode) "#58DCFF" else "#1269BB"), lineWidth(6f),
                lineJoin(Property.LINE_JOIN_ROUND), lineCap(Property.LINE_CAP_ROUND)))
            mapOf("history-start" to "#078667", "history-stops" to "#D9901A", "history-end" to "#DB4644").forEach { (id,color) ->
                style.addLayer(CircleLayer("$id-dot",id).withProperties(circleColor(color),
                    circleStrokeColor(Color.WHITE), circleStrokeWidth(2.5f), circleRadius(if(id=="history-end") 7f else 10f)))
            }
            listOf("history-start","history-end","history-stops").forEach { id ->
                val label=SymbolLayer("$id-label",id)
                label.setProperties(textSize(13f),textAllowOverlap(true),textIgnorePlacement(true),
                    textColor(Color.WHITE),textHaloColor("#122C44"),textHaloWidth(1.6f))
                if(id=="history-stops") label.setProperties(textField(org.maplibre.android.style.expressions.Expression.get("sequence")))
                else label.setProperties(textField(if(id=="history-start")"Start" else "End"),
                    textOffset(arrayOf(0f,if(id=="history-start") -1.6f else 1.6f)))
                style.addLayer(label)
            }
            val flag=createBitmap(64,64,Bitmap.Config.ARGB_8888)
            val canvas=Canvas(flag)
            val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.WHITE;strokeWidth=8f;strokeCap=Paint.Cap.ROUND}
            canvas.drawLine(13f,8f,13f,59f,paint)
            paint.color=Color.rgb(8,91,74);paint.strokeWidth=4f
            canvas.drawLine(13f,8f,13f,59f,paint)
            val banner=Path().apply{moveTo(13f,8f);lineTo(55f,8f);lineTo(44f,21f);lineTo(55f,34f);lineTo(13f,34f);close()}
            paint.color=Color.rgb(0,139,109);canvas.drawPath(banner,paint)
            paint.color=Color.WHITE;paint.style=Paint.Style.STROKE;paint.strokeWidth=3f;canvas.drawPath(banner,paint)
            style.addImage("arrival-flag-icon",flag)
            style.addLayer(SymbolLayer("arrival-marker","arrival-flag").withProperties(
                iconImage("arrival-flag-icon"),iconAnchor(Property.ICON_ANCHOR_BOTTOM),iconSize(.72f),
                iconAllowOverlap(true),iconIgnorePlacement(true),iconPitchAlignment(Property.ICON_PITCH_ALIGNMENT_VIEWPORT)))
            style.addLayer(SymbolLayer("door-labels","doors").withProperties(
                textField(org.maplibre.android.style.expressions.Expression.get("number")),textSize(13f),
                textColor(Color.rgb(17,46,68)),textHaloColor(Color.WHITE),textHaloWidth(1.6f),
                textAllowOverlap(false),textIgnorePlacement(false)).apply{minZoom=17f})
            drawNumbers(style)
            style.addLayer(CircleLayer("parking-dots","parking").withProperties(circleColor("#005C9B"),circleRadius(15f),circleStrokeWidth(2f),circleStrokeColor(Color.WHITE)))
            style.addLayer(SymbolLayer("parking-labels","parking").withProperties(
                textField(org.maplibre.android.style.expressions.Expression.get("label")),
                textSize(13f),textColor(Color.WHITE),textAllowOverlap(true),textIgnorePlacement(true)))
            style.addImage("vehicle-arrow",vehicleIcon())
            style.addLayer(SymbolLayer("position-arrow","position").withProperties(iconImage("vehicle-arrow"),iconSize(.65f),iconAllowOverlap(true),iconIgnorePlacement(true),iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),iconPitchAlignment(Property.ICON_PITCH_ALIGNMENT_VIEWPORT)))
            style.addLayer(CircleLayer("result-dots","results").withProperties(
                circleColor("#1464B4"),circleRadius(13f),circleStrokeWidth(2f),circleStrokeColor(Color.WHITE)))
            style.addLayer(CircleLayer("result-highlight","selected-result").withProperties(
                circleColor("#006C56"),circleRadius(16f),circleStrokeWidth(3f),circleStrokeColor(Color.WHITE)))
            style.addLayer(SymbolLayer("result-numbers","results").withProperties(
                textField(org.maplibre.android.style.expressions.Expression.get("label")),
                textSize(12f),textColor(Color.WHITE),textAllowOverlap(true),textIgnorePlacement(true)))
            removeCallbacks(styleTimeout)
            renderedPaid="";cachedPaid=null;bayZoom=-1
            loadedStyle=style
            renderAlternatives()
            renderResults()
            renderHistory()
            lastRenderedRoute=null;lastRenderedFuture=null;lastRenderedPosition=null;lastRenderedDestination=null
            status=""
            renderRoute();renderSignals();renderPersonal();renderManeuvers()
            if(summary!=null)summary?.let{fit(summaryPoints(it))} else pendingFit?.let{fit(it)}
        }
    }
    private fun signalIcon(ahead:Boolean):Bitmap{
        val bitmap=createBitmap(44,64,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(bitmap);val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color=if(ahead)Color.rgb(251,190,68)else Color.WHITE
        canvas.drawRoundRect(3f,2f,41f,62f,9f,9f,paint)
        paint.color=Color.rgb(52,65,77)
        canvas.drawRoundRect(7f,6f,37f,58f,7f,7f,paint)
        // All lamps are neutral; the data describes a mapped signal's location only.
        paint.color=Color.rgb(203,213,225)
        for(y in listOf(16f,32f,48f))canvas.drawCircle(22f,y,5f,paint)
        return bitmap
    }
    fun setSignals(points:List<GeoPoint>,ahead:List<GeoPoint>){
        if(points==signalLocations && ahead==highlightedSignals)return
        signalLocations=points;highlightedSignals=ahead
        renderSignals()
    }
    private fun renderSignals(){
        if(paused)return
        val style=loadedStyle?:return
        fun collection(points:List<GeoPoint>):String=JSONObject().put("type","FeatureCollection").put("features",JSONArray().apply{
            points.forEach{put(JSONObject(point(it)))}
        }).toString()
        style.getSourceAs<GeoJsonSource>("signals")?.setGeoJson(collection(signalLocations.filterNot{it in highlightedSignals}))
        style.getSourceAs<GeoJsonSource>("signals-ahead")?.setGeoJson(collection(highlightedSignals))
    }

    private fun maneuverIcon(symbol:String):Bitmap{
        val bitmap=createBitmap(60,60,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(bitmap)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.WHITE}
        canvas.drawCircle(30f,30f,29f,paint)
        paint.color=Color.rgb(19,70,78)
        canvas.drawCircle(30f,30f,26f,paint)
        val target=androidx.compose.ui.graphics.Canvas(bitmap.asImageBitmap())
        target.translate(6f,6f)
        androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
            androidx.compose.ui.unit.Density(1f),androidx.compose.ui.unit.LayoutDirection.Ltr,
            target,androidx.compose.ui.geometry.Size(48f,48f)
        ){drawManeuver(symbol)}
        return bitmap
    }
    private var primary:MapManeuver?=null
    private var turnScale=.72f
    private var emphasis=false
    private var accent=emptyList<GeoPoint>()
    private val breathe=object:Runnable {
        override fun run(){
            if(paused || !emphasis || primary==null || turnScale<1f)return
            val radius=21f+2f*kotlin.math.sin(android.os.SystemClock.uptimeMillis()*.0038).toFloat()
            loadedStyle?.getLayerAs<CircleLayer>("turn-halo")?.setProperties(circleRadius(radius))
            postDelayed(this,100L)
        }
    }
    fun setManeuvers(points:List<MapManeuver>,active:MapManeuver?=null,scale:Float=.72f,
                     bright:Boolean=false,path:List<GeoPoint> = emptyList()){
        if(points==upcomingManeuvers && primary==active && turnScale==scale && emphasis==bright && accent==path)return
        primary=active;turnScale=scale;emphasis=bright;accent=path
        upcomingManeuvers=points;renderManeuvers()
    }
    private fun renderManeuvers(){
        if(paused)return
        val style=loadedStyle?:return
        val features=JSONArray()
        val focus=primary
        style.getSourceAs<GeoJsonSource>("primary-turn")?.setGeoJson(if(focus==null)emptyFeatures() else
            JSONObject(point(focus.point)).put("properties",JSONObject().put("icon","maneuver-${focus.symbol}")).toString())
        style.getSourceAs<GeoJsonSource>("turn-stroke")?.setGeoJson(line(accent))
        style.getLayerAs<SymbolLayer>("primary-arrow")?.setProperties(iconSize(turnScale))
        style.getLayerAs<CircleLayer>("turn-halo")?.setProperties(circleRadius(if(emphasis)19f else 0f))
        removeCallbacks(breathe)
        if(emphasis && turnScale>=1f)postDelayed(breathe,100L)
        upcomingManeuvers.forEach{maneuver->
            if(focus!=null && RouteProgress.distance(focus.point,maneuver.point)<.032)return@forEach
            val feature=JSONObject(point(maneuver.point));feature.put("properties",JSONObject().put("icon","maneuver-${maneuver.symbol}").put("exit",maneuver.exit));features.put(feature)
        }
        style.getSourceAs<GeoJsonSource>("maneuvers")?.setGeoJson(JSONObject().put("type","FeatureCollection").put("features",features).toString())
    }

    private fun vehicleIcon():Bitmap{
        val result=createBitmap(64,64,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(result)
        val path=Path().apply{moveTo(32f,5f);lineTo(9f,55f);lineTo(32f,45f);lineTo(55f,55f);close()}
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.STROKE;strokeWidth=7f;strokeJoin=Paint.Join.ROUND;color=Color.WHITE}
        canvas.drawPath(path,paint);paint.style=Paint.Style.FILL;paint.color=Color.rgb(17,91,180);canvas.drawPath(path,paint)
        return result
    }

    private fun emptyFeatures() = "{\"type\":\"FeatureCollection\",\"features\":[]}"
    private fun feature(type:String,coordinates:JSONArray):String{
        return JSONObject().put("type","Feature").put("properties",JSONObject())
            .put("geometry",JSONObject().put("type",type).put("coordinates",coordinates)).toString()
    }
    private fun coord(point:GeoPoint)=JSONArray().put(point.lon).put(point.lat)
    private fun line(points:List<GeoPoint>):String{
        if(points.size<2)return emptyFeatures()
        return feature("LineString",JSONArray().apply{points.forEach{put(coord(it))}})
    }
    private fun point(point:GeoPoint?)=if(point==null)emptyFeatures() else feature("Point",coord(point))

    fun renderRoute(){
        if(paused)return
        val style=loadedStyle?:return
        drawPaid(style);drawParking()
        val overview=if(driving && !followPerspective && remainingRoute!=null) route else emptyList()
        val future=if(summary!=null)emptyList() else if(driving)remainingRoute?:route else route
        val pos=if(sharedStart!=null || summary!=null)null else if(driving)guidancePosition?:gps else gps
        if(lastRenderedRoute!==overview){style.getSourceAs<GeoJsonSource>("trip")?.setGeoJson(line(overview));lastRenderedRoute=overview}
        if(lastRenderedFuture!==future){style.getSourceAs<GeoJsonSource>("future")?.setGeoJson(line(future));lastRenderedFuture=future}
        if(lastRenderedPosition!=pos){style.getSourceAs<GeoJsonSource>("position")?.setGeoJson(point(pos));lastRenderedPosition=pos}
        val destination=if(summary==null)destination else null
        if(lastRenderedDestination!=destination){style.getSourceAs<GeoJsonSource>("destination")?.setGeoJson(point(destination));lastRenderedDestination=destination}
        style.getLayerAs<LineLayer>("future-line")?.setProperties(lineColor(if(routeUncertain)Color.rgb(132,149,160) else if(nightMode)Color.rgb(66,213,255) else Color.rgb(21,101,192)))
        style.getLayerAs<SymbolLayer>("position-arrow")?.setProperties(iconRotate(courseBearing?:0f))
    }
    private fun applyCamera(camera:CameraPosition,animate:Boolean=false){
        desiredCamera=camera
        camera.target?.let{center=GeoPoint(it.latitude,it.longitude)}
        if(paused)return
        val map=renderer?:return
        if(animate)map.easeCamera(CameraUpdateFactory.newCameraPosition(camera),350)
        else map.moveCamera(CameraUpdateFactory.newCameraPosition(camera))
    }
    fun focus(point:GeoPoint,level:Int=zoom){
        pendingFit=null;followPerspective=false
        applyCamera(CameraPosition.Builder().target(LatLng(point.lat,point.lon)).zoom(level.toDouble().coerceIn(3.0,20.0)).bearing(0.0).tilt(0.0).padding(0.0,0.0,0.0,0.0).build())
        renderRoute()
    }
    fun followDriving(point:GeoPoint,bearing:Float?,lens:Lens){
        val level=lens.zoom
        drivingTilt=lens.tilt
        pendingFit=null;followPerspective=true;drivingLevel=level
        desiredCamera=CameraPosition.Builder(desiredCamera).target(LatLng(point.lat,point.lon)).bearing((bearing?:0f).toDouble()).build()
        applyDrivingCamera(true)
        renderRoute()
    }
    fun northUp(){focus(center,zoom)}
    fun currentPoint():GeoPoint=renderer?.cameraPosition?.target?.let{GeoPoint(it.latitude,it.longitude)}?:center
    fun changeZoom(delta:Int){
        val camera=renderer?.cameraPosition?:desiredCamera
        applyCamera(CameraPosition.Builder(camera).zoom((camera.zoom+delta).coerceIn(3.0,20.0)).build(),true)
    }
    fun retry(){loadStyle()}
    fun fit(points:List<GeoPoint>){
        if(points.isEmpty())return
        val map=renderer
        if(paused || map==null || width==0 || height==0){pendingFit=points;return}
        pendingFit=null;followPerspective=false
        val distinct=points.distinct()
        if(distinct.size<2){
            if(resultPoints.isEmpty()){focus(distinct.first(),16);return}
            val wide=width>height*1.2 && width/resources.displayMetrics.density>=520
            val point=distinct.first()
            val camera=CameraPosition.Builder().target(LatLng(point.lat,point.lon)).zoom(16.0)
                .padding(if(wide)width*.56 else 0.0,0.0,0.0,if(wide)0.0 else height*.52).build()
            applyCamera(camera,true)
            return
        }
        val bounds=LatLngBounds.Builder().includes(distinct.map{LatLng(it.lat,it.lon)}).build()
        val padding=(resources.displayMetrics.density*38).roundToInt().coerceAtMost(minOf(width,height)/4)
        // Remove the driving camera padding and bearing before fitting the entire trip.
        map.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder(map.cameraPosition).bearing(0.0).tilt(0.0).padding(0.0,0.0,0.0,0.0).build()))
        val landscape=width>height*1.2 && width/resources.displayMetrics.density>=520
        val left=if(landscape)(width*(if(resultPoints.isNotEmpty() || driving && alternatives.isNotEmpty()).59 else if(driving).36 else .46)).toInt() else padding
        val top=if(landscape)(height*.10).toInt() else (height*.19).toInt()
        val bottom=if((resultPoints.isNotEmpty() || driving && alternatives.isNotEmpty()) && !landscape)(height*.54).toInt() else if((summary!=null || sharedStart!=null) && !landscape) (height*.43).toInt() else if(landscape)(height*.12).toInt() else (height*.28).toInt()
        map.easeCamera(CameraUpdateFactory.newLatLngBounds(bounds,left,top,padding,bottom),450)
        renderRoute()
    }
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){
        super.onSizeChanged(w,h,oldw,oldh)
        if(w<=0||h<=0)return
        if(sharedStart!=null)post{sharedStart?.let{start->destination?.let{fit(listOf(start,it))}}}
        if(summary!=null)post{summary?.let{fit(summaryPoints(it))}}
        pendingFit?.let{post{if(!closed)fit(it)}}
        if(driving && followPerspective && (w!=oldw||h!=oldh))post{if(!closed && followPerspective)applyDrivingCamera(false)}
    }
    private fun resumeView(){
        view.onResume()
        if(stylePending)loadStyle()
        if(status=="Loading map"){
            removeCallbacks(styleTimeout)
            postDelayed(styleTimeout,15000L)
        }
        val trip=summary
        val fitPoints=pendingFit
        when {
            trip!=null -> fit(summaryPoints(trip))
            fitPoints!=null -> fit(fitPoints)
            driving && followPerspective -> applyDrivingCamera(false)
            else -> applyCamera(desiredCamera)
        }
        if(overlaysPending){
            overlaysPending=false
            renderAlternatives()
            renderHistory()
            renderResults()
        }
        renderRoute()
        renderPersonal()
        renderManeuvers()
        renderSignals()
        renderer?.triggerRepaint()
    }
    fun start()=lifecycle.start()
    fun resume()=lifecycle.resume()
    fun pause(){
        removeCallbacks(styleTimeout)
        removeCallbacks(breathe)
        lifecycle.pause()
    }
    fun stop()=lifecycle.stop()
    fun lowMemory(){view.onLowMemory()}
    fun save(out:Bundle){view.onSaveInstanceState(out)}
    fun close(){
        removeCallbacks(styleTimeout)
        loadedStyle=null
        renderer=null
        removeCallbacks(breathe)
        lifecycle.close()
    }
}
