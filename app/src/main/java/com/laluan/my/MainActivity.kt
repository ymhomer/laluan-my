package com.laluan.my

import android.Manifest
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import android.content.res.Configuration
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import android.content.*
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.GeomagneticField
import java.text.SimpleDateFormat
import java.util.Date
import android.graphics.drawable.GradientDrawable
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.net.http.HttpResponseCache
import android.os.*
import android.speech.tts.TextToSpeech
import android.media.AudioAttributes
import android.text.Editable
import android.text.TextWatcher
import android.view.*
import android.view.inputmethod.InputMethodManager
import android.widget.*
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceError
import android.webkit.WebChromeClient
import android.view.inputmethod.EditorInfo
import org.json.JSONObject
import org.json.JSONArray
import kotlinx.coroutines.delay
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalDensity
import android.speech.tts.UtteranceProgressListener
import android.net.ConnectivityManager
import android.net.Network
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.*

class MainActivity : ComponentActivity() {
    private class Label(initial:String=""){var text by mutableStateOf(initial)}
    private lateinit var audio:GuidanceAudio
    private lateinit var calls:CallMonitor
    private lateinit var updates:ComponentUpdates
    private var callStatusEnabled by mutableStateOf(true)
    private var audioMode by mutableStateOf("Reduce media volume")
    private var searchFocusRequest by mutableStateOf(0)
    private var foregroundVisible=false
    private var mapResumed=false
    private var restoreGuidancePending=false
    private var restorePreviewPending=false
    private var lastDrivingZoom=16
    private data class RetainedTrip(
        val mode:String,val destination:Place,val stops:List<Place>,val options:List<RouteOption>,
        val optionIndex:Int,val progress:Double,val origin:GeoPoint?,val originAccuracy:Float,
        val approximate:Boolean,val following:Boolean,val arrivedAtStop:Boolean,
        val startedAt:Long,val travelled:Double,val lastPosition:GeoPoint?,
        val gps:GeoPoint?,val gpsAt:Long,val accuracy:Float
    )
    private fun captureTrip():RetainedTrip?{
        val destination=selected?:return null
        if(currentMode!="Guidance" && currentMode!="RoutePreview" && currentMode!="Navigation")return null
        return RetainedTrip(currentMode,destination,listOfNotNull(viaStop)+queuedStops,routeOptions,activeOption,trackedKm,routeOrigin,routeOriginAccuracy,routeOriginApproximate,guidanceFollow,stopArrived,tripStartedAt,tripTravelledKm,tripLastPosition,gpsLocation,gpsFixAt,gpsAccuracy)
    }
    private fun restoreTrip(retained:RetainedTrip?,state:Bundle?){
        val mode=retained?.mode?:state?.getString("tripMode")?:return
        val destination=retained?.destination?:state?.getString("tripDestination")?.let{try{decodePlace(JSONObject(it))}catch(_:Exception){null}}?:return
        if(destination.point==null)return
        val stops=retained?.stops?:state?.getString("tripStops")?.let{try{val a=JSONArray(it);(0 until a.length()).mapNotNull{index->decodePlace(a.optJSONObject(index))}}catch(_:Exception){emptyList()}}?:emptyList()
        selected=destination;viaStop=stops.firstOrNull();queuedStops=stops.drop(1)
        searchDraft=destination.name;searchQuery=destination.name;map.destination=destination.point
        if(retained!=null){
            gpsLocation=retained.gps;gpsFixAt=retained.gpsAt;gpsAccuracy=retained.accuracy;map.gps=retained.gps
            routeOrigin=retained.origin;routeOriginAccuracy=retained.originAccuracy;routeOriginApproximate=retained.approximate;routeUsesGps=retained.origin!=null
            routeOptions=retained.options
            activeOption=retained.optionIndex.coerceIn(0,maxOf(0,routeOptions.lastIndex))
            routeOptions.getOrNull(activeOption)?.let{applyOption(it);trackedKm=retained.progress.coerceIn(0.0,tracker?.lengthKm?:0.0);map.remainingRoute=tracker?.remainingPath(trackedKm)}
            stopArrived=retained.arrivedAtStop;tripLastPosition=retained.lastPosition
        }else stopArrived=state?.getBoolean("tripStopArrived")?:false
        tripStartedAt=(retained?.startedAt?:state?.getLong("tripStartedAt")?:0L).takeIf{it>0&&it<=SystemClock.elapsedRealtime()}?:SystemClock.elapsedRealtime()
        tripTravelledKm=(retained?.travelled?:state?.getDouble("tripTravelled")?:0.0).coerceAtLeast(0.0)
        when(mode){
            "Guidance"->{
                showMode("Guidance");guidancePanel();resumeGuidance=true;restoreGuidancePending=true
                guidanceFollow=retained?.following?:true
                gpsLocation?.let{map.focus(it,16)}
            }
            "RoutePreview"->if(map.route.size>=2){showMode("RoutePreview");fitRoute()}else{showMode("Navigation");restorePreviewPending=true}
            else -> {showMode("Navigation");routeSummary="Destination selected";restorePreviewPending=true}
        }
    }
    @Suppress("DEPRECATION")
    override fun onRetainCustomNonConfigurationInstance():Any?=captureTrip()

    private var searchFocused by mutableStateOf(false)
    private var clearSearchFocus by mutableStateOf(0)
    private var pinPlace by mutableStateOf<Place?>(null)
    private var pinReturn="Navigation"
    private var markerSelected by mutableStateOf<Place?>(null)
    private var markerLookup=emptyMap<String,Place>()
    private var favoriteEdit by mutableStateOf<Place?>(null)
    private var favoriteName by mutableStateOf("")
    private var facilityType by mutableStateOf("Fuel")
    private var facilityResults by mutableStateOf<List<Place>>(emptyList())
    private var facilityStatus by mutableStateOf("")
    @Volatile private var facilityGeneration=0
    private val facilityWorker=Executors.newSingleThreadExecutor()
    private data class ArrivalSummary(val destination:String,val minutes:Long,val distanceKm:Double,val arrivedAt:String,val automatic:Boolean)
    private var arrivalSummary by mutableStateOf<ArrivalSummary?>(null)
    private val arrivalConfirmation=ArrivalConfirmation()
    private var turnPreviews by mutableStateOf<List<TurnPreview>>(emptyList())
    private var roadReference by mutableStateOf("")
    private var roadDestination by mutableStateOf("")
    private var roadExit by mutableStateOf("")
    private data class LaneHint(val arrows:List<String>,val valid:Boolean)
    private var laneHints by mutableStateOf<List<LaneHint>>(emptyList())
    private var tripStartedAt=0L
    private var tripTravelledKm=0.0
    private var tripLastPosition:GeoPoint?=null
    private var activeNetwork:ConnectivityManager.NetworkCallback?=null
    private fun openSearch(slot:String?=null,focusInput:Boolean=true){
        arrivalSummary=null
        markerSelected=null;quickPanel=null;favoriteEdit=null;clearRoute()
        assignPlace=slot;searchDraft="";searchQuery="";searchResults=emptyList();searchStatus="";searchBusy=false;searchGeneration++
        showMode("Navigation");if(focusInput){clearSearchFocus=0;searchFocusRequest++}else searchFocusRequest=0
    }
    private fun beginPin(place:Place,returnMode:String="Navigation"){
        cancelCountdown();hideKeyboard();searchFocused=false;searchGeneration++;searchBusy=false;pinNearbyGeneration++;pinNearbyOpen=false;pinNearby=emptyList();pinNearbyQuery="";pinNearbyStatus="";pinPartial=score(searchDraft,place)==3;pinPlace=place;pinReturn=returnMode
        showMode("AdjustPin");place.point?.let{map.focus(it,if(place.kind=="Road"||place.kind=="Area")15 else 17)}
    }
    private fun confirmPin(){
        val place=pinPlace?:return
        val adjusted=place.copy(point=map.currentPoint())
        pinPlace=null;pinNearbyOpen=false;pinNearbyGeneration++
        if(assignPlace!=null){setSavedPlace(assignPlace!!,adjusted)}
        else if(favoriteEdit!=null){val old=favoriteEdit!!;favorites=favorites.map{if(samePlace(it,old))adjusted.copy(autoEnd=old.autoEnd) else it};writePlaces("favorites",favorites);favoriteEdit=null;showMode("Navigation")}
        else {selectDestination(adjusted,true)}
    }
    private fun refreshMarkers(){
        val entries=mutableListOf<Pair<String,Place>>()
        home?.let{entries.add("home" to it)};work?.let{entries.add("work" to it)}
        favorites.forEach{entries.add("favorite" to it)};recent.take(5).forEach{entries.add("recent" to it)}
        val unique=entries.filter{it.second.point!=null}.distinctBy{it.second.point}
        markerLookup=unique.mapIndexed{i,entry->"place-$i" to entry.second}.toMap()
        map.setPersonalMarkers(if(currentMode=="Map")unique.mapIndexed{i,entry->NavigationMap.PersonalMarker("place-$i",entry.second.point!!,entry.first)} else emptyList())
    }
    private fun stopVoice(){speech?.stop();if(::audio.isInitialized)audio.release()}
    private fun applyComponents(){
        val config=updates.config
        map.setStyleSources(config.day,config.night);searchCache.clear();restLastAt=0;signalLastAt=0
    }
    private fun checkComponents(){
        if(!foregroundVisible)return
        updates.check()
        if(currentMode=="Map" && !routeBusy && !searchBusy && quickPanel==null && updates.applyWhenIdle())applyComponents()
    }
    private var routeStepsOpen by mutableStateOf(false)
    private var avoidTolls by mutableStateOf(false)
    private var avoidHighways by mutableStateOf(false)
    private var resumePreview=false
    private var themeMode by mutableStateOf("Auto")
    private var nightMode by mutableStateOf(false)
    private fun updateTheme(){
        val hour=java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        nightMode=themeMode=="Night" || themeMode=="Auto" && (hour<7 || hour>=19)
        map.setNightMode(nightMode)
        window.statusBarColor=if(nightMode)Color.rgb(20,40,60) else bg
        window.navigationBarColor=window.statusBarColor
        window.decorView.systemUiVisibility=if(nightMode)0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
    }
    private var autoStart by mutableStateOf(true)
    private var countdownAllowed by mutableStateOf(false)
    private var countdown by mutableStateOf<Int?>(null)
    private var home by mutableStateOf<Place?>(null)
    private var work by mutableStateOf<Place?>(null)
    private var favorites by mutableStateOf<List<Place>>(emptyList())
    private var recent by mutableStateOf<List<Place>>(emptyList())
    private var assignPlace by mutableStateOf<String?>(null)
    private var savedTrip by mutableStateOf<Place?>(null)
    private var savedStop:Place?=null
    private var savedQueuedStops=emptyList<Place>()
    private var queuedStops by mutableStateOf<List<Place>>(emptyList())
    private var snappedStop:GeoPoint?=null
    private var stopAtKm by mutableStateOf<Double?>(null)
    private var stopEstimate by mutableStateOf("")
    private var directRemainingKm:Double?=null
    private var directRemainingSeconds:Double?=null
    private var detourSummary by mutableStateOf("")
    private var currentRemainingKm=0.0
    private var currentRemainingSeconds=0.0
    private var voiceVolume by mutableStateOf(1f)
    private data class RouteOption(val path:List<GeoPoint>,val details:List<StepDetail>,val turns:List<Maneuver>,val times:List<TravelStep>,val km:Double,val seconds:Double,val stopKm:Double?,val stopPoint:GeoPoint?,val signalNodeIds:Set<Long>)
    private var routeOptions by mutableStateOf<List<RouteOption>>(emptyList())
    private var activeOption by mutableStateOf(0)
    private var routeDetails by mutableStateOf<List<StepDetail>>(emptyList())
    private data class StepDetail(val instruction:String,val symbol:String,val distance:String,val point:GeoPoint?,val atKm:Double)
    private var searchLastRequest=0L
    private var nearbyPreference by mutableStateOf(true)
    private var pinNearby by mutableStateOf<List<Place>>(emptyList())
    private var pinNearbyStatus by mutableStateOf("")
    @Volatile private var pinNearbyGeneration=0
    private var pinNearbyQuery by mutableStateOf("")
    private var pinNearbyOpen by mutableStateOf(false)
    private var sharedPending by mutableStateOf<SharedDestination.Result?>(null)
    private var shareBusy by mutableStateOf(false)
    private var shareError by mutableStateOf("")
    @Volatile private var shareGeneration=0
    private val shareWorker=Executors.newSingleThreadExecutor()
    private fun consumeSharedIntent(intent:Intent?){
        val raw=when(intent?.action){
            Intent.ACTION_SEND->if(intent.type=="text/plain")intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()else null
            Intent.ACTION_VIEW->intent.dataString?.takeIf{it.startsWith("geo:",true)}
            else->null
        }?:return
        val text=raw.take(4096)
        intent?.action=null
        val parsed=SharedDestination.parse(text)
        if(parsed==null){toast("No location found in shared content");return}
        shareGeneration++
        val generation=shareGeneration
        if(parsed.link!=null && parsed.point==null){
            shareBusy=true;shareError=""
            shareWorker.execute{
                val resolved=try{SharedDestination.expand(parsed)}catch(_:Exception){null}
                handler.post{
                    if(isDestroyed || generation!=shareGeneration)return@post
                    shareBusy=false
                    if(resolved!=null)receiveShared(resolved)
                    else if(parsed.query!=null)receiveShared(parsed.copy(link=null))
                    else shareError="Map link could not be resolved. Share the coordinates or Plus Code instead."
                }
            }
        }else{shareBusy=false;receiveShared(parsed)}
    }
    private fun receiveShared(result:SharedDestination.Result){
        if(currentMode=="Guidance"){sharedPending=result;return}
        openShared(result)
    }
    private fun openShared(result:SharedDestination.Result){
        sharedPending=null;shareError="";quickPanel=null;quickMenu=false;assignPlace=null;favoriteEdit=null
        if(result.point!=null){
            val returnMode=if(currentMode in listOf("Navigation","RoutePreview"))currentMode else "Map"
            beginPin(Place(result.label,result.point,if(result.approximate)"Approximate position from shared map · verify pin" else "Shared coordinates · verify pin","Shared location",source="Shared location"),returnMode)
        }else if(!result.query.isNullOrBlank()){
            openSearch(focusInput=false);searchDraft=result.query;searchFocusRequest=0;searchPlaces(result.query,force=true)
        }else shareError="No exact destination coordinates in the shared link. Share a pin or Plus Code."
    }
    private var pinPartial by mutableStateOf(false)
    private val placeWorker=Executors.newSingleThreadExecutor()
    private fun score(query:String,place:Place)=PlaceSearch.match(query,place.name,place.detail,place.kind,place.house,place.postcode)
    private fun placeKey(place:Place)=place.osmId.ifBlank{place.name.lowercase(Locale.ROOT)+"|"+place.point?.let{number(it.lat,5)+","+number(it.lon,5)}+"|"+place.postcode}
    private fun parsePhoton(data:JSONObject):List<Place>{
        val features=data.getJSONArray("features")
        return (0 until features.length()).mapNotNull{i->
            val feature=features.getJSONObject(i)
            val props=feature.optJSONObject("properties")?:return@mapNotNull null
            val coords=feature.optJSONObject("geometry")?.optJSONArray("coordinates")?:return@mapNotNull null
            val lat=coords.optDouble(1);val lon=coords.optDouble(0)
            if(!lat.isFinite()||!lon.isFinite()||abs(lat)>85||abs(lon)>180)return@mapNotNull null
            val country=props.optString("countrycode")
            if(country.isNotBlank()&&!country.equals("MY",true))return@mapNotNull null
            val house=props.optString("housenumber")
            val street=props.optString("street")
            val address=listOf(house,street).filter{it.isNotBlank()}.joinToString(" ")
            val name=props.optString("name").ifBlank{address}.ifBlank{props.optString("city")}
            if(name.isBlank())return@mapNotNull null
            val postcode=props.optString("postcode")
            val detail=listOf(address,props.optString("locality"),props.optString("district"),props.optString("city"),props.optString("county"),props.optString("state"),postcode).filter{it.isNotBlank()&&it!=name}.distinct().joinToString(", ")
            val key=props.optString("osm_key");val type=props.optString("type")
            val kind=when{
                type=="street"||key=="highway"->"Road"
                key in listOf("shop","amenity","office","tourism","leisure","craft") -> "Place"
                house.isNotBlank()->"Address"
                type in listOf("city","locality","district","county","state")||key=="place"->"Area"
                key=="building"->"Building"
                else->"Place"
            }
            val id=props.optLong("osm_id",0)
            Place(name,GeoPoint(lat,lon),detail,kind,house,postcode,if(id>0)props.optString("osm_type")+id else "","Photon")
        }
    }
    private fun directPlace(query:String):Place?{
        if(SharedDestination.appearsToBeLocation(query)){
            val shared=SharedDestination.parse(query)
            if(shared?.point!=null)return Place(shared.label,shared.point,if(shared.approximate)"Approximate position · verify pin" else "Shared map coordinates","Shared location",source="Shared location")
        }
        val code=PlusCode.parse(query)
        if(code!=null && code.full)return PlusCode.decode(code.code)?.let{Place(code.code,it,"Open Location Code · confirm pin","Plus Code",source="Open Location Code")}
        val parts=query.trim().split(',').map{it.trim().toDoubleOrNull()}
        if(parts.size==2 && parts[0]!=null && parts[1]!=null && abs(parts[0]!!)<=85 && abs(parts[1]!!)<=180)return Place("Custom coordinates",GeoPoint(parts[0]!!,parts[1]!!),"Lat / lon","Coordinates")
        return null
    }
    private fun searchBias():String{
        val point=gpsLocation?.takeIf{nearbyPreference && availablePlanningLocation()}?:return ""
        return "&lat=${number(point.lat,2)}&lon=${number(point.lon,2)}&zoom=11&location_bias_scale=0.3"
    }
    private fun fetchPhoton(query:String,bias:String):List<Place>{
        return parsePhoton(JSONObject(fetch("${updates.config.photon}?q=${URLEncoder.encode(query,"UTF-8")}&countrycode=MY&limit=30$bias")))
    }
    private fun waitSearchRate(){
        val wait=1200-(SystemClock.elapsedRealtime()-searchLastRequest)
        if(wait>0)Thread.sleep(wait)
        searchLastRequest=SystemClock.elapsedRealtime()
    }
    private fun searchPinArea(){
        val term=pinNearbyQuery.trim()
        if(term.isBlank()){searchNearbyPins();return}
        val centre=map.currentPoint()
        val ticket=++pinNearbyGeneration
        pinNearbyStatus="Searching this map area…";pinNearby=emptyList()
        val box=listOf(centre.lon-.025,centre.lat-.025,centre.lon+.025,centre.lat+.025).joinToString(","){number(it,5)}
        searchWorker.execute{
            try{
                if(ticket!=pinNearbyGeneration)return@execute
                waitSearchRate()
                if(ticket!=pinNearbyGeneration)return@execute
                val results=fetchPhoton(PlaceSearch.normalizedQuery(term),"&bbox=$box")
                    .filter{score(term,it)!=null}.distinctBy(::placeKey)
                handler.post{if(!isDestroyed&&ticket==pinNearbyGeneration){pinNearby=results;pinNearbyStatus=if(results.isEmpty())"No mapped match in this area" else "${results.size} local matches"}}
            }catch(_:Exception){handler.post{if(!isDestroyed&&ticket==pinNearbyGeneration)pinNearbyStatus="Local search unavailable · retry"}}
        }
    }
    private fun searchNearbyPins(){
        val centre=map.currentPoint()
        val ticket=++pinNearbyGeneration
        pinNearbyStatus="Searching mapped addresses and places…";pinNearby=emptyList()
        placeWorker.execute{
            try{
                val around="(around:1500,${number(centre.lat)},${number(centre.lon)})"
                val query="[out:json][timeout:12];(nwr[\"addr:housenumber\"]$around;nwr[\"name\"][\"shop\"]$around;nwr[\"name\"][\"amenity\"]$around;nwr[\"name\"][\"office\"]$around;nwr[\"name\"][\"building\"]$around;nwr[\"name\"][\"tourism\"]$around;);out center tags;"
                val elements=fetchOverpass(query).getJSONArray("elements")
                val results=(0 until elements.length()).mapNotNull{i->
                    val e=elements.getJSONObject(i);val pos=e.optJSONObject("center")?:e
                    val lat=pos.optDouble("lat");val lon=pos.optDouble("lon")
                    val tags=e.optJSONObject("tags")?:return@mapNotNull null
                    if(!lat.isFinite()||!lon.isFinite())return@mapNotNull null
                    val house=tags.optString("addr:housenumber");val street=tags.optString("addr:street")
                    val address=listOf(house,street).filter{it.isNotBlank()}.joinToString(" ")
                    val name=tags.optString("name").ifBlank{address}
                    if(name.isBlank())return@mapNotNull null
                    val postal=tags.optString("addr:postcode")
                    val detail=listOf(address,tags.optString("addr:city"),postal).filter{it.isNotBlank()&&it!=name}.distinct().joinToString(", ")
                    Place(name,GeoPoint(lat,lon),detail,if(tags.optString("name").isNotBlank())"Place" else "Address",house,postal,e.optString("type")+e.optLong("id"),"OpenStreetMap")
                }.distinctBy(::placeKey).sortedBy{distance(centre,it.point!!)}.take(200)
                handler.post{if(!isDestroyed && ticket==pinNearbyGeneration){pinNearby=results;pinNearbyStatus=if(results.isEmpty())"No mapped addresses or places found" else "${results.size} mapped places · within 1.5 km"}}
            }catch(_:Exception){handler.post{if(!isDestroyed&&ticket==pinNearbyGeneration)pinNearbyStatus="Nearby data unavailable · retry"}}
        }
    }

    private val searchWorker=Executors.newSingleThreadExecutor()
    private fun encodePlace(p:Place)=JSONObject().put("name",p.name).put("lat",p.point?.lat).put("lon",p.point?.lon).put("detail",p.detail).put("kind",p.kind).put("house",p.house).put("postcode",p.postcode).put("osmId",p.osmId).put("source",p.source).put("autoEnd",p.autoEnd)
    private fun decodePlace(o:JSONObject?):Place? {
        if(o==null)return null
        val lat=o.optDouble("lat");val lon=o.optDouble("lon")
        if(!lat.isFinite()||!lon.isFinite()||abs(lat)>85||abs(lon)>180)return null
        return Place(o.optString("name"),GeoPoint(lat,lon),o.optString("detail"),o.optString("kind"),o.optString("house"),o.optString("postcode"),o.optString("osmId"),o.optString("source"),o.optBoolean("autoEnd",false))
    }
    private fun readPlaces(key:String):List<Place> = try {
        val a=JSONArray(getPreferences(MODE_PRIVATE).getString(key,"[]"))
        (0 until a.length()).mapNotNull{decodePlace(a.optJSONObject(it))}
    }catch(_:Exception){emptyList()}
    private fun writePlaces(key:String,list:List<Place>){
        getPreferences(MODE_PRIVATE).edit().putString(key,JSONArray(list.map{encodePlace(it)}).toString()).apply()
    }
    private fun samePlace(a:Place,b:Place)=a.point==b.point && a.name==b.name
    private fun favorite(place:Place){
        favorites=if(favorites.any{samePlace(it,place)})favorites.filterNot{samePlace(it,place)} else (listOf(place)+favorites).take(50)
        writePlaces("favorites",favorites);refreshMarkers()
    }
    private fun checkpoint(){
        savedTrip=selected;savedStop=viaStop;savedQueuedStops=queuedStops
        writePlaces("trip",listOfNotNull(savedTrip,savedStop)+savedQueuedStops)
    }
    private fun setSavedPlace(slot:String,place:Place){
        val updated=place.copy(autoEnd=(if(slot=="Home")home else work)?.autoEnd?:place.autoEnd)
        if(slot=="Home")home=updated else work=updated
        writePlaces(slot,listOf(updated))
        assignPlace=null
        discardTrip();searchFocusRequest=0;showMode("Navigation");refreshMarkers();toast("$slot saved")
    }
    private fun toggleSavedAutoEnd(slot:String?,place:Place){
        if(slot!=null){
            val updated=place.copy(autoEnd=!place.autoEnd)
            if(slot=="Home")home=updated else work=updated
            writePlaces(slot,listOf(updated))
        }else{
            favorites=favorites.map{if(samePlace(it,place))it.copy(autoEnd=!it.autoEnd)else it}
            writePlaces("favorites",favorites)
        }
    }
    private fun autoEndSelected():Boolean=selected?.let{destination->(listOfNotNull(home,work)+favorites).any{it.autoEnd&&samePlace(it,destination)}}==true
    private fun resumeTrip(){
        val destination=savedTrip?:return
        val stop=savedStop;val remaining=savedQueuedStops
        selectDestination(destination,false)
        viaStop=stop;queuedStops=remaining
        resumePreview=true
        calculateRoute(destination)
    }
    private fun cancelCountdown(){countdownAllowed=false;countdown=null}

    private enum class NavAlert(val title:String,val detail:String,val tint:Long){
        NONE("","",0xFF13464B), GPS_WEAK("GPS","Waiting for precise GPS",0xFF85550D),
        GPS_LOST("GPS","Location unavailable",0xFF8C3036), CHECK_ROAD("Road","Confirming road position",0xFF85550D),
        OFF_ROUTE("Off route","Finding the planned road",0xFF934318),
        REROUTING("Routing","Finding a route",0xFF245080), NETWORK("Network","Route service unavailable · retry",0xFF8C3036),
        PAUSED("Paused","Guidance paused",0xFF52616E)
    }
    private var navAlert by mutableStateOf(NavAlert.NONE)
    private var quickMenu by mutableStateOf(false)
    private var quickPanel by mutableStateOf<String?>(null)
    private var sheetExpanded by mutableStateOf(false)
    private var viaStop by mutableStateOf<Place?>(null)
    private var stopArrived by mutableStateOf(false)
    private val signalWorker=Executors.newSingleThreadExecutor()
    private var signalBusy=false
    private var signalLastAt=0L
    private var signalCentre:GeoPoint?=null
    private var signalPoints=emptyList<Pair<Long,GeoPoint>>()
    private var routeSignalNodeIds=emptySet<Long>()
    private var fixedExit by mutableStateOf(0)
    private var junctionRemaining by mutableStateOf<Int?>(null)
    private var insideRoundabout by mutableStateOf(false)
    private var signalStatus by mutableStateOf("")
    private var nextSignal by mutableStateOf<Double?>(null)

    private var cameraSelected by mutableStateOf<Highway?>(null)
    private var sourceUrl by mutableStateOf("")
    private var sourceStatus by mutableStateOf("")

    private val ink = Color.rgb(23,43,65)
    private val muted = Color.rgb(92,111,129)
    private val navy = Color.rgb(19,40,61)
    private val drivingInk = Color.rgb(19,58,66)
    private val blue = Color.rgb(21,101,192)
    private val mint = Color.rgb(29,144,119)
    private val bg = Color.rgb(245,248,250)
    private val pale = Color.rgb(230,239,249)
    private val white = Color.WHITE
    private val red = Color.rgb(191,49,56)
    private lateinit var map: NavigationMap
    private var menuCollapsed by mutableStateOf(false)
    private val speedChip=Label()
    private val compassChip=Label()
    private val turnIcon=Label()
    private val followingInstruction=Label()
        private val overviewButton=Label()
    private var speech: TextToSpeech? = null
    private var speechReady = false
    private var voiceEnabled by mutableStateOf(true)
    private var spokenManeuver = -1.0
    private var spokenStage = 0
    private var lastCameraZoomAt = 0L
    private val instructionDistance=Label()
    private val etaLabel=Label()
    private var course: Float? = null
    private var deviceHeading: Float? = null
    private var sensorListener: SensorEventListener? = null
    private var offRouteSamples=0
    private var lastOffRouteFixAt=0L
    private var lastRerouteAt=0L
    private val locationLabel=Label("Location not acquired")
    private val tabs = listOf("Map", "R&R", "Live Cam", "Traffic")
    private var currentTab by mutableStateOf("Map")
    private var currentMode by mutableStateOf("Map")
    private var plannerReturnMode = "Map"
    private val worker = Executors.newSingleThreadExecutor()
    private val routeWorker = Executors.newFixedThreadPool(2)
    private var pendingLocation by mutableStateOf(false)
    private var gpsLocation by mutableStateOf<GeoPoint?>(null)
    private var gpsFixAt by mutableStateOf(0L)
    private var lastLocationAttempt = 0L
    private var locationListener: LocationListener? = null
    private var restStops by mutableStateOf<List<Place>>(emptyList())
    private var restStatus by mutableStateOf("Saved mapped rest areas")
    private var restLastCentre: GeoPoint? = null
    private var restLastAt = 0L
    private var searchQuery by mutableStateOf("")
    private var searchResults by mutableStateOf<List<Place>>(emptyList())
    private var searchStatus by mutableStateOf("")
    private var searchBusy by mutableStateOf(false)
    @Volatile private var searchGeneration = 0
    private val searchCache = mutableMapOf<String,List<Place>>()
    private var sourceView by mutableStateOf<WebView?>(null)
    
    private var guidance = false
    private var guidanceReady = false
    private var guidanceRequested = false
    private var guidanceFollow by mutableStateOf(false)
    private var guidanceJoined = false
    private var lastGuidanceLocation: Location? = null
    private var guidanceListener: LocationListener? = null
    private val guidanceLabel=Label()
    private val guidanceDistance=Label()
    private var restBusy by mutableStateOf(false)
    private var routeBusy by mutableStateOf(false)
    private var routeGeneration = 0
    private var routeSummary by mutableStateOf("")
    private var selected by mutableStateOf<Place?>(null)
    private var routeOrigin by mutableStateOf<GeoPoint?>(null)
    private var routeUsesGps by mutableStateOf(false)
    private var manualOrigin by mutableStateOf(false)
    private var pendingRoute: Place? = null
    private var gpsAccuracy by mutableStateOf(0f)
    private var routeOriginAccuracy by mutableStateOf(0f)
    private var routeOriginApproximate by mutableStateOf(false)
    private var bestLocation: Location? = null
    private var searchDraft by mutableStateOf("")
    private data class Maneuver(val atKm:Double,val instruction:String,val symbol:String,val road:String,val point:GeoPoint?,val countdown:JunctionCountdown?=null,val exit:Int=0,val exitPoint:GeoPoint?=null,val type:String="",val ref:String="",val sign:String="",val roadExit:String="",val lanes:List<LaneHint> = emptyList())
    private var maneuvers:List<Maneuver> = emptyList()
    private var routeLengthKm by mutableStateOf(0.0)
    private var routeDurationSeconds by mutableStateOf(0.0)
    private var travelSteps: List<TravelStep> = emptyList()
    private var tracker: RouteProgress? = null
    private var trackedKm by mutableStateOf(0.0)
    private var trackedFixAt = 0L
    private var lastValidFixAt = 0L
    private var resumeGuidance = false
    private var reusablePreview = false
    private val gpsWatchdog = object : Runnable {
        override fun run() {
            if(!guidance)return
            if(SystemClock.elapsedRealtime()-lastValidFixAt>15_000L){
                navAlert=NavAlert.GPS_LOST;updateSignals()
                stopVoice();map.routeUncertain=true;map.renderRoute()
                followingInstruction.text=""
                turnIcon.text="⌖"
                instructionDistance.text="GPS unavailable"
                guidanceLabel.text="Waiting for a reliable position"
                speedChip.text="— km/h"
                etaLabel.text="—"
                guidanceDistance.text="Last known route shown"
            }
            handler.postDelayed(this,2000)
        }
    }
    private val handler = Handler(Looper.getMainLooper())
    private data class Place(val name: String, val point: GeoPoint? = null, val detail: String = "", val kind:String="", val house:String="", val postcode:String="", val osmId:String="",val source:String="",val autoEnd:Boolean=false)
    private data class Highway(val code: String, val name: String, val operator: String)
    private val places = listOf(
        Place("AEON Mall Bukit Tinggi", GeoPoint(2.99397,101.4444), "Klang · mapped shopping centre"), Place("Klang", GeoPoint(3.0449,101.4456)), Place("Shah Alam", GeoPoint(3.0738,101.5183)),
        Place("Kuala Lumpur", GeoPoint(3.139,101.6869)), Place("Petaling Jaya", GeoPoint(3.1073,101.6067)),
        Place("Putrajaya", GeoPoint(2.9264,101.6964)), Place("KLIA", GeoPoint(2.7456,101.7072)),
        Place("Seremban", GeoPoint(2.7258,101.9381)), Place("Melaka", GeoPoint(2.1896,102.2501)),
        Place("Taman Pontian Jaya", GeoPoint(1.48689,103.42816), "Pontian, Johor · mapped neighbourhood"), Place("Johor Bahru", GeoPoint(1.4927,103.7414)), Place("Ipoh", GeoPoint(4.5975,101.0901)),
        Place("George Town", GeoPoint(5.4141,100.3288)), Place("Kuantan", GeoPoint(3.8077,103.3260)),
        Place("Kota Bharu", GeoPoint(6.1254,102.2381)), Place("Kuching", GeoPoint(1.5533,110.3592)),
        Place("Kota Kinabalu", GeoPoint(5.9804,116.0735)))
    private val savedRest = listOf(
        Place("Kawasan Rehat Sijangkang", GeoPoint(2.9465,101.5077), "Saved mapped location · direction unverified"),
        Place("Tanjung Dua Belas R&R (south-side site)", GeoPoint(2.91247,101.52732), "Saved mapped location · confirm motorway direction"),
        Place("Tanjung Dua Belas R&R (north-side site)", GeoPoint(2.91449,101.5268), "Saved mapped location · confirm motorway direction"),
        Place("Johan Setia R&R", detail="Resolve location in app"))
    private val highways = listOf(Highway("E1","North–South Expressway (North)","PLUS"), Highway("E1","New Klang Valley Expressway (NKVE)","PLUS"), Highway("E2","North–South Expressway (South)","PLUS"), Highway("E3","Malaysia–Singapore Second Link","PLUS"), Highway("E5","Shah Alam Expressway (KESAS)","LLM"))
    private fun open(url:String){showSource(url)}
    private fun allowedSource(url:String):Boolean {
        val uri=Uri.parse(url)
        val host=uri.host?.lowercase(Locale.US)?:return false
        return uri.scheme=="https" && listOf("llm.gov.my","plus.com.my","openstreetmap.org").any{host==it || host.endsWith(".$it")}
    }
    private fun showSource(url:String){
        if(!allowedSource(url)){toast("Source link unavailable.");return}
        closeSource();hideKeyboard()
        sourceUrl=url;sourceStatus="Loading official source…"
        val web=WebView(this)
        web.settings.javaScriptEnabled=true
        web.settings.domStorageEnabled=true
        web.settings.allowFileAccess=false
        web.settings.allowContentAccess=false
        web.settings.mixedContentMode=android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
        web.webChromeClient=WebChromeClient()
        web.webViewClient=object:WebViewClient(){
            override fun shouldOverrideUrlLoading(v:WebView,request:WebResourceRequest):Boolean{
                if(!request.isForMainFrame)return false
                val target=request.url.toString()
                if(request.url.scheme=="tel"){dial(request.url.schemeSpecificPart);return true}
                if(!allowedSource(target)){sourceStatus="Linked source unavailable in the app.";return true}
                return false
            }
            override fun onPageFinished(v:WebView,url:String){if(sourceStatus.startsWith("Loading"))sourceStatus="Official source · provider availability"}
            override fun onReceivedError(v:WebView,request:WebResourceRequest,error:WebResourceError){if(request.isForMainFrame)sourceStatus="Source unavailable. Retry or return."}
            override fun onReceivedHttpError(v:WebView,request:WebResourceRequest,response:android.webkit.WebResourceResponse){if(request.isForMainFrame)sourceStatus="Source returned HTTP ${response.statusCode}. Retry or return."}
        }
        sourceView=web
        web.loadUrl(url)
    }
    private fun closeSource(){
        val web=sourceView
        sourceView=null;sourceUrl=""
        if(web!=null){web.stopLoading();(web.parent as? ViewGroup)?.removeView(web);web.destroy()}
    }
    private fun dial(number:String){
        try{startActivity(Intent(Intent.ACTION_DIAL,Uri.parse("tel:$number")))}catch(_:Exception){toast("Dialler unavailable.")}
    }
    private fun toast(value:String)=Toast.makeText(this,value,Toast.LENGTH_SHORT).show()
    private fun number(value:Double,places:Int=5)=String.format(Locale.US,"%.${places}f",value)

    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        window.statusBarColor=bg;window.navigationBarColor=bg
        window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        try{HttpResponseCache.install(File(cacheDir,"http"),32L*1024*1024)}catch(_:Exception){}
        map=NavigationMap(this)
        audio=GuidanceAudio(this){speech?.stop()};calls=CallMonitor(this){if(calls.active){stopVoice()}else{spokenManeuver=-1.0;spokenStage=0}}
        updates=ComponentUpdates(getPreferences(MODE_PRIVATE))
        callStatusEnabled=getPreferences(MODE_PRIVATE).getBoolean("callStatus",true)
        audioMode=getPreferences(MODE_PRIVATE).getString("audioMode","Reduce media volume")?:"Reduce media volume"
        applyComponents()
        map.onPersonalMarker={id->if(currentMode=="Map")markerSelected=markerLookup[id]}
        val cm=getSystemService(ConnectivityManager::class.java)
        val callback=object:ConnectivityManager.NetworkCallback(){
            override fun onAvailable(network:Network){handler.post{
                if(isDestroyed)return@post
                if(map.status.contains("unavailable",true))map.retry()
                if(guidance && navAlert==NavAlert.NETWORK && !routeBusy)requestGuidanceRoute()
                checkComponents()
            }}
        }
        try{cm.registerDefaultNetworkCallback(callback);activeNetwork=callback}catch(_:Exception){}

        map.onPointSelected={point->if(currentMode=="Map")beginPin(Place("Selected map point",point),"Map")}
        map.onViewportIdle={_,_->}
        map.onInteraction={cancelCountdown();if(guidance){guidanceFollow=false;overviewButton.text="Follow"}}
        voiceEnabled=getPreferences(MODE_PRIVATE).getBoolean("voiceEnabled",true)
        themeMode=getPreferences(MODE_PRIVATE).getString("themeMode","Auto")?:"Auto";updateTheme()
        nearbyPreference=getPreferences(MODE_PRIVATE).getBoolean("nearbyPreference",true)
        autoStart=getPreferences(MODE_PRIVATE).getBoolean("autoStart",true)
        avoidTolls=getPreferences(MODE_PRIVATE).getBoolean("avoidTolls",false);avoidHighways=getPreferences(MODE_PRIVATE).getBoolean("avoidHighways",false)
        voiceVolume=getPreferences(MODE_PRIVATE).getFloat("voiceVolume",1f)
        home=readPlaces("Home").firstOrNull();work=readPlaces("Work").firstOrNull()
        favorites=readPlaces("favorites");recent=readPlaces("recent")
        val trip=readPlaces("trip");savedTrip=trip.firstOrNull();savedStop=trip.getOrNull(1);savedQueuedStops=trip.drop(2);refreshMarkers()
        @Suppress("DEPRECATION")
        val retained=lastCustomNonConfigurationInstance as? RetainedTrip
        restoreTrip(retained,savedInstanceState)
        setContent{
            MaterialTheme(colorScheme=if(nightMode)darkColorScheme(primary=ComposeColor(0xFF9AC8FF),surface=ComposeColor(0xFF182B3B),background=ComposeColor(0xFF102332)) else lightColorScheme(primary=ComposeColor(0xFF1765C2),onPrimary=ComposeColor.White,
                secondary=ComposeColor(0xFF1C625C),surface=ComposeColor(0xFFF9FBFD),background=ComposeColor(0xFFF3F6FA),
                surfaceVariant=ComposeColor(0xFFE8EEF5),onSurface=ComposeColor(0xFF14283C))){
                Screen()
            }
        }
        if(hasLocationPermission() && !restoreGuidancePending && !restorePreviewPending)handler.post{requestLocation()}
        handler.post{handleLaunchIntent(intent)}
    }

    private fun goToTab(mode:String){
        sheetExpanded=false
        if(currentMode=="Navigation" || currentMode=="Map" && selected!=null)discardTrip()
        showMode(mode)
    }
    private fun showMode(mode:String){
        if(mode=="Navigation" && currentMode!="Navigation" && currentMode!="RoutePreview" && currentMode!="AdjustPin")plannerReturnMode=if(currentMode=="R&R")"R&R" else "Map"
        if(mode!="Navigation")pendingRoute=null
        if(guidance && mode!="Guidance")stopGuidance()
        currentMode=mode
        currentTab=if(mode in tabs)mode else "Map"
        map.driving=mode=="Guidance"
        if(mode!="Guidance"){map.setSignals(emptyList(),emptyList());map.setManeuvers(emptyList());clearJunctionHint()}
        refreshMarkers()
        if(mode!="Guidance"){if(mode!="Navigation")map.northUp();map.courseBearing=null;map.guidancePosition=null;map.routeUncertain=false}
        map.renderRoute()
        if(mode=="R&R"){
            val centre=gpsLocation?:map.center
            val now=SystemClock.elapsedRealtime()
            if(!pendingLocation && (gpsLocation==null || now-gpsFixAt>120_000L) && now-lastLocationAttempt>30_000L && hasLocationPermission())handler.post{if(currentMode=="R&R")requestLocation()}
            if(!restBusy && (restLastCentre==null||distance(centre,restLastCentre!!)>3 || System.currentTimeMillis()-restLastAt>600_000))handler.post{if(currentMode=="R&R"&&!restBusy)findRest()}
        }
    }

    private fun toggleOverview(){
        if(guidanceFollow){guidanceFollow=false;overviewButton.text="Follow";fitRoute()}
        else{guidanceFollow=true;overviewButton.text="Overview";lastGuidanceLocation?.let{followCamera(it,true)}}
    }
    private fun toggleVoice(){
        voiceEnabled=!voiceEnabled
        getPreferences(MODE_PRIVATE).edit().putBoolean("voiceEnabled",voiceEnabled).apply()
        if(!voiceEnabled)stopVoice() else if(!speechReady)toast("Offline English voice unavailable")
    }
    private fun editSearch(value:String){
        if(value==searchDraft)return
        clearRoute();searchGeneration++;searchBusy=false;searchStatus="";searchResults=emptyList();searchQuery="";searchDraft=value
    }
    private fun searchMatches():List<Pair<Place,Int>>{
        val query=searchDraft.trim()
        val custom=listOfNotNull(directPlace(query))
        val local=(listOfNotNull(home,work)+favorites+recent+places).filter{query.isBlank()||score(query,it)!=null}
        val remote=if(query==searchQuery)searchResults else emptyList()
        val centre=gpsLocation?.takeIf{availablePlanningLocation()}
        return (custom+local+remote).distinctBy(::placeKey)
            .mapNotNull{p->(if(p in custom||p.kind in listOf("Plus Code","Shared location")||query.isBlank())0 else score(query,p))?.let{p to it}}
            .sortedWith(compareBy<Pair<Place,Int>>{it.second}.thenBy{if(nearbyPreference && centre!=null)it.first.point?.let{p->distance(centre,p)}?:Double.MAX_VALUE else 0.0})
    }

    @Composable
    private fun Screen(){
        val mode=currentMode
        LaunchedEffect(Unit){
            while(true){checkComponents();delay(30_000)}
        }
        LaunchedEffect(mode,searchDraft,selected){
            val term=searchDraft.trim()
            if(mode=="Navigation" && selected==null && term.length>=3 && term!=searchQuery){
                delay(850)
                if(currentMode=="Navigation" && searchDraft.trim()==term && selected==null)searchPlaces(term)
            }
        }
        LaunchedEffect(mode,autoStart,countdownAllowed,routeStepsOpen,quickPanel){
            if(mode=="RoutePreview" && autoStart && countdownAllowed && !routeStepsOpen && quickPanel==null && !manualOrigin && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED && freshLocation() && gpsAccuracy<=40){
                for(i in 5 downTo 1){
                    if(!countdownAllowed || !freshLocation() || gpsAccuracy>40)break
                    countdown=i;delay(1000)
                }
                if(countdown==1 && countdownAllowed && freshLocation() && gpsAccuracy<=40 && currentMode=="RoutePreview")startGuidance()
                countdown=null
            }
        }
        BackHandler(enabled=arrivalSummary!=null || sourceView!=null || mode!="Map" || selected!=null || quickPanel!=null || quickMenu || routeStepsOpen || markerSelected!=null ){handleBack()}
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
            Column(Modifier.fillMaxSize().systemBarsPadding()){
                Box(Modifier.fillMaxWidth().weight(1f)){
                    AndroidView(factory={map},modifier=Modifier.fillMaxSize(),update={view->view.visibility=if(mode=="Navigation")View.INVISIBLE else View.VISIBLE})
                    // The vector map is persistent across screens, including route preview and guidance.
                    if(mode!="Navigation" && map.status.isNotBlank())Surface(
                        modifier=Modifier.align(Alignment.Center).padding(16.dp),
                        color=MaterialTheme.colorScheme.surface,shape=RoundedCornerShape(24.dp),tonalElevation=3.dp
                    ){
                        Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){
                            Text(map.status,style=MaterialTheme.typography.bodySmall)
                            if(map.status.contains("unavailable",true))TextButton(onClick={map.retry()}){Text("Retry")}
                        }
                    }
                    when(mode){
                        "Guidance"->DrivingOverlay()
                        "RoutePreview"->PreviewOverlay()
                        "Map"->HomeOverlay()
                        "AdjustPin"->PinOverlay()
                        "Navigation"->Unit
                        else->{Header(Modifier.align(Alignment.TopCenter).padding(top=26.dp,start=12.dp,end=12.dp));AuxiliaryOverlay(mode)}
                    }
                    if(mode!="Navigation")Text("© OpenStreetMap · OpenFreeMap · OpenMapTiles",
                        modifier=Modifier.align(Alignment.TopStart).padding(6.dp).background(ComposeColor.White.copy(alpha=.86f),RoundedCornerShape(6.dp)).padding(4.dp),
                        color=ComposeColor(0xFF344757),style=MaterialTheme.typography.labelSmall)
                    if(mode=="Navigation")Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.surface){Planner()}
                    quickPanel?.let{AuxiliaryOverlay(it,true)}
                    if(routeStepsOpen)RouteDetails()
                    if(mode=="Map")arrivalSummary?.let{ArrivalOverlay(it)}
                    sourceView?.let{web->SourceOverlay(web)}
                }
            }
        }
        if(shareBusy)AlertDialog(onDismissRequest={shareGeneration++;shareBusy=false},title={Text("Opening shared location")},text={Row(verticalAlignment=Alignment.CenterVertically){CircularProgressIndicator(Modifier.size(24.dp));Text("Reading the shared map link",Modifier.padding(start=12.dp))}},confirmButton={TextButton(onClick={shareGeneration++;shareBusy=false}){Text("Cancel")}})
        if(shareError.isNotBlank())AlertDialog(onDismissRequest={shareError=""},title={Text("Shared location")},text={Text(shareError)},confirmButton={TextButton(onClick={shareError=""}){Text("Close")}})
        sharedPending?.let{shared->
            AlertDialog(onDismissRequest={sharedPending=null},title={Text("Shared destination")},text={Text(shared.label+"\nChoose how to use this location in your current trip.")},
                confirmButton={TextButton(onClick={sharedPending=null;endTrip();openShared(shared)}){Text("Replace trip")}},
                dismissButton={Row{if(shared.point!=null && !shared.approximate && guidance)TextButton(onClick={sharedPending=null;addStop(Place(shared.label,shared.point,"Shared coordinates","Shared location"))}){Text("Add stop")};TextButton(onClick={sharedPending=null}){Text("Cancel")}}})
        }

        cameraSelected?.let{highway->
            AlertDialog(onDismissRequest={cameraSelected=null},title={Text("${highway.code} · ${highway.name}")},
                text={Text("Live camera feed depends on the highway operator. Open the official source for current availability.")},
                confirmButton={TextButton(onClick={cameraSelected=null;open("https://www.llm.gov.my/awam/cctv1")}){Text("Open LLM")}},
                dismissButton={TextButton(onClick={cameraSelected=null}){Text("Close")}})
        }
    }

    @Composable
    private fun Header(modifier:Modifier=Modifier){
        Surface(modifier.fillMaxWidth(),shape=RoundedCornerShape(32.dp),color=MaterialTheme.colorScheme.surface,shadowElevation=4.dp){
            Row(Modifier.padding(start=12.dp,end=4.dp,top=3.dp,bottom=3.dp),verticalAlignment=Alignment.CenterVertically){
                Image(painterResource(R.drawable.app_icon),contentDescription="Laluan MY",modifier=Modifier.size(32.dp))
                Column(Modifier.weight(1f).padding(start=10.dp)){
                    Text("Laluan MY",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold,maxLines=1)
                    Text(locationLabel.text,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                IconButton(onClick={quickPanel="Settings";sheetExpanded=true},modifier=Modifier.size(44.dp)){Icon(Icons.Default.Settings,"Settings")}
            }
        }
    }

    private fun openNearby(type:String?=null){
        if(type!=null)facilityType=type
        quickMenu=false;quickPanel="Nearby";sheetExpanded=false;findFacilities()
    }

    @Composable
    private fun NearbyControl(size:androidx.compose.ui.unit.Dp=48.dp){
        FilledTonalIconButton(onClick={openNearby()},modifier=Modifier.size(size),colors=IconButtonDefaults.filledTonalIconButtonColors(containerColor=MaterialTheme.colorScheme.surface,contentColor=MaterialTheme.colorScheme.primary)){
            Icon(painterResource(R.drawable.ic_nearby),"Nearby facilities")
        }
    }

    @Composable
    private fun NearbyStrip(modifier:Modifier=Modifier){
        val facilities=listOf(Triple("Fuel","Fuel",R.drawable.ic_fuel),Triple("EV charging","EV",R.drawable.ic_ev),Triple("Parking","Parking",R.drawable.ic_parking),Triple("Food","Food",R.drawable.ic_food))
        Surface(modifier.fillMaxWidth(),shape=RoundedCornerShape(28.dp),color=MaterialTheme.colorScheme.surface,shadowElevation=3.dp){
            Row(Modifier.padding(horizontal=5.dp,vertical=3.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceEvenly){
                IconButton(onClick={openNearby()},modifier=Modifier.size(42.dp)){Icon(painterResource(R.drawable.ic_nearby),"Nearby",tint=MaterialTheme.colorScheme.primary)}
                facilities.forEach{(type,label,icon)->
                    Column(Modifier.weight(1f).clickable{openNearby(type)}.padding(vertical=5.dp),horizontalAlignment=Alignment.CenterHorizontally){
                        Icon(painterResource(icon),type,Modifier.size(20.dp),tint=MaterialTheme.colorScheme.primary)
                        Text(label,style=MaterialTheme.typography.labelSmall,maxLines=1)
                    }
                }
            }
        }
    }

    @Composable
    private fun RoundControl(label:String,icon:androidx.compose.ui.graphics.vector.ImageVector,action:()->Unit){
        FilledTonalIconButton(onClick=action,modifier=Modifier.size(48.dp),colors=IconButtonDefaults.filledTonalIconButtonColors(containerColor=MaterialTheme.colorScheme.surface,contentColor=MaterialTheme.colorScheme.primary)){
            Icon(icon,label)
        }
    }

    @Composable
    private fun QuickMenuPill(){
        Surface(shape=RoundedCornerShape(28.dp),shadowElevation=4.dp,color=MaterialTheme.colorScheme.surface){
            Row(verticalAlignment=Alignment.CenterVertically){
                if(quickMenu){
                    val entries=listOf("R&R" to Icons.Default.Place,"Live Cam" to Icons.Default.PlayArrow,"Traffic" to Icons.Default.Info,"SOS" to Icons.Default.Warning)
                    entries.forEach{(mode,icon)->
                        Column(Modifier.width(54.dp).clickable{quickMenu=false;quickPanel=mode;sheetExpanded=false;if(mode=="R&R")findRest()}.padding(vertical=8.dp),horizontalAlignment=Alignment.CenterHorizontally){
                            Icon(icon,mode,tint=MaterialTheme.colorScheme.primary)
                            Text(mode,style=MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                IconButton(onClick={quickMenu=!quickMenu}){Icon(if(quickMenu)Icons.Default.Close else Icons.Default.Menu,"Quick menu")}
            }
        }
    }
    @Composable
    private fun BoxScope.HomeOverlay(){
        BoxWithConstraints(Modifier.fillMaxSize()){
        val landscape=maxWidth>=520.dp && maxWidth>maxHeight
        val compact=maxHeight<360.dp
        val showNearbyStrip=!compact || (landscape && maxHeight>=280.dp)
        val fraction=if(landscape).48f else 1f
        Column(Modifier.align(if(landscape)Alignment.TopStart else Alignment.TopCenter).fillMaxWidth(fraction).padding(top=25.dp,start=10.dp,end=10.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Header()
            if(showNearbyStrip)NearbyStrip()
        }
        if(compact && (!landscape || maxHeight<280.dp)){
            Row(Modifier.align(Alignment.CenterEnd).padding(end=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(3.dp)){
                if(quickMenu)QuickMenuPill()else{
                    QuickMenuPill();NearbyControl(44.dp)
                    RoundControl("Current location",Icons.Default.LocationOn){requestLocation()}
                }
            }
        }else Column(Modifier.align(Alignment.CenterEnd).padding(end=10.dp),horizontalAlignment=Alignment.End,verticalArrangement=Arrangement.spacedBy(6.dp)){
            QuickMenuPill()
            RoundControl("Current location",Icons.Default.LocationOn){requestLocation()}
            RoundControl("Zoom in",Icons.Default.Add){cancelCountdown();map.changeZoom(1)}
            FilledTonalIconButton(onClick={map.changeZoom(-1)},modifier=Modifier.size(44.dp)){Text("−",fontSize=24.sp)}
        }
        Column(Modifier.align(if(landscape)Alignment.BottomStart else Alignment.BottomCenter).padding(10.dp).fillMaxWidth(fraction),verticalArrangement=Arrangement.spacedBy(5.dp)){
            markerSelected?.let{place->
                ElevatedCard(Modifier.fillMaxWidth()){Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)){Text(place.name,style=MaterialTheme.typography.titleMedium);Text(place.detail,maxLines=1)}
                    TextButton(onClick={markerSelected=null;selectDestination(place,true)}){Text("Route")}
                    IconButton(onClick={markerSelected=null}){Icon(Icons.Default.Close,"Close")}
                }}
            }
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                listOf("Home" to home,"Work" to work).forEach{(label,place)->if(place!=null)Surface(shape=RoundedCornerShape(28.dp),shadowElevation=3.dp,color=MaterialTheme.colorScheme.surface,modifier=Modifier.clickable{selectDestination(place,true)}){
                    Row(Modifier.padding(horizontal=16.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically){Icon(if(label=="Home")Icons.Default.Home else Icons.Default.Place,null);Spacer(Modifier.width(8.dp));Text(label)}
                }}
                if(savedTrip!=null)AssistChip(onClick={resumeTrip()},label={Text("Resume")})
            }
            Surface(Modifier.fillMaxWidth().clickable{openSearch()},shape=RoundedCornerShape(30.dp),shadowElevation=4.dp,color=MaterialTheme.colorScheme.surface){
                Row(Modifier.padding(horizontal=18.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically){Icon(Icons.Default.Search,null,tint=MaterialTheme.colorScheme.primary);Text("Where to?",Modifier.padding(start=14.dp),style=MaterialTheme.typography.titleMedium)}
            }
        }
    }
    }

    @Composable
    private fun BoxScope.PinOverlay(){
        val place=pinPlace?:return
        BoxWithConstraints(Modifier.fillMaxSize()){
        val landscape=maxWidth>=520.dp&&maxWidth>maxHeight
        val fraction=if(landscape).48f else 1f
        val cardMaxHeight=maxHeight*.60f
        ElevatedCard(Modifier.align(if(landscape)Alignment.TopStart else Alignment.TopCenter).padding(top=25.dp,start=10.dp,end=10.dp).fillMaxWidth(fraction)){
            Row(Modifier.padding(8.dp),verticalAlignment=Alignment.CenterVertically){
                IconButton(onClick={handleBack()}){Icon(Icons.Default.ArrowBack,"Back")}
                Column(Modifier.weight(1f)){Text(if(assignPlace!=null)"Confirm ${assignPlace}" else "Confirm destination",style=MaterialTheme.typography.titleMedium);Text(place.name,maxLines=2)}
            }
        }
        if(!pinNearbyOpen)Icon(Icons.Default.LocationOn,"Map centre pin",Modifier.align(Alignment.Center).offset(y=(-24).dp).size(48.dp),tint=ComposeColor(0xFF1565C0))
        Column(Modifier.align(Alignment.CenterEnd).padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            RoundControl("Zoom in",Icons.Default.Add){map.changeZoom(1)}
            FilledTonalIconButton(onClick={map.changeZoom(-1)},modifier=Modifier.size(48.dp)){Text("−",fontSize=24.sp)}
        }
        ElevatedCard(Modifier.align(if(landscape)Alignment.BottomStart else Alignment.BottomCenter).padding(10.dp).fillMaxWidth(fraction)){
            Column(Modifier.heightIn(max=cardMaxHeight).verticalScroll(rememberScrollState()).padding(12.dp)){
                Text(place.name,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
                if(place.detail.isNotBlank())Text(place.detail,style=MaterialTheme.typography.bodyMedium,maxLines=3)
                if(pinPartial)Text("Exact address not found · verify destination on map",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.labelMedium)
                else if(place.kind=="Road"||place.kind=="Area")Text("Approximate road or area location · position the pin at your destination",color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.labelMedium)
                else Text(listOf(place.kind,"Move map to adjust pin").filter{it.isNotBlank()}.joinToString(" · "),style=MaterialTheme.typography.labelMedium)
                Text("${number(map.center.lat,6)}, ${number(map.center.lon,6)}",style=MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
                    if(assignPlace==null && favoriteEdit==null)IconButton(onClick={favorite(place.copy(point=map.currentPoint()))}){Icon(if(favorites.any{samePlace(it,place)})Icons.Default.Star else Icons.Default.Add,"Save favorite")}
                    TextButton(onClick={pinNearbyOpen=true;searchNearbyPins()}){Text("Nearby places")}
                    Button(onClick={confirmPin()},modifier=Modifier.weight(1f),enabled=map.status.isBlank()){Text(assignPlace?.let{"Save $it"}?:if(favoriteEdit!=null)"Save" else "Route")}
                }
            }
        }
        if(pinNearbyOpen)Surface(Modifier.align(if(landscape)Alignment.CenterStart else Alignment.BottomCenter).fillMaxWidth(if(landscape).52f else 1f).fillMaxHeight(if(landscape)1f else .72f),shape=RoundedCornerShape(topStart=28.dp,topEnd=28.dp),shadowElevation=6.dp){
            Column(Modifier.fillMaxSize().padding(16.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){Text("Nearby addresses & places",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium);IconButton(onClick={pinNearbyOpen=false}){Icon(Icons.Default.Close,"Close")}}
                OutlinedTextField(pinNearbyQuery,{pinNearbyQuery=it},singleLine=true,placeholder={Text("Name, lot, address")},modifier=Modifier.fillMaxWidth())
                Row(verticalAlignment=Alignment.CenterVertically){Text(pinNearbyStatus,Modifier.weight(1f),style=MaterialTheme.typography.labelSmall);TextButton(onClick={searchPinArea()}){Text(if(pinNearbyQuery.isBlank())"Refresh" else "Find in area")}}
                val filter=pinNearbyQuery.trim()
                LazyColumn(Modifier.weight(1f)){
                    items(pinNearby.filter{filter.isBlank()||PlaceSearch.normalizedQuery(it.name+" "+it.detail).contains(PlaceSearch.normalizedQuery(filter),true)||score(filter,it)!=null}){candidate->
                        ListItem(headlineContent={Text(candidate.name)},supportingContent={Column{Text(candidate.detail);if(score(pinNearbyQuery,candidate)==3)Text("Road only · verify pin",color=MaterialTheme.colorScheme.error)}},leadingContent={Icon(Icons.Default.Place,null)},modifier=Modifier.clickable{
                            pinPlace=candidate;pinPartial=score(pinNearbyQuery,candidate)==3;pinNearbyOpen=false;pinNearbyGeneration++;candidate.point?.let{map.focus(it,18)}
                        })
                    }
                }
            }
        }
    }
    }

    @Composable
    private fun PreviewHeader(compact:Boolean){
        Row(Modifier.fillMaxWidth().padding(if(compact)4.dp else 6.dp),verticalAlignment=Alignment.CenterVertically){
            IconButton(onClick={handleBack()}){Icon(Icons.Default.ArrowBack,"Edit destination")}
            Column(Modifier.weight(1f)){
                Text(originLabel(),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(selected?.name?:"Destination",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis)
            }
            IconButton(onClick={discardTrip();showMode("Map")}){Icon(Icons.Default.Close,"Cancel route")}
        }
    }

    @Composable
    private fun PreviewDetails(compact:Boolean){
        Column(Modifier.fillMaxWidth().padding(horizontal=if(compact)8.dp else 13.dp,vertical=6.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){
                    Text("${(routeDurationSeconds/60).roundToInt().coerceAtLeast(1)} min",style=if(compact)MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
                    Text("${number(routeLengthKm,1)} km · driving estimate",style=MaterialTheme.typography.bodyMedium)
                    viaStop?.let{Text("Via ${it.name} · $stopEstimate",style=MaterialTheme.typography.labelSmall)}
                    Text("No live traffic",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    if(routeOriginApproximate)Text("Estimated from approximate location. Guidance waits for precise GPS.",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.error)
                }
                FilledTonalIconButton(onClick={selected?.let{beginPin(it,"RoutePreview")}},modifier=Modifier.size(44.dp)){Icon(Icons.Default.Edit,"Adjust pin")}
                FilledTonalIconButton(onClick={cancelCountdown();routeStepsOpen=true},modifier=Modifier.size(44.dp)){Icon(Icons.Default.List,"Route steps")}
            }
            if(routeOptions.size>1)Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                routeOptions.forEachIndexed{index,option->FilterChip(selected=index==activeOption,onClick={cancelCountdown();activeOption=index;applyOption(option);fitRoute()},label={Text("${(option.seconds/60).roundToInt()} min · ${number(option.km,1)} km")})}
            }
        }
    }

    @Composable
    private fun PreviewActions(compact:Boolean){
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp,vertical=6.dp),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically){
            if(countdown!=null)TextButton(onClick={cancelCountdown()}){Text("Pause")}
            Button(onClick={cancelCountdown();startGuidance()},modifier=Modifier.weight(1f).height(if(compact)42.dp else 48.dp),shape=RoundedCornerShape(25.dp)){
                Icon(Icons.Default.PlayArrow,null,Modifier.size(19.dp));Spacer(Modifier.width(6.dp));Text(countdown?.let{"Start navigation ($it)"}?:"Start navigation",maxLines=1,style=MaterialTheme.typography.labelLarge)
            }
        }
    }

    @Composable
    private fun BoxScope.PreviewOverlay(){
        BoxWithConstraints(Modifier.fillMaxSize()){
            val landscape=maxWidth>=520.dp&&maxWidth>maxHeight
            val compact=maxHeight<360.dp
            val availableHeight=(maxHeight-32.dp).coerceAtLeast(1.dp)
            val cardMaxHeight=(maxHeight*.60f).coerceAtLeast(1.dp)
            if(landscape){
                ElevatedCard(Modifier.align(Alignment.TopStart).padding(top=24.dp,start=8.dp,end=8.dp).width((maxWidth*.42f).coerceIn(260.dp,410.dp)).heightIn(max=availableHeight),shape=RoundedCornerShape(24.dp)){
                    Column(Modifier.fillMaxWidth()){
                        PreviewHeader(true)
                        HorizontalDivider()
                        Column(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState())){PreviewDetails(true)}
                        PreviewActions(true)
                    }
                }
            }else{
                ElevatedCard(Modifier.align(Alignment.TopCenter).padding(top=24.dp,start=10.dp,end=10.dp).fillMaxWidth()){PreviewHeader(compact)}
                ElevatedCard(Modifier.align(Alignment.BottomCenter).padding(10.dp).fillMaxWidth().heightIn(max=cardMaxHeight),shape=RoundedCornerShape(28.dp)){
                    Column(Modifier.fillMaxWidth()){
                        Column(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState())){PreviewDetails(compact)}
                        PreviewActions(compact)
                    }
                }
            }
            Column(Modifier.align(Alignment.CenterEnd).padding(8.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                RoundControl("Fit route",Icons.Default.Place){cancelCountdown();fitRoute()}
                RoundControl("Zoom in",Icons.Default.Add){map.changeZoom(1)}
                FilledTonalIconButton(onClick={map.changeZoom(-1)},modifier=Modifier.size(48.dp)){Text("−",fontSize=24.sp)}
            }
        }
    }

    @Composable
    private fun SignalLamp(alert:NavAlert){
        val flashing=alert==NavAlert.GPS_WEAK||alert==NavAlert.OFF_ROUTE
        val transition=rememberInfiniteTransition(label="warning lamp")
        val pulse by transition.animateFloat(.4f,1f,infiniteRepeatable(tween(950),RepeatMode.Reverse),label="lamp brightness")
        Surface(shape=RoundedCornerShape(20.dp),color=ComposeColor.Black.copy(alpha=.22f)){
            Row(Modifier.padding(horizontal=10.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                if(alert==NavAlert.REROUTING)CircularProgressIndicator(Modifier.size(16.dp),strokeWidth=2.dp,color=ComposeColor.White)
                else Box(Modifier.size(11.dp).alpha(if(flashing)pulse else 1f).background(
                    if(alert==NavAlert.GPS_LOST||alert==NavAlert.NETWORK)ComposeColor(0xFFFFB4A9)else ComposeColor(0xFFFFD77C),RoundedCornerShape(50)))
                Text(alert.title,style=MaterialTheme.typography.labelLarge,color=ComposeColor.White)
            }
        }
    }

    @Composable
    private fun GuidanceButtons(compact:Boolean){
        val size=if(compact)44.dp else 48.dp
        NearbyControl(size)
        FilledTonalIconButton(onClick={guidanceFollow=true;overviewButton.text="Overview";lastGuidanceLocation?.let{followCamera(it,true)}},modifier=Modifier.size(size),colors=IconButtonDefaults.filledTonalIconButtonColors(containerColor=MaterialTheme.colorScheme.surface,contentColor=MaterialTheme.colorScheme.primary)){Icon(Icons.Default.LocationOn,"Follow position")}
        if(navAlert!=NavAlert.NONE)FilledTonalIconButton(onClick={requestGuidanceRoute()},modifier=Modifier.size(size),colors=IconButtonDefaults.filledTonalIconButtonColors(containerColor=MaterialTheme.colorScheme.surface,contentColor=MaterialTheme.colorScheme.primary)){Icon(Icons.Default.Refresh,"Recalculate")}
        FilledTonalIconButton(onClick={toggleVoice()},modifier=Modifier.size(size),colors=IconButtonDefaults.filledTonalIconButtonColors(containerColor=MaterialTheme.colorScheme.surface,contentColor=MaterialTheme.colorScheme.primary)){
            Icon(painterResource(if(voiceEnabled)R.drawable.ic_voice_on else R.drawable.ic_voice_off),if(voiceEnabled)"Mute navigation voice" else "Enable navigation voice")
        }
    }

    @Composable
    private fun ManeuverBadge(symbol:String,exit:Int,size:androidx.compose.ui.unit.Dp){
        Box(Modifier.size(size)){
            ManeuverArrow(symbol,Modifier.align(Alignment.Center).size(size*.84f))
            if(exit>0)Surface(Modifier.align(Alignment.TopEnd),shape=androidx.compose.foundation.shape.CircleShape,color=ComposeColor.White,contentColor=ComposeColor(0xFF15464B)){
                Text("$exit",Modifier.padding(horizontal=4.dp,vertical=1.dp),style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold)
            }
        }
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun TurnPreviewStrip(compact:Boolean){
        if(navAlert!=NavAlert.NONE || turnPreviews.isEmpty())return
        FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
            turnPreviews.forEach{turn->
                Surface(shape=RoundedCornerShape(24.dp),color=ComposeColor(NavAlert.NONE.tint),contentColor=ComposeColor.White,shadowElevation=2.dp){
                    Row(Modifier.padding(start=9.dp,end=6.dp,top=4.dp,bottom=4.dp),verticalAlignment=Alignment.CenterVertically){
                        Text(if(turn.intervalKm>=1)"${number(turn.intervalKm,1)} km" else "${(turn.intervalKm*1000).roundToInt()} m",style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.SemiBold,maxLines=1)
                        Spacer(Modifier.width(3.dp))
                        ManeuverBadge(turn.symbol,turn.exit,if(compact)22.dp else 24.dp)
                    }
                }
            }
        }
    }

    @Composable
    private fun GuidanceStack(compact:Boolean){
        Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(5.dp)){
            GuidanceInstructions(compact)
            TurnPreviewStrip(compact)
        }
    }

    @Composable
    private fun GuidanceInstructions(compact:Boolean){
        val alert=navAlert
        Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(22.dp),color=ComposeColor(alert.tint),contentColor=ComposeColor.White,shadowElevation=2.dp){
            Column(Modifier.clickable{routeStepsOpen=true}.padding(horizontal=10.dp,vertical=if(compact)7.dp else 10.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                if(alert==NavAlert.NONE){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        ManeuverBadge(turnIcon.text,fixedExit,if(compact)46.dp else 54.dp)
                        junctionRemaining?.let{count->
                            val pulse=if(insideRoundabout){val value by rememberInfiniteTransition(label="roundabout").animateFloat(.67f,1f,infiniteRepeatable(tween(850),RepeatMode.Reverse),label="exit count");value}else 1f
                            Surface(Modifier.padding(start=4.dp).size(if(compact)32.dp else 38.dp).alpha(pulse),shape=androidx.compose.foundation.shape.CircleShape,color=if(insideRoundabout)ComposeColor(0xFFFFCD65)else ComposeColor.White.copy(alpha=.18f),contentColor=if(insideRoundabout)ComposeColor(0xFF493000)else ComposeColor.White){Box(contentAlignment=Alignment.Center){Text("$count",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)}}
                        }
                        Column(Modifier.weight(1f).padding(start=7.dp)){
                            Text(instructionDistance.text,style=if(compact)MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Bold,maxLines=1)
                            Text(guidanceLabel.text,style=if(compact)MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium,maxLines=if(compact)2 else 3,overflow=TextOverflow.Ellipsis)
                        }
                        if(calls.active){val pulse by rememberInfiniteTransition(label="call").animateFloat(.45f,1f,infiniteRepeatable(tween(900),RepeatMode.Reverse),label="call lamp");Icon(Icons.Default.Call,if(calls.state==CallMonitor.State.RINGING)"Incoming call" else "Call in progress",Modifier.size(20.dp).alpha(if(calls.state==CallMonitor.State.RINGING)pulse else 1f))}
                    }
                    if(roadReference.isNotBlank()||roadExit.isNotBlank()||roadDestination.isNotBlank()){
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp),verticalAlignment=Alignment.CenterVertically){
                            if(roadReference.isNotBlank())Surface(shape=RoundedCornerShape(7.dp),color=ComposeColor(0xFFFFD569),contentColor=ComposeColor(0xFF352600)){Text(roadReference,Modifier.widthIn(max=100.dp).padding(horizontal=6.dp,vertical=3.dp),style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)}
                            if(roadExit.isNotBlank())Surface(shape=RoundedCornerShape(7.dp),color=ComposeColor.White,contentColor=ComposeColor(0xFF15464B)){Text("Exit $roadExit",Modifier.widthIn(max=105.dp).padding(horizontal=6.dp,vertical=3.dp),style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)}
                            if(roadDestination.isNotBlank())Text(roadDestination,Modifier.weight(1f),style=MaterialTheme.typography.labelMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                        }
                    }
                    if(laneHints.isNotEmpty()&&laneHints.size<=8){
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(3.dp)){
                            laneHints.forEach{lane->Surface(Modifier.weight(1f),shape=RoundedCornerShape(7.dp),color=if(lane.valid)ComposeColor(0xFF29877A)else ComposeColor.White.copy(alpha=.07f),contentColor=ComposeColor.White){
                                Row(Modifier.padding(vertical=3.dp).alpha(if(lane.valid)1f else .42f),horizontalArrangement=Arrangement.Center){lane.arrows.take(3).forEach{symbol->ManeuverArrow(symbol,Modifier.size(if(lane.arrows.size>1)14.dp else 23.dp))}}
                            }}
                        }
                    }
                    nextSignal?.takeIf{it<.5}?.let{km->Text("Signal ahead · ${(km*1000).roundToInt()} m",style=MaterialTheme.typography.labelSmall)}
                }else{
                    Row(verticalAlignment=Alignment.CenterVertically){
                        ManeuverArrow(turnIcon.text,Modifier.size(if(compact)36.dp else 46.dp))
                        Column(Modifier.weight(1f).padding(start=8.dp)){Text(alert.title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold);Text(alert.detail,style=MaterialTheme.typography.bodySmall,maxLines=2,overflow=TextOverflow.Ellipsis)}
                        if(calls.active)Icon(Icons.Default.Call,"Call in progress",Modifier.size(19.dp))
                        SignalLamp(alert)
                    }
                }
            }
        }
    }

    @Composable
    private fun SpeedReadout(){
        Column(horizontalAlignment=Alignment.CenterHorizontally){
            Text(speedChip.text.ifBlank{"— km/h"}.substringBefore(" "),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
            Text("km/h",style=MaterialTheme.typography.labelSmall)
        }
    }

    @Composable
    private fun TripControls(compact:Boolean,landscape:Boolean){
        Column(Modifier.fillMaxWidth().padding(horizontal=7.dp,vertical=4.dp)){
            viaStop?.let{stop->Row(Modifier.fillMaxWidth().padding(horizontal=5.dp),verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){Text("Via ${stop.name}",style=MaterialTheme.typography.labelLarge,maxLines=1,overflow=TextOverflow.Ellipsis);if(!compact)Text(stopEstimate.ifBlank{"Then ${selected?.name.orEmpty()}"},style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)}
                TextButton(onClick={continueTrip()}){Text(if(stopArrived)"Continue" else "Skip")}
            }}
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                FilledTonalIconButton(onClick={completeTrip()},modifier=Modifier.size(44.dp),colors=IconButtonDefaults.filledTonalIconButtonColors(containerColor=ComposeColor(0xFFFFE5E3),contentColor=ComposeColor(0xFFA32C2C))){Icon(if(instructionDistance.text=="Arriving")Icons.Default.Check else Icons.Default.Close,if(instructionDistance.text=="Arriving")"Finish trip" else "End navigation")}
                if(!landscape)Box(Modifier.padding(horizontal=5.dp)){SpeedReadout()}
                Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
                    Text(if(navAlert==NavAlert.NONE)etaLabel.text else "—",style=if(compact)MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold,maxLines=1)
                    Text(if(navAlert!=NavAlert.NONE)"Waiting for guidance" else guidanceDistance.text,style=MaterialTheme.typography.labelMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                FilledTonalIconButton(onClick={toggleOverview()},modifier=Modifier.size(44.dp)){Icon(painterResource(if(guidanceFollow)R.drawable.ic_overview else R.drawable.ic_follow),if(guidanceFollow)"Route overview" else "Follow driving view")}
            }
        }
    }

    @Composable
    private fun BoxScope.DrivingOverlay(){
        BoxWithConstraints(Modifier.fillMaxSize()){
            val landscape=maxWidth>=520.dp&&maxWidth>maxHeight
            val compact=maxHeight<380.dp
            val panelWidth=(maxWidth*.35f).coerceIn(220.dp,360.dp)
            val verticalRail=maxHeight>=285.dp
            val density=LocalDensity.current
            val margin=with(density){8.dp.roundToPx()}
            val topMargin=with(density){25.dp.roundToPx()}
            if(landscape){
                var etaHeight by remember{mutableStateOf(84.dp)}
                val topCardLimit=(maxHeight-24.dp-8.dp-8.dp-etaHeight).coerceAtLeast(48.dp)
                Box(Modifier.align(Alignment.TopStart).padding(top=24.dp,start=8.dp).width(panelWidth).heightIn(max=topCardLimit).verticalScroll(rememberScrollState()).onSizeChanged{size->map.setDrivingInsets(top=topMargin,bottom=margin,left=size.width+margin*2)}){GuidanceStack(true)}
                Surface(Modifier.align(Alignment.BottomStart).padding(start=8.dp,bottom=8.dp).width(panelWidth).onSizeChanged{size->etaHeight=with(density){size.height.toDp()}},shape=RoundedCornerShape(24.dp),color=MaterialTheme.colorScheme.surface,shadowElevation=4.dp){TripControls(true,true)}
                Column(Modifier.align(Alignment.TopEnd).padding(top=24.dp,end=8.dp),horizontalAlignment=Alignment.End,verticalArrangement=Arrangement.spacedBy(5.dp)){
                    QuickMenuPill()
                    if(!quickMenu){if(verticalRail)GuidanceButtons(true)else Row(horizontalArrangement=Arrangement.spacedBy(3.dp)){GuidanceButtons(true)}}
                }
                Surface(Modifier.align(Alignment.BottomStart).padding(start=panelWidth+18.dp,bottom=12.dp),shape=RoundedCornerShape(24.dp),color=MaterialTheme.colorScheme.surface,shadowElevation=3.dp){Box(Modifier.padding(horizontal=14.dp,vertical=5.dp)){SpeedReadout()}}
            }else{
                Box(Modifier.align(Alignment.TopCenter).padding(top=24.dp,start=8.dp,end=8.dp).fillMaxWidth().onSizeChanged{size->map.setDrivingInsets(top=size.height+topMargin,left=0)}){GuidanceStack(compact)}
                if(compact)Row(Modifier.align(Alignment.CenterEnd).padding(end=8.dp),horizontalArrangement=Arrangement.spacedBy(3.dp),verticalAlignment=Alignment.CenterVertically){QuickMenuPill();if(!quickMenu)GuidanceButtons(true)}
                else Column(Modifier.align(Alignment.CenterEnd).padding(end=8.dp),horizontalAlignment=Alignment.End,verticalArrangement=Arrangement.spacedBy(6.dp)){QuickMenuPill();GuidanceButtons(false)}
                Surface(Modifier.align(Alignment.BottomCenter).padding(8.dp).fillMaxWidth().onSizeChanged{size->map.setDrivingInsets(bottom=size.height+margin)},shape=RoundedCornerShape(27.dp),color=MaterialTheme.colorScheme.surface,shadowElevation=4.dp){TripControls(compact,false)}
            }
        }
    }

    @Composable
    private fun BoxScope.ArrivalOverlay(summary:ArrivalSummary){
        LaunchedEffect(summary){if(summary.automatic){delay(8000);if(arrivalSummary==summary)arrivalSummary=null}}
        BoxWithConstraints(Modifier.fillMaxSize()){
            val landscape=maxWidth>=520.dp&&maxWidth>maxHeight
            Surface(Modifier.align(if(landscape)Alignment.CenterStart else Alignment.BottomCenter).padding(12.dp).fillMaxWidth(if(landscape).40f else 1f),shape=RoundedCornerShape(28.dp),color=MaterialTheme.colorScheme.surface,shadowElevation=8.dp){
                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Surface(shape=androidx.compose.foundation.shape.CircleShape,color=ComposeColor(0xFF17745F),contentColor=ComposeColor.White){Box(Modifier.size(46.dp),contentAlignment=Alignment.Center){Icon(Icons.Default.Check,"Arrived",Modifier.size(30.dp))}}
                        Column(Modifier.weight(1f).padding(start=12.dp)){Text("Trip complete",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text(summary.destination,style=MaterialTheme.typography.bodyMedium,maxLines=2,overflow=TextOverflow.Ellipsis)}
                        IconButton(onClick={arrivalSummary=null}){Icon(Icons.Default.Close,"Dismiss trip summary")}
                    }
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        listOf("${summary.minutes} min" to "Trip time","${number(summary.distanceKm,1)} km" to "Tracked",summary.arrivedAt to "Arrived").forEach{(value,label)->
                            Surface(Modifier.weight(1f),shape=RoundedCornerShape(15.dp),color=MaterialTheme.colorScheme.surfaceVariant){Column(Modifier.padding(8.dp),horizontalAlignment=Alignment.CenterHorizontally){Text(value,style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.Bold,maxLines=1);Text(label,style=MaterialTheme.typography.labelSmall)}}
                        }
                    }
                    Button(onClick={arrivalSummary=null},modifier=Modifier.fillMaxWidth()){Text("Done")}
                }
            }
        }
    }

    @Composable
    private fun BoxScope.AuxiliaryOverlay(mode:String,whileDriving:Boolean=false){
        val title=when(mode){"Navigation"->assignPlace?.let{"Set $it"}?:"Plan a route";"Settings"->"Settings";"About"->"About";"Updates"->"Components & updates";"Nearby"->"Nearby facilities";"R&R"->"Rest & service areas";"Live Cam"->"Highway cameras";"Traffic"->"Traffic info";else->"Roadside assistance"}
        BoxWithConstraints(Modifier.fillMaxSize()){
        val landscape=maxWidth>=520.dp&&maxWidth>maxHeight
        val compact=maxHeight<360.dp
        Surface(Modifier.align(if(landscape)Alignment.CenterStart else Alignment.BottomCenter).fillMaxWidth(if(landscape).56f else 1f).fillMaxHeight(if(landscape)1f else if(compact).85f else if(mode=="Navigation") .73f else if(sheetExpanded) .78f else .48f),
            shape=RoundedCornerShape(topStart=28.dp,topEnd=28.dp),tonalElevation=3.dp,shadowElevation=6.dp){
            Column(Modifier.fillMaxSize()){
                Box(Modifier.fillMaxWidth().height(24.dp).pointerInput(Unit){
                    detectVerticalDragGestures{change,amount->change.consume();if(amount < -6)sheetExpanded=true else if(amount>6){
                        if(sheetExpanded)sheetExpanded=false else if(whileDriving)quickPanel=null else if(mode!="Navigation")showMode("Map")
                    }}
                },contentAlignment=Alignment.Center){Box(Modifier.width(42.dp).height(4.dp).background(MaterialTheme.colorScheme.outlineVariant,RoundedCornerShape(4.dp))) }
                Row(Modifier.fillMaxWidth().padding(horizontal=18.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically){
                    Text(title,Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
                    if(mode!="Navigation")IconButton(onClick={sheetExpanded=!sheetExpanded}){Icon(if(sheetExpanded)Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,"Resize panel")}
                    IconButton(onClick={sheetExpanded=false;if(whileDriving)quickPanel=null else if(mode=="Navigation"){discardTrip();showMode(plannerReturnMode)}else showMode("Map")}){Icon(Icons.Default.Close,"Close")}
                }
                when(mode){
                    "Navigation"->Planner()
                    "R&R"->RestDirectory()
                    "Live Cam"->CameraDirectory()
                    "Traffic"->TrafficDirectory()
                    "SOS"->Assistance()
                    "Settings"->SettingsPanel()
                    "About"->AboutPanel()
                    "Updates"->UpdatesPanel()
                    "Nearby"->FacilitiesPanel()
                }
            }
        }
    }

    }

    @Composable
    private fun Planner(){
        val focus=LocalFocusManager.current
        val keyboard=LocalSoftwareKeyboardController.current
        val requester=remember{FocusRequester()}
        val imeVisible=WindowInsets.ime.getBottom(LocalDensity.current)>0
        var imeWasVisible by remember{mutableStateOf(false)}
        LaunchedEffect(imeVisible){
            if(imeVisible)imeWasVisible=true
            else if(imeWasVisible){
                delay(160)
                if(searchFocusRequest==0){focus.clearFocus();searchFocused=false}
                imeWasVisible=false
            }
        }
        LaunchedEffect(searchFocusRequest){
            if(searchFocusRequest>0){
                imeWasVisible=false
                if(selected==null && clearSearchFocus==0){
                    withFrameNanos{}
                    requester.requestFocus()
                    withFrameNanos{}
                    keyboard?.show()
                }
                searchFocusRequest=0
            }
        }
        LaunchedEffect(clearSearchFocus){if(clearSearchFocus>0){focus.clearFocus();keyboard?.hide();clearSearchFocus=0}}
        Column(Modifier.fillMaxSize().imePadding().padding(horizontal=16.dp)){
            Row(Modifier.fillMaxWidth().padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
                IconButton(onClick={handleBack()}){Icon(Icons.Default.ArrowBack,"Back")}
                OutlinedTextField(value=searchDraft,onValueChange={editSearch(it)},singleLine=true,placeholder={Text(assignPlace?.let{"Search for $it"}?:"Where to?")},leadingIcon={Icon(Icons.Default.Search,null)},trailingIcon={if(searchDraft.isNotBlank())IconButton(onClick={editSearch("")}){Icon(Icons.Default.Clear,"Clear search")}},keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),keyboardActions=KeyboardActions(onSearch={focus.clearFocus();keyboard?.hide();if(selected==null)searchPlaces(searchDraft)}),shape=RoundedCornerShape(28.dp),modifier=Modifier.weight(1f).focusRequester(requester).onFocusChanged{searchFocused=it.isFocused})
                IconButton(onClick={focus.clearFocus();keyboard?.hide();quickPanel="Settings";sheetExpanded=true}){Icon(Icons.Default.Settings,"Settings")}
            }
            if(!imeVisible && (!freshLocation() || gpsAccuracy>40)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Icon(Icons.Default.Warning,null,Modifier.size(16.dp),tint=MaterialTheme.colorScheme.error)
                    Text(if(!hasLocationPermission())"Location permission required" else if(pendingLocation)"Acquiring location…" else if(gpsLocation!=null)"Weak GPS · search available" else "Location unavailable · search available",Modifier.weight(1f).padding(start=6.dp),style=MaterialTheme.typography.labelSmall)
                    TextButton(onClick={requestLocation()}){Text(if(hasLocationPermission())"Locate" else "Enable")}
                }
            }
            if(searchDraft.isNotBlank() && selected==null && directPlace(searchDraft)==null){
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    FilterChip(nearbyPreference,{nearbyPreference=true;getPreferences(MODE_PRIVATE).edit().putBoolean("nearbyPreference",true).apply();searchPlaces(searchDraft,force=true)},label={Text("Nearby first")})
                    FilterChip(!nearbyPreference,{nearbyPreference=false;getPreferences(MODE_PRIVATE).edit().putBoolean("nearbyPreference",false).apply();searchPlaces(searchDraft,force=true)},label={Text("Malaysia")})
                    if(PlaceSearch.address(searchDraft)!=null)TextButton(onClick={focus.clearFocus();keyboard?.hide();searchPlaces(searchDraft,detailed=true,force=true)},enabled=!searchBusy){Text("Exact address")}
                }
            }
            if(searchBusy||routeBusy)LinearProgressIndicator(Modifier.fillMaxWidth())
            LazyColumn(Modifier.weight(1f),contentPadding=PaddingValues(bottom=15.dp)){
                selected?.let{place->item{ElevatedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp)){
                    Text(place.name,style=MaterialTheme.typography.titleMedium);Text(routeSummary.ifBlank{"Preparing route"})
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        if(!routeBusy && !pendingLocation && map.route.isEmpty())TextButton(onClick={calculateRoute(place)}){Text("Retry route")}
                        TextButton(onClick={beginPin(place,"Navigation")}){Text("View on map")}
                    }
                    if(map.route.isNotEmpty())TextButton(onClick={showMode("RoutePreview");fitRoute()}){Text("Preview")}
                }}}}
                if(searchDraft.isBlank() && assignPlace==null){
                    if(savedTrip!=null)item{ListItem(headlineContent={Text("Resume trip")},supportingContent={Text(savedTrip?.name.orEmpty())},modifier=Modifier.clickable{resumeTrip()})}
                    items(listOf("Home" to home,"Work" to work)){(slot,place)->
                        var menu by remember{mutableStateOf(false)}
                        ListItem(headlineContent={Text(place?.name?:"Set $slot")},supportingContent={Text(slot)},leadingContent={Icon(if(slot=="Home")Icons.Default.Home else Icons.Default.Place,null)},trailingContent={
                            if(place!=null)Box{IconButton(onClick={menu=true}){Icon(Icons.Default.MoreVert,"Manage $slot")}
                                DropdownMenu(menu,{menu=false}){
                                    DropdownMenuItem(text={Text(if(place.autoEnd)"Auto-end on arrival · On" else "Auto-end on arrival · Off")},onClick={menu=false;toggleSavedAutoEnd(slot,place)})
                                    DropdownMenuItem(text={Text("Change address")},onClick={menu=false;openSearch(slot)})
                                    DropdownMenuItem(text={Text("Adjust pin")},onClick={menu=false;assignPlace=slot;beginPin(place)})
                                    DropdownMenuItem(text={Text("Remove")},onClick={menu=false;if(slot=="Home")home=null else work=null;writePlaces(slot,emptyList());refreshMarkers()})
                                }
                            }else Icon(Icons.Default.Add,"Set $slot")
                        },modifier=Modifier.clickable{if(place==null)openSearch(slot)else selectDestination(place,true)})
                    }
                    if(favorites.isNotEmpty())item{Text("Favorites",Modifier.padding(vertical=12.dp),style=MaterialTheme.typography.titleMedium)}
                    items(favorites){place->SavedPlaceRow(place,true)}
                    if(recent.isNotEmpty())item{Row(verticalAlignment=Alignment.CenterVertically){Text("Recent",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium);TextButton(onClick={recent=emptyList();writePlaces("recent",recent);refreshMarkers()}){Text("Clear history")}}}
                    items(recent){place->SavedPlaceRow(place,false)}
                }
                if(assignPlace!=null && searchDraft.isBlank())item{TextButton(onClick={beginPin(Place(assignPlace!!,gpsLocation?:map.center))}){Text("Choose on map")}}
                if(searchStatus.isNotBlank())item{
                    Row(verticalAlignment=Alignment.CenterVertically){Text(searchStatus,Modifier.weight(1f).padding(vertical=6.dp),style=MaterialTheme.typography.labelMedium)
                        if(searchStatus.startsWith("Online search unavailable") && searchDraft.isNotBlank() && selected==null)TextButton(onClick={searchPlaces(searchDraft)}){Text("Retry search")}
                    }
                }
                val results=if(searchDraft.isBlank() || selected!=null)emptyList()else searchMatches()
                if(searchDraft.isNotBlank() && selected==null && results.isEmpty() && !searchBusy)item{Column(Modifier.padding(12.dp)){Text("No exact mapped destination",style=MaterialTheme.typography.bodyMedium);Text("Try a street and postcode, a business name, coordinates or a Plus Code.",style=MaterialTheme.typography.bodySmall);TextButton(onClick={beginPin(Place(searchDraft,gpsLocation?:map.center,"Manually selected location","Map pin"))}){Text("Choose location on map")}}}
                items(results){(place,match)->
                    ListItem(headlineContent={Text(place.name,fontWeight=FontWeight.SemiBold)},supportingContent={Column{
                        if(place.detail.isNotBlank())Text(place.detail,maxLines=2,overflow=TextOverflow.Ellipsis)
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Text(place.kind.ifBlank{"Saved place"},style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
                            gpsLocation?.takeIf{availablePlanningLocation()}?.let{origin->place.point?.let{p->Text(" · ${number(distance(origin,p),1)} km away",style=MaterialTheme.typography.labelSmall)}}
                        }
                        if(match==2)Text("Similar spelling · confirm destination",color=MaterialTheme.colorScheme.error)
                        if(match==3)Text("Exact address not found · road location",color=MaterialTheme.colorScheme.error)
                    }},leadingContent={Icon(Icons.Default.Place,null,tint=MaterialTheme.colorScheme.primary)},trailingContent={if(place.point!=null && assignPlace==null){if(match>=2 || place.kind=="Road" || place.kind=="Area")IconButton(onClick={focus.clearFocus();keyboard?.hide();beginPin(place)}){Icon(Icons.Default.Place,"Confirm position")}else IconButton(onClick={favorite(place)}){Icon(if(favorites.any{samePlace(it,place)})Icons.Default.Star else Icons.Default.Add,"Favorite")}}},
                    modifier=Modifier.clickable{focus.clearFocus();keyboard?.hide();beginPin(place)})
                    HorizontalDivider()
                }
            }
        }
    }

    @Composable
    private fun SavedPlaceRow(place:Place,isFavorite:Boolean){
        var menu by remember{mutableStateOf(false)}
        var rename by remember{mutableStateOf(false)}
        var name by remember{mutableStateOf(place.name)}
        ListItem(headlineContent={Text(place.name)},supportingContent={Text(place.detail,maxLines=1)},leadingContent={Icon(if(isFavorite)Icons.Default.Star else Icons.Default.Refresh,null)},modifier=Modifier.clickable{selectDestination(place,true)},trailingContent={Box{
            IconButton(onClick={menu=true}){Icon(Icons.Default.MoreVert,"Manage place")}
            DropdownMenu(menu,{menu=false}){
                if(isFavorite){
                    DropdownMenuItem(text={Text("Rename")},onClick={menu=false;name=place.name;rename=true})
                    DropdownMenuItem(text={Text("Adjust pin")},onClick={menu=false;favoriteEdit=place;beginPin(place)})
                }
                if(isFavorite)DropdownMenuItem(text={Text(if(place.autoEnd)"Auto-end on arrival · On" else "Auto-end on arrival · Off")},onClick={menu=false;toggleSavedAutoEnd(null,place)})
                DropdownMenuItem(text={Text("Remove")},onClick={menu=false;if(isFavorite)favorite(place)else{recent=recent.filterNot{samePlace(it,place)};writePlaces("recent",recent);refreshMarkers()}})
            }
        }})
        if(rename)AlertDialog(onDismissRequest={rename=false},title={Text("Rename favorite")},text={OutlinedTextField(name,{name=it},singleLine=true)},confirmButton={TextButton(onClick={favorites=favorites.map{if(samePlace(it,place))it.copy(name=name.trim())else it};writePlaces("favorites",favorites);refreshMarkers();rename=false},enabled=name.isNotBlank()){Text("Save")}},dismissButton={TextButton(onClick={rename=false}){Text("Cancel")}})
    }
    @Composable
    private fun SettingsPanel(){
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){Text("Auto-start navigation",Modifier.weight(1f));Switch(autoStart,{autoStart=it;cancelCountdown();getPreferences(MODE_PRIVATE).edit().putBoolean("autoStart",it).apply()})}
            Text("Starts after 5 seconds with a fresh, precise GPS fix.",style=MaterialTheme.typography.bodySmall)
            Row(verticalAlignment=Alignment.CenterVertically){Text("Voice guidance",Modifier.weight(1f));Switch(voiceEnabled,{toggleVoice()})}
            Row(verticalAlignment=Alignment.CenterVertically){Text("Avoid tolls",Modifier.weight(1f));Switch(avoidTolls,{avoidTolls=it;getPreferences(MODE_PRIVATE).edit().putBoolean("avoidTolls",it).apply()})}
            Row(verticalAlignment=Alignment.CenterVertically){Text("Avoid highways",Modifier.weight(1f));Switch(avoidHighways,{avoidHighways=it;getPreferences(MODE_PRIVATE).edit().putBoolean("avoidHighways",it).apply()})}
            Text("Routing preferences apply to the next route. Provider support varies.",style=MaterialTheme.typography.bodySmall)
            Text("Appearance")
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                listOf("Auto","Day","Night").forEach{mode->FilterChip(selected=themeMode==mode,onClick={themeMode=mode;getPreferences(MODE_PRIVATE).edit().putString("themeMode",mode).apply();updateTheme()},label={Text(mode)})}
            }
            HorizontalDivider(Modifier.padding(vertical=12.dp))
            Text("Navigation audio",style=MaterialTheme.typography.titleMedium)
            listOf("Reduce media volume","Pause media","Mix audio","Mute guidance").forEach{mode->Row(Modifier.fillMaxWidth().clickable{audioMode=mode;getPreferences(MODE_PRIVATE).edit().putString("audioMode",mode).apply();stopVoice()},verticalAlignment=Alignment.CenterVertically){RadioButton(audioMode==mode,onClick={audioMode=mode;getPreferences(MODE_PRIVATE).edit().putString("audioMode",mode).apply();stopVoice()});Text(mode)}}
            Text("Voice volume")
            Slider(voiceVolume,{voiceVolume=it;getPreferences(MODE_PRIVATE).edit().putFloat("voiceVolume",it).apply()})
            Row(verticalAlignment=Alignment.CenterVertically){Text("Call status",Modifier.weight(1f));Switch(callStatusEnabled,{enabled->
                callStatusEnabled=enabled;getPreferences(MODE_PRIVATE).edit().putBoolean("callStatus",enabled).apply()
                if(enabled && guidance)calls.refresh()else calls.close()
            })}
            Text("Optional call indicator from Android audio mode. Availability varies by device.",style=MaterialTheme.typography.bodySmall)
            TextButton(onClick={quickPanel="Updates";sheetExpanded=true}){Text("Components & updates")}
            TextButton(onClick={quickPanel="About";sheetExpanded=true}){Text("About")}
        }
    }
    @Composable
    private fun AboutPanel(){
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Image(painterResource(R.drawable.app_icon),"Laluan MY",Modifier.size(64.dp))
            Text("Laluan MY",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
            Text("0.9.0 Alpha 3 · Malaysian driving companion")
            Text("Independent, personal, non-profit open-source project")
            Text("Credits",style=MaterialTheme.typography.titleMedium)
            Text("Alan Tan — Creator & Maintainer")
            Text("ChatGPT & OpenAI Codex — AI-assisted Development")
            HorizontalDivider()
            Text("Powered by",style=MaterialTheme.typography.titleMedium)
            Text("Kotlin 2.2.21 · Jetpack Compose BOM 2025.10.00 · Material 3 1.4.0 · MapLibre Native 13.8.0")
            Text("OpenStreetMap · OpenFreeMap · OSRM · Photon · Overpass API · Open Location Code")
            Text("Android Audio Focus, audio mode and Text-to-Speech")
            Text("Map data © OpenStreetMap contributors · ODbL")
            Text("Local places and trips remain on this device. Search and route requests send relevant coordinates or text to configured providers. Navigation voice uses Android audio focus; call indication uses system audio mode.")
            TextButton(onClick={quickPanel="Updates";sheetExpanded=true}){Text("Component versions & updates")}
            TextButton(onClick={open("https://www.openstreetmap.org/copyright")}){Text("Map data attribution")}
            Text("Third-party licenses: Kotlin and AndroidX (Apache-2.0), MapLibre Native (BSD-2-Clause), OSRM (BSD-2-Clause), Photon (Apache-2.0), OpenStreetMap data (ODbL). External services have their own usage terms.",style=MaterialTheme.typography.bodySmall)
        }
    }
    @Composable
    private fun UpdatesPanel(){
        var url by remember{mutableStateOf(updates.manifestUrl)}
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("App 0.9.0 Alpha 3")
            Text("MapLibre 13.8.0 · Kotlin 2.2.21 · Compose 2025.10.00",style=MaterialTheme.typography.bodySmall)
            Text("Data version: ${updates.version}")
            Text(if(updates.lastUpdated>0)"Last updated: "+Date(updates.lastUpdated).toString() else "Bundled service configuration")
            Text(updates.status)
            Row(verticalAlignment=Alignment.CenterVertically){Text("Automatic component updates",Modifier.weight(1f));Switch(updates.automatic,{updates.changeAutomatic(it)})}
            OutlinedTextField(url,{url=it},label={Text("Trusted HTTPS manifest URL")},singleLine=true,modifier=Modifier.fillMaxWidth())
            Text("Optional data-only update source. Releases must be provided by the project maintainer. App code and SDKs update with the APK.",style=MaterialTheme.typography.bodySmall)
            Row{TextButton(onClick={if(updates.setSource(url))updates.check(true)else toast("Enter an HTTPS URL")}){Text("Save & check")};TextButton(onClick={updates.check(true)}){Text("Check now")}}
            TextButton(onClick={if(currentMode=="Map"&&!routeBusy){updates.restore();applyComponents()}else toast("Finish the current trip first")}){Text("Restore previous configuration")}
            Text("Updates apply when no trip is active.",style=MaterialTheme.typography.bodySmall)
        }
    }
    private fun fetchNearbyPhoton(centre:GeoPoint,type:String,tags:List<String>):List<Place>{
        val base=updates.config.photon.trimEnd('/').removeSuffix("/api")
        val filters=tags.joinToString(""){"&osm_tag="+URLEncoder.encode("amenity:$it","UTF-8")}
        val response=JSONObject(fetch("$base/reverse?lat=${number(centre.lat)}&lon=${number(centre.lon)}&radius=12&limit=40$filters"))
        val features=response.getJSONArray("features")
        val matched=JSONArray()
        for(i in 0 until features.length()){
            val feature=features.getJSONObject(i)
            val properties=feature.optJSONObject("properties")?:continue
            if(properties.optString("osm_key")!="amenity" || properties.optString("osm_value") !in tags)continue
            if(properties.optString("name").isBlank())properties.put("name",type)
            matched.put(feature)
        }
        return parsePhoton(JSONObject().put("features",matched)).filter{place->place.point?.let{distance(centre,it)<=12.0}==true}
    }

    private fun fetchNearbyOverpass(around:String,type:String,tags:List<String>):List<Place>{
        val filter=tags.joinToString("|")
        val query="[out:json][timeout:12];nwr[\"amenity\"~\"^($filter)$\"](around:$around);out center tags;"
        val elements=fetchOverpass(query).getJSONArray("elements")
        return (0 until elements.length()).mapNotNull{i->
            val e=elements.getJSONObject(i)
            val pos=e.optJSONObject("center")?:e
            val lat=pos.optDouble("lat");val lon=pos.optDouble("lon")
            if(!lat.isFinite()||!lon.isFinite()||abs(lat)>85||abs(lon)>180)null
            else Place(e.optJSONObject("tags")?.optString("name")?.ifBlank{type}?:type,GeoPoint(lat,lon),type,source="OpenStreetMap / Overpass")
        }
    }

    private fun findFacilities(){
        val location=gpsLocation?.takeIf{availablePlanningLocation()}
        val centre=location?:map.center
        val type=facilityType
        val corridor=if(guidance)tracker?.remainingPath(trackedKm).orEmpty() else emptyList()
        val samples=mutableListOf<GeoPoint>();var travelled=0.0;var previous:GeoPoint?=null
        for(point in corridor){previous?.let{travelled+=distance(it,point)};if(travelled>15)break;if(samples.isEmpty()||distance(samples.last(),point)>.8)samples.add(point);previous=point}
        val alongRoute=samples.size>1
        val around=if(alongRoute)"2000,"+samples.joinToString(","){"${number(it.lat)},${number(it.lon)}"} else "12000,${number(centre.lat)},${number(centre.lon)}"
        val tags=when(type){"EV charging"->listOf("charging_station");"Parking"->listOf("parking");"Food"->listOf("restaurant","fast_food");else->listOf("fuel")}
        val generation=++facilityGeneration
        facilityStatus="Searching nearby…";facilityResults=emptyList()
        facilityWorker.execute{
            if(generation!=facilityGeneration)return@execute
            var source=if(alongRoute)"Upcoming route · OpenStreetMap" else if(location!=null)"Nearby · Photon / OpenStreetMap" else "Map area · Photon / OpenStreetMap"
            var result:List<Place>?=null
            try{
                result=if(alongRoute)fetchNearbyOverpass(around,type,tags) else fetchNearbyPhoton(centre,type,tags)
            }catch(e:Exception){android.util.Log.w("LaluanNearby","Primary facility lookup failed: ${e.javaClass.simpleName}")}
            if(generation!=facilityGeneration)return@execute
            if(result.isNullOrEmpty()){
                try{
                    val fallback=if(alongRoute)fetchNearbyPhoton(centre,type,tags) else fetchNearbyOverpass(around,type,tags)
                    if(fallback.isNotEmpty()||result==null){
                        result=fallback
                        source=if(alongRoute)"Nearby · route search unavailable" else if(location!=null)"Nearby · OpenStreetMap" else "Map area · OpenStreetMap"
                    }
                }catch(e:Exception){android.util.Log.w("LaluanNearby","Backup facility lookup failed: ${e.javaClass.simpleName}")}
            }
            val sorted=result?.distinctBy(::placeKey)?.sortedBy{distance(centre,it.point!!)}?.take(40).orEmpty()
            val status=when{
                result==null->"Facility services unavailable · retry"
                sorted.isEmpty()->"No facilities found in available map data"
                else->"$source · nearest first"
            }
            handler.post{if(generation==facilityGeneration){facilityResults=sorted;facilityStatus=status}}
        }
    }
    @Composable
    private fun FacilitiesPanel(){
        Column(Modifier.fillMaxSize().padding(horizontal=16.dp)){
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                listOf("Fuel","EV charging","Parking","Food").forEach{type->FilterChip(facilityType==type,{facilityType=type;findFacilities()},label={Text(type)})}
            }
            Row(verticalAlignment=Alignment.CenterVertically){Text(facilityStatus,Modifier.weight(1f),style=MaterialTheme.typography.labelSmall);TextButton(onClick={findFacilities()}){Text("Refresh")}}
            LazyColumn(Modifier.weight(1f)){items(facilityResults){place->ListItem(headlineContent={Text(place.name)},supportingContent={Text("${number(distance(gpsLocation?.takeIf{availablePlanningLocation()}?:map.center,place.point!!),1)} km straight-line")},trailingContent={Text(if(guidance)"Add stop" else "Route")},modifier=Modifier.clickable{if(guidance)addStop(place)else selectDestination(place,true)})}}
        }
    }

    @Composable
    private fun BoxScope.RouteDetails(){
        val active=currentMode=="Guidance"
        val progress=tracker?.let{if(it.lengthKm>0)trackedKm/it.lengthKm*routeLengthKm else 0.0}?:0.0
        val steps=if(active)routeDetails.filter{it.atKm>=progress-.012}.take(3) else routeDetails
        BoxWithConstraints(Modifier.fillMaxSize()){
        val landscape=maxWidth>=520.dp&&maxWidth>maxHeight
        val compact=maxHeight<360.dp
        Surface(Modifier.align(if(landscape)Alignment.CenterStart else Alignment.BottomCenter).fillMaxWidth(if(landscape).56f else 1f).fillMaxHeight(if(landscape)1f else if(compact).90f else if(sheetExpanded).78f else .48f),shape=RoundedCornerShape(topStart=28.dp,topEnd=28.dp),shadowElevation=6.dp){
            Column(Modifier.padding(16.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){Text(if(active)"Upcoming turns" else "Route steps",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge);IconButton(onClick={sheetExpanded=!sheetExpanded}){Icon(if(sheetExpanded)Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,"Resize")};IconButton(onClick={routeStepsOpen=false}){Icon(Icons.Default.Close,"Close")}}
                if(active && navAlert!=NavAlert.NONE)Text(navAlert.detail,color=MaterialTheme.colorScheme.error)
                viaStop?.let{Text("Via ${it.name} · $stopEstimate",style=MaterialTheme.typography.labelMedium)}
                if(queuedStops.isNotEmpty())Column{
                    queuedStops.forEachIndexed{index,place->Row(verticalAlignment=Alignment.CenterVertically){Text("${index+2}. ${place.name}",Modifier.weight(1f),maxLines=1);IconButton(onClick={if(!stopArrived){if(index==0){val old=viaStop;viaStop=place;queuedStops=listOfNotNull(old)+queuedStops.drop(1)}else queuedStops=queuedStops.toMutableList().apply{val item=removeAt(index);add(index-1,item)};checkpoint();requestGuidanceRoute()}},enabled=!stopArrived){Icon(Icons.Default.KeyboardArrowUp,"Move stop earlier")};IconButton(onClick={queuedStops=queuedStops.filterIndexed{i,_->i!=index};checkpoint();requestGuidanceRoute()}){Icon(Icons.Default.Close,"Remove stop")}}}
                }
                LazyColumn(Modifier.weight(1f)){
                    items(steps){step->
                        ListItem(headlineContent={Text(step.instruction)},supportingContent={Text(if(active)"${((step.atKm-progress).coerceAtLeast(0.0)*1000).roundToInt()} m ahead" else step.distance)},leadingContent={Surface(color=ComposeColor(0xFF13464B),shape=RoundedCornerShape(12.dp)){ManeuverArrow(step.symbol,Modifier.size(44.dp))}},modifier=Modifier.clickable{step.point?.let{if(active){guidanceFollow=false;overviewButton.text="Follow"};map.focus(it,16);routeStepsOpen=false}})
                        HorizontalDivider()
                    }
                }
                if(active)TextButton(onClick={say(guidanceLabel.text)}){Text("Replay voice guidance")}
                else Button(onClick={routeStepsOpen=false;cancelCountdown();startGuidance()},modifier=Modifier.fillMaxWidth()){Text("Start navigation")}
            }
        }
    }
    }

    @Composable
    private fun RestDirectory(){
        var query by remember(currentMode){mutableStateOf("")}
        val centre=gpsLocation?:map.center
        val results=(restStops+savedRest).distinctBy{it.point?.let{p->"${number(p.lat,3)},${number(p.lon,3)}"}?:it.name}
            .filter{it.name.contains(query,true)}.sortedBy{it.point?.let{p->distance(centre,p)}?:Double.MAX_VALUE}
        Column(Modifier.fillMaxSize().padding(horizontal=16.dp)){
            OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),singleLine=true,placeholder={Text("Search R&R")},leadingIcon={Icon(Icons.Default.Search,null)},shape=RoundedCornerShape(22.dp))
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text("Nearest first · ${distanceBasis()}",Modifier.weight(1f),style=MaterialTheme.typography.labelMedium)
                TextButton(onClick={findRest()},enabled=!restBusy){Text(if(restBusy)"Finding" else "Refresh")}
            }
            Text(restStatus,style=MaterialTheme.typography.labelSmall)
            LazyColumn(Modifier.weight(1f),contentPadding=PaddingValues(bottom=14.dp)){
                items(results){place->
                    ListItem(headlineContent={Text(place.name,fontWeight=FontWeight.SemiBold)},supportingContent={Text(
                        (place.point?.let{"${number(distance(centre,it),1)} km straight-line · "}?: "Location unresolved · ")+place.detail)},
                        leadingContent={Icon(Icons.Default.Place,null)},trailingContent={if(currentMode=="Guidance" && place.point!=null)Text("Add stop",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary) else Icon(Icons.Default.ArrowForward,"Directions")},
                        modifier=Modifier.clickable{
                            if(currentMode=="Guidance"){
                                if(place.point!=null)addStop(place) else toast("Mapped coordinates unavailable")
                            }else if(place.point!=null)selectDestination(place,true)
                            else{quickPanel=null;showMode("Navigation");searchPlaces(place.name)}
                        })
                    HorizontalDivider()
                }
                if(currentMode!="Guidance")item{TextButton(onClick={if(query.isNotBlank()){quickPanel=null;showMode("Navigation");searchPlaces(query)}}){Text("Search map by name")}}
                item{TextButton(onClick={open("https://www.plus.com.my/")}){Text("PLUS directory")}}
            }
        }
    }

    @Composable
    private fun CameraDirectory(){
        var query by remember(currentMode){mutableStateOf("")}
        LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(horizontal=16.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            item{ElevatedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp)){Text("Official CCTV",style=MaterialTheme.typography.titleMedium);Text("Camera availability is provided by the highway operator.");TextButton(onClick={open("https://www.llm.gov.my/awam/cctv1")}){Text("Open LLM CCTV")}}}}
            item{OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),singleLine=true,placeholder={Text("Search highway")},leadingIcon={Icon(Icons.Default.Search,null)})}
            items(highways.filter{(it.code+" "+it.name).contains(query,true)}){highway->
                ListItem(headlineContent={Text(highway.name)},supportingContent={Text(highway.operator)},
                    leadingContent={Surface(shape=RoundedCornerShape(8.dp),color=ComposeColor(0xFFFFDE83)){Text(highway.code,Modifier.padding(10.dp),fontWeight=FontWeight.Bold)}},
                    trailingContent={Icon(Icons.Default.ArrowForward,"Open highway")},modifier=Modifier.clickable{cameraSelected=highway})
            }
        }
    }

    @Composable
    private fun TrafficDirectory(){
        LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            item{Text("Live traffic feed unavailable. Check the official sources for current road conditions.",style=MaterialTheme.typography.bodyMedium)}
            item{SourceCard("LLM","Malaysian Highway Authority","Official traffic page"){open("https://www.llm.gov.my/awam/traffic")}}
            item{SourceCard("PLUS","Expressway advisories","Official updates"){open("https://www.plus.com.my/")}}
            item{OutlinedButton(onClick={dial("1800887752")}){Text("Traffic hotline 1800-88-7752")}}
        }
    }

    @Composable
    private fun SourceCard(title:String,detail:String,actionLabel:String,action:()->Unit){
        ElevatedCard(Modifier.fillMaxWidth()){
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                Text(title,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                Text(detail,style=MaterialTheme.typography.bodyMedium)
                TextButton(onClick=action){Text(actionLabel);Icon(Icons.Default.ArrowForward,null,Modifier.padding(start=8.dp).size(18.dp))}
            }
        }
    }

    @Composable
    private fun Assistance(){
        LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            item{SourceCard("Emergency assistance","Malaysia emergency line","Call 999"){dial("999")}}
            item{SourceCard("Highway assistance","LLM traffic information hotline","Call 1800-88-7752"){dial("1800887752")}}
            item{
                val point=gpsLocation
                SourceCard("Your location",point?.let{"${number(it.lat)}, ${number(it.lon)}"}?:"Location not available",if(point==null)"Find location" else "Copy coordinates"){
                    if(point==null)requestLocation() else{
                        (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Location","${number(point.lat)}, ${number(point.lon)}"))
                        toast("Coordinates copied")
                    }
                }
            }
        }
    }

    @Composable
    private fun BoxScope.SourceOverlay(web:WebView){
        BoxWithConstraints(Modifier.fillMaxSize()){
        val landscape=maxWidth>=520.dp&&maxWidth>maxHeight
        Surface(Modifier.align(if(landscape)Alignment.CenterStart else Alignment.BottomCenter).fillMaxWidth(if(landscape).65f else 1f).fillMaxHeight(if(landscape)1f else if(maxHeight<360.dp).90f else if(sheetExpanded) .78f else .48f),shape=RoundedCornerShape(topStart=26.dp,topEnd=26.dp),color=MaterialTheme.colorScheme.surface){
            Column(Modifier.fillMaxSize()){
                Row(Modifier.padding(8.dp),verticalAlignment=Alignment.CenterVertically){
                    IconButton(onClick={closeSource()}){Icon(Icons.Default.ArrowBack,"Back")}
                    Text(Uri.parse(sourceUrl).host.orEmpty(),Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                    IconButton(onClick={sheetExpanded=!sheetExpanded}){Icon(if(sheetExpanded)Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,"Resize source")}
                    IconButton(onClick={sourceStatus="Loading official source…";web.loadUrl(sourceUrl)}){Icon(Icons.Default.Refresh,"Retry")}
                }
                Text(sourceStatus,Modifier.padding(horizontal=12.dp,vertical=6.dp),style=MaterialTheme.typography.labelSmall)
                AndroidView(factory={web},modifier=Modifier.fillMaxWidth().weight(1f))
            }
        }
    }

    }

    private fun resetRouteResult(){routeOptions=emptyList();activeOption=0;routeDetails=emptyList();nextSignal=null;map.setSignals(emptyList(),emptyList());map.setManeuvers(emptyList());routeSignalNodeIds=emptySet();clearJunctionHint();pendingRoute=null;routeGeneration++;routeBusy=false;routeSummary="";maneuvers=emptyList();routeLengthKm=0.0;routeDurationSeconds=0.0;map.route=emptyList();map.remainingRoute=null;map.guidancePosition=null;map.routeUncertain=false;map.approach=null;tracker=null;travelSteps=emptyList();trackedKm=0.0;trackedFixAt=0L;map.renderRoute()}
    private fun clearRoute(){cancelCountdown();stopAtKm=null;stopEstimate="";resetRouteResult();if(!manualOrigin)routeOrigin=null;selected=null;map.destination=null;map.renderRoute()}
    private fun selectDestination(place: Place, calculate: Boolean=false) {
        arrivalSummary=null
        if(assignPlace!=null && place.point!=null){beginPin(place);return}
        markerSelected=null;quickPanel=null;cancelCountdown();resumePreview=false;if(currentMode!="Navigation"){manualOrigin=false;routeOrigin=null;routeUsesGps=false};viaStop=null;queuedStops=emptyList();stopArrived=false
        if(!manualOrigin)routeOrigin=null
        searchDraft=place.name;searchQuery=place.name;searchResults=emptyList();searchStatus="";searchGeneration++;searchBusy=false
        selected=place;resetRouteResult();map.destination=place.point;map.renderRoute();hideKeyboard();showMode("Navigation")
        if(calculate && place.point!=null)calculateRoute(place)
    }
    private fun searchPlaces(query: String,detailed:Boolean=false,force:Boolean=false) {
        val term=query.trim();if(term.isBlank())return
        if(searchBusy && term==searchQuery && !force)return
        clearRoute();searchGeneration++
        searchQuery=term;searchDraft=term
        directPlace(term)?.let{searchResults=listOf(it);searchBusy=false;searchStatus="Exact coordinate area · confirm pin";return}
        val bias=searchBias()
        val cacheKey=term.lowercase(Locale.US)+"|"+bias+"|"+detailed
        if(!force)searchCache[cacheKey]?.let{searchResults=it;searchStatus="Malaysia-wide results";searchBusy=false;return}
        val code=PlusCode.parse(term)
        val shared=if(SharedDestination.appearsToBeLocation(term))SharedDestination.parse(term)else null
        val reference=gpsLocation?.takeIf{availablePlanningLocation()}
        searchBusy=true;searchResults=emptyList();searchStatus="Searching mapped places…";val generation=++searchGeneration
        searchWorker.execute{
            try{
                if(generation!=searchGeneration)return@execute
                val results=if(shared!=null && shared.point==null){
                    val result=if(shared.link!=null)try{SharedDestination.expand(shared)}catch(_:Exception){null}else shared
                    if(result?.point!=null)listOf(Place(result.label,result.point,if(result.approximate)"Approximate position · verify pin" else "Shared map coordinates","Shared location",source="Shared location"))
                    else (result?.query?:shared.query)?.let{query->waitSearchRate();fetchPhoton(PlaceSearch.normalizedQuery(query),bias).filter{score(query,it)!=null}.map{it.copy(kind="Shared location")}}?:emptyList()
                }else if(code!=null && !code.full){
                    val locality=if(code.locality.isNotBlank()){
                        waitSearchRate()
                        fetchPhoton(code.locality,"").filter{candidate->candidate.kind=="Area" && PlaceSearch.match(code.locality,candidate.name,candidate.detail)?.let{it<=1}==true}
                            .minByOrNull{PlaceSearch.match(code.locality,it.name,it.detail)?:3}?.point
                    }else reference
                    if(locality==null)emptyList() else listOfNotNull(PlusCode.recover(code,locality)?.let{point->Place(code.code,point,"Recovered near ${code.locality.ifBlank{"current location"}} · verify pin","Plus Code",source="Open Location Code")})
                }else{
                    waitSearchRate()
                    if(generation!=searchGeneration)return@execute
                    val address=if(detailed)PlaceSearch.address(term)else null
                    if(address!=null){
                        val params=listOfNotNull("street" to address.street,address.house?.let{"housenumber" to it},address.postcode?.let{"postcode" to it},address.city?.let{"city" to it}).joinToString("&"){(k,v)->"$k=${URLEncoder.encode(v,"UTF-8")}"}
                        val base=updates.config.photon.trimEnd('/').removeSuffix("/api")
                        val precise=try{parsePhoton(JSONObject(fetch("$base/structured?$params&countrycode=MY&limit=30$bias")))}catch(_:Exception){emptyList()}
                        if(precise.any{score(term,it)?.let{rank->rank<3}==true})precise
                        else{
                            waitSearchRate();if(generation!=searchGeneration)return@execute
                            val roadQuery=listOfNotNull(address.street,address.postcode,address.city).joinToString(" ")
                            (precise+fetchPhoton(roadQuery,bias)).distinctBy(::placeKey)
                        }
                    }else fetchPhoton(PlaceSearch.normalizedQuery(term),bias)
                }
                val matches=results.filter{it.kind in listOf("Plus Code","Shared location")||score(term,it)!=null}.distinctBy(::placeKey)
                runOnUiThread{
                    if(generation!=searchGeneration||isDestroyed)return@runOnUiThread
                    searchBusy=false;searchResults=matches
                    if(matches.isNotEmpty())searchCache[cacheKey]=matches
                    searchStatus=when{
                        shared!=null && matches.isEmpty()->"Could not resolve shared location · paste coordinates or Plus Code"
                        code!=null && matches.isEmpty()->"Enter a full Plus Code or include its town"
                        matches.isEmpty()->"No mapped match · try address details or map pin"
                        matches.all{it.kind=="Plus Code"}->"Recovered code · verify location"
                        matches.all{it.kind=="Shared location"}->"Shared location · verify pin"
                        matches.all{score(term,it)==3}->"Exact address not found · related roads"
                        else->"Malaysia-wide results · best match first"
                    }
                }
            }catch(_:Exception){runOnUiThread{if(generation==searchGeneration&&!isDestroyed){searchBusy=false;searchStatus="Online search unavailable. Saved places and map pin remain available."}}}
        }
    }
    private fun hideKeyboard(){currentFocus?.let { (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(it.windowToken,0) }}
    private fun hasLocationPermission() =
        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED ||
        checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED

    private fun freshLocation() = gpsLocation!=null && SystemClock.elapsedRealtime()-gpsFixAt in 0L..30_000L

    private fun availablePlanningLocation() = gpsLocation!=null && gpsAccuracy.isFinite() && gpsAccuracy in 0f..2000f && SystemClock.elapsedRealtime()-gpsFixAt in 0L..600_000L

    private fun updateLastKnownLocation(){
        if(!hasLocationPermission())return
        val lm=getSystemService(LOCATION_SERVICE) as LocationManager
        val now=SystemClock.elapsedRealtimeNanos()
        val best=lm.getProviders(true).mapNotNull{provider->try{lm.getLastKnownLocation(provider)}catch(_:SecurityException){null}}
            .filter{it.hasAccuracy() && it.accuracy in 0f..2000f && now-it.elapsedRealtimeNanos in 0L..600_000_000_000L}
            .minByOrNull{it.accuracy+(now-it.elapsedRealtimeNanos)/1_000_000_000.0*2}
        if(best!=null && (!availablePlanningLocation() || (best.elapsedRealtimeNanos/1_000_000L>gpsFixAt && best.accuracy<=gpsAccuracy))){
            gpsLocation=GeoPoint(best.latitude,best.longitude);gpsFixAt=best.elapsedRealtimeNanos/1_000_000L;gpsAccuracy=best.accuracy;map.gps=gpsLocation
        }
    }

    private fun distanceBasis() = when {
        freshLocation() -> "current location"
        gpsLocation!=null -> "last known location"
        else -> "map centre"
    }

    private fun originLabel(): String = when {
        manualOrigin || (routeOrigin!=null && !routeUsesGps) -> routeOrigin?.let { "Map centre · ${number(it.lat,4)}, ${number(it.lon,4)}" } ?: "Map centre"
        routeOrigin!=null && routeUsesGps -> if(routeOriginApproximate)"Approximate start · ±${routeOriginAccuracy.roundToInt()} m" else "GPS start · ±${routeOriginAccuracy.roundToInt()} m"
        freshLocation() -> "Current location · ±${gpsAccuracy.roundToInt()} m"
        availablePlanningLocation() -> "Last known location · ±${gpsAccuracy.roundToInt()} m"
        pendingLocation -> "Finding current location…"
        else -> "Current location required"
    }

    private fun requestLocation(){
        if(!hasLocationPermission()){
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION),1)
            return
        }
        if(pendingLocation)return
        updateLastKnownLocation()
        lastLocationAttempt=SystemClock.elapsedRealtime()
        val lm=getSystemService(LOCATION_SERVICE) as LocationManager
        val fine=checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
        val providers=lm.getProviders(true).filter { (fine && it==LocationManager.GPS_PROVIDER) || it==LocationManager.NETWORK_PROVIDER }
        if(providers.isEmpty()){locationFailed("Enable location services.");return}
        pendingLocation=true;bestLocation=null;locationLabel.text="Finding location…"
        val listener=object:LocationListener{
            override fun onLocationChanged(location:Location){
                if(!pendingLocation || locationListener!==this)return
                val age=SystemClock.elapsedRealtimeNanos()-location.elapsedRealtimeNanos
                if(age>15_000_000_000L || !location.hasAccuracy())return
                if(bestLocation==null || location.accuracy<bestLocation!!.accuracy)bestLocation=location
                if(!fine || location.accuracy<=40f || (pendingRoute!=null && location.accuracy<=2000f))receiveLocation(location)
            }
            override fun onProviderEnabled(provider:String){}
            override fun onProviderDisabled(provider:String){}
            override fun onStatusChanged(provider:String?,status:Int,extras:Bundle?){}
        }
        locationListener=listener
        try{providers.forEach { lm.requestLocationUpdates(it,1000,0f,listener,Looper.getMainLooper()) }}
        catch(_:SecurityException){locationFailed("Location permission unavailable.");return}
        handler.postDelayed({
            if(pendingLocation && locationListener===listener){
                bestLocation?.let { receiveLocation(it) } ?: locationFailed("Location timed out.")
            }
        },12_000)
    }

    private fun locationFailed(message:String){
        finishLocation()
        locationLabel.text=if(gpsLocation==null)"Location unavailable" else "Last known location"
        val waiting=pendingRoute
        pendingRoute=null
        if(waiting!=null && currentMode=="Navigation" && selected==waiting){
            updateLastKnownLocation()
            if(availablePlanningLocation())calculateRoute(waiting)
            else routeSummary="Destination selected. Location unavailable for route planning."
        }
        if(currentMode!="Navigation")toast(message)
    }

    private fun receiveLocation(location:Location){
        finishLocation()
        val p=GeoPoint(location.latitude,location.longitude)
        gpsLocation=p
        gpsFixAt=location.elapsedRealtimeNanos/1_000_000L
        gpsAccuracy=location.accuracy
        map.gps=p
        if(map.route.isEmpty() && !manualOrigin && currentMode!="AdjustPin" && currentMode!="Navigation")map.focus(p,14) else map.renderRoute()
        locationLabel.text="Location acquired · ±${location.accuracy.toInt()} m"
        val waiting=pendingRoute
        pendingRoute=null
        if(waiting!=null && selected==waiting && currentMode=="Navigation" && !manualOrigin){if(availablePlanningLocation())calculateRoute(waiting)else routeSummary="Destination selected. Location is too uncertain for route planning."}
        else if(currentMode in listOf("SOS","R&R"))showMode(currentMode)
    }

    private fun finishLocation(){locationListener?.let{(getSystemService(LOCATION_SERVICE) as LocationManager).removeUpdates(it)};locationListener=null;pendingLocation=false;bestLocation=null}
    override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<String>,grantResults:IntArray){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults)
        if(requestCode==1){
            if(hasLocationPermission())requestLocation() else locationFailed("Location permission declined. Enable location to calculate a route.")
        }else if(requestCode==2&&checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED)startGuidance(restoring=resumeGuidance&&currentMode=="Guidance")
    }
    private fun fetch(url:String):String {val c=URL(url).openConnection() as HttpURLConnection;c.connectTimeout=9000;c.readTimeout=18000;c.setRequestProperty("User-Agent","LaluanMY/0.9.0-alpha.3 (Android personal prototype)");return try{if(c.responseCode!=200)throw IllegalStateException("HTTP ${c.responseCode}");c.inputStream.bufferedReader().use{it.readText()}}finally{c.disconnect()}}
    private fun distance(a:GeoPoint,b:GeoPoint):Double {val dlat=Math.toRadians(b.lat-a.lat);val dlon=Math.toRadians(b.lon-a.lon);val h=sin(dlat/2).pow(2)+cos(Math.toRadians(a.lat))*cos(Math.toRadians(b.lat))*sin(dlon/2).pow(2);return 6371*2*asin(sqrt(h.coerceIn(0.0,1.0)))}
    private fun findRest(){if(restBusy)return;val centre=gpsLocation?:map.center;restLastCentre=centre;restLastAt=System.currentTimeMillis();restBusy=true;restStatus="Searching nearby OpenStreetMap rest areas…";if(currentMode!="Guidance" && quickPanel==null)showMode("R&R")
        worker.execute { try {val q="[out:json][timeout:12];nwr[\"highway\"~\"^(services|rest_area)$\"](around:25000,${number(centre.lat)},${number(centre.lon)});out center tags;";val arr=fetchOverpass(q).getJSONArray("elements");val items=mutableListOf<Place>();for(i in 0 until arr.length()){val e=arr.getJSONObject(i);val tags=e.optJSONObject("tags")?:continue;val name=tags.optString("name");if(name.isBlank())continue;val pos=e.optJSONObject("center")?:e;val lat=pos.optDouble("lat");val lon=pos.optDouble("lon");if(!lat.isFinite()||!lon.isFinite())continue;val p=GeoPoint(lat,lon);items.add(Place(name,p,"${number(distance(centre,p),1)} km straight-line from search location"))};val result=items.distinctBy{it.name+it.point}.sortedBy{distance(centre,it.point!!)}.take(30);runOnUiThread{restBusy=false;restStops=result;restStatus=if(result.isEmpty())"No named areas returned · saved search directory" else "${result.size} areas · OpenStreetMap data";if(currentMode=="R&R")showMode("R&R")}}catch(_:Exception){runOnUiThread{restBusy=false;restStops=emptyList();restStatus="Nearby search unavailable · saved search directory";if(currentMode=="R&R")showMode("R&R")}} }
    }
    private fun addStop(place:Place){
        if(!guidance || place.point==null || selected==null)return
        if(listOfNotNull(viaStop).plus(queuedStops).any{samePlace(it,place)}){toast("Stop already in the trip");return}
        if(queuedStops.size>=4){toast("Maximum five stops");return}
        directRemainingKm=currentRemainingKm.takeIf{it>0};directRemainingSeconds=currentRemainingSeconds.takeIf{it>0}
        if(viaStop==null){viaStop=place;stopArrived=false}else queuedStops=queuedStops+place
        checkpoint();quickPanel=null;sheetExpanded=false;quickMenu=false
        if(stopArrived)return
        if(routeBusy){routeGeneration++;routeBusy=false}
        requestGuidanceRoute()
    }

    private fun continueTrip(){
        if(viaStop==null)return
        viaStop=queuedStops.firstOrNull();queuedStops=queuedStops.drop(1);stopArrived=false;stopAtKm=null;snappedStop=null;stopEstimate="";detourSummary="";directRemainingKm=null;directRemainingSeconds=null;checkpoint()
        if(routeBusy){routeGeneration++;routeBusy=false}
        requestGuidanceRoute()
    }

    private fun fetchOverpass(query:String):JSONObject{
        val encoded=URLEncoder.encode(query,"UTF-8")
        var failure:Exception?=null
        for(endpoint in listOf(updates.config.overpass,"https://overpass.private.coffee/api/interpreter").distinct()){
            try{
                val response=JSONObject(fetch("$endpoint?data=$encoded"))
                if(!response.has("elements") || response.has("remark"))throw IllegalStateException("Overpass response unavailable")
                return response
            }catch(e:Exception){failure=e}
        }
        throw failure?:IllegalStateException("Overpass unavailable")
    }

    private fun fetchSignals(point:GeoPoint){
        val now=SystemClock.elapsedRealtime()
        if(signalBusy || (signalLastAt!=0L && (now-signalLastAt<60_000L || signalCentre?.let{distance(it,point)<1.0}==true && now-signalLastAt<600_000L)))return
        signalBusy=true;signalLastAt=now;signalCentre=point
        signalWorker.execute{
            try{
                val query="[out:json][timeout:12];node[highway=traffic_signals](around:2200,${number(point.lat)},${number(point.lon)});out skel;"
                val elements=fetchOverpass(query).getJSONArray("elements")
                val locations=(0 until elements.length()).mapNotNull{i->
                    val n=elements.getJSONObject(i);val lat=n.optDouble("lat");val lon=n.optDouble("lon")
                    if(lat.isFinite()&&lon.isFinite())n.optLong("id") to GeoPoint(lat,lon) else null
                }.distinct()
                runOnUiThread{if(isDestroyed)return@runOnUiThread;signalBusy=false;signalPoints=locations;signalStatus="";updateSignals()}
            }catch(_:Exception){runOnUiThread{if(!isDestroyed){signalBusy=false;signalCentre=null;signalStatus="Signal locations unavailable"}}}
        }
    }
    private fun updateSignals(){
        val progress=tracker
        val active=if(currentMode=="Guidance" && guidanceReady && navAlert==NavAlert.NONE && progress!=null)
            progress.upcomingSignals(signalPoints.filter{it.first in routeSignalNodeIds}.map{it.second},trackedKm)else emptyList()
        nextSignal=active.minOfOrNull{it.second}
        map.setSignals(emptyList(),active.map{it.first})
        if(navAlert!=NavAlert.NONE || currentMode!="Guidance"){map.setManeuvers(emptyList());clearJunctionHint()}
    }

    private fun fitRoute() {
        if(map.route.size<2)return
        val points=map.route+listOfNotNull(routeOrigin,selected?.point)
        map.post { if(map.route.isNotEmpty())map.fit(points) }
    }

    private fun parseJunctions(step:JSONObject,startKm:Double,stepKm:Double):List<RouteJunction>{
        val coordinates=step.optJSONObject("geometry")?.optJSONArray("coordinates")?:return emptyList()
        if(coordinates.length()<2||stepKm<=0)return emptyList()
        val path=List(coordinates.length()){i->val pair=coordinates.getJSONArray(i);GeoPoint(pair.getDouble(1),pair.getDouble(0))}
        val tracker=RouteProgress(path)
        if(tracker.lengthKm<=0)return emptyList()
        val intersections=step.optJSONArray("intersections")?:return emptyList()
        var lastKm=0.0
        return (0 until intersections.length()).mapNotNull{i->
            val j=intersections.optJSONObject(i)?:return@mapNotNull null
            val position=j.optJSONArray("location")?:return@mapNotNull null
            val bearings=j.optJSONArray("bearings")?:return@mapNotNull null
            val allowed=j.optJSONArray("entry")?:return@mapNotNull null
            val projection=tracker.project(GeoPoint(position.optDouble(1),position.optDouble(0)),lastKm,tracker.lengthKm)?:return@mapNotNull null
            if(projection.distanceKm>.012)return@mapNotNull null
            lastKm=projection.progressKm
            RouteJunction(startKm+lastKm/tracker.lengthKm*stepKm,List(bearings.length()){bearings.optInt(it)},List(allowed.length()){allowed.optBoolean(it)},j.optInt("in",-1),j.optInt("out",-1))
        }
    }

    private fun parseRoute(route:JSONObject,origin:GeoPoint,end:GeoPoint,stops:List<GeoPoint>):RouteOption{
        val coordinates=route.getJSONObject("geometry").getJSONArray("coordinates")
        val path=List(coordinates.length()){i->val pair=coordinates.getJSONArray(i);GeoPoint(pair.getDouble(1),pair.getDouble(0))}
        require(path.size>=2 && path.all{it.lat.isFinite() && it.lon.isFinite()})
        val details=mutableListOf<StepDetail>()
        val turns=mutableListOf<Maneuver>()
        val times=mutableListOf<TravelStep>()
        var accumulatedKm=0.0
        val routeNodes=mutableSetOf<Long>()
        val legs=route.getJSONArray("legs")
        require(legs.length()==stops.size+1)
        for(li in 0 until legs.length()){
            val leg=legs.getJSONObject(li)
            leg.optJSONObject("annotation")?.optJSONArray("nodes")?.let{nodes->for(i in 0 until nodes.length())nodes.optLong(i).takeIf{it>0}?.let{routeNodes.add(it)}}
            val steps=leg.getJSONArray("steps")
            var previousJunctions:List<RouteJunction> = emptyList()
            var previousStart=accumulatedKm
            for(si in 0 until steps.length()){
                val step=steps.getJSONObject(si)
                val maneuver=step.getJSONObject("maneuver")
                val type=maneuver.optString("type").replaceFirstChar{it.uppercase()}
                val direction=maneuver.optString("modifier")
                val name=step.optString("name")
                val metres=step.getDouble("distance")
                val instruction=if(type.equals("Arrive",true)&&li<legs.length()-1)"Arrive at stop" else maneuverInstruction(type,direction,name,maneuver.optInt("exit",0))
                val location=maneuver.optJSONArray("location")
                val point=location?.let{GeoPoint(it.getDouble(1),it.getDouble(0))}
                val symbol=turnSymbol(type,direction)
                val junctions=parseJunctions(step,accumulatedKm,metres/1000)
                val exit=maneuver.optInt("exit",0)
                val roundabout=type.lowercase(Locale.ROOT) in listOf("roundabout","rotary","roundabout turn") && exit>0
                val left=direction.contains("left",true) || roundabout
                val turn=direction.contains("left",true)||direction.contains("right",true)
                val approach=sideEntrancePositions(previousJunctions,previousStart,accumulatedKm,left)
                val countdown=when{
                    roundabout->{
                        val nextType=steps.optJSONObject(si+1)?.optJSONObject("maneuver")?.optString("type")
                        val exitKm=(accumulatedKm+metres/1000).takeIf{nextType in listOf("exit roundabout","exit rotary")}
                        val exits=exitKm?.let{sideEntrancePositions(junctions,accumulatedKm,it,true)}
                        JunctionCountdown(accumulatedKm,approach.takeIf{previousJunctions.isNotEmpty()},exit,exitKm,exits?.takeIf{it.size==exit-1 && junctions.isNotEmpty()})
                    }
                    turn && type.lowercase(Locale.ROOT) in listOf("turn","end of road","fork","off ramp","on ramp") && previousJunctions.isNotEmpty()->JunctionCountdown(accumulatedKm,approach)
                    else->null
                }
                details.add(StepDetail(instruction,symbol,if(metres>=1000)number(metres/1000,1)+" km" else "${metres.roundToInt()} m",point,accumulatedKm))
                val lanes=step.optJSONArray("intersections")?.optJSONObject(0)?.optJSONArray("lanes")?.let{array->
                    (0 until array.length()).mapNotNull{index->val lane=array.optJSONObject(index)?:return@mapNotNull null;val indications=lane.optJSONArray("indications")?:return@mapNotNull null;LaneHint((0 until indications.length()).map{indications.optString(it)}.takeIf{values->values.all{it in listOf("left","right","slight left","slight right","sharp left","sharp right","straight","uturn")}}?.map{turnSymbol("turn",it)}?.distinct().orEmpty(),lane.optBoolean("valid",false))}
                }.orEmpty()
                if(!type.equals("Depart",true))turns.add(Maneuver(accumulatedKm,instruction,symbol,name,point,countdown,if(roundabout)exit else 0,if(roundabout)step.optJSONObject("geometry")?.optJSONArray("coordinates")?.let{coords->coords.optJSONArray(coords.length()-1)?.let{GeoPoint(it.optDouble(1),it.optDouble(0))}} else null,type,step.optString("ref"),step.optString("destinations"),step.optString("exits"),lanes.takeIf{list->list.isNotEmpty()&&list.any{it.valid}&&list.all{it.arrows.isNotEmpty()}}.orEmpty()))
                previousStart=accumulatedKm;previousJunctions=junctions
                accumulatedKm+=metres/1000
                times.add(TravelStep(accumulatedKm,metres/1000,step.getDouble("duration").coerceAtLeast(0.0)))
            }
        }
        val firstLegKm=if(stops.isNotEmpty())legs.getJSONObject(0).getDouble("distance")/1000 else null
        val km=route.getDouble("distance")/1000
        val seconds=route.getDouble("duration")
        val startSnap=distance(origin,path.first())
        val endSnap=distance(end,path.last())
        require(km.isFinite() && seconds.isFinite() && km>=0 && seconds>=0 && startSnap<=1 && endSnap<=1 && km+startSnap+endSnap+.05>=distance(origin,end)*.97)
        var firstPoint:GeoPoint?=null
        stops.forEachIndexed{index,stop->
            val arrival=legs.getJSONObject(index).getJSONArray("steps").let{it.getJSONObject(it.length()-1).getJSONObject("maneuver").getJSONArray("location")}
            val snapped=GeoPoint(arrival.getDouble(1),arrival.getDouble(0))
            require(distance(stop,snapped)<=1.0)
            if(index==0)firstPoint=snapped
        }
        return RouteOption(path,details,turns,times,km,seconds,firstLegKm,firstPoint,routeNodes)
    }
    private fun applyOption(option:RouteOption){
        val km=option.km;val seconds=option.seconds
        routeDetails=option.details;stopAtKm=option.stopKm;snappedStop=option.stopPoint
        stopEstimate=option.stopKm?.let{"${number(it,1)} km to stop"}?:""
        detourSummary=directRemainingKm?.let{"Detour: %+.1f km".format(Locale.US,km-it)+(directRemainingSeconds?.let{baseline->" · %+.0f min".format(Locale.US,(seconds-baseline)/60)}?:"")}?:""
        routeSummary="${number(km,1)} km by road · ${(seconds/60).roundToInt().coerceAtLeast(1)} min est. (no live traffic)"
        maneuvers=option.turns;routeSignalNodeIds=option.signalNodeIds;clearJunctionHint();map.setSignals(emptyList(),emptyList());map.setManeuvers(emptyList());routeLengthKm=km;routeDurationSeconds=seconds;travelSteps=option.times
        tracker=RouteProgress(option.path);trackedKm=0.0;trackedFixAt=0L
        map.route=option.path;map.remainingRoute=null;map.routeUncertain=false;map.destination=selected?.point;map.approach=null
        spokenManeuver=-1.0;spokenStage=0;map.renderRoute()
    }
    private fun calculateRoute(place: Place, forGuidance: Boolean = false) {
        val end=place.point ?: return
        val stops=(listOfNotNull(viaStop)+queuedStops).mapNotNull{it.point}
        val alternatives=if(!forGuidance && stops.isEmpty())"&alternatives=true" else ""
        val exclusions=listOfNotNull("toll".takeIf{avoidTolls},"motorway".takeIf{avoidHighways}).joinToString(",")
        cancelCountdown()
        if(routeBusy)return
        if(!forGuidance && !manualOrigin)updateLastKnownLocation()
        if(!forGuidance && !manualOrigin && !availablePlanningLocation()){
            resetRouteResult()
            routeOrigin=null
            pendingRoute=place
            routeSummary="Finding current location…"
            showMode("Navigation")
            requestLocation()
            return
        }
        val origin = if(forGuidance || manualOrigin) routeOrigin ?: return else gpsLocation ?: return
        routeOrigin=origin
        routeUsesGps=forGuidance || !manualOrigin
        if(routeUsesGps){routeOriginAccuracy=gpsAccuracy;routeOriginApproximate=!freshLocation() || gpsAccuracy>40}
        if(!forGuidance){resetRouteResult();showMode("Navigation")}
        routeBusy=true
        val generation=++routeGeneration
        if(forGuidance){
            navAlert=NavAlert.REROUTING;updateSignals()
            guidanceReady=false
            map.routeUncertain=true;map.renderRoute();stopVoice();followingInstruction.text=""
            say("Recalculating route")
            turnIcon.text="↻";instructionDistance.text="Rerouting";guidanceLabel.text="Calculating from current GPS…"
            etaLabel.text="—";guidanceDistance.text="Updating route"
        }else routeSummary="Calculating route…"
        if(!forGuidance)showMode("Navigation")
        routeWorker.execute {
            try {
                val pathQuery="route/v1/driving/${number(origin.lon)},${number(origin.lat)};${stops.joinToString(""){"${number(it.lon)},${number(it.lat)};"}}${number(end.lon)},${number(end.lat)}?overview=full&geometries=geojson&steps=true&annotations=nodes&generate_hints=false"+alternatives+(if(exclusions.isNotEmpty())"&exclude=$exclusions" else "")
                val response=try { fetch("${updates.config.osrm.trimEnd('/')}/$pathQuery") }
                catch(_:Exception){Thread.sleep(1200);fetch("https://routing.openstreetmap.de/routed-car/$pathQuery")}
                val result=JSONObject(response)
                if(result.optString("code")!="Ok")throw IllegalStateException("No route returned")
                val routes=result.getJSONArray("routes")
                val options=(0 until routes.length()).mapNotNull{index->
                    try{parseRoute(routes.getJSONObject(index),origin,end,stops)}catch(_:Exception){null}
                }
                require(options.isNotEmpty())
                runOnUiThread {
                    if(generation!=routeGeneration || isDestroyed)return@runOnUiThread
                    routeBusy=false;routeOptions=options;activeOption=0;applyOption(options.first())
                    if(forGuidance && guidance){
                        guidanceReady=true;reusablePreview=false;guidanceJoined=false;offRouteSamples=0;lastOffRouteFixAt=0L;lastRerouteAt=SystemClock.elapsedRealtime()
                        guidanceLabel.text="Route ready"
                        guidanceDistance.text=routeSummary
                        lastGuidanceLocation?.let{updateGuidance(it)}
                    }else{
                        if(currentMode=="Navigation"){showMode("RoutePreview");countdownAllowed=!resumePreview && !routeOriginApproximate;resumePreview=false}
                        fitRoute()
                    }
                }
            }catch(_:Exception){
                runOnUiThread {
                    if(generation!=routeGeneration || isDestroyed)return@runOnUiThread
                    routeBusy=false
                    if(forGuidance && guidance){
                        navAlert=NavAlert.NETWORK;guidanceReady=false;map.routeUncertain=true;map.renderRoute();lastRerouteAt=SystemClock.elapsedRealtime();instructionDistance.text="Route unavailable";guidanceLabel.text="Retry when safe";guidanceDistance.text="Previous route shown; guidance paused"
                    }else{
                        routeSummary=if(exclusions.isNotEmpty())"Route unavailable with selected avoidance preferences. Check Settings or retry." else "Route unavailable. Try again when connected.";map.route=emptyList();map.approach=null;map.renderRoute()
                        if(currentMode=="Navigation")showMode("Navigation")
                    }
                }
            }
        }
    }
    private fun turnSymbol(type:String,modifier:String):String=when{
        type.contains("arrive",true)->"◆"
        type.contains("roundabout",true)||type.contains("rotary",true)->"⟳"
        modifier.contains("uturn",true)->"↶"
        modifier.equals("slight left",true)->"↖"
        modifier.equals("slight right",true)->"↗"
        modifier.contains("left",true)->"↰"
        modifier.contains("right",true)->"↱"
        else->"↑"
    }
    private fun maneuverInstruction(type:String,modifier:String,road:String,exit:Int):String{
        val action=when(type.lowercase(Locale.ROOT)){
            "arrive"->"Arrive at destination"
            "depart"->"Head ${modifier.ifBlank{"straight"}}"
            "roundabout","rotary","roundabout turn"->if(exit>0)"Take exit $exit at the roundabout" else "Enter the roundabout"
            "exit roundabout","exit rotary"->"Exit the roundabout"
            "merge"->"Merge ${modifier.ifBlank{"ahead"}}"
            "fork"->"Keep ${modifier.ifBlank{"straight"}}"
            "off ramp"->"Take the exit ${modifier.ifBlank{"ahead"}}"
            "on ramp"->"Take the ramp ${modifier.ifBlank{"ahead"}}"
            "continue","new name","notification","end of road","turn"->when(modifier){
                "uturn"->"Make a U-turn"
                "straight",""->"Continue straight"
                "slight left"->"Bear left"
                "slight right"->"Bear right"
                "sharp left"->"Turn sharply left"
                "sharp right"->"Turn sharply right"
                else->"Turn $modifier"
            }
            else->"Continue ${modifier.ifBlank{"ahead"}}"
        }
        return if(road.isNotBlank() && !type.equals("arrive",true))"$action onto $road" else action
    }

    private fun guidancePanel(){
        navAlert=NavAlert.GPS_WEAK;turnIcon.text="↑";instructionDistance.text="Getting GPS";guidanceLabel.text="Preparing your route"
        followingInstruction.text="";etaLabel.text="—";guidanceDistance.text="Preparing route";overviewButton.text="Overview"
        speedChip.text="— km/h";compassChip.text="N"
    }

    private fun initVoice(){
        if(speech!=null)return
        speech=TextToSpeech(this){status->
            handler.post{
                if(isDestroyed)return@post
                val engine=speech ?: return@post
                if(status==TextToSpeech.SUCCESS){
                    val localVoice=engine.voices?.firstOrNull{it.locale.language=="en" && !it.isNetworkConnectionRequired}
                    speechReady=if(localVoice!=null)engine.setVoice(localVoice)==TextToSpeech.SUCCESS
                        else false
                    engine.setOnUtteranceProgressListener(object:UtteranceProgressListener(){
                        override fun onStart(utteranceId:String?){}
                        override fun onDone(utteranceId:String?){handler.post{audio.release(utteranceId)}}
                        override fun onError(utteranceId:String?){handler.post{audio.release(utteranceId)}}
                        override fun onStop(utteranceId:String?,interrupted:Boolean){handler.post{audio.release(utteranceId)}}
                    })
                    engine.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                }
                if(!speechReady && guidance && voiceEnabled)toast("Offline English voice unavailable")
            }
        }
    }

    private fun say(message:String):Boolean{
        if(!guidance || !voiceEnabled || !speechReady || calls.audioBusy() || !foregroundVisible)return false
        val id="nav-${SystemClock.elapsedRealtime()}"
        if(!audio.acquire(id,audioMode))return false
        val ok=speech?.speak(message,TextToSpeech.QUEUE_FLUSH,Bundle().apply{putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME,voiceVolume)},id)==TextToSpeech.SUCCESS
        if(!ok)audio.release(id)
        return ok
    }

    private fun speakManeuver(maneuver:Maneuver,distanceKm:Double){
        if(spokenManeuver!=maneuver.atKm){spokenManeuver=maneuver.atKm;spokenStage=0}
        val stage=when{distanceKm<=.025->3;distanceKm<=.10->2;distanceKm<=.35->1;else->0}
        if(stage>spokenStage){
            val message=if(stage==3)maneuver.instruction else "In ${(distanceKm*1000/10).roundToInt()*10} metres, ${maneuver.instruction}"
            if(say(message))spokenStage=stage
        }
    }
    private fun requestGuidanceRoute(){
        if(!guidance){startGuidance();return}
        if(routeBusy){routeGeneration++;routeBusy=false}
        navAlert=NavAlert.REROUTING;guidanceReady=false;guidanceRequested=false;reusablePreview=false;guidanceJoined=false;offRouteSamples=0;lastOffRouteFixAt=0L;map.routeUncertain=true;map.renderRoute()
        turnIcon.text="↻";instructionDistance.text="Rerouting";guidanceLabel.text="Waiting for current GPS";followingInstruction.text="";etaLabel.text="—";guidanceDistance.text="Updating route"
        val fix=lastGuidanceLocation
        if(fix!=null&&SystemClock.elapsedRealtimeNanos()-fix.elapsedRealtimeNanos<15_000_000_000L)updateGuidance(fix)
    }
    private fun followCamera(location:Location, initial:Boolean=false){
        val point=map.guidancePosition?:GeoPoint(location.latitude,location.longitude)
        if(location.hasBearing()&&location.hasSpeed()&&location.speed>=1.5f){
            val newBearing=location.bearing
            val old=course
            course=if(old==null)newBearing else ((old+(((newBearing-old+540f)%360f)-180f)*.72f+360f)%360f)
        }
        val now=SystemClock.elapsedRealtime()
        val speed=if(location.hasSpeed())location.speed else 0f
        val stepDistanceKm=upcomingManeuverDistance()
        val desired=when{speed>22f && stepDistanceKm>.5->15;stepDistanceKm<.25 && speed<14f->17;else->16}
        if(initial || now-lastCameraZoomAt>5000L){lastCameraZoomAt=now;lastDrivingZoom=desired}
        map.courseBearing=course;map.followDriving(point,course,lastDrivingZoom)
    }
    private fun upcomingManeuverDistance():Double{
        val geometry=tracker?.lengthKm?:return Double.MAX_VALUE
        val progress=if(geometry>0)trackedKm/geometry*routeLengthKm else 0.0
        return maneuvers.firstOrNull{it.atKm>=progress-.012}?.let{(it.atKm-progress).coerceAtLeast(0.0)}?: Double.MAX_VALUE
    }
    private fun startCompass(){
        val manager=getSystemService(SENSOR_SERVICE) as SensorManager;val sensor=manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)?:return
        val listener=object:SensorEventListener{
            override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int){}
            override fun onSensorChanged(event:SensorEvent){
                if(!guidance)return
                val rotation=FloatArray(9);val values=FloatArray(3);SensorManager.getRotationMatrixFromVector(rotation,event.values);SensorManager.getOrientation(rotation,values)
                val declination=gpsLocation?.let{GeomagneticField(it.lat.toFloat(),it.lon.toFloat(),0f,System.currentTimeMillis()).declination}?:0f
                deviceHeading=((Math.toDegrees(values[0].toDouble()).toFloat()+declination+360f)%360f)
                val displayed=course?:deviceHeading?:0f
                compassChip.text="${listOf("N","NE","E","SE","S","SW","W","NW")[((displayed+22.5f)/45).toInt()%8]} ↑"
            }
        }
        sensorListener=listener;manager.registerListener(listener,sensor,SensorManager.SENSOR_DELAY_UI)
    }
    private fun startGuidance(restoring:Boolean=false){
        if(map.route.size<2 && !(restoring && selected?.point!=null)){toast("Calculate a route first.");return}
        if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED){toast("Enable precise location to follow a route.");requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION),2);return}
        val preserveFollow=if(restoring)guidanceFollow else true
        if(!resumeGuidance && !restoring){tripStartedAt=SystemClock.elapsedRealtime();tripTravelledKm=0.0;tripLastPosition=null}
        cancelCountdown();routeStepsOpen=false;quickPanel=null;finishLocation();stopGuidance();guidancePanel();showMode("Guidance");guidance=true
        if(callStatusEnabled)calls.refresh()
        selected?.let{recent=(listOf(it)+recent.filterNot{old->samePlace(it,old)}).take(30);writePlaces("recent",recent)};checkpoint()
        initVoice();spokenManeuver=-1.0;spokenStage=0;lastCameraZoomAt=0L;lastDrivingZoom=16
        resumeGuidance=false
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        lastValidFixAt=SystemClock.elapsedRealtime()
        handler.removeCallbacks(gpsWatchdog)
        handler.postDelayed(gpsWatchdog,2000)
        guidanceReady=false;guidanceRequested=false;guidanceFollow=preserveFollow;guidanceJoined=false;lastGuidanceLocation=null;course=null;offRouteSamples=0;lastOffRouteFixAt=0L;map.approach=null;map.guidancePosition=null;map.routeUncertain=true;map.remainingRoute=tracker?.remainingPath(trackedKm);gpsLocation?.let{map.focus(it,16)};if(!guidanceFollow && map.route.size>=2)fitRoute();startCompass()
        reusablePreview=tracker!=null && !manualOrigin && !routeOriginApproximate
        lastRerouteAt=0L
        val lm=getSystemService(LOCATION_SERVICE) as LocationManager
        if(!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)){navAlert=NavAlert.GPS_LOST;guidanceLabel.text="Enable GPS to follow the route."}
        val listener=object:LocationListener{
            override fun onLocationChanged(location:Location){if(guidance)updateGuidance(location)}
            override fun onProviderEnabled(provider:String){}
            override fun onProviderDisabled(provider:String){lastValidFixAt=0L;navAlert=NavAlert.GPS_LOST;instructionDistance.text="GPS unavailable";guidanceLabel.text="Waiting for a reliable position";etaLabel.text="—"}
            override fun onStatusChanged(provider:String?,status:Int,extras:Bundle?){}
        }
        guidanceListener=listener
        try{if(foregroundVisible)startForegroundService(Intent(this,TripForegroundService::class.java))}catch(_:Exception){}
        try{lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000L,0f,listener,Looper.getMainLooper())}
        catch(_:Exception){stopGuidance();showMode(if(map.route.size>=2)"RoutePreview" else "Navigation");if(map.route.size>=2)fitRoute();toast("Unable to start GPS route tracking.")}
    }
    private fun updateGuidance(location: Location){
        val fixAge=SystemClock.elapsedRealtimeNanos()-location.elapsedRealtimeNanos
        if(!location.hasAccuracy() || location.accuracy>40 || fixAge>15_000_000_000L){
            navAlert=if(fixAge>15_000_000_000L)NavAlert.GPS_LOST else NavAlert.GPS_WEAK
            updateSignals()
            speedChip.text="— km/h";map.routeUncertain=true;map.renderRoute();stopVoice();followingInstruction.text=""
            if(!routeBusy){
                turnIcon.text="⌖"
                instructionDistance.text="Checking GPS"
                guidanceLabel.text="Waiting for precise GPS"
                etaLabel.text="—"
                guidanceDistance.text="Last known route shown"
            }
            return
        }
        val p=GeoPoint(location.latitude,location.longitude)
        tripLastPosition?.let{old->val segment=distance(old,p);if(segment<.3 && segment>location.accuracy/1000.0 && location.hasSpeed() && location.speed>1)tripTravelledKm+=segment}
        tripLastPosition=p
        val now=SystemClock.elapsedRealtime()
        lastValidFixAt=location.elapsedRealtimeNanos/1_000_000L
        if(navAlert==NavAlert.GPS_WEAK || navAlert==NavAlert.GPS_LOST)navAlert=if(routeBusy)NavAlert.REROUTING else if(!guidanceReady && guidanceRequested)NavAlert.NETWORK else NavAlert.CHECK_ROAD
        fetchSignals(p)
        gpsLocation=p;gpsFixAt=lastValidFixAt;gpsAccuracy=location.accuracy;map.gps=p;lastGuidanceLocation=location
        speedChip.text=if(location.hasSpeed())"${(location.speed*3.6f).roundToInt()} km/h" else "— km/h"
        locationLabel.text="GPS · ±${location.accuracy.toInt()} m"
        map.guidancePosition=p
        if(stopArrived && viaStop!=null){clearJunctionHint();navAlert=NavAlert.NONE;instructionDistance.text="Arrived at stop";guidanceLabel.text=viaStop?.name.orEmpty();followingInstruction.text="";etaLabel.text="—";guidanceDistance.text="Ready to continue";map.renderRoute();return}
        if(guidanceFollow && !guidanceReady)followCamera(location) else map.renderRoute()

        if(!guidanceReady && reusablePreview){
            reusablePreview=false
            val preview=tracker
            val projection=preview?.project(p,(trackedKm-.12).coerceAtLeast(0.0),trackedKm+.15)
            if(projection!=null && projection.distanceKm<=.06){
                guidanceReady=true;guidanceJoined=true;trackedKm=max(trackedKm,projection.progressKm)
                lastRerouteAt=0L
                map.routeUncertain=false
                if(guidanceFollow)followCamera(location,true)
            }
        }
        if(!guidanceReady){
            if(!routeBusy && (!guidanceRequested || now-lastRerouteAt>15_000L)){
                val place=selected?:return
                guidanceRequested=true;lastRerouteAt=now;manualOrigin=false;routeOrigin=p;routeUsesGps=true
                calculateRoute(place,true)
            }
            return
        }

        val activeTracker=tracker?:return
        val elapsed=if(trackedFixAt==0L)1.0 else ((lastValidFixAt-trackedFixAt)/1000.0).coerceIn(0.0,15.0)
        val reach= .06 + elapsed*.055
        val projection=activeTracker.project(p, trackedKm-.10, trackedKm+reach)
        val threshold=max(.025,location.accuracy/1000.0*1.5)
        val confirmations=if(location.accuracy<=15f)2 else 3
        val reversing=projection!=null && location.hasSpeed() && location.speed>3f && projection.progressKm<trackedKm-.035
        if(projection==null || projection.distanceKm>threshold || reversing){
            if(lastValidFixAt>lastOffRouteFixAt){offRouteSamples++;lastOffRouteFixAt=lastValidFixAt}
            map.approach=null;map.routeUncertain=true
            stopVoice();followingInstruction.text=""
            if(guidanceFollow)followCamera(location)
            map.renderRoute()
            turnIcon.text="⌖"
            navAlert=if(offRouteSamples>=confirmations)NavAlert.OFF_ROUTE else NavAlert.CHECK_ROAD
            updateSignals()
            instructionDistance.text=if(offRouteSamples>=confirmations)"Off route" else "Checking GPS"
            guidanceLabel.text=if(offRouteSamples>=confirmations)"Finding the planned road" else "Confirming road position"
            etaLabel.text="—"
            guidanceDistance.text="Waiting for route position"
            if(offRouteSamples>=confirmations && location.hasSpeed() && location.speed>1.5f &&
                !routeBusy && now-lastRerouteAt>8_000L){
                lastRerouteAt=now
                requestGuidanceRoute()
            }
            return
        }
        navAlert=NavAlert.NONE;guidanceJoined=true;offRouteSamples=0;lastOffRouteFixAt=0L;map.approach=null;map.routeUncertain=false
        trackedKm=max(trackedKm,projection.progressKm);trackedFixAt=lastValidFixAt
        map.remainingRoute=activeTracker.remainingPath(trackedKm)
        updateSignals()
        if(projection.distanceKm<=.025)map.guidancePosition=projection.point
        if(guidanceFollow)followCamera(location)
        map.renderRoute()
        val routeProgress=if(activeTracker.lengthKm>0) trackedKm/activeTracker.lengthKm*routeLengthKm else 0.0
        val remainingKm=(routeLengthKm-routeProgress).coerceAtLeast(0.0)
        val estimatedSeconds=if(travelSteps.isNotEmpty())RouteProgress.remainingSeconds(routeProgress,travelSteps)
            else if(routeLengthKm>0)routeDurationSeconds*remainingKm/routeLengthKm else 0.0
        currentRemainingKm=remainingKm;currentRemainingSeconds=estimatedSeconds
        stopAtKm?.let{km->
            val left=(km-routeProgress).coerceAtLeast(0.0)
            val secondsToStop=(estimatedSeconds-RouteProgress.remainingSeconds(km,travelSteps)).coerceAtLeast(0.0)
            stopEstimate="${ceil(secondsToStop/60).toInt()} min · ${number(left,1)} km to stop"
            if(viaStop!=null && left<.07 && snappedStop?.let{distance(p,it)<.12}==true){
                stopArrived=true;clearJunctionHint();map.setManeuvers(emptyList());navAlert=NavAlert.NONE;instructionDistance.text="Arrived at stop";guidanceLabel.text=viaStop?.name.orEmpty();followingInstruction.text="";etaLabel.text="—";guidanceDistance.text="Ready to continue";say("Arrived at your stop");return
            }
        }
        val minutes=ceil(estimatedSeconds/60).toInt().coerceAtLeast(0)
        val eta=SimpleDateFormat("h:mm a",Locale.getDefault()).format(Date(System.currentTimeMillis()+estimatedSeconds.toLong()*1000))
        etaLabel.text=eta;guidanceDistance.text="$minutes min  ·  ${number(remainingKm,1)} km"
        val upcomingMarkers=maneuvers.flatMap{turn->
            listOfNotNull(turn.point?.let{turn.atKm to MapManeuver(it,turn.symbol,turn.exit)},turn.exitPoint?.takeIf{it.lat.isFinite()&&it.lon.isFinite()}?.let{p->turn.countdown?.exitKm?.let{it to MapManeuver(p,"⟳",turn.exit)}})
        }.filter{it.first>=routeProgress+.012 && it.first<=routeProgress+2.5 && it.second.symbol in listOf("↰","↱","↖","↗","↶","⟳")}.sortedBy{it.first}.take(3).map{it.second}
        map.setManeuvers(upcomingMarkers)
        val next=maneuvers.firstOrNull{it.countdown?.inside(routeProgress)==true} ?: maneuvers.firstOrNull{it.atKm>=routeProgress-.012}
        when{
            remainingKm<.035 && distance(p,map.route.last())<.06->{
                fixedExit=0;junctionRemaining=null;insideRoundabout=false;turnPreviews=emptyList();roadReference="";roadExit="";laneHints=emptyList();roadDestination=selected?.point?.let{destinationSide(map.route,it)}?.let{"Destination on the ${it.lowercase()}"}.orEmpty()
                map.setManeuvers(emptyList());turnIcon.text="◆";instructionDistance.text="Arriving";guidanceLabel.text=selected?.name ?: "Near destination";stopArrived=false;followingInstruction.text=""
                if(viaStop==null && queuedStops.isEmpty() && autoEndSelected() && arrivalConfirmation.update(lastValidFixAt,remainingKm,distance(p,map.route.last()),selected?.point?.let{distance(p,it)}?:Double.MAX_VALUE,location.accuracy,location.speed.takeIf{location.hasSpeed()})){completeTrip(automatic=true);return}
                if(spokenStage<4 && say("You are near your destination"))spokenStage=4
            }
            next!=null->{
                arrivalConfirmation.reset()
                val hint=next.countdown
                insideRoundabout=hint?.inside(routeProgress)==true
                fixedExit=next.exit
                junctionRemaining=hint?.remaining(routeProgress,location.accuracy)
                val d=((if(insideRoundabout)hint?.exitKm?:next.atKm else next.atKm)-routeProgress).coerceAtLeast(0.0)
                turnIcon.text=next.symbol
                instructionDistance.text=if(d>=1)"${number(d,1)} km" else if(d<.015)"Now" else "${(d*1000).roundToInt()} m"
                guidanceLabel.text=next.instruction
                val boundary=next.countdown?.exitKm?:next.atKm
                turnPreviews=previewTurns(maneuvers.filter{it.type.lowercase(Locale.ROOT) !in listOf("exit roundabout","exit rotary") && it.symbol in listOf("↰","↱","↖","↗","↶","⟳")}.map{UpcomingTurn(it.atKm,it.countdown?.exitKm?:it.atKm,it.symbol,it.exit)},boundary,routeProgress)
                roadReference=next.ref;roadDestination=next.sign;roadExit=next.roadExit
                laneHints=next.lanes.takeIf{d<=.65 && !insideRoundabout}.orEmpty()
                followingInstruction.text=""
                speakManeuver(next,d)
            }
            else->{clearJunctionHint();turnIcon.text="↑";instructionDistance.text="Continue";guidanceLabel.text="Following planned route";followingInstruction.text=""}
        }
    }

    private fun clearJunctionHint(){fixedExit=0;junctionRemaining=null;insideRoundabout=false;turnPreviews=emptyList();roadReference="";roadDestination="";roadExit="";laneHints=emptyList();arrivalConfirmation.reset()}

    private fun stopGuidance(){
        clearJunctionHint();map.setManeuvers(emptyList());map.setSignals(emptyList(),emptyList())
        stopVoice()
        calls.close()
        stopService(Intent(this,TripForegroundService::class.java))
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        handler.removeCallbacks(gpsWatchdog)
        guidanceListener?.let{(getSystemService(LOCATION_SERVICE) as LocationManager).removeUpdates(it)};guidanceListener=null
        sensorListener?.let { (getSystemService(SENSOR_SERVICE) as SensorManager).unregisterListener(it) };sensorListener=null;course=null;deviceHeading=null
        if(guidance && routeBusy){routeGeneration++;routeBusy=false}
        guidance=false;guidanceReady=false;guidanceRequested=false;guidanceFollow=false;guidanceJoined=false;map.approach=null;map.renderRoute()
    }
    private fun discardTrip(){
        resumeGuidance=false
        cancelCountdown();pinPlace=null;favoriteEdit=null;markerSelected=null;assignPlace=null;routeStepsOpen=false;stopAtKm=null;stopEstimate="";detourSummary="";directRemainingKm=null;directRemainingSeconds=null
        quickMenu=false;quickPanel=null;sheetExpanded=false;viaStop=null;queuedStops=emptyList();stopArrived=false;nextSignal=null
        stopGuidance()
        clearRoute()
        manualOrigin=false;routeOrigin=null;routeUsesGps=false
        searchGeneration++;searchBusy=false;searchQuery="";searchDraft="";searchStatus="";searchResults=emptyList()
        hideKeyboard()
    }

    private fun completeTrip(automatic:Boolean=false){
        val arrived=instructionDistance.text=="Arriving"
        val destination=selected?.name.orEmpty()
        val minutes=((SystemClock.elapsedRealtime()-tripStartedAt)/60000).coerceAtLeast(0)
        val travelled=tripTravelledKm
        endTrip()
        if(arrived)arrivalSummary=ArrivalSummary(destination,minutes,travelled,SimpleDateFormat("h:mm a",Locale.getDefault()).format(Date()),automatic)
    }
    private fun endTrip(returnMode:String="Map"){
        discardTrip()
        savedTrip=null;savedStop=null;savedQueuedStops=emptyList();writePlaces("trip",emptyList())
        plannerReturnMode="Map"
        showMode(returnMode)
        gpsLocation?.let{map.focus(it,14)}
    }
    override fun onStart(){
        super.onStart();foregroundVisible=true;map.start()
        if(!mapResumed){map.resume();mapResumed=true}
    }
    override fun onStop(){
        foregroundVisible=false;stopVoice()
        if(guidance){
            checkpoint()
            if(!TripForegroundService.running){
                val wasFollowing=guidanceFollow
                resumeGuidance=true;stopGuidance();guidanceFollow=wasFollowing;navAlert=NavAlert.PAUSED
                instructionDistance.text="Paused";guidanceLabel.text="Guidance resumes when you return"
            }
        }
        if(mapResumed){map.pause();mapResumed=false}
        map.stop();super.onStop()
    }
    override fun onLowMemory(){super.onLowMemory();map.lowMemory()}
    override fun onSaveInstanceState(outState:Bundle){
        captureTrip()?.let{trip->
            outState.putString("tripMode",trip.mode)
            outState.putString("tripDestination",encodePlace(trip.destination).toString())
            outState.putString("tripStops",JSONArray(trip.stops.map{encodePlace(it)}).toString())
            outState.putBoolean("tripStopArrived",trip.arrivedAtStop)
            outState.putLong("tripStartedAt",trip.startedAt)
            outState.putDouble("tripTravelled",trip.travelled)
            if(trip.mode=="Guidance")checkpoint()
        }
        super.onSaveInstanceState(outState);map.save(outState)
    }
    override fun onConfigurationChanged(newConfig:Configuration){
        super.onConfigurationChanged(newConfig)
        cancelCountdown()
        updateTheme()
        if(currentMode=="RoutePreview" || currentMode=="Guidance" && !guidanceFollow)fitRoute()
    }
    override fun onPause(){
        cancelCountdown()
        if(guidance)checkpoint()
        super.onPause()
    }
    override fun onResume(){
        super.onResume();foregroundVisible=true
        if(!mapResumed){map.resume();mapResumed=true}
        updateTheme()
        if(callStatusEnabled && guidance)calls.refresh()
        checkComponents()
        if(restoreGuidancePending){restoreGuidancePending=false;startGuidance(restoring=true)}
        else if(resumeGuidance && currentMode=="Guidance")startGuidance(restoring=true)
        else if(restorePreviewPending){restorePreviewPending=false;resumePreview=true;selected?.let{calculateRoute(it)}}
    }
    private fun handleLaunchIntent(intent:Intent?){
        if(intent?.action=="com.laluan.my.END_TRIP"){
            intent.action=null
            restoreGuidancePending=false;resumeGuidance=false
            if(currentMode=="Guidance" || savedTrip!=null)endTrip()
        }else consumeSharedIntent(intent)
    }
    override fun onNewIntent(intent:Intent){super.onNewIntent(intent);setIntent(intent);handleLaunchIntent(intent)}
    override fun onBackPressed(){handleBack()}
    private fun handleBack(){
        if(arrivalSummary!=null){arrivalSummary=null;return}
        if(pinNearbyOpen){pinNearbyOpen=false;return}
        if(routeStepsOpen){routeStepsOpen=false;sheetExpanded=false;return}
        if(cameraSelected!=null){cameraSelected=null;return}
        if(sourceView!=null){
            if(sourceView!!.canGoBack())sourceView!!.goBack() else closeSource()
            return
        }
        if(quickPanel!=null){quickPanel=null;sheetExpanded=false;return}
        if(quickMenu){quickMenu=false;return}
        when(currentMode){
            "AdjustPin"->{pinPlace=null;pinNearbyGeneration++;favoriteEdit=null;if(pinReturn=="RoutePreview"){showMode("RoutePreview");fitRoute()}else showMode(pinReturn)}
            "Guidance"->{
                if(!guidanceFollow && guidance){guidanceFollow=true;overviewButton.text="Overview";lastGuidanceLocation?.let{followCamera(it,true)}}
                else endTrip()
            }
            "RoutePreview"->{openSearch(focusInput=false);clearSearchFocus++}
            "Navigation"->{if(searchFocused){clearSearchFocus++;hideKeyboard();searchFocused=false}else if(assignPlace!=null){assignPlace=null;openSearch(focusInput=false);clearSearchFocus++}else{discardTrip();showMode(plannerReturnMode)}}
            "Map"->if(markerSelected!=null)markerSelected=null else if(selected!=null)endTrip() else super.onBackPressed()
            else->showMode("Map")
        }
    }
    override fun onDestroy(){activeNetwork?.let{try{getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(it)}catch(_:Exception){}};stopGuidance();updates.close();facilityWorker.shutdownNow();placeWorker.shutdownNow();shareWorker.shutdownNow();speech?.shutdown();speech=null;closeSource();finishLocation();worker.shutdownNow();searchWorker.shutdownNow();routeWorker.shutdownNow();signalWorker.shutdownNow();map.close();handler.removeCallbacksAndMessages(null);try{HttpResponseCache.getInstalled()?.flush()}catch(_:Exception){};super.onDestroy()}
}
