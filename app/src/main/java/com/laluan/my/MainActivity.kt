package com.laluan.my

import androidx.core.content.edit

import android.Manifest
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.compose.foundation.layout.WindowInsets
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.animation.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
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
import androidx.core.net.toUri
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)
class MainActivity : ComponentActivity() {
    private class Label(initial:String=""){var text by mutableStateOf(initial)}
    private lateinit var audio:GuidanceAudio
    private lateinit var calls:CallMonitor
    private lateinit var updates:ComponentUpdates
    private val software by lazy { AppUpdates.get(application) }
    private fun updateAllowed()=!commutePending && commuting==null && currentMode=="Map" && !guidance && !routeBusy &&
        !recovering && !resumeGuidance && !restoreGuidancePending && arrivalSummary==null
    private val patches get()=software.patches
    private val pack get()=patches.active
    private fun productLink(url:String)=showSource(url)
    private fun external(url:String){
        if(!allowedSource(url))return
        runCatching{startActivity(Intent(Intent.ACTION_VIEW,url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE))}
            .onFailure{toast(tr("Link unavailable"))}
    }
    private var callStatusEnabled by mutableStateOf(true)
    private lateinit var cues:NavigationCues
    private var voiceMode by mutableStateOf(GuidanceMode.FULL)
    private var previousMode=GuidanceMode.FULL
    private val voiceEnabled get()=voiceMode==GuidanceMode.FULL
    private var effects by mutableStateOf(true)
    private var cueVolume by mutableStateOf(.58f)
    private val cueSettings=mutableStateMapOf<Cue,Boolean>()
    private var showFuel by mutableStateOf(true)
    private var brandFilter by mutableStateOf("")
    private var leftHand by mutableStateOf(false)
    private var minimal by mutableStateOf(false)
    private var hideTools by mutableStateOf(false)
    private var showArrivalButton by mutableStateOf(true)
    private var audioMode by mutableStateOf("Reduce media volume")
    private var searchFocusRequest by mutableStateOf(0)
    private var foregroundVisible=false
    private var screenResumed by mutableStateOf(false)
    private var restoreGuidancePending=false
    private var restorePreviewPending=false
    private val roadCamera=RoadCamera()
    private val prompts=TurnPrompts()
    private var risk=JunctionRisk()
    private var turnTitle by mutableStateOf("")
    private var caution by mutableStateOf("")
    private var approaching:String?=null
    private var approachAt=0L
    private val missedThisTrip=mutableSetOf<String>()
    private fun recordDiversion(){
        val key=approaching?:return
        if(!option("learnTurns",false) || lastValidFixAt-approachAt !in 0..15000L || !missedThisTrip.add(key))return
        val seen=settings.getStringSet("turnSeen",emptySet()).orEmpty()
        val repeated=settings.getStringSet("turnRepeated",emptySet()).orEmpty()
        settings.edit{
            putStringSet("turnSeen",(seen+key).takeLastKeys())
            if(key in seen)putStringSet("turnRepeated",(repeated+key).takeLastKeys())
        }
    }
    private fun Set<String>.takeLastKeys()=toList().takeLast(100).toSet()
    private data class RetainedTrip(
        val mode:String,val destination:Place,val stops:List<Place>,val options:List<RouteOption>,
        val optionIndex:Int,val progress:Double,val origin:GeoPoint?,val originAccuracy:Float,
        val approximate:Boolean,val following:Boolean,val arrivedAtStop:Boolean,
        val startedAt:Long,val travelled:Double,val lastPosition:GeoPoint?,
        val gps:GeoPoint?,val gpsAt:Long,val accuracy:Float,val trace:TripTrace
    )
    private fun captureTrip():RetainedTrip?{
        val destination=selected?:return null
        if(currentMode!="Guidance" && currentMode!="RoutePreview" && currentMode!="Navigation")return null
        return RetainedTrip(currentMode,destination,listOfNotNull(viaStop)+queuedStops,routeOptions,activeOption,trackedKm,routeOrigin,routeOriginAccuracy,routeOriginApproximate,guidanceFollow,stopArrived,tripStartedAt,tripTravelledKm,tripLastPosition,gpsLocation,gpsFixAt,gpsAccuracy,trace)
    }
    private fun restoreTrip(retained:RetainedTrip?,state:Bundle?){
        val mode=retained?.mode?:state?.getString("tripMode")?:return
        if(mode=="Guidance" && retained==null && !getPreferences(MODE_PRIVATE).contains("trip"))return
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
            trace=retained.trace;stopArrived=retained.arrivedAtStop;tripLastPosition=retained.lastPosition
        }else {
            stopArrived=state?.getBoolean("tripStopArrived")?:false
            trace.started=state?.getLong("tripWallStart")?.takeIf{it>0}
        }
        tripStartedAt=(retained?.startedAt?:state?.getLong("tripStartedAt")?:0L).takeIf{it>0&&it<=SystemClock.elapsedRealtime()}?:SystemClock.elapsedRealtime()
        tripTravelledKm=(retained?.travelled?:state?.getDouble("tripTravelled")?:0.0).coerceAtLeast(0.0)
        if(retained==null && state!=null && state.containsKey("arrivalTime")){
            trace.arrival=ArrivalMark(state.getString("arrivalName").orEmpty(),
                GeoPoint(state.getDouble("arrivalLat"),state.getDouble("arrivalLon")),
                state.getLong("arrivalTime"),state.getDouble("arrivalKm"))
        }
        trace.arrival?.let{mark->
            setArrival(mark)
            val original=state?.getString("originalDestination")?.let{runCatching{decodePlace(JSONObject(it))}.getOrNull()}
            if(original!=null && !samePlace(original,destination)){
                originalDestination=original
                parkingDestination=destination
            }
        }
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
    override fun onRetainCustomNonConfigurationInstance():Any?=if(recovering)null else captureTrip()

    private var searchFocused by mutableStateOf(false)
    private var clearSearchFocus by mutableStateOf(0)
    private var pinPlace by mutableStateOf<Place?>(null)
    private var pinReturn="Navigation"
    private var markerSelected by mutableStateOf<Place?>(null)
    private var markerLookup=emptyMap<String,Place>()
    private var favoriteEdit by mutableStateOf<Place?>(null)
    private var favoriteName by mutableStateOf("")
    private var facilityType by mutableStateOf("Fuel")
    private var facilityCentre:GeoPoint?=null
    private var facilityStatus by mutableStateOf("")
    @Volatile private var facilityGeneration=0
    private val facilityWorker=Executors.newSingleThreadExecutor()
    private var trace = TripTrace()
    private val tripStore by lazy { TripStore(this) }
    private var history by mutableStateOf<List<TripSummary>>(emptyList())
    private var historyOpen by mutableStateOf(false)
    private var liveSummary by mutableStateOf(false)
    private var arrivalSummary by mutableStateOf<TripSummary?>(null)
    private val markerGate=ArrivalMarkerGate()
    private var arrivalMark by mutableStateOf<ArrivalMark?>(null)
    private var arrivalDetails by mutableStateOf<ArrivalMark?>(null)
    private var parkingDestination by mutableStateOf<Place?>(null)
    private var originalDestination:Place?=null
    private var suppressMark=false
    private var arrivalConfirmed by mutableStateOf(false)

    private fun setArrival(mark:ArrivalMark?){
        trace.arrival=mark
        arrivalMark=mark
        map.showArrival(mark)
        if(mark==null)resetParkingSearch()
        undoPlan=null
        if(mark!=null){originalDestination=selected;fuelHint=null;roadNotice=null;roadAlerts=emptyList()}
        else originalDestination=null
    }

    private fun markArrival(){
        val place=selected?:return
        if(arrivalMark!=null || viaStop!=null || queuedStops.isNotEmpty())return
        val point=lastGuidanceLocation?.takeIf{SystemClock.elapsedRealtime()-lastValidFixAt in 0L..15000L}
            ?.let{GeoPoint(it.latitude,it.longitude)} ?: place.point ?: return
        cue(Cue.ARRIVAL)
        setArrival(ArrivalMark(place.name,point,System.currentTimeMillis(),trace.distanceKm))
        scanParking()
        if(!guidanceReady || navAlert!=NavAlert.NONE)trace.savedKey=null
        checkpoint()
    }

    private fun undoArrival(){
        if(provisional)storeParking(null)
        provisional=false;lastStopped=null;park.gap()
        liveSummary=false
        val original=originalDestination
        val reroute=parkingDestination!=null
        parkingDestination=null
        setArrival(null)
        passedDestination=false
        suppressMark=true
        resetArrival()
        if(reroute && original!=null){selected=original;resetRouteResult();map.destination=original.point;requestGuidanceRoute()}
        checkpoint()
    }

    private var changeOpen by mutableStateOf(false)
    private var pickingPoint by mutableStateOf(false)
    private var proposedPlace by mutableStateOf<Place?>(null)
    private var changeBusy by mutableStateOf(false)
    private var changeToken=0

    private var placeAction by mutableStateOf(PlaceAction.CHOOSE)
    private var draft by mutableStateOf<List<Place>>(emptyList())
    private var replaceIndex=-1
    private var review by mutableStateOf<List<RouteOption>>(emptyList())
    private var reviewIndex by mutableIntStateOf(0)
    private var reviewPlaces by mutableStateOf<List<Place>>(emptyList())
    private var reviewApply:((RouteOption)->Unit)?=null
    private var reviewFollow=false
    private var reviewExpanded=false
    private var undoPlan by mutableStateOf<Itinerary<Place>?>(null)
    private var undoUntil=0L
    private var undoToken=0
    private var panelStack by mutableStateOf<List<Pair<String,Boolean>>>(emptyList())
    private var scope by mutableStateOf(Scope.HERE)
    private var searchReturn=false
    private var routeProblem by mutableStateOf("")
    private var changeScroll=androidx.compose.foundation.lazy.LazyListState()
    private fun pendingStops()=listOfNotNull(viaStop)+queuedStops
    private fun panel(name:String,large:Boolean=true){
        if(quickPanel==null)panelStack=emptyList()
        // Fuel results and prices link to each other. Keep Back finite across repeated switches.
        if(quickPanel!=name)quickPanel?.let{
            val previous=panelStack.indexOfLast{entry->entry.first==name}
            panelStack=if(previous>=0)panelStack.take(previous) else panelStack+(it to sheetExpanded)
        }
        sheetExpanded=large
        quickPanel=name
    }
    private fun closePanels(){
        closeChange()
        panelStack=emptyList()
        facilityGeneration++
        quickPanel=null
        sheetExpanded=false
    }
    private fun panelBack(){
        if(quickPanel=="Nearby")facilityGeneration++
        val prev=panelStack.lastOrNull()
        if(prev==null){closePanels();return}
        panelStack=panelStack.dropLast(1)
        quickPanel=prev.first
        sheetExpanded=prev.second
    }
    private fun stopReview(){
        if(review.isEmpty())return
        review=emptyList()
        reviewPlaces=emptyList()
        sheetExpanded=reviewExpanded
        reviewApply=null
        refreshAlternatives()
        if(reviewFollow && guidance && !guidanceFollow)toggleOverview()
        else if(guidance && quickPanel=="Nearby" && resultIndex in fuelChoices.indices)focusResult(resultIndex,fuelChoices[resultIndex].place)
        else if(guidance && !guidanceFollow)fitRoute()
        reviewFollow=false
    }
    private fun changeBack(){
        changeToken++
        changeBusy=false
        routeProblem=""
        when{
            review.isNotEmpty()->stopReview()
            proposedPlace!=null || pickingPoint->{
                pickingPoint=false;proposedPlace=null;changeOpen=searchReturn
            }
            else->closeChange()
        }
    }
    private fun closeChange(){
        stopReview()
        routeProblem=""
        searchReturn=false
        placeHint=""
        placeAction=PlaceAction.CHOOSE
        changeToken++
        changeOpen=false
        pickingPoint=false
        proposedPlace=null
        changeBusy=false
    }

    private var changeQuery by mutableStateOf("")
    private var lastQuery:String?=null
    private var lastPlaces:List<Place> = emptyList()
    private fun openChange(initial:String="",action:PlaceAction=PlaceAction.CHOOSE){
        changeQuery=initial.take(4096)
        lastQuery=null;lastPlaces=emptyList()
        closeChange()
        placeAction=action
        changeScroll=androidx.compose.foundation.lazy.LazyListState()
        searchReturn=true
        changeOpen=true
    }

    private fun editStops(stops:List<Place>){
        val destination=selected ?: return
        routeStepsOpen=false
        changeRoute(destination,false,true,stops,undoable=!stopArrived)
    }

    private fun changeRoute(place:Place,add:Boolean,keep:Boolean,editedStops:List<Place>?=null,preview:Boolean=false,compare:Boolean=false,undoable:Boolean=false){
        if(!guidance || changeBusy || place.point==null)return
        if(routeBusy){toast(tr("Updating route"));return}
        val old=selected?:return
        val end=if(add)old else place
        val target=end.point?:return
        val origin=gpsLocation?.takeIf{freshLocation() && gpsAccuracy<=40}
        if(origin==null){toast(tr("Waiting for precise GPS"));return}
        val pending=pendingStops()
        val stops=editedStops ?: if(add)Itinerary(pending,old).insertNext(place).stops else if(keep)pending.drop(if(stopArrived)1 else 0) else emptyList()
        if(stops.size>5){toast(tr("Maximum five stops"));return}
        if(duplicateVisit(stops.mapNotNull{it.point}+target)){
            toast(tr("Stop already in the trip"))
            return
        }
        val points=stops.mapNotNull{it.point}
        if(points.size!=stops.size)return
        val exclusions=listOfNotNull("toll".takeIf{avoidTolls},"motorway".takeIf{avoidHighways}).joinToString(",")
        val direction=lastGuidanceLocation?.let{fix->
            rerouteDirection(fix.bearing.takeIf{fix.hasBearing()},fix.speed.takeIf{fix.hasSpeed()},
                fix.accuracy,SystemClock.elapsedRealtimeNanos()-fix.elapsedRealtimeNanos,
                fix.bearingAccuracyDegrees.takeIf{fix.hasBearingAccuracy()},points.size)
        }.orEmpty()
        routeProblem=""
        val generation=routeGeneration
        val startedEdit=SystemClock.elapsedRealtime()
        val token=++changeToken
        val priorArrival=arrivalMark
        val wasAtStop=stopArrived
        changeBusy=true
        fun valid()=guidance && !isDestroyed && validTripEdit(token,changeToken,generation.toLong(),routeGeneration.toLong(),
            SystemClock.elapsedRealtime()-startedEdit,gpsLocation?.let{distance(it,origin)}) &&
            wasAtStop==stopArrived && priorArrival==arrivalMark && old==selected && pending==pendingStops() &&
            lastGuidanceLocation!=null && SystemClock.elapsedRealtime()-lastValidFixAt in 0..15000L &&
            freshLocation() && gpsAccuracy<=40
        fun failed(){
            changeBusy=false
            stopReview()
            routeProblem=tr("Route unchanged. Try again.")
            toast(routeProblem)
        }
        routeWorker.execute{
            val options=runCatching{requestOptions(origin,target,points,if(compare && points.isEmpty())"&alternatives=true" else "",exclusions,direction)}.getOrDefault(emptyList())
            runOnUiThread{
                if(isDestroyed || token!=changeToken)return@runOnUiThread
                changeBusy=false
                if(options.isEmpty() || !valid()){failed();return@runOnUiThread}
                if(compare && options.size<2){toast(tr("No alternative routes"));return@runOnUiThread}
                val commit: (RouteOption)->Unit=commit@{option->
                if(!valid()){failed();return@commit}
                val delta=if(currentRemainingSeconds>0)((option.seconds-currentRemainingSeconds)/60).roundToInt() else null
                closePanels()
                val version=++undoToken
                undoPlan=if(undoable && priorArrival==null && !wasAtStop && (old!=end || pending!=stops))
                    Itinerary(pending,old) else null
                undoUntil=SystemClock.elapsedRealtime()+8000L
                handler.postDelayed({if(undoToken==version)undoPlan=null},8000)
                if(delta!=null)toast(tr("Route ready")+" · "+(if(delta>0)"+" else "")+delta+" min")
                routeGeneration++
                routeBusy=false
                if(arrivalMark!=null)parkingDestination=end.takeUnless{it==originalDestination}
                trace.savedKey=null
                directRemainingKm=if(add)currentRemainingKm.takeIf{it>0} else null
                directRemainingSeconds=if(add)currentRemainingSeconds.takeIf{it>0} else null
                selected=end
                viaStop=stops.firstOrNull()
                queuedStops=stops.drop(1)
                stopArrived=false
                routeOrigin=origin
                routeUsesGps=true
                manualOrigin=false
                routeOptions=listOf(option)
                activeOption=0
                applyOption(option)
                guidanceReady=true
                guidanceJoined=false
                guidanceFollow=true
                navAlert=NavAlert.NONE
                offRouteSamples=0
                lastRerouteAt=SystemClock.elapsedRealtime()
                stopVoice()
                instructionDistance.text="Route ready"
                guidanceLabel.text=end.name
                guidanceDistance.text=routeSummary
                lastGuidanceLocation?.let{updateGuidance(it,replay=true)}
                checkpoint()
                }
                if(preview){
                    reviewExpanded=sheetExpanded
                    sheetExpanded=false
                    reviewFollow=guidanceFollow
                    leaveFollow()
                    reviewPlaces=stops+end
                    reviewIndex=0
                    reviewApply=commit
                    review=options
                    map.setAlternatives(mapOf(0 to options.first().path))
                    map.fit(options.first().path)
                }else {
                    val choice=preferRoute(options.map{it.seconds to it.toll},options.indices.minByOrNull{options[it].seconds}?:0,"toll" in exclusions)
                    commit(options[choice])
                }
            }
        }
    }

    @Composable
    private fun BoxScope.ChangePanel(){
        val query=changeQuery
        val term=query.trim()
        var results by remember(term){mutableStateOf(if(lastQuery==term)lastPlaces else emptyList())}
        var error by remember(term){mutableStateOf(false)}
        val link=containsLink(term)
        var searching by remember(term){mutableStateOf(false)}
        val saved=(listOfNotNull(home,work)+favorites+recent).distinctBy(::placeKey)
        val local=saved.filter{term.isBlank() || score(term,it)!=null}
        val direct=directPlace(term)
        LaunchedEffect(term){
            if(term.length>=3 && direct==null && !link && term!=lastQuery){
                searching=true
                delay(700)
                val bias=searchBias()
                val response=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){
                    runCatching{waitSearchRate();fetchPhoton(PlaceSearch.normalizedQuery(term),bias)}
                }
                results=response.getOrDefault(emptyList())
                if(response.isSuccess && term==changeQuery.trim()){lastQuery=term;lastPlaces=results}
                searching=false
                error=response.isFailure
            }
        }
        val label=when(placeAction){
            PlaceAction.NEXT->"Add stop"
            PlaceAction.EDIT->if(replaceIndex==draft.size)"Add stop" else "Replace stop"
            PlaceAction.REPLACE->if(arrivalMark!=null)"Next destination" else "Change destination"
            else->"Change route"
        }
        LaluanSheet(tr(label),::tr,::closePanels,::changeBack,full=true){
            Column(Modifier.padding(horizontal=20.dp)){
                OutlinedTextField(query,{changeQuery=it.take(4096)},Modifier.fillMaxWidth(),singleLine=true,label={Text(tr("Where to?"))})

                if(searching)LinearProgressIndicator(Modifier.fillMaxWidth())
                if(error)Text(tr("Search unavailable"))
                if(link && direct==null)Text(tr("Share the location from Maps or enter a place name"))
                if(!searching && !error && !link && term.length>=3 && direct==null && local.isEmpty() && results.isEmpty())Text(tr("No matches"))
                LazyColumn(Modifier.weight(1f),state=changeScroll){
                    item{TextButton(onClick={hideKeyboard();changeOpen=false;pickingPoint=true}){Text(tr("Choose location on map"))}}
                    items((listOfNotNull(direct)+local+results).distinctBy(::placeKey).filter{it.point!=null}){place->
                        ListItem(headlineContent={Text(place.name)},supportingContent={Text(place.detail,maxLines=2)},
                            modifier=Modifier.clickable{hideKeyboard();changeOpen=false;proposedPlace=place})
                    }
                }
            }
        }
    }

    @Composable
    private fun BoxScope.ChangeDialog(place:Place){
        val active=arrivalMark==null
        val editing=placeAction==PlaceAction.EDIT
        val canAdd=active && pendingStops().size<5 && !stopArrived
        val choose=placeAction==PlaceAction.CHOOSE || placeAction==PlaceAction.NEXT
        val end=selected
        LaluanSheet(place.name,::tr,::closePanels,if(searchReturn || quickPanel!=null) ::changeBack else null,
            expanded=sheetExpanded,resize={sheetExpanded=it},compact=true){
            Page{
                if(place.detail.isNotBlank())Text(place.detail,color=MaterialTheme.colorScheme.onSurfaceVariant)
                if(placeHint.isNotBlank())Text(placeHint,style=MaterialTheme.typography.labelLarge)
                if(changeBusy)LinearProgressIndicator(Modifier.fillMaxWidth())
                if(routeProblem.isNotEmpty())Text(routeProblem,color=MaterialTheme.colorScheme.error)
                ActionGroup{
                    if(editing && stopArrived)Text(tr("Arrived at stop"),Modifier.padding(16.dp))
                    else if(editing){
                        ActionRow(Icons.Default.Edit,tr(if(replaceIndex==draft.size)"Add stop" else "Replace stop"),draft.getOrNull(replaceIndex)?.name.orEmpty(),!changeBusy){
                            if(replaceIndex in 0..draft.size){
                                draft=if(replaceIndex==draft.size) draft.dropLast(1)+place+draft.last()
                                    else draft.withStop(place,PlaceAction.EDIT,replaceIndex)
                                closeChange()
                            }
                        }
                    }else{
                        if(canAdd && choose){
                            ActionRow(Icons.Default.Add,tr("Add stop"),tr("Then")+" "+(viaStop?:end)?.name.orEmpty(),!changeBusy){
                                changeRoute(place,true,true,preview=true,undoable=true)
                            }
                            if(end!=null)ActionRow(Icons.Default.List,tr("Add after destination"),tr("After")+" "+end.name,!changeBusy){
                                val plan=Itinerary(pendingStops(),end).appendDestination(place)
                                changeRoute(plan.destination,false,true,plan.stops,preview=true,undoable=true)
                            }
                        }
                        if(active && pendingStops().size>=5 && choose)Text(tr("Maximum five stops"),Modifier.padding(16.dp))
                        if(choose || placeAction==PlaceAction.REPLACE){

                            ActionRow(Icons.Default.LocationOn,tr(if(active)"Change destination" else "Next destination"),
                                if(active)tr("Replace")+" "+end?.name.orEmpty() else tr("Keep arrival marker"),!changeBusy){
                                changeRoute(place,false,true,preview=true,undoable=active)
                            }
                        }
                    }
                }
                val saved=favorites.any{samePlace(it,place)}
                ActionGroup{
                    ActionRow(Icons.Default.Star,tr(if(saved)"Remove favorite" else "Save place"),chosen=saved){favorite(place)}
                    place.point?.let{p->ActionRow(Icons.Default.Share,tr("Share")){
                        val url="https://www.google.com/maps/search/?api=1&query="+p.lat+","+p.lon
                        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply{
                            type="text/plain";putExtra(Intent.EXTRA_TEXT,place.name+"\n"+url)
                        },tr("Share")))
                    }}
                }
            }
        }
    }

    @Composable
    private fun BoxScope.ReviewSheet(){
        val route=review.getOrNull(reviewIndex)?:return
        val delta=if(currentRemainingSeconds>0)((route.seconds-currentRemainingSeconds)/60).roundToInt() else null
        val eta=android.text.format.DateFormat.getTimeFormat(this@MainActivity).format(Date(System.currentTimeMillis()+route.seconds.toLong()*1000))
        LaluanSheet(tr("Review route"),::tr,::closePanels,::changeBack,expanded=sheetExpanded,resize={sheetExpanded=it}){
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal=20.dp)){
                if(review.size>1)Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    review.forEachIndexed{i,r->
                        FilterChip(i==reviewIndex,onClick={reviewIndex=i;map.setAlternatives(mapOf(0 to r.path));map.fit(r.path)},
                            label={Text("#"+(i+1)+" · "+ceil(r.seconds/60).toInt()+" min")})
                    }
                }
                Text(eta+"  ·  "+number(route.km,1)+" km  ·  "+ceil(route.seconds/60).toInt()+" min",
                    style=MaterialTheme.typography.titleMedium)
                if(delta!=null)Text(tr("Time difference")+"  "+(if(delta>0)"+" else "")+delta+" min")
                SectionTitle(tr("Current location"))
                reviewPlaces.forEachIndexed{i,place->
                    val leg=route.legs.getOrNull(i)
                    Text((if(i==reviewPlaces.lastIndex)"⚑ " else (i+1).toString()+". ")+place.name,fontWeight=FontWeight.Medium)
                    if(leg!=null)Text(number(leg.first,1)+" km  ·  "+ceil(leg.second/60).toInt()+" min",style=MaterialTheme.typography.bodyMedium)
                }
            }
            Button(onClick={reviewApply?.invoke(route)},modifier=Modifier.padding(horizontal=20.dp,vertical=6.dp).fillMaxWidth().heightIn(min=56.dp)){
                Text(tr("Apply changes"))
            }
        }
    }

    @Composable
    private fun StopEditor(){
        val end=selected?:return
        if(draft.isEmpty())return
        Page{
            if(stopArrived || draftSource!=pendingStops()+end || arrivalMark!=null){Text(tr("Trip updated"));return@Page}
            SectionTitle(tr("Current location"))
            val threshold=with(LocalDensity.current){76.dp.toPx()}
            draft.forEachIndexed{i,p->key(i,p){
                var y by remember{mutableFloatStateOf(0f)}
                var rowHeight by remember{mutableFloatStateOf(threshold)}
                Surface(Modifier.fillMaxWidth().onSizeChanged{rowHeight=it.height.toFloat()+threshold*10/76}.zIndex(if(y!=0f)2f else 0f).graphicsLayer{translationY=y},
                    shape=RoundedCornerShape(18.dp),shadowElevation=if(y!=0f)6.dp else 0.dp){
                    Column{
                        Row(Modifier.padding(start=12.dp),verticalAlignment=Alignment.CenterVertically){
                            Text((if(i==draft.lastIndex)"⚑ " else (i+1).toString()+". ")+p.name,Modifier.weight(1f),maxLines=2,overflow=TextOverflow.Ellipsis)
                            if(draft.size>1)Box(Modifier.size(48.dp).pointerInput(draft){
                                detectDragGesturesAfterLongPress(onDragEnd={
                                    draft=draft.moved(i,(i+(y/rowHeight).roundToInt()).coerceIn(draft.indices));y=0f
                                },onDragCancel={y=0f}){change,delta->change.consume();y+=delta.y}
                            },contentAlignment=Alignment.Center){Icon(Icons.Default.Menu,tr("Reorder"))}
                        }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
                            if(draft.size>1){
                                IconButton(onClick={draft=draft.moved(i,i-1)},enabled=i>0){Icon(Icons.Default.KeyboardArrowUp,tr("Move stop earlier"))}
                                IconButton(onClick={draft=draft.moved(i,i+1)},enabled=i<draft.lastIndex){Icon(Icons.Default.KeyboardArrowDown,tr("Move stop later"))}
                            }
                            IconButton(onClick={replaceIndex=i;openChange(action=PlaceAction.EDIT)}){Icon(Icons.Default.Edit,tr("Replace stop"))}
                            IconButton(enabled=draft.size>1,onClick={draft=draft.filterIndexed{j,_->j!=i}}){Icon(Icons.Default.Delete,tr("Remove stop"))}
                        }
                    }
                }
            }}
            Text(tr("Last place is the destination"),style=MaterialTheme.typography.bodySmall)
            if(draft.size<6)OutlinedButton(onClick={replaceIndex=draft.size;openChange(action=PlaceAction.EDIT)}){
                Text(tr("Add stop"))
            }
            if(draft.size>1)Text(tr("Hold and drag to reorder"),style=MaterialTheme.typography.bodySmall)
            if(routeProblem.isNotBlank())Text(routeProblem,color=MaterialTheme.colorScheme.error)
            Button(onClick={val plan=Itinerary.from(draft)
                if(draftSource==pendingStops()+selected)changeRoute(plan.destination,false,true,plan.stops,preview=true,undoable=true)},
                enabled=!changeBusy && !stopArrived && draft!=draftSource && arrivalMark==null,
                modifier=Modifier.fillMaxWidth().heightIn(min=56.dp)){Text(tr("Review route"))}
        }
    }

    private fun navigateToParking(place:Place)=changeRoute(place,false,false)

    private var nearDestination by mutableStateOf(false)
    private var confirmArrival by mutableStateOf(false)
    private val historyScroll = androidx.compose.foundation.lazy.LazyListState()

    private fun showSummary(trip: TripSummary?) {
        if (arrivalSummary == null && trip == null) return
        arrivalSummary = trip
        map.showSummary(trip)
    }

    private var usualIndex by mutableStateOf(-1)
    private var fastestIndex by mutableStateOf(-1)
    private fun savedKey(place:Place):String? {
        val point=place.point?:return null
        val slot=when {
            home?.let{samePlace(it,place)}==true -> "home"
            work?.let{samePlace(it,place)}==true -> "work"
            favorites.any{samePlace(it,place)} -> "favorite"
            else -> return null
        }
        return "$slot:${point.lat},${point.lon}"
    }
    private fun learningEnabled(key:String)=getPreferences(MODE_PRIVATE).getBoolean("usual:$key",true)

    @Composable
    private fun HabitMenu(place:Place, close:()->Unit) {
        val key=savedKey(place)?:return
        val enabled=learningEnabled(key)
        DropdownMenuItem(text={Text("Usual route · "+if(enabled)"On" else "Off")},onClick={
            close()
            getPreferences(MODE_PRIVATE).edit { putBoolean("usual:$key",!enabled) }
        })
        DropdownMenuItem(text={Text("Forget usual route")},onClick={
            close()
            updateHistory { records -> records.map { if(it.savedKey==key) it.copy(savedKey=null) else it } }
        })
    }

    private var historyBusy by mutableStateOf(false)
    private var historyQuery by mutableStateOf("")
    private var exportId:String?=null
    private val exportTrack=registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/gpx+xml")
    ){ uri ->
        val id=exportId
        exportId=null
        if(uri!=null && id!=null){
            val store=tripStore
            val resolver=applicationContext.contentResolver
            TripStore.io.execute {
                val result=runCatching {
                    val gpx=store.read().first { it.id==id }.toGpx()
                    checkNotNull(resolver.openOutputStream(uri,"wt")).bufferedWriter().use{it.write(gpx)}
                }
                handler.post{if(!isDestroyed)toast(if(result.isSuccess)"GPX saved" else "Could not export trip")}
            }
        }
    }
    private fun export(trip:TripSummary){
        exportId=trip.id
        runCatching{exportTrack.launch("LaluanMY-${trip.ended}.gpx")}.onFailure{
            exportId=null
            toast("Could not export trip")
        }
    }

    private fun updateHistory(transform: ((List<TripSummary>) -> List<TripSummary>)? = null) {
        val store = tripStore
        historyBusy = true
        TripStore.io.execute {
            val result = runCatching {
                val previous = store.read()
                if (transform == null) previous else transform(previous).also { store.write(it) }
            }
            handler.post {
                if (!isDestroyed) {
                    historyBusy = false
                    result.onSuccess { history = it }.onFailure {
                        toast(if (transform == null) "Could not read trip history." else "Could not save trip history.")
                    }
                }
            }
        }
    }

    private fun openHistory() {
        historyQuery=""
        historyOpen = true
        updateHistory()
    }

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
        showSummary(null)
        markerSelected=null;quickPanel=null;favoriteEdit=null;clearRoute()
        assignPlace=slot;searchDraft="";searchQuery="";searchResults=emptyList();searchStatus="";searchBusy=false;searchGeneration++
        showMode("Navigation");if(focusInput){clearSearchFocus=0;searchFocusRequest++}else searchFocusRequest=0
    }
    private fun beginPin(place:Place,returnMode:String="Navigation"){
        cancelCountdown();hideKeyboard();searchFocused=false;searchGeneration++;searchBusy=false;pinNearbyGeneration++;pinNearbyOpen=false;pinNearby=emptyList();pinNearbyQuery="";pinNearbyStatus="";pinPartial=score(searchDraft,place)==3;pinPlace=place;
        rememberThis=false
        pinAddress=searchDraft.trim().takeIf{returnMode=="Navigation" && PlaceSearch.address(it)?.house!=null && place.kind!="Parked" && favoriteEdit==null && (score(it,place)!=null || place.kind=="User confirmed")}
        pinReturn=returnMode
        showMode("AdjustPin");place.point?.let{map.focus(it,if(place.kind=="Road"||place.kind=="Area")15 else 17)}
    }
    private fun confirmPin(){
        val place=pinPlace?:return
        val target=map.currentPoint()
        val saved=pinAddress?.takeIf{rememberThis && option("rememberAddress",false)}
        if(saved!=null)rememberPin(saved,target)
        val adjusted=if(saved!=null)manualAddress(saved)?:place.copy(point=target) else place.copy(point=target)
        pinAddress=null;rememberThis=false
        pinPlace=null;pinNearbyOpen=false;pinNearbyGeneration++
        if(place.kind=="Parked"){
            parked?.let{storeParking(it.copy(point=map.currentPoint(),approximate=false))}
            showMode("Map")
        }else if(assignPlace!=null){setSavedPlace(assignPlace!!,adjusted)}
        else if(favoriteEdit!=null){val old=favoriteEdit!!;favorites=favorites.map{if(samePlace(it,old))adjusted else it};writePlaces("favorites",favorites);favoriteEdit=null;showMode("Navigation")}
        else {selectDestination(adjusted,true)}
    }
    private fun refreshMarkers(){
        val entries=mutableListOf<Pair<String,Place>>()
        parked?.let{entries.add("park" to carPlace(it))}
        home?.let{entries.add("home" to it)};work?.let{entries.add("work" to it)}
        favorites.forEach{entries.add("favorite" to it)};recent.take(5).forEach{entries.add("recent" to it)}
        val unique=entries.filter{it.second.point!=null}.distinctBy{it.second.point}
        markerLookup=unique.mapIndexed{i,entry->"place-$i" to entry.second}.toMap()
        map.setPersonalMarkers(if(currentMode=="Map")unique.mapIndexed{i,entry->NavigationMap.PersonalMarker("place-$i",entry.second.point!!,entry.first)} else emptyList())
    }
    private fun stopVoice(){if(::cues.isInitialized)cues.stop();speech?.stop();if(::audio.isInitialized)audio.release()}
    private fun applyComponents(){
        val config=updates.config
        map.setStyleSources(config.day,config.night);searchCache.clear();restLastAt=0;signalLastAt=0
    }
    private fun checkComponents(){
        if(!foregroundVisible)return
        if(updateAllowed())software.idle()
        updates.check()
        if(currentMode=="Map" && arrivalSummary==null && !historyOpen && !routeBusy && !searchBusy && quickPanel==null && updates.applyWhenIdle())applyComponents()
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
        WindowCompat.getInsetsController(window,window.decorView).apply {
            isAppearanceLightStatusBars=!nightMode
            isAppearanceLightNavigationBars=!nightMode
        }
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
    private data class RouteOption(val path:List<GeoPoint>,val details:List<StepDetail>,val turns:List<Maneuver>,val times:List<TravelStep>,val km:Double,val seconds:Double,val stopKm:Double?,val stopPoint:GeoPoint?,val signalNodeIds:Set<Long>,val legs:List<Pair<Double,Double>>,
        val nodes:List<Long>,val paid:List<RoadSpan>,val toll:TollState)
    private var routeOptions by mutableStateOf<List<RouteOption>>(emptyList())
    private var activeOption by mutableStateOf(0)
    private var routeDetails by mutableStateOf<List<StepDetail>>(emptyList())
    private data class StepDetail(val instruction:String,val symbol:String,val distance:String,val point:GeoPoint?,val atKm:Double)
    @Volatile private var searchLastRequest=0L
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
    private var sharedRoute by mutableStateOf<SharedDestination.Result?>(null)
    private var sharedOriginName: String? = null
    private fun openShared(result:SharedDestination.Result){
        sharedPending=null;shareError="";quickPanel=null;assignPlace=null;favoriteEdit=null
        if(result.start!=null && result.point!=null){
            discardTrip()
            finishLocation()
            sharedRoute=result
            showMode("SharedRoute")
            map.destination=result.point
            map.showSharedStart(result.start)
            map.fit(listOf(result.start,result.point))
            return
        }
        if(result.point!=null){
            val returnMode=if(currentMode in listOf("Navigation","RoutePreview"))currentMode else "Map"
            beginPin(Place(result.label,result.point,if(result.approximate)"Approximate position from shared map · verify pin" else "Shared coordinates · verify pin","Shared location",source="Shared location"),returnMode)
        }else if(!result.query.isNullOrBlank()){
            openSearch(focusInput=false);searchDraft=result.query;searchFocusRequest=0;searchPlaces(result.query,force=true)
        }else shareError="No exact destination coordinates in the shared link. Share a pin or Plus Code."
    }
    private fun chooseSharedRoute(useStart:Boolean){
        val shared=sharedRoute?:return
        val place=Place(shared.label,shared.point,"Shared coordinates","Shared location")
        selectDestination(place)
        if(useStart){
            manualOrigin=true
            routeOrigin=shared.start
            sharedOriginName=shared.startLabel
        }
        calculateRoute(place)
    }

    @Composable
    private fun BoxScope.SharedRoutePreview(){
        val shared=sharedRoute?:return
        BoxWithConstraints(Modifier.fillMaxSize()){
            val wide=maxWidth>maxHeight && maxWidth>=520.dp
            ElevatedCard(Modifier.align(if(wide)Alignment.CenterStart else Alignment.BottomCenter)
                .padding(10.dp).fillMaxWidth(if(wide).43f else 1f).heightIn(max=maxHeight*.78f)){
                Column(Modifier.verticalScroll(rememberScrollState()).padding(14.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Text(tr("Shared route"),Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                        IconButton(onClick={handleBack()}){Icon(Icons.Default.Close,tr("Close"))}
                    }
                    Text("Start · "+shared.startLabel.orEmpty(),maxLines=2,overflow=TextOverflow.Ellipsis)
                    Text("End · "+shared.label,maxLines=2,overflow=TextOverflow.Ellipsis)
                    Button(onClick={chooseSharedRoute(false)},modifier=Modifier.fillMaxWidth()){Text(tr("From current location"))}
                    OutlinedButton(onClick={chooseSharedRoute(true)},modifier=Modifier.fillMaxWidth()){Text(tr("Use shared start"))}
                }
            }
        }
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
    private var rememberThis by mutableStateOf(false)
    private var pinAddress:String?=null
    private var addressRevision by mutableIntStateOf(0)
    private val labelsWorker=Executors.newSingleThreadExecutor()
    private var labelEpoch=0
    private var labelAt=0L
    private var labelCentre:GeoPoint?=null
    private val streetCache=mutableMapOf<String,List<Place>>()

    private fun manualAddress(term:String):Place?{
        val address=PlaceSearch.address(term)?:return null
        if(!option("rememberAddress",false) || address.house==null)return null
        val data=settings.getString("door:"+PlaceSearch.key(address),null)?:return null
        return runCatching{
            val obj=JSONObject(data)
            val p=GeoPoint(obj.getDouble("lat"),obj.getDouble("lon"))
            if(!p.valid)return null
            Place(term,p,"","User confirmed",address.house,address.postcode.orEmpty(),source="Device")
        }.getOrNull()
    }

    private fun rememberPin(term:String,point:GeoPoint){
        val address=PlaceSearch.address(term)?:return
        if(address.house==null || !option("rememberAddress",false) || !point.valid)return
        val key="door:"+PlaceSearch.key(address)
        val keys=settings.all.filterKeys{it.startsWith("door:")}
        settings.edit{
            if(key !in keys && keys.size>=100)keys.keys.firstOrNull()?.let{remove(it)}
            putString(key,JSONObject().put("lat",point.lat).put("lon",point.lon).toString())
        }
        addressRevision++
    }
    private fun clearDoors(){
        val keys=settings.all.keys.filter{it.startsWith("door:")}
        settings.edit{keys.forEach{remove(it)}}
        rememberThis=false
        addressRevision++
    }

    private fun doorsAt(p:GeoPoint,radius:Int):List<Door>{
        val area="(around:$radius,"+number(p.lat,5)+","+number(p.lon,5)+")"
        val data=fetchOverpass("[out:json][timeout:10];nwr[\"addr:housenumber\"]$area;out center 650;")
        return mappedDoors(data.getJSONArray("elements"))
    }

    private fun updateDoorLabels(centre:GeoPoint,zoom:Int){
        if(isDestroyed || labelsWorker.isShutdown)return
        if(!option("houseNumbers") || zoom<17 || !screenResumed || currentMode !in listOf("Map","AdjustPin","Guidance","RoutePreview")){
            labelEpoch++
            labelCentre=null
            map.numbers(emptyList())
            return
        }
        if(guidance && (currentRemainingKm>.35 || !guidanceFollow))return
        val now=SystemClock.elapsedRealtime()
        if(labelCentre?.let{distance(centre,it)<.12}==true && now-labelAt<300000L)return
        if(labelAt!=0L && now-labelAt<8000L)return
        val ticket=++labelEpoch
        labelAt=now
        labelCentre=centre
        labelsWorker.execute{
            val found=runCatching{doorsAt(centre,245)}.getOrDefault(emptyList())
            handler.post{
                if(!isDestroyed && screenResumed && ticket==labelEpoch && option("houseNumbers") && map.zoom>=17)
                    map.numbers(found.take(400))
            }
        }
    }

    // A second street index is consulted only after the user's explicit deep-search tap.
    // Never forward a door number, GPS fix or a full query to the public street lookup.
    private fun secondaryStreets(a:PlaceSearch.Address):List<Place>{
        val term=listOfNotNull(a.street,a.postcode,a.city,a.state).joinToString(", ")
        streetCache[term]?.let{return it}
        waitSearchRate()
        val url="https://nominatim.openstreetmap.org/search?format=jsonv2&countrycodes=my&limit=5&q="+URLEncoder.encode(term,"UTF-8")
        val array=JSONArray(fetch(url))
        val list=(0 until array.length()).mapNotNull{i->
            val obj=array.getJSONObject(i)
            if(obj.optString("category")!="highway")return@mapNotNull null
            val p=GeoPoint(obj.optDouble("lat"),obj.optDouble("lon"))
            if(!p.valid || PlaceSearch.normalizedQuery(obj.optString("name"))!=a.street)return@mapNotNull null
            Place(obj.optString("name"),p,obj.optString("display_name"),"Road",source="OSM · Nominatim")
        }
        if(streetCache.size>=40)streetCache.clear()
        streetCache[term]=list
        return list
    }

    private fun deeper(term:String,a:PlaceSearch.Address,base:List<Place>,reference:GeoPoint?,epoch:Int):List<Place>{
        val house=a.house?:return base
        val roads=base.filter{it.kind=="Road" && score(term,it)==3}
        val alternatives=if(roads.isEmpty() && option("streetLookup"))runCatching{secondaryStreets(a)}.getOrDefault(emptyList()) else emptyList()
        val candidate=(roads+alternatives).filter{it.point!=null && score(term,it)==3}.sortedBy{road->
            reference?.let{distance(it,road.point!!)}?:0.0
        }.firstOrNull()?:return base
        if(epoch!=searchGeneration)return base
        val doors=runCatching{doorsAt(candidate.point!!,900)}.getOrDefault(emptyList())
            .filter{PlaceSearch.normalizedQuery(it.street)==a.street && (a.postcode==null || a.postcode==it.postcode)}
        val matches=doors.filter{it.number.equals(house,true)}
        val results=if(matches.isNotEmpty())matches else listOfNotNull(if(option("estimateAddress") && house.toIntOrNull()?.toString()==house)
            estimateDoor(house.toInt(),doors) else null)
        return results.map{door->
            Place(door.number+", "+door.street,door.point,door.area,
                if(door.estimated)"Estimated address" else if(door.entry)"Mapped entrance" else "Exact address",
                door.number,door.postcode,source="OpenStreetMap")
        }+base+alternatives
    }


    private fun searchBias():String{
        val point=gpsLocation?.takeIf{availablePlanningLocation()}?:return ""
        return "&lat=${number(point.lat,2)}&lon=${number(point.lon,2)}&zoom=11&location_bias_scale=0.75"
    }
    private fun fetchPhoton(query:String,bias:String):List<Place>{
        if(containsLink(query))return emptyList()
        return parsePhoton(JSONObject(fetch("${updates.config.photon}?q=${URLEncoder.encode(query,"UTF-8")}&countrycode=MY&limit=30$bias")))
    }
    @Synchronized private fun waitSearchRate(){
        val wait=1200-(SystemClock.elapsedRealtime()-searchLastRequest)
        if(wait>0)Thread.sleep(wait)
        searchLastRequest=SystemClock.elapsedRealtime()
    }
    private fun searchPinArea(){
        val term=pinNearbyQuery.trim()
        if(containsLink(term)){toast("Share the location from Maps or enter a place name");return}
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
    private fun encodePlace(p:Place)=JSONObject().put("name",p.name).put("lat",p.point?.lat).put("lon",p.point?.lon).put("detail",p.detail).put("kind",p.kind).put("house",p.house).put("postcode",p.postcode).put("osmId",p.osmId).put("source",p.source)
    private fun decodePlace(o:JSONObject?):Place? {
        if(o==null)return null
        val lat=o.optDouble("lat");val lon=o.optDouble("lon")
        if(!lat.isFinite()||!lon.isFinite()||abs(lat)>85||abs(lon)>180)return null
        return Place(o.optString("name"),GeoPoint(lat,lon),o.optString("detail"),o.optString("kind"),o.optString("house"),o.optString("postcode"),o.optString("osmId"),o.optString("source"))
    }
    private fun readPlaces(key:String):List<Place> = try {
        val a=JSONArray(getPreferences(MODE_PRIVATE).getString(key,"[]"))
        (0 until a.length()).mapNotNull{decodePlace(a.optJSONObject(it))}
    }catch(_:Exception){emptyList()}
    private fun writePlaces(key:String,list:List<Place>){
        getPreferences(MODE_PRIVATE).edit { putString(key,JSONArray(list.map{encodePlace(it)}).toString()) }
    }
    private fun samePlace(a:Place,b:Place)=a.point==b.point && a.name==b.name
    private fun favorite(place:Place){
        favorites=if(favorites.any{samePlace(it,place)})favorites.filterNot{samePlace(it,place)} else (listOf(place)+favorites).take(50)
        writePlaces("favorites",favorites);refreshMarkers()
    }
    private val activeTripStore by lazy { TripStore(this,"active-trip.json") }
    private var lastSnapshotAt=0L
    private var recovering by mutableStateOf(false)
    private var recoveryFailed by mutableStateOf(false)
    private val tripRead=TripReadGate()
    private var readTimeout:Runnable?=null

    private fun cancelRead(){
        tripRead.cancel()
        readTimeout?.let{handler.removeCallbacks(it)}
        readTimeout=null
        recovering=false
        recoveryFailed=false
    }
    // Leave the persisted itinerary and last complete trace available through Resume.
    private fun returnFromRecovery(failed:Boolean=false){
        cancelRead()
        restoreGuidancePending=false
        resumeGuidance=false
        if(currentMode=="Guidance" && !guidance){
            discardTrip()
            showMode("Map")
        }
        recoveryFailed=failed
    }
    private var checkpointError=false

    private fun checkpoint(){
        val destination=selected?:return
        savedTrip=destination
        savedStop=viaStop
        savedQueuedStops=queuedStops
        val stops=listOfNotNull(destination,viaStop)+queuedStops
        getPreferences(MODE_PRIVATE).edit { putString("trip",JSONArray(stops.map(::encodePlace)).toString())
            .putLong("activeStarted",trace.started?:0L)
            .putString("activeOriginal",originalDestination?.let{encodePlace(it).toString()})
            .putBoolean("activeAtStop",stopArrived) }
        saveTrace()
    }

    private fun saveTrace(){
        val name=selected?.name?:return
        if(trace.started==null)return
        lastSnapshotAt=SystemClock.elapsedRealtime()
        // Save itinerary and trace in one atomic record. Drafts never enter this snapshot.
        val plan=JSONObject().put("places",JSONArray((listOfNotNull(selected,viaStop)+queuedStops).map(::encodePlace)))
            .put("original",originalDestination?.let(::encodePlace)).put("atStop",stopArrived)
        val snapshot=trace.snapshot(name,(lastSnapshotAt-tripStartedAt).coerceAtLeast(0)/1000).copy(activePlan=plan.toString())
        val store=activeTripStore
        TripStore.io.execute{
            runCatching{store.write(listOf(snapshot))}.onFailure{
                handler.post{
                    if(!isDestroyed && !checkpointError && guidance)toast("Trip backup unavailable")
                    checkpointError=true
                }
            }
        }
    }

    private fun recoverTrace(automatic:Boolean){
        if(recovering)return
        val prefs=getPreferences(MODE_PRIVATE)
        val started=prefs.getLong("activeStarted",0L)
        val original=prefs.getString("activeOriginal",null)?.let{runCatching{decodePlace(JSONObject(it))}.getOrNull()}
        val store=activeTripStore
        val ticket=tripRead.begin()
        recovering=true
        recoveryFailed=false
        readTimeout=Runnable {
            if(tripRead.finish(ticket) && !isDestroyed) returnFromRecovery(failed=true)
        }.also{handler.postDelayed(it,8000L)}
        TripStore.io.execute{
            val result=runCatching{store.read().singleOrNull()}
            handler.post{
                if(isDestroyed || !tripRead.finish(ticket))return@post
                cancelRead()
                if(guidance)return@post
                if(prefs.getLong("activeStarted",0L)!=started ||
                    (automatic && currentMode!="Guidance") ||
                    (!automatic && currentMode !in listOf("Map","Navigation"))){
                    returnFromRecovery()
                    return@post
                }
                val snapshot=result.getOrNull()
                if(result.isFailure || (snapshot!=null && snapshot.started!=started)){
                    returnFromRecovery(failed=true)
                    return@post
                }
                if(snapshot!=null && started>0){
                    val plan=runCatching{snapshot.activePlan?.let{JSONObject(it)}}.getOrNull()
                    val places=runCatching{plan?.getJSONArray("places")?.let{a->
                        List(a.length()){i->decodePlace(a.getJSONObject(i))?:error("Missing place")}
                            .takeIf{list->list.size in 1..6 && list.all{it.point!=null}}
                    }}.getOrNull()
                    val originalPlace=if(places==null)original else runCatching{
                        plan?.optJSONObject("original")?.let{decodePlace(it)}
                    }.getOrNull()
                    val destination=places?.first()?:savedTrip?:run{
                        returnFromRecovery(failed=true)
                        return@post
                    }
                    selected=destination
                    viaStop=if(places!=null)places.getOrNull(1) else savedStop
                    queuedStops=places?.drop(2)?:savedQueuedStops
                    stopArrived=(plan?.optBoolean("atStop")?:prefs.getBoolean("activeAtStop",false)) && viaStop!=null
                    trace=TripTrace().apply{restore(snapshot)}
                    tripStartedAt=SystemClock.elapsedRealtime()-snapshot.seconds*1000L
                    tripTravelledKm=trace.distanceKm
                    setArrival(snapshot.arrival)
                    if(snapshot.arrival!=null && originalPlace!=null){
                        originalDestination=originalPlace
                        parkingDestination=destination.takeUnless{samePlace(it,originalPlace)}
                    }
                    map.destination=destination.point
                    showMode("Guidance")
                    guidanceFollow=true
                    resumeGuidance=true
                    restoreGuidancePending=true
                }else if(!automatic){
                    resumePreviewOnly()
                    return@post
                }
                if(screenResumed && restoreGuidancePending){
                    restoreGuidancePending=false
                    startGuidance(restoring=true)
                }
            }
        }
    }

    private fun clearCheckpoint(){
        savedTrip=null
        savedStop=null
        savedQueuedStops=emptyList()
        getPreferences(MODE_PRIVATE).edit { remove("trip").remove("activeStarted")
            .remove("activeOriginal").remove("activeAtStop") }
        val store=activeTripStore
        TripStore.io.execute{store.clear()}
    }
    private fun setSavedPlace(slot:String,place:Place){
        val updated=place
        if(slot=="Home")home=updated else work=updated
        writePlaces(slot,listOf(updated))
        assignPlace=null
        discardTrip();searchFocusRequest=0;showMode("Navigation");refreshMarkers();toast("$slot saved")
    }
    private fun resumeTrip(){
        if(recovering)return
        if(getPreferences(MODE_PRIVATE).getLong("activeStarted",0L)>0){
            if(!hasLocationPermission() || checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED){
                requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION),3)
                return
            }
            discardTrip()
            showMode("Map")
            recoverTrace(false)
        }else resumePreviewOnly()
    }

    private fun resumePreviewOnly(){
        val destination=savedTrip?:return
        val stop=savedStop;val remaining=savedQueuedStops
        selectDestination(destination,false)
        viaStop=stop;queuedStops=remaining
        resumePreview=true
        calculateRoute(destination)
    }
    private val settings by lazy { getPreferences(MODE_PRIVATE) }
    private var preferenceRevision by mutableIntStateOf(0)
    private fun option(key:String,default:Boolean=true)=settings.getBoolean(key,default)
    private fun setOption(key:String,value:Boolean){
        pref(key,value)
        preferenceRevision++
        if(key=="commute" || key=="nearCommute")quietSlot=null
        if(key=="commute" || key=="notifyTrip"){
            CommuteReminder.clear(this)
            CommuteReminder.scheduleNext(this)
        }
    }
    private var commutePending by mutableStateOf(false)
    private var compactBriefHidden by mutableStateOf(false)
    private var commuting by mutableStateOf<Commute?>(null)
    private var returningToCar by mutableStateOf<Place?>(null)
    private var launchShared=false
    private var quietSlot by mutableStateOf<String?>(null)
    private var offer by mutableStateOf<Commute?>(null)
    private var departureState by mutableStateOf(Departure.OFF)
    private var awaitingCommute:Commute?=null
    private val departureMotion=DepartureMotion()
    private fun idleMap()=currentMode=="Map" && !guidance && !routeBusy && !recovering &&
        !resumeGuidance && !restoreGuidancePending && !restorePreviewPending && savedTrip==null &&
        arrivalSummary==null && selected==null && markerSelected==null && quickPanel==null &&
        sourceView==null && !historyOpen && sharedPending==null && !shareBusy && shareError.isBlank() &&
        !changeOpen && !searchBusy && !launchShared && !routeStepsOpen && !manualOrigin && assignPlace==null &&
        returningToCar==null

    private fun departureNow(trip:Commute?):Departure {
        if(!option("commute",false))return Departure.OFF
        if(savedTrip!=null || guidance || recovering || returningToCar!=null || launchShared || sharedPending!=null)return Departure.BUSY
        if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED)
            return Departure.PERMISSION
        return departure(trip,home?.point,work?.point,gpsLocation,gpsAccuracy,
            SystemClock.elapsedRealtime()-gpsFixAt,option("nearCommute",false),
            settings.getString("skipDay",null)==java.time.LocalDate.now().toString(),
            settings.getString("usedSlot",null),
            trip!=null && settings.getString("laterSlot",null)==trip.slot &&
                System.currentTimeMillis()<settings.getLong("laterUntil",0L))
    }

    private fun markCommute(trip:Commute){
        settings.edit { putString("usedSlot",trip.slot);remove("laterSlot");remove("laterUntil") }
        CommuteReminder.clear(this)
        preferenceRevision++
    }

    private fun dismissCommute(later:Boolean){
        val trip=commuting ?: offer ?: return
        if(later){
            settings.edit {
                putString("laterSlot",trip.slot)
                putLong("laterUntil",System.currentTimeMillis()+10*60_000L)
            }
            CommuteReminder.clear(this)
        }else markCommute(trip)
        quietSlot=null
        offer=null
        if(commuting!=null)endTrip()
    }

    private fun prepareCommute(trip:Commute,confirmed:Boolean=false){
        if(!idleMap() || !screenResumed || !hasWindowFocus() ||
            settings.schedule().current(java.time.LocalDateTime.now())!=trip)return
        val state=departureNow(trip)
        if(!state.preview && !(confirmed && state==Departure.CONFIRM))return
        val place=(if(trip.work)work else home) ?: return
        offer=null
        quietSlot=trip.slot
        selectDestination(place,true,option("commuteUsual"))
        compactBriefHidden=false
        commuting=trip
    }

    // Monitor the visible idle map and the commute preview only. Never start from a notification alone.
    @Composable private fun CommuteEffect(){
        LaunchedEffect(screenResumed,preferenceRevision,currentMode,quickPanel,commuting){
            commutePending=false
            offer=null
            if(!screenResumed || !option("commute",false))return@LaunchedEffect
            val preview=commuting!=null && currentMode=="RoutePreview"
            val diagnostics=quickPanel=="Smart commute"
            if(!diagnostics && !preview && (currentMode!="Map" || quickPanel!=null))return@LaunchedEffect
            val timer=DepartureTimer()
            while(screenResumed){
                val trip=settings.schedule().current(java.time.LocalDateTime.now())
                val state=departureNow(trip)
                departureState=state
                val focused=hasWindowFocus()
                val idle=focused && idleMap()
                val manual=trip!=null && trip.slot==quietSlot
                val watch=trip!=null && (state==Departure.WAIT || state.preview || state==Departure.CONFIRM)
                val now=SystemClock.elapsedRealtime()
                val activePreview=preview && currentMode=="RoutePreview" && trip!=null && commuting==trip && !routeStepsOpen && quickPanel==null
                commutePending=idle && watch && !manual
                if(watch && focused && (commutePending || activePreview || diagnostics) &&
                    !pendingLocation && (state==Departure.WAIT || now-gpsFixAt>8000) && now-lastLocationAttempt>8000)
                    requestLocation(true)
                offer=trip?.takeIf{idle && (state==Departure.CONFIRM || manual && state.preview)}
                if(commutePending && state.preview && trip!=null){
                    prepareCommute(trip)
                    if(commuting!=null)return@LaunchedEffect
                }
                if(preview){
                    val key=trip?.slot?.takeIf{activePreview && focused && state.countdown && !routeBusy}
                    countdown=timer.remaining(key,now)
                    if(countdown==0){
                        countdown=null
                        if(commuting==trip && currentMode=="RoutePreview" && !routeBusy &&
                            hasWindowFocus() && screenResumed && departureNow(trip).countdown){
                            startGuidance()
                            return@LaunchedEffect
                        }
                        timer.remaining(null,now)
                    }
                }
                delay(if(preview)200L else if(watch)500L else 5000L)
            }
        }
    }

    override fun dispatchTouchEvent(event:android.view.MotionEvent):Boolean{
        if(event.actionMasked==android.view.MotionEvent.ACTION_DOWN && currentMode=="Map" &&
            quickPanel==null && option("commute",false)){
            quietSlot=settings.schedule().current(java.time.LocalDateTime.now())?.slot
            commutePending=false
        }
        return super.dispatchTouchEvent(event)
    }

    @Composable private fun CommuteStatus(schedule:Schedule){
        if(!option("commute",false))return
        var clock by remember { mutableStateOf(java.time.LocalDateTime.now()) }
        LaunchedEffect(screenResumed){
            while(screenResumed){clock=java.time.LocalDateTime.now();delay(2000)}
        }
        val trip=schedule.current(clock)
        val state=departureNow(trip)
        val next=trip ?: schedule.candidates(clock).filter{it.centre>clock}.minByOrNull{it.centre}
        val timeFormat=java.time.format.DateTimeFormatter.ofPattern("HH:mm",Locale.ROOT)
        val origin=(if(trip?.work==true)home else work)?.point
        val here=gpsLocation
        Surface(shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.secondaryContainer){
            Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                Text(tr(state.label),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                if(next!=null){
                    val centre=next.centre
                    val day=centre.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT,Locale.forLanguageTag(uiLanguage()))
                    Text(tr(if(next.work)"Commute to work" else "Commute home")+" · "+day+" "+
                        centre.minusMinutes(60).format(timeFormat)+" – "+centre.plusMinutes(60).format(timeFormat))
                }
                if(here!=null && freshLocation() && gpsAccuracy.isFinite()){
                    val area=if(origin!=null && trip!=null)"  ·  "+tr(if(trip.work)"Home" else "Work")+
                        " "+number(distance(here,origin),2)+" km" else ""
                    Text("GPS ±"+gpsAccuracy.roundToInt()+" m"+area,style=MaterialTheme.typography.bodyMedium)
                }
                if(trip!=null && (state==Departure.USED || state==Departure.LATER || quietSlot==trip.slot && state.preview)){
                    TextButton(onClick={
                        settings.edit{remove("usedSlot");remove("laterSlot");remove("laterUntil")}
                        quietSlot=null
                        preferenceRevision++
                        closePanels()
                    }){Text(tr("Retry commute"))}
                }
            }
        }
    }

    @Composable private fun TypicalDepartures(schedule:Schedule){
        var times by remember { mutableStateOf<Map<Boolean,Int>>(emptyMap()) }
        LaunchedEffect(schedule,home,work,preferenceRevision){
            val keys=listOf(true to work,false to home).mapNotNull{(toWork,place)->
                place?.let(::savedKey)?.takeIf(::learningEnabled)?.let{toWork to it}
            }
            times=if(keys.isEmpty() || !option("commuteUsual"))emptyMap() else
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){
                    val entries=runCatching{tripStore.read()}.getOrDefault(emptyList())
                    keys.mapNotNull{(toWork,key)->
                        val dates=entries.filter{it.arrived && it.savedKey==key}.mapNotNull{it.started}.map{
                            java.time.LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(it),java.time.ZoneId.systemDefault())
                        }
                        typicalDeparture(schedule,toWork,dates)?.let{toWork to it}
                    }.toMap()
                }
        }
        if(times.isNotEmpty()){
            Text(tr("Usual departure")+" · "+times.entries.joinToString("  /  "){(toWork,t)->
                tr(if(toWork)"Work" else "Home")+" %02d:%02d".format(Locale.ROOT,t/60,t%60)
            },style=MaterialTheme.typography.bodySmall)
        }
    }

    private val park=ParkDetector()
    private data class Parking(val point:GeoPoint,val at:Long,val note:String="",val approximate:Boolean=false)
    private var parked by mutableStateOf<Parking?>(null)
    private var provisional=false
    private var parkingSuppressed=false
    private var lastStopped:Pair<Long,GeoPoint>?=null
    private fun readParking():Parking?=runCatching{
        val json=JSONObject(settings.getString("lastParking",null)?:return null)
        Parking(GeoPoint(json.getDouble("lat"),json.getDouble("lon")),json.getLong("at"),json.optString("note"),
            json.optBoolean("approx")).takeIf{it.point.valid}
    }.getOrNull()
    private fun storeParking(pin:Parking?){
        parked=pin
        settings.edit{
            if(pin==null)remove("lastParking") else putString("lastParking",JSONObject()
                .put("lat",pin.point.lat).put("lon",pin.point.lon).put("at",pin.at)
                .put("note",pin.note).put("approx",pin.approximate).toString())
        }
        refreshMarkers()
    }
    private val localWorker=Executors.newSingleThreadExecutor()
    private var parkingArea:GeoPoint?=null
    private var parkingList by mutableStateOf<List<Place>>(emptyList())
    private var parkingToken=0
    private var parkedHere by mutableStateOf(false)
    private var parkingAttempt=0L
    private fun resetParkingSearch(){
        parkingToken++
        parkingArea=null
        parkingList=emptyList()
        parkedHere=false
        map.parking(emptyList())
    }

    private fun usualEntry(place:Place):Place? {
        if(!option("learnParking",false))return null
        val key=savedKey(place)?.takeIf(::learningEnabled)?:return null
        return runCatching{
            val item=JSONObject(settings.getString("entry:$key",null)?:return null)
            val p=GeoPoint(item.getDouble("lat"),item.getDouble("lon"))
            if(item.getInt("count")>=2 && p.valid && distance(place.point!!,p)<=.85)
                Place(tr("Usual parking entrance"),p,kind="Entrance") else null
        }.getOrNull()
    }

    private fun confirmParking(){
        val fix=lastGuidanceLocation
        if(fix==null || !freshLocation() || fix.accuracy>25 || !fix.hasSpeed() || fix.speed>.75f ||
            SystemClock.elapsedRealtime()-lastValidFixAt !in 0..5000L){
            toast(tr("Stop and wait for precise GPS"));return
        }
        val p=GeoPoint(fix.latitude,fix.longitude)
        val dest=originalDestination?:return
        val key=savedKey(dest)?.takeIf(::learningEnabled)
        val entrance=parkingDestination?.takeIf{it.kind=="Entrance"}?.point
        if(option("learnParking",false) && key!=null && entrance!=null && distance(entrance,p)<.25){
            val old=runCatching{JSONObject(settings.getString("entry:$key",null)?:"{}")}.getOrNull()
            val oldPoint=old?.let{GeoPoint(it.optDouble("lat"),it.optDouble("lon"))}
            val count=if(oldPoint?.valid==true && distance(oldPoint,entrance)<.025)old.optInt("count") else 0
            val tripId=arrivalMark?.time ?:return
            if(old?.optLong("visit")!=tripId)settings.edit{putString("entry:$key",JSONObject().put("lat",entrance.lat)
                .put("lon",entrance.lon).put("count",count+1).put("visit",tripId).toString())}
        }
        storeParking(Parking(p,System.currentTimeMillis(),approximate=fix.accuracy>18))
        parkedHere=true
        parkingSuppressed=true
        provisional=false
        map.parking(emptyList())
        toast(tr("Parking saved"))
    }

    private fun scanParking(){
        if(!option("parkingPins") || viaStop!=null || queuedStops.isNotEmpty() || parkedHere)return
        val place=originalDestination?:selected?:return
        val centre=place.point?:return
        val now=SystemClock.elapsedRealtime()
        if(parkingArea==centre && (parkingList.isNotEmpty() || now-parkingAttempt<90000))return
        parkingArea=centre
        parkingAttempt=now
        val token=++parkingToken
        val entry=usualEntry(place)
        val start=gpsLocation?:centre
        val filter="(around:800,${number(centre.lat)},${number(centre.lon)})"
        val host=updates.config.osrm.trimEnd('/')
        localWorker.execute{
            val found=runCatching{
                val list=fetchOverpass("[out:json][timeout:12];(node[amenity=parking_entrance]$filter;nwr[amenity=parking]$filter;);out center;").getJSONArray("elements")
                (0 until list.length()).mapNotNull{i->
                    val e=list.getJSONObject(i)
                    val tags=e.optJSONObject("tags")?:return@mapNotNull null
                    if(tags.optString("access") in listOf("private","no","customers","permit","residents") ||
                        tags.optString("motor_vehicle") in listOf("no","private") || tags.optString("entrance")=="exit" ||
                        tags.optString("parking")=="street_side" || tags.optString("parking_entrance")=="exit")return@mapNotNull null
                    val pos=e.optJSONObject("center")?:e
                    val point=GeoPoint(pos.optDouble("lat"),pos.optDouble("lon"))
                    if(!point.valid || distance(centre,point)>.8)return@mapNotNull null
                    val entrance=tags.optString("amenity")=="parking_entrance"
                    val label=tags.optString("name").ifBlank{if(entrance)"Parking entrance" else "Parking"}
                    Place(label,point,when(tags.optString("fee")){"yes"->"Paid";"no"->"Free";else->""},
                        if(entrance)"Entrance" else "Parking")
                }
            }.getOrDefault(emptyList())
            val entries=found.filter{it.kind=="Entrance"}
            val unique=(listOfNotNull(entry?.takeIf{p->entries.any{distance(it.point!!,p.point!!)<.025}})+entries+
                found.filter{it.kind!="Entrance" && entries.none{e->distance(e.point!!,it.point!!)<.05}})
                .distinctBy{number(it.point!!.lat,4)+","+number(it.point.lon,4)}
                .sortedBy{distance(centre,it.point!!)}.take(80)
            fun post(items:List<Place>){
                handler.post{if(!isDestroyed && token==parkingToken && guidance && !parkedHere)parkingList=items}
            }
            post(unique)
            if(unique.isEmpty())return@execute
            val ranked=runCatching{
                val coords=(listOf(start)+unique.mapNotNull{it.point}).joinToString(";"){"${number(it.lon)},${number(it.lat)}"}
                val table=JSONObject(fetch("$host/table/v1/driving/$coords?sources=0&annotations=duration"))
                val durations=table.getJSONArray("durations").getJSONArray(0)
                unique.mapIndexedNotNull{i,item->
                    val duration=durations.optDouble(i+1)
                    if(!duration.isFinite())return@mapIndexedNotNull null
                    val walk=distance(centre,item.point!!)
                    val score=duration+walk*800+(if(item.kind=="Entrance")0 else 50)+(if(item.detail=="Paid")35 else 0)
                    item.copy(detail=listOf(item.detail,"${ceil(duration/60).toInt().coerceAtLeast(1)} min",
                        "${(walk*1000).roundToInt()} m").filter{it.isNotEmpty()}.joinToString(" · ")) to score
                }.sortedBy{if(it.first.name==entry?.name)-1.0 else it.second}.map{it.first}
            }.getOrNull()
            if(!ranked.isNullOrEmpty())post(ranked)
        }
    }

    @Composable private fun ParkingSuggestions(){
        if(parkingList.isEmpty() || parkedHere || parkingDestination!=null)return
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            parkingList.take(6).forEach{p->
                AssistChip(onClick={changeRoute(p,false,false)},enabled=!changeBusy && !routeBusy,
                    label={Text("P · "+p.name.take(26)+if(p.detail.isBlank())"" else " · "+p.detail,maxLines=1)})
            }
        }
    }


    private fun clearEntries(){
        val keys=settings.all.keys.filter{it.startsWith("entry:")}
        settings.edit{keys.forEach{remove(it)}}
    }
    private fun trackParking(p:GeoPoint,fix:Location){
        if(!option("rememberCar",false))return
        val speed=fix.speed.toDouble().takeIf{fix.hasSpeed()}
        val arrived=arrivalMark!=null && viaStop==null && queuedStops.isEmpty()
        val candidate=park.sample(p,lastValidFixAt,speed,fix.accuracy.toDouble(),arrived)
        if(park.departed){
            if(parked!=null)storeParking(null)
            provisional=false;parkingSuppressed=false;lastStopped=null
        }
        if(!arrived || parkingSuppressed || !park.drove)return
        if(speed!=null && speed in 0.0..0.75 && fix.accuracy<=18)lastStopped=lastValidFixAt to p
        else if(speed!=null && speed>1.2)lastStopped=null
        if(candidate!=null && (!provisional || parked?.point?.let{distance(it,candidate)>.025}==true)){
            storeParking(Parking(candidate,System.currentTimeMillis()))
            provisional=true
        }
    }
    private fun finishParking(){
        if(!option("rememberCar",false) || parkingSuppressed || arrivalMark==null || provisional)return
        if(lastGuidanceLocation?.let{it.hasSpeed() && it.speed>.75f}==true)return
        val stop=lastStopped?:return
        val age=SystemClock.elapsedRealtime()-stop.first
        if(age in 0..60000L)storeParking(Parking(stop.second,System.currentTimeMillis()-age,approximate=age>5000 || gpsAccuracy>18))
    }
    private fun carPlace(pin:Parking)=Place(tr("Last parking"),pin.point,pin.note,"Parked")
    private fun locateCar(pin:Parking){
        quietSlot=settings.schedule().current(java.time.LocalDateTime.now())?.slot
        closePanels()
        map.focus(pin.point,18)
        panel("Last parking",false)
        if(hasLocationPermission() && !freshLocation())requestLocation()
    }

    @Composable private fun SmartSettings(page:String){
        val revision=preferenceRevision
        when(page){
            "Smart guidance"->{
                SmartSwitch("smartZoom",tr("Adaptive zoom"))
                SmartSwitch("smartAngle",tr("Adaptive tilt"))
                SmartSwitch("turnHighlight",tr("Highlight turns"))
                SmartSwitch("adaptiveVoice",tr("Speed-based prompts"))
                SmartSwitch("restartVoice",tr("Remind me after a stop"))
                SmartSwitch("junctionAlert",tr("Junction warnings"))
                SmartSwitch("learnTurns",tr("Learn repeated detours on this phone"),false)
                TextButton(onClick={
                    settings.edit{remove("turnSeen");remove("turnRepeated")}
                    approaching=null;missedThisTrip.clear();toast(tr("Turn history cleared"))
                }){Text(tr("Clear turn history"))}
            }
            "Smart commute"->{
                SmartSwitch("commute",tr("Auto-start commute"),false)
                Text(tr("Within one hour of the set time, the map can start a trip after five seconds. Directions wait for precise GPS."))
                if(home?.point==null || work?.point==null)Text(tr("Set Home and Work in Saved places."))
                val schedule=remember(revision){settings.schedule()}
                CommuteStatus(schedule)
                TypicalDepartures(schedule)
                listOf("morning" to schedule.morning,"evening" to schedule.evening).forEach{(key,time)->
                    ActionRow(Icons.Default.Edit,if(key=="morning")tr("Commute to work") else tr("Commute home"),
                        "%02d:%02d".format(Locale.ROOT,time/60,time%60)){
                        android.app.TimePickerDialog(this@MainActivity,{_,hour,minute->
                            val other=if(key=="morning")schedule.evening else schedule.morning
                            if(abs(hour*60+minute-other) in 121..1319){
                                settings.edit{putInt(key,hour*60+minute)}
                                preferenceRevision++;CommuteReminder.scheduleNext(this@MainActivity)
                            }else toast(tr("Choose times over two hours apart"))
                        },time/60,time%60,true).show()
                    }
                }
                val locale=Locale.forLanguageTag(uiLanguage())
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    java.time.DayOfWeek.values().forEach{day->
                        val bit=1 shl day.ordinal
                        FilterChip(selected=schedule.days and bit!=0,onClick={
                            settings.edit{putInt("days",schedule.days xor bit)}
                            preferenceRevision++;CommuteReminder.scheduleNext(this@MainActivity)
                        },label={Text(day.getDisplayName(java.time.format.TextStyle.SHORT,locale))})
                    }
                }
                SmartSwitch("nearCommute",tr("Only near Home or Work")+" · 1.5 km",false)
                SmartSwitch("commuteUsual",tr("Prefer usual routes"))
                ToggleRow(tr("System reminders"),option("notifyTrip",false)){
                    if(it && android.os.Build.VERSION.SDK_INT>=33 &&
                       checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
                        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),73)
                    }else setOption("notifyTrip",it)
                }
                val today=java.time.LocalDate.now().toString()
                ToggleRow(tr("Skip today"),settings.getString("skipDay",null)==today){
                    settings.edit{putString("skipDay",if(it)today else null)}
                    preferenceRevision++;CommuteReminder.clear(this@MainActivity)
                }
            }
            "Last parking"->{
                SmartSwitch("parkingPins",tr("Show nearby parking on arrival"))
                SmartSwitch("learnParking",tr("Learn confirmed parking entrances"),false)
                TextButton(onClick={clearEntries();toast(tr("Parking history cleared"))}){Text(tr("Clear parking entrances"))}
                SmartSwitch("rememberCar",tr("Remember parking after arrival"),false)
                val pin=parked
                if(pin==null)Text(tr("No saved parking location"))
                else{
                    Text(java.text.DateFormat.getDateTimeInstance().format(Date(pin.at)))
                    if(pin.approximate)Text(tr("Approximate position"))
                    gpsLocation?.takeIf{freshLocation()}?.let{p->
                        Text((distance(p,pin.point)*1000).roundToInt().toString()+" m  ·  "+heading(p,pin.point).roundToInt()+"°")
                    }
                    if(currentMode=="Map"){
                        Row{
                            TextButton(onClick={closePanels();map.focus(pin.point,18)}){Text(tr("Show on map"))}
                            TextButton(onClick={closePanels();beginPin(carPlace(pin),"Map")}){Text(tr("Adjust pin"))}
                        }
                    }
                    var note by remember(pin){mutableStateOf(pin.note)}
                    OutlinedTextField(note,{note=it.take(120)},label={Text(tr("Level, zone or bay"))},singleLine=true,modifier=Modifier.fillMaxWidth())
                    Row{
                        TextButton(enabled=note!=pin.note,onClick={storeParking(pin.copy(note=note.trim()))}){Text(tr("Save"))}
                        TextButton(onClick={storeParking(null);parkingSuppressed=true;provisional=false;lastStopped=null}){Text(tr("Remove"))}
                    }
                }
                returningToCar?.let{place->Button(onClick={returningToCar=null;selectDestination(place,true)}){Text(tr("Continue")+" · "+place.name,maxLines=1)}}
            }
        }
    }
    @Composable private fun SmartSwitch(key:String,label:String,default:Boolean=true){
        val enabled=remember(preferenceRevision){option(key,default)}
        ToggleRow(label,enabled){
            setOption(key,it)
            if(key=="houseNumbers"){
                labelEpoch++;labelCentre=null;labelAt=0
                if(!it)map.numbers(emptyList()) else updateDoorLabels(map.center,map.zoom)
            }
            if(key=="learnParking" && !it)clearEntries()
            if(key=="parkingPins" && !it)resetParkingSearch()
            if(key=="rememberCar" && !it){
                park.reset();lastStopped=null;provisional=false;storeParking(null)
            }
        }
    }

    private fun cancelCountdown(){
        if(commuting!=null && currentMode=="Navigation")resumePreview=true
        commutePending=false;commuting=null;countdownAllowed=false;countdown=null
    }

    private enum class NavAlert(val title:String,val detail:String,val tint:Long){
        NONE("","",0xFF13464B), GPS_WEAK("GPS","Waiting for precise GPS",0xFF85550D),
        DEPARTURE("Ready to depart","Confirming road position",0xFF13464B),
        GPS_LOST("GPS","Location unavailable",0xFF8C3036), CHECK_ROAD("Road","Confirming road position",0xFF85550D),
        OFF_ROUTE("Off route","Finding the planned road",0xFF934318),
        REROUTING("Routing","Finding a route",0xFF245080), NETWORK("Network","Route service unavailable · retry",0xFF8C3036),
        PAUSED("Paused","Guidance paused",0xFF52616E)
    }
    private var navAlert by mutableStateOf(NavAlert.NONE)
    private var toolsRevealed by mutableStateOf(true)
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
    private var speechReady by mutableStateOf(false)

    private var spokenManeuver = -1.0
    private var spokenStage = 0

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
    private val searchCache = object:LinkedHashMap<String,List<Place>>(32,.75f,true) {
        override fun removeEldestEntry(eldest:MutableMap.MutableEntry<String,List<Place>>?)=size>40
    }
    private var sourceView by mutableStateOf<WebView?>(null)

    private var guidance by mutableStateOf(false)
    private var guidanceReady by mutableStateOf(false)
    private var fixContinuity=FixContinuity()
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
    private data class Maneuver(val atKm:Double,val instruction:String,val symbol:String,val road:String,val point:GeoPoint?,val junction:JunctionContext?=null,val exit:Int=0,val exitPoint:GeoPoint?=null,val type:String="",val ref:String="",val sign:String="",val roadExit:String="",val lanes:List<LaneHint> = emptyList())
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
            if(SystemClock.elapsedRealtime()-lastValidFixAt>5000L)fuelHint=null
            if(SystemClock.elapsedRealtime()-lastValidFixAt>15_000L){
                trace.gap();resetArrival();clearJunctionHint();map.setManeuvers(emptyList())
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
    private data class Place(val name: String, val point: GeoPoint? = null, val detail: String = "", val kind:String="", val house:String="", val postcode:String="", val osmId:String="",val source:String="")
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
        val uri=runCatching{java.net.URI(url)}.getOrNull()?:return false
        return uri.scheme=="https" && !uri.host.isNullOrBlank() && uri.userInfo==null && uri.port in setOf(-1,443) &&
            uri.host.equals(url.toUri().host,true)
    }
    private fun showSource(url:String){
        if(!allowedSource(url)){toast("Source link unavailable.");return}
        closeSource();hideKeyboard();sheetExpanded=true
        sourceUrl=url;sourceStatus="Loading official source…"
        val web=runCatching{WebView(this)}.getOrElse{external(url);return}
        web.settings.javaScriptEnabled=true
        web.settings.javaScriptCanOpenWindowsAutomatically=false
        web.settings.setSupportMultipleWindows(false)
        web.settings.safeBrowsingEnabled=true
        web.settings.domStorageEnabled=true
        web.settings.allowFileAccess=false
        web.settings.allowContentAccess=false
        web.settings.mixedContentMode=android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
        web.webChromeClient=WebChromeClient()
        web.webViewClient=object:WebViewClient(){
            override fun shouldOverrideUrlLoading(v:WebView,request:WebResourceRequest):Boolean{
                if(!request.isForMainFrame)return request.url.scheme!="https"
                val target=request.url.toString()
                if(request.url.scheme=="tel"){if(request.hasGesture())dial(request.url.schemeSpecificPart);return true}
                if(request.url.scheme=="mailto" && request.hasGesture()){
                    runCatching{startActivity(Intent(Intent.ACTION_SENDTO,request.url))};return true
                }
                if(!allowedSource(target)){sourceStatus="Linked source unavailable in the app.";return true}
                return false
            }
            override fun onPageStarted(v:WebView,url:String,icon:android.graphics.Bitmap?){
                if(v===sourceView && allowedSource(url)){sourceUrl=url;sourceStatus=tr("Loading")}
            }
            override fun onPageFinished(v:WebView,url:String){
                if(v===sourceView && allowedSource(url)){sourceUrl=url;if(sourceStatus==tr("Loading"))sourceStatus=""}
            }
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
        try{startActivity(Intent(Intent.ACTION_DIAL,"tel:$number".toUri()))}catch(_:Exception){toast("Dialler unavailable.")}
    }
    private var language by mutableStateOf("system")
    private var voiceLanguage by mutableStateOf("system")
    private var phoneLanguage by mutableStateOf("en")
    private fun uiLanguage()=if(language=="system")phoneLanguage else language
    private fun tr(value:String):String{
        val code=uiLanguage()
        return pack.labels[value]?.getOrNull(Language.names.keys.indexOf(code))?:Language.text(code,value)
    }
    private fun toast(value:String)=Toast.makeText(this,tr(value),Toast.LENGTH_SHORT).show()
    private fun number(value:Double,places:Int=5)=String.format(Locale.US,"%.${places}f",value)

    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        exportId=savedInstanceState?.getString("exportId")
        enableEdgeToEdge()
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        try{HttpResponseCache.install(File(cacheDir,"http"),32L*1024*1024)}catch(_:Exception){}
        map=NavigationMap(this)
        map.onParkingClick={pin->
            if(guidance && arrivalMark!=null && quickPanel==null && review.isEmpty() && !changeOpen &&
                proposedPlace==null && !liveSummary && !parkedHere)
                parkingList.firstOrNull{it.point==pin}?.let{changeRoute(it,false,false)}
        }
        map.onAlternativeClick={index->
            if(currentMode=="RoutePreview" && !routeStepsOpen)chooseAlternative(index)
        }
        map.onArrivalClick={if(quickPanel==null && proposedPlace==null && review.isEmpty())arrivalDetails=arrivalSummary?.arrival ?: arrivalMark}
        map.onEmptyClick={
            if(pickingPoint)Unit
            else if(arrivalDetails!=null)arrivalDetails=null
            else if(cameraSelected!=null)cameraSelected=null
            else if(quickPanel!=null || changeOpen || proposedPlace!=null || review.isNotEmpty())closePanels()
            else if(routeStepsOpen)routeStepsOpen=false
            else if(guidance && hideTools)toolsRevealed=!toolsRevealed
        }
        audio=GuidanceAudio(this){speech?.stop();cues.stop()};cues=NavigationCues(this,audio);calls=CallMonitor(this){if(calls.active){stopVoice()}else{spokenManeuver=-1.0;spokenStage=0}}
        updates=ComponentUpdates(getPreferences(MODE_PRIVATE))
        callStatusEnabled=getPreferences(MODE_PRIVATE).getBoolean("callStatus",true)
        audioMode=getPreferences(MODE_PRIVATE).getString("audioMode","Reduce media volume")?:"Reduce media volume"
        applyComponents()
        map.onPersonalMarker={id->if(currentMode=="Map" && arrivalSummary==null && !historyOpen){
            val place=markerLookup[id]
            if(place?.kind=="Parked")parked?.let(::locateCar) else markerSelected=place
        }}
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

        map.onPointSelected={point->if(pickingPoint){pickingPoint=false;proposedPlace=Place("Selected map point",point)}else if(currentMode=="Map" && arrivalSummary==null && !historyOpen)beginPin(Place("Selected map point",point),"Map")}
        map.onViewportIdle=::updateDoorLabels
        map.onInteraction={cancelCountdown();if(guidance){leaveFollow()}}
        language=getPreferences(MODE_PRIVATE).getString("language","system")?:"system"
        voiceLanguage=getPreferences(MODE_PRIVATE).getString("voiceLanguage","system")?:"system"
        phoneLanguage=Language.resolve(resources.configuration.locales)
        with(getPreferences(MODE_PRIVATE)){
            voiceMode=GuidanceMode.restore(getString("guidanceMode",null),getBoolean("voiceEnabled",true),audioMode)
            if(audioMode=="Mute guidance")audioMode="Reduce media volume"
            previousMode=GuidanceMode.restore(getString("lastMode",null),true,audioMode)
            effects=getBoolean("effects",true)
            cueVolume=getFloat("cueVolume",.58f)
            Cue.entries.forEach{cueSettings[it]=getBoolean("cue."+it.name,it.enabled)}
            showFuel=getBoolean("showFuel",true)
            leftHand=getBoolean("leftHand",false)
            minimal=getBoolean("minimal",false)
            hideTools=getBoolean("hideTools",false)
            showArrivalButton=getBoolean("showArrivalButton",true)
            brandFilter=getString("brandFilter","").orEmpty()
        }
        themeMode=getPreferences(MODE_PRIVATE).getString("themeMode","Auto")?:"Auto";updateTheme()
        autoStart=getPreferences(MODE_PRIVATE).getBoolean("autoStart",true)
        avoidTolls=getPreferences(MODE_PRIVATE).getBoolean("avoidTolls",false);avoidHighways=getPreferences(MODE_PRIVATE).getBoolean("avoidHighways",false)
        voiceVolume=getPreferences(MODE_PRIVATE).getFloat("voiceVolume",1f)
        parked=readParking()
        if(option("notifyTrip",false))CommuteReminder.scheduleNext(this)
        home=readPlaces("Home").firstOrNull();work=readPlaces("Work").firstOrNull()
        favorites=readPlaces("favorites");recent=readPlaces("recent")
        val trip=readPlaces("trip");savedTrip=trip.firstOrNull();savedStop=trip.getOrNull(1);savedQueuedStops=trip.drop(2);refreshMarkers()
        @Suppress("DEPRECATION")
        val retained=lastCustomNonConfigurationInstance as? RetainedTrip
        restoreTrip(retained,savedInstanceState)
        if(restoreGuidancePending && retained==null)recoverTrace(true)
        setContent{
            LaluanTheme(nightMode) {
                Screen()
            }
        }
        if(hasLocationPermission() && !restoreGuidancePending && !restorePreviewPending)handler.post{requestLocation()}
        launchShared=intent?.action==Intent.ACTION_VIEW || intent?.action==Intent.ACTION_SEND
        handler.post{handleLaunchIntent(intent)}
    }

    private fun goToTab(mode:String){
        sheetExpanded=false
        if(currentMode=="Navigation" || currentMode=="Map" && selected!=null)discardTrip()
        showMode(mode)
    }
    private fun showMode(mode:String){
        if(mode!="Navigation")searchMap=false
        if(mode!="SharedRoute" && sharedRoute!=null){
            sharedRoute=null
            map.showSharedStart(null)
        }
        if(mode!="Map"){
            historyOpen=false
            showSummary(null)
        }
        if(mode=="Navigation" && currentMode!="Navigation" && currentMode!="RoutePreview" && currentMode!="AdjustPin")plannerReturnMode=if(currentMode=="R&R")"R&R" else "Map"
        if(mode!="Navigation")pendingRoute=null
        if(guidance && mode!="Guidance")stopGuidance()
        currentMode=mode
        software.patchIdle=false
        software.trip(mode=="Guidance")
        currentTab=if(mode in tabs)mode else "Map"
        map.driving=mode=="Guidance"
        refreshAlternatives()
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

    private fun leaveFollow(){
        if(guidanceFollow && !passedDestination)map.remainingRoute=tracker?.remainingPath(trackedKm)
        guidanceFollow=false
        overviewButton.text="Follow"
        map.renderRoute()
    }

    private fun toggleOverview(){
        if(guidanceFollow){leaveFollow();fitRoute()}
        else{guidanceFollow=true;overviewButton.text="Overview";lastGuidanceLocation?.let{followCamera(it,true)}}
    }
    private fun selectMode(mode:GuidanceMode){
        stopVoice()
        voiceMode=mode
        if(mode!=GuidanceMode.SILENT)previousMode=mode
        getPreferences(MODE_PRIVATE).edit{
            putString("guidanceMode",mode.name)
            putString("lastMode",previousMode.name)
            putString("audioMode",audioMode)
        }
        if(voiceEnabled && !speechReady)initVoice()
    }
    private fun toggleVoice()=selectMode(voiceMode.toggle(previousMode))
    private fun cue(event:Cue,preview:Boolean=false){
        if(!::cues.isInitialized || voiceMode==GuidanceMode.SILENT || calls.audioBusy() ||
           (!foregroundVisible && !TripForegroundService.running) || (!preview && !effects) ||
           (!preview && cueSettings[event]!=true))return
        cues.play(event,cueVolume,audioMode,preview)
    }

    private fun editSearch(value:String){
        if(value==searchDraft)return
        clearRoute();searchGeneration++;searchBusy=false;searchStatus="";searchResults=emptyList();searchQuery="";searchDraft=value
    }
    private var searchMap by mutableStateOf(false)
    private var resultIndex by mutableStateOf(-1)
    private val resultScroll=androidx.compose.foundation.lazy.LazyListState()
    private var facilityScroll by mutableStateOf(androidx.compose.foundation.lazy.LazyListState())
    private val plannerScroll=androidx.compose.foundation.lazy.LazyListState()

    private var resumeAfterResult=false
    private fun focusResult(index:Int,place:Place){
        resultIndex=index
        sheetExpanded=false
        if(guidance && guidanceFollow){
            resumeAfterResult=true
            leaveFollow()
        }
        place.point?.let{map.fit(listOf(it))}
    }

    @Composable
    private fun BoxScope.SearchMapPanel(results:List<Place>){
        BoxWithConstraints(Modifier.fillMaxSize()){
            val wide=maxWidth>=520.dp && maxWidth>maxHeight
            Surface(Modifier.align(if(wide)Alignment.CenterStart else Alignment.BottomCenter)
                .fillMaxWidth(if(wide).56f else 1f).fillMaxHeight(if(wide)1f else .46f),
                shape=MaterialTheme.shapes.extraLarge,shadowElevation=6.dp){
                Column(Modifier.padding(10.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Text(searchDraft,Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
                        TextButton(onClick={searchMap=false}){Text(tr("List"))}
                    }
                    LazyColumn(state=resultScroll){
                        items(results.size){index->
                            val place=results[index]
                            ListItem(headlineContent={Text("${index+1}. ${place.name}")},
                                supportingContent={Text(place.detail,maxLines=2)},
                                colors=ListItemDefaults.colors(containerColor=if(index==resultIndex)MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface),
                                modifier=Modifier.clickable{focusResult(index,place)},
                                trailingContent={TextButton(onClick={searchMap=false;beginPin(place)}){Text(tr("Route"))}})
                        }
                    }
                }
            }
        }
    }

    private fun searchMatches():List<Pair<Place,Int>>{
        val query=searchDraft.trim()
        addressRevision
        val custom=listOfNotNull(manualAddress(query),directPlace(query))
        val local=(listOfNotNull(home,work)+favorites+recent+places).filter{query.isBlank()||score(query,it)!=null}
        val remote=if(query==searchQuery)searchResults else emptyList()
        val centre=gpsLocation?.takeIf{availablePlanningLocation()}
        val address=PlaceSearch.address(query)
        val localFirst=address==null && PlaceSearch.postcode(query)==null && !query.contains(',') && centre!=null
        return (custom+local+remote).distinctBy(::placeKey)
            .mapNotNull{p->(if(p in custom||p.kind in listOf("Plus Code","Shared location")||query.isBlank())0 else score(query,p))?.let{p to it}}
            .sortedWith(compareBy<Pair<Place,Int>>{when{it.first.kind=="User confirmed"->-2;it.first.kind=="Mapped entrance"->-1;it.first.kind=="Estimated address"->2;localFirst && it.second<=1->0;else->it.second}}
                .thenBy{if(centre!=null)it.first.point?.let{p->distance(centre,p)}?:Double.MAX_VALUE else 0.0}
                .thenBy{it.second})
    }

    @Composable
    @OptIn(ExperimentalLayoutApi::class)
    private fun Screen(){
        LiveEffects()
        val canPatch=updateAllowed() && screenResumed && foregroundVisible
        SideEffect{software.patchIdle=canPatch && screenResumed && updateAllowed()}
        LaunchedEffect(canPatch,patches.pending,software.busy,patches.auto,patches.wifi){
            if(canPatch && !software.busy && patches.pending!=null)software.idle()
        }
        var lost by remember{mutableStateOf(false)}
        val weak=navAlert==NavAlert.GPS_LOST || navAlert==NavAlert.GPS_WEAK
        LaunchedEffect(guidance,weak){
            if(!guidance)lost=false
            else if(weak){
                delay(10000)
                if(!lost){lost=true;cue(Cue.LOST)}
            }else if(lost){lost=false;cue(Cue.FOUND)}
        }
        LaunchedEffect(fuelHint?.access){
            if(fuelHint!=null && guidance)cue(Cue.FUEL)
        }
        val mode=currentMode
        val nearby=quickPanel=="Nearby"
        val pins=guidance && arrivalMark!=null && !parkedHere && parkingDestination==null &&
            quickPanel==null && !liveSummary && review.isEmpty() && !routeStepsOpen && !changeOpen &&
            proposedPlace==null && option("parkingPins")
        LaunchedEffect(pins,parkingList){
            map.parking(if(pins)parkingList.mapNotNull{it.point} else emptyList())
        }
        LaunchedEffect(review.isNotEmpty(),nearby){
            if(review.isNotEmpty() && nearby)map.setResults(emptyList(),-1)
            else if(nearby)map.setResults(fuelChoices.mapNotNull{it.place.point},resultIndex)
        }
        val results=when{
            nearby->fuelChoices.map{it.place}
            searchMap && mode=="Navigation"->searchMatches().map{it.first}.filter{it.point!=null}
            else->emptyList()
        }
        LaunchedEffect(mode,viaStop,queuedStops,nearby){
            val showStops=mode in setOf("Guidance","RoutePreview") && !nearby
            map.setPlannedStops(if(showStops)(listOfNotNull(viaStop)+queuedStops).mapNotNull{it.point} else emptyList())
        }
        LaunchedEffect(nearby){
            if(!nearby && review.isEmpty() && resumeAfterResult){
                resumeAfterResult=false
                if(guidance && !guidanceFollow)toggleOverview()
            }
        }
        LaunchedEffect(results,nearby,searchMap){
            resultIndex=-1
            map.setResults(results.mapNotNull{it.point},-1)
            map.onResultClick={index->if(proposedPlace==null && review.isEmpty())results.getOrNull(index)?.let{focusResult(index,it)}}
            if(results.isNotEmpty() && !guidance){
                val points=results.take(5).mapNotNull{it.point}
                map.fit(points+listOfNotNull(gpsLocation?.takeIf{availablePlanningLocation()}))
            }
        }
        LaunchedEffect(resultIndex,results){
            map.setResults(results.mapNotNull{it.point},resultIndex)
            if(resultIndex in results.indices)(if(nearby)facilityScroll else resultScroll).scrollToItem(resultIndex)
        }
        LaunchedEffect(Unit){
            while(true){
                if(foregroundVisible){
                    checkComponents()
                    if(themeMode=="Auto"){
                        val hour=java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
                        if(nightMode!=(hour<7 || hour>=19))updateTheme()
                    }
                }
                delay(30_000)
            }
        }
        LaunchedEffect(mode,searchDraft,selected){
            val term=searchDraft.trim()
            if(mode=="Navigation" && selected==null && term.length>=3 && term!=searchQuery){
                delay(850)
                if(currentMode=="Navigation" && searchDraft.trim()==term && selected==null)searchPlaces(term)
            }
        }
        CommuteEffect()
        LaunchedEffect(mode,autoStart,countdownAllowed,routeStepsOpen,quickPanel,screenResumed,commuting){
            fun valid()=screenResumed && hasWindowFocus() && countdownAllowed && freshLocation() && gpsAccuracy<=40 && commuting==null
            if(mode=="RoutePreview" && commuting==null && autoStart && valid() && !routeStepsOpen && quickPanel==null && !manualOrigin && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED && freshLocation() && gpsAccuracy<=40){
                for(i in 5 downTo 1){
                    if(!valid() || routeStepsOpen || quickPanel!=null){countdown=null;break}
                    countdown=i;delay(1000)
                }
                if(countdown==1 && valid() && currentMode=="RoutePreview" && !routeStepsOpen && quickPanel==null)startGuidance()
                countdown=null
            }
        }
        BackHandler(enabled=historyOpen || arrivalSummary!=null || sourceView!=null || mode!="Map" || selected!=null || quickPanel!=null || routeStepsOpen || markerSelected!=null ){handleBack()}
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
            // Keep the last system-defined navigation area even during a transient bar hide.
            // The union takes the maximum per edge. Child sheets handle the keyboard separately.
            val safeControls=WindowInsets.systemBars.union(WindowInsets.displayCutout)
                .union(WindowInsets.navigationBarsIgnoringVisibility)
            Column(Modifier.fillMaxSize().windowInsetsPadding(safeControls)){
                Box(Modifier.fillMaxWidth().weight(1f)){
                    AndroidView(factory={map},modifier=Modifier.fillMaxSize(),update={view->view.visibility=if(mode=="Navigation" && !searchMap)View.INVISIBLE else View.VISIBLE})
                    // The vector map is persistent across screens, including route preview and guidance.
                    if(mode!="Navigation" && map.status.isNotBlank())Surface(
                        modifier=Modifier.align(Alignment.Center).padding(16.dp),
                        color=MaterialTheme.colorScheme.surface,shape=RoundedCornerShape(24.dp),tonalElevation=3.dp
                    ){
                        Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){
                            Text(map.status,style=MaterialTheme.typography.bodySmall)
                            if(map.status.contains("unavailable",true))TextButton(onClick={map.retry()}){Text(tr("Retry"))}
                        }
                    }
                    val homeVisible = mode=="Map" && arrivalSummary==null && !historyOpen
                    // Measure the credit in the same layout pass as the controls below it.
                    if(mode=="Guidance")DrivingOverlay()
                    else if(mode=="Navigation" && !searchMap)Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.surface){Planner()}
                    else Column(Modifier.fillMaxSize()){
                        if(!historyOpen){
                            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp)){
                                val onRight=maxWidth>=496.dp && (searchMap || quickPanel=="Nearby" || mode=="SharedRoute")
                                Surface(Modifier.align(if(onRight)Alignment.TopEnd else Alignment.TopStart)
                                    .widthIn(max=if(onRight)maxWidth*.41f else maxWidth)
                                    .clickable{cancelCountdown();panel("Map attribution",false)},
                                    color=MaterialTheme.colorScheme.surface.copy(alpha=.94f),
                                    contentColor=MaterialTheme.colorScheme.onSurfaceVariant,
                                    shape=RoundedCornerShape(8.dp),shadowElevation=1.dp){
                                    Row(Modifier.padding(horizontal=7.dp,vertical=3.dp),verticalAlignment=Alignment.CenterVertically){
                                        Text("© OpenStreetMap · OpenFreeMap · © OpenMapTiles",
                                            Modifier.weight(1f,fill=false),fontSize=11.sp,lineHeight=15.sp)
                                        Icon(Icons.Default.Info,tr("Map attribution"),Modifier.padding(start=4.dp).size(14.dp))
                                    }
                                }
                            }
                        }
                        if(homeVisible && quickPanel==null && androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp>=420)LiveStrip()
                        Box(Modifier.fillMaxWidth().weight(1f)){
                            if(homeVisible && quickPanel==null)HomeOverlay()
                            when(mode){
                                "RoutePreview"->PreviewOverlay()
                                "Map"->Unit
                                "SharedRoute"->SharedRoutePreview()
                                "AdjustPin"->PinOverlay()
                                "Navigation"->SearchMapPanel(results)
                                else->{Header(Modifier.align(Alignment.TopCenter).padding(horizontal=12.dp));AuxiliaryOverlay(mode)}
                            }
                        }
                    }
                    if(mode=="AdjustPin" && !pinNearbyOpen)Icon(Icons.Default.LocationOn,"Map centre pin",Modifier.align(Alignment.Center).offset(y=(-24).dp).size(48.dp),tint=ComposeColor(0xFF1565C0))
                    if(!changeOpen && !pickingPoint && proposedPlace==null && cameraSelected==null && review.isEmpty())quickPanel?.let{AuxiliaryOverlay(it,true)}
                    if(routeStepsOpen)RouteDetails()
                    if(mode=="Map"){
                        if(historyOpen && arrivalSummary==null) HistoryOverlay()
                        arrivalSummary?.let{ArrivalOverlay(it)}
                    }
                    if(recovering)AlertDialog(onDismissRequest={returnFromRecovery()},
                        title={Text(tr("Restoring trip"))},text={LinearProgressIndicator(Modifier.fillMaxWidth())},
                        confirmButton={TextButton(onClick={returnFromRecovery()}){Text(tr("Back to map"))}})
                    if(recoveryFailed)AlertDialog(onDismissRequest={recoveryFailed=false},
                        title={Text(tr("Could not restore trip"))},
                        text={Text(tr("Your saved trip has not been cleared."))},
                        confirmButton={TextButton(onClick={recoveryFailed=false;resumeTrip()}){Text(tr("Retry"))}},
                        dismissButton={TextButton(onClick={recoveryFailed=false}){Text(tr("Back to map"))}})
                    if(changeBusy && proposedPlace==null)Surface(Modifier.align(Alignment.Center).padding(12.dp),shape=MaterialTheme.shapes.large,shadowElevation=5.dp){
                        Row(Modifier.padding(10.dp),verticalAlignment=Alignment.CenterVertically){
                            CircularProgressIndicator(Modifier.size(22.dp))
                            Text(tr("Updating route"),Modifier.weight(1f).padding(horizontal=12.dp))
                            TextButton(onClick={closeChange()}){Text(tr("Cancel"))}
                        }
                    }
                    if(changeOpen)ChangePanel()
                    if(review.isNotEmpty())ReviewSheet() else proposedPlace?.let{ChangeDialog(it)}
                    if(pickingPoint)TextButton(onClick={changeBack()},modifier=Modifier.align(Alignment.Center).background(MaterialTheme.colorScheme.surface)){Text(tr("Long press the map · Cancel"))}
                    if(liveSummary && guidance) {
                        remember{trace.summary(selected?.name.orEmpty(),(SystemClock.elapsedRealtime()-tripStartedAt).coerceAtLeast(0)/1000,true)}?.let{
                            ArrivalOverlay(it,true)
                        }
                    }
                    arrivalDetails?.let { mark ->
                        LaluanSheet(mark.name,::tr,{arrivalDetails=null},compact=true){
                            Page{
                                Text(tr("Arrived")+" · "+mark.displayTime+" · "+number(mark.km,1)+" km")
                                if(guidance && arrivalSummary==null)ActionGroup{
                                    ActionRow(Icons.Default.Refresh,tr("Undo arrival")){arrivalDetails=null;undoArrival()}
                                    ActionRow(Icons.Default.Place,tr("Route back")){
                                        arrivalDetails=null
                                        originalDestination?.let{changeRoute(it,false,false,preview=true)}
                                    }
                                }
                            }
                        }
                    }
                    cameraSelected?.let{highway->
                        LaluanSheet(highway.code+" · "+highway.name,::tr,
                            {cameraSelected=null;closePanels()},{cameraSelected=null}){
                            Page{
                                Text("Live camera availability depends on the highway operator.")
                                ActionGroup{
                                    ActionRow(Icons.Default.PlayArrow,"Open LLM"){
                                        cameraSelected=null;open("https://www.llm.gov.my/awam/cctv1")
                                    }
                                }
                            }
                        }
                    }
                    if(confirmArrival) AlertDialog(
                        onDismissRequest={confirmArrival=false},
                        title={Text(tr("Have you arrived?"))},
                        text={Text("GPS cannot confirm your arrival. Choose how to end this trip.")},
                        confirmButton={TextButton(onClick={markArrival();completeTrip(arrived=true)}){Text(tr("I’ve arrived"))}},
                        dismissButton={TextButton(onClick={completeTrip(arrived=false)}){Text(tr("End early"))}}
                    )
                    sourceView?.let{web->SourceOverlay(web)}
                }
            }
        }
        if(shareBusy)AlertDialog(onDismissRequest={shareGeneration++;shareBusy=false},title={Text("Opening shared location")},text={Row(verticalAlignment=Alignment.CenterVertically){LoadingIndicator(Modifier.size(32.dp));Text("Reading the shared map link",Modifier.padding(start=12.dp))}},confirmButton={TextButton(onClick={shareGeneration++;shareBusy=false}){Text(tr("Cancel"))}})
        if(shareError.isNotBlank())AlertDialog(onDismissRequest={shareError=""},title={Text("Shared location")},text={Text(shareError)},confirmButton={TextButton(onClick={shareError=""}){Text(tr("Close"))}})
        sharedPending?.let{shared->
            AlertDialog(onDismissRequest={sharedPending=null},title={Text(tr("Shared destination"))},text={Text(shared.label)},
                confirmButton={TextButton(onClick={
                    sharedPending=null
                    closePanels();routeStepsOpen=false;liveSummary=false;arrivalDetails=null
                    openChange(shared.label)
                    if(shared.point!=null && !shared.approximate){changeOpen=false;proposedPlace=Place(shared.label,shared.point)}
                }){Text(tr("Change route"))}},
                dismissButton={TextButton(onClick={sharedPending=null}){Text(tr("Cancel"))}})
        }

    }

    @Composable
    private fun Header(modifier:Modifier=Modifier){
        Surface(modifier.fillMaxWidth(),shape=MaterialTheme.shapes.extraLarge,color=MaterialTheme.colorScheme.surface,shadowElevation=3.dp){
            Row(Modifier.padding(start=12.dp,end=4.dp,top=3.dp,bottom=3.dp),verticalAlignment=Alignment.CenterVertically){
                Image(painterResource(R.drawable.app_icon),contentDescription="Laluan MY",modifier=Modifier.size(32.dp))
                Column(Modifier.weight(1f).padding(start=10.dp)){
                    Text("Laluan MY",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold,maxLines=1)
                    Text(if(commutePending && departureState==Departure.WAIT)tr("Waiting for a fresh location") else locationLabel.text,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                if(currentMode=="Map")IconButton(onClick={markerSelected=null;openHistory()},modifier=Modifier.size(44.dp)){
                    Icon(painterResource(R.drawable.ic_history),tr("Trip history"),tint=MaterialTheme.colorScheme.primary)
                }
                Box(Modifier.size(48.dp),contentAlignment=Alignment.Center){
                FilledTonalIconButton(onClick={panel("Settings")},modifier=Modifier.size(44.dp),colors=IconButtonDefaults.filledTonalIconButtonColors(containerColor=MaterialTheme.colorScheme.primaryContainer,contentColor=MaterialTheme.colorScheme.primary)){Icon(painterResource(R.drawable.ic_settings),tr("Settings"))}
                    val dot=when{
                        software.badge && software.ready->ComposeColor(0xFF168352)
                        software.badge->ComposeColor(0xFFE2263F)
                        patches.pending!=null->ComposeColor(0xFF1769D3)
                        patches.unseen->ComposeColor(0xFF007766)
                        else->null
                    }
                    if(dot!=null)Box(Modifier.align(Alignment.TopEnd).padding(top=4.dp,end=4.dp)
                        .size(14.dp).background(dot,androidx.compose.foundation.shape.CircleShape)
                        .border(2.dp,MaterialTheme.colorScheme.surface,androidx.compose.foundation.shape.CircleShape),
                        contentAlignment=Alignment.Center){
                        if(!software.badge && patches.pending==null)Icon(Icons.Default.Check,tr("Patch applied"),Modifier.size(10.dp),tint=ComposeColor.White)
                    }
                }
            }
        }
    }

    private fun openNearby(type:String?=null){
        scope=if(guidance && arrivalMark==null && guidanceReady)Scope.ROUTE else Scope.HERE
        if(type!=null)facilityType=type
        panel("Nearby",false);findFacilities()
    }

    @Composable
    private fun NearbyControl(size:androidx.compose.ui.unit.Dp=48.dp){
        MapControl({openNearby()},size){
            Icon(painterResource(R.drawable.ic_nearby),tr("Nearby facilities"))
        }
    }

    @Composable
    private fun NearbyStrip(modifier:Modifier=Modifier){
        val facilities=listOf(Triple("Fuel","Fuel",R.drawable.ic_fuel),Triple("EV charging","EV",R.drawable.ic_ev),Triple("Parking","Parking",R.drawable.ic_parking),Triple("Food","Food",R.drawable.ic_food))
        Surface(modifier.fillMaxWidth(),shape=MaterialTheme.shapes.extraLarge,color=MaterialTheme.colorScheme.surface,shadowElevation=3.dp){
            Row(Modifier.padding(horizontal=5.dp,vertical=3.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceEvenly){
                IconButton(onClick={openNearby()},modifier=Modifier.size(42.dp)){Icon(painterResource(R.drawable.ic_nearby),tr("Nearby"),tint=MaterialTheme.colorScheme.primary)}
                facilities.forEach{(type,label,icon)->
                    Column(Modifier.weight(1f).padding(2.dp).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.primaryContainer).clickable{openNearby(type)}.padding(vertical=6.dp),horizontalAlignment=Alignment.CenterHorizontally){
                        Icon(painterResource(icon),type,Modifier.size(20.dp),tint=MaterialTheme.colorScheme.primary)
                        Text(tr(label),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onPrimaryContainer,maxLines=1)
                    }
                }
            }
        }
    }

    @Composable
    private fun MapControl(
        action:()->Unit,
        size:androidx.compose.ui.unit.Dp=48.dp,
        content:@Composable ()->Unit
    ){
        if(guidance){
            Surface(onClick=action,modifier=Modifier.size(size),shape=RoundedCornerShape(13.dp),shadowElevation=3.dp,
                color=MaterialTheme.colorScheme.surface,contentColor=MaterialTheme.colorScheme.primary){
                Box(contentAlignment=Alignment.Center){content()}
            }
            return
        }
        FilledTonalIconButton(onClick=action,modifier=Modifier.size(size),shapes=IconButtonDefaults.shapes(),
            colors=IconButtonDefaults.filledTonalIconButtonColors(containerColor=MaterialTheme.colorScheme.surface,contentColor=MaterialTheme.colorScheme.primary),
            content=content)
    }

    @Composable
    private fun RoundControl(label:String,icon:androidx.compose.ui.graphics.vector.ImageVector,action:()->Unit){
        MapControl(action){Icon(icon,label)}
    }

    @Composable
    private fun ZoomOutControl(){
        MapControl({map.changeZoom(-1)}){Icon(painterResource(R.drawable.ic_zoom_out),"Zoom out")}
    }

    @Composable
    private fun QuickMenuPill(){
        MapControl({toolsRevealed=true;openLive()}){Icon(Icons.Default.Menu,tr("Drive Hub"))}
    }
    @Composable
    private fun BoxScope.HomeOverlay(){
        BoxWithConstraints(Modifier.fillMaxSize()){
        val landscape=maxWidth>=520.dp && maxWidth>maxHeight
        val compact=maxHeight<360.dp
        val showNearbyStrip=(!landscape || markerSelected==null) && (!compact || (landscape && maxHeight>=280.dp && LocalDensity.current.fontScale<=1.15f))
        val fraction=if(landscape).48f else 1f
        Column(Modifier.align(if(landscape)Alignment.TopStart else Alignment.TopCenter).fillMaxWidth(fraction).padding(horizontal=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Header()
            val suggestion=offer
            if(suggestion!=null && idleMap()){
                Surface(shape=MaterialTheme.shapes.extraLarge,color=MaterialTheme.colorScheme.primaryContainer){
                    Row(Modifier.fillMaxWidth().padding(horizontal=10.dp),verticalAlignment=Alignment.CenterVertically){
                        TextButton(onClick={prepareCommute(suggestion,true)},modifier=Modifier.weight(1f)){
                            Text(tr(if(suggestion.work)"Commute to work" else "Commute home")+" · ±"+gpsAccuracy.roundToInt()+" m")
                        }
                        IconButton(onClick={dismissCommute(false)}){Icon(Icons.Default.Close,tr("Cancel"))}
                    }
                }
            }else if(showNearbyStrip)NearbyStrip()
        }
        if(!showNearbyStrip){
            Row(Modifier.align(Alignment.CenterEnd).padding(end=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(3.dp)){
                QuickMenuPill();NearbyControl(44.dp)
                MapControl({requestLocation()}){Icon(painterResource(R.drawable.ic_locate),"Current location")}
            }
        }else Column(Modifier.align(Alignment.CenterEnd).padding(end=12.dp),horizontalAlignment=Alignment.End,verticalArrangement=Arrangement.spacedBy(6.dp)){
            QuickMenuPill()
            MapControl({requestLocation()}){Icon(painterResource(R.drawable.ic_locate),"Current location")}
            MapControl({cancelCountdown();map.changeZoom(1)}){Icon(painterResource(R.drawable.ic_zoom_in),"Zoom in")}
            ZoomOutControl()
        }
        Column(Modifier.align(if(landscape)Alignment.BottomStart else Alignment.BottomCenter).padding(horizontal=12.dp,vertical=8.dp).fillMaxWidth(fraction),verticalArrangement=Arrangement.spacedBy(8.dp)){
            markerSelected?.let{place->
                ElevatedCard(Modifier.fillMaxWidth()){Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)){Text(place.name,style=MaterialTheme.typography.titleMedium);Text(place.detail,maxLines=1)}
                    TextButton(onClick={markerSelected=null;selectDestination(place,true)}){Text(tr("Route"))}
                    IconButton(onClick={markerSelected=null}){Icon(Icons.Default.Close,tr("Close"))}
                }}
            }
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                listOf("Home" to home,"Work" to work).forEach{(label,place)->if(place!=null)Surface(shape=RoundedCornerShape(28.dp),shadowElevation=3.dp,color=MaterialTheme.colorScheme.surface,modifier=Modifier.clickable{selectDestination(place,true)}){
                    Row(Modifier.padding(horizontal=16.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically){Icon(if(label=="Home")Icons.Default.Home else Icons.Default.Place,null);Spacer(Modifier.width(8.dp));Text(tr(label))}
                }}
                parked?.let{pin->AssistChip(onClick={locateCar(pin)},label={Text(tr("Find my car"))})}
                if(savedTrip!=null)AssistChip(onClick={resumeTrip()},leadingIcon={Icon(Icons.Default.PlayArrow,null)},label={Text(tr("Resume"))})
            }
            val interactions=remember{androidx.compose.foundation.interaction.MutableInteractionSource()}
            val pressed by interactions.collectIsPressedAsState()
            Surface(Modifier.fillMaxWidth().clickable(interactionSource=interactions,indication=LocalIndication.current){openSearch()},shape=RoundedCornerShape(30.dp),shadowElevation=4.dp,color=if(pressed)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,contentColor=MaterialTheme.colorScheme.onSurface){
                Row(Modifier.padding(horizontal=18.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically){Icon(painterResource(R.drawable.ic_search),null,tint=MaterialTheme.colorScheme.primary);Text(tr("Where to?"),Modifier.weight(1f).padding(start=14.dp),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Icon(painterResource(R.drawable.ic_forward),null,tint=MaterialTheme.colorScheme.primary)}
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
        ElevatedCard(Modifier.align(if(landscape)Alignment.TopStart else Alignment.TopCenter).padding(horizontal=12.dp).fillMaxWidth(fraction)){
            Row(Modifier.padding(8.dp),verticalAlignment=Alignment.CenterVertically){
                IconButton(onClick={handleBack()}){Icon(Icons.Default.ArrowBack,tr("Back"))}
                Column(Modifier.weight(1f)){Text(if(assignPlace!=null)"Confirm ${assignPlace}" else "Confirm destination",style=MaterialTheme.typography.titleMedium);Text(place.name,maxLines=2)}
            }
        }
        Column(Modifier.align(Alignment.CenterEnd).padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            RoundControl("Zoom in",Icons.Default.Add){map.changeZoom(1)}
            ZoomOutControl()
        }
        ElevatedCard(Modifier.align(if(landscape)Alignment.BottomStart else Alignment.BottomCenter).padding(10.dp).fillMaxWidth(fraction)){
            Column(Modifier.heightIn(max=cardMaxHeight).verticalScroll(rememberScrollState()).padding(12.dp)){
                Text(place.name,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
                if(place.detail.isNotBlank())Text(place.detail,style=MaterialTheme.typography.bodyMedium,maxLines=3)
                if(pinAddress!=null && option("rememberAddress",false)){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Checkbox(rememberThis,{rememberThis=it})
                        Text(tr("Remember this address")+" · "+pinAddress.orEmpty(),maxLines=2,overflow=TextOverflow.Ellipsis)
                    }
                }
                if(place.kind=="Estimated address")Text(tr("Estimated address")+" · "+tr("Adjust pin"),color=MaterialTheme.colorScheme.error)
                else if(place.kind=="Parked")Text(tr("Adjust pin"))
                else if(pinPartial)Text("Exact address not found · verify destination on map",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.labelMedium)
                else if(place.kind=="Road"||place.kind=="Area")Text("Approximate road or area location · position the pin at your destination",color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.labelMedium)
                else Text(listOf(place.kind,"Move map to adjust pin").filter{it.isNotBlank()}.joinToString(" · "),style=MaterialTheme.typography.labelMedium)
                Text("${number(map.center.lat,6)}, ${number(map.center.lon,6)}",style=MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
                    if(place.kind!="Parked" && assignPlace==null && favoriteEdit==null)IconButton(onClick={favorite(place.copy(point=map.currentPoint()))}){Icon(if(favorites.any{samePlace(it,place)})Icons.Default.Star else Icons.Default.Add,"Save favorite")}
                    if(place.kind!="Parked")TextButton(onClick={pinNearbyOpen=true;searchNearbyPins()}){Text("Nearby places")}
                    Button(onClick={confirmPin()},modifier=Modifier.weight(1f),enabled=map.status.isBlank()){Text(assignPlace?.let{"Save $it"}?:if(favoriteEdit!=null || place.kind=="Parked")tr("Save") else tr("Route"))}
                }
            }
        }
        if(pinNearbyOpen)Surface(Modifier.align(if(landscape)Alignment.CenterStart else Alignment.BottomCenter).fillMaxWidth(if(landscape).52f else 1f).fillMaxHeight(if(landscape)1f else .72f),shape=RoundedCornerShape(topStart=28.dp,topEnd=28.dp),shadowElevation=6.dp){
            Column(Modifier.fillMaxSize().padding(16.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){Text("Nearby addresses & places",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium);IconButton(onClick={pinNearbyOpen=false}){Icon(Icons.Default.Close,tr("Close"))}}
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
            IconButton(onClick={if(commuting!=null)dismissCommute(false) else endTrip()}){Icon(Icons.Default.Close,"Cancel route")}
        }
    }

    @Composable
    private fun PreviewDetails(compact:Boolean){
        var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
        LaunchedEffect(Unit){while(true){delay(30_000);now=System.currentTimeMillis()}}
        val eta=android.text.format.DateFormat.getTimeFormat(this).format(Date(now+routeDurationSeconds.toLong()*1000))
        Column(Modifier.fillMaxWidth().padding(horizontal=if(compact)8.dp else 13.dp,vertical=6.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){
                    Text("${(routeDurationSeconds/60).roundToInt().coerceAtLeast(1)} min",style=if(compact)MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
                    Text("${number(routeLengthKm,1)} km · ETA $eta",style=MaterialTheme.typography.bodyMedium)
                    viaStop?.let{Text("Via ${it.name} · $stopEstimate",style=MaterialTheme.typography.labelSmall)}
                    val toll=routeOptions.getOrNull(activeOption)?.toll?:TollState.UNKNOWN
                    Text(tr(toll.title)+" · "+tr("No live traffic"),style=MaterialTheme.typography.labelMedium,
                        fontWeight=FontWeight.Bold,color=if(toll==TollState.PAID)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                    if(option("fuelRates") && commuting==null && routeLengthKm>0){
                        val price=currentWeeks().firstOrNull()?.sen?.get(fuelSelection())
                        val per100=decimalEntry(consumption(),100)
                        if(price!=null && per100!=null){
                            val cost=fillEstimate(tripLitres(routeLengthKm.toBigDecimal(),per100),false,price,null)
                            Text(tr("Estimated fuel")+" · "+cost.cost.moneyText()+" · "+pumpSummary(),
                                Modifier.clickable{cancelCountdown();panel("Trip cost")}.padding(vertical=4.dp),
                                color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelMedium)
                        }
                    }
                    if(routeOriginApproximate)Text(if(commuting!=null)tr("Waiting for precise GPS") else "Estimated from approximate location. Guidance waits for precise GPS.",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.error)
                }
                FilledTonalIconButton(onClick={selected?.let{beginPin(it,"RoutePreview")}},modifier=Modifier.size(44.dp)){Icon(Icons.Default.Edit,tr("Adjust pin"))}
                FilledTonalIconButton(onClick={cancelCountdown();routeStepsOpen=true},modifier=Modifier.size(44.dp)){Icon(Icons.Default.List,tr("Route steps"))}
            }
            if(routeOptions.size>1)Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                routeOptions.forEachIndexed{index,option->FilterChip(selected=index==activeOption,onClick={chooseAlternative(index)},label={
                    val role=when {
                        index==usualIndex -> tr("Usual route")+" · "
                        index==fastestIndex -> tr("Fastest")+" · "
                        else -> ""
                    }
                    val delta=routeOptions.getOrNull(fastestIndex)?.let{((option.seconds-it.seconds)/60).roundToInt()}?:0
                    Text(tr(option.toll.title)+" · "+role+"${(option.seconds/60).roundToInt().coerceAtLeast(1)} min · ${number(option.km,1)} km"+if(delta>0)" (+$delta min)" else "")
                })}
            }
        }
    }

    @Composable
    private fun PreviewActions(compact:Boolean){
        HorizontalDivider()
        commuting?.let{trip->
            if(option("tripBrief") && !compactBriefHidden){
                val summary=briefingText()
                if(summary.isNotEmpty())Row(Modifier.padding(start=12.dp),verticalAlignment=Alignment.CenterVertically){
                    Text(summary,Modifier.weight(1f),style=MaterialTheme.typography.bodySmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                    TextButton(onClick={compactBriefHidden=true}){Text(tr("Skip"))}
                }
            }
            Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.fillMaxWidth().padding(horizontal=12.dp)){
                Text(if(trip.work)tr("Commute to work") else tr("Commute home"),Modifier.weight(1f),style=MaterialTheme.typography.labelLarge,maxLines=2,overflow=TextOverflow.Ellipsis)
                val now=java.time.LocalDateTime.now()
                if(now.plusMinutes(10).isBefore(trip.centre.plusMinutes(61)))
                    TextButton(onClick={dismissCommute(true)}){Text(tr("Later · 10 min"),maxLines=1)}
                parked?.let{pin->IconButton(onClick={
                    returningToCar=selected;discardTrip();showMode("Map");locateCar(pin)
                }){Icon(painterResource(R.drawable.ic_parking),tr("Find my car"))}}
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp,vertical=6.dp),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically){
            if(commuting!=null)TextButton(onClick={dismissCommute(false)}){Text(tr("Cancel"))}
            else if(countdown!=null)TextButton(onClick={cancelCountdown()}){Text(tr("Pause"))}
            Button(onClick={startGuidance()},modifier=Modifier.weight(1f).heightIn(min=48.dp),shapes=ButtonDefaults.shapes()){
                Icon(Icons.Default.PlayArrow,null,Modifier.size(19.dp));Spacer(Modifier.width(6.dp));Text(tr("Start navigation"),maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f,fill=false),style=MaterialTheme.typography.labelLarge)
                countdown?.let{Text("  ($it)",maxLines=1,fontWeight=FontWeight.Bold)}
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
                ElevatedCard(Modifier.align(Alignment.TopStart).padding(horizontal=12.dp).width((maxWidth*.42f).coerceIn(260.dp,410.dp)).heightIn(max=availableHeight),shape=RoundedCornerShape(24.dp)){
                    Column(Modifier.fillMaxWidth()){
                        PreviewHeader(true)
                        HorizontalDivider()
                        Column(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState())){PreviewDetails(true)}
                        PreviewActions(true)
                    }
                }
            }else{
                ElevatedCard(Modifier.align(Alignment.TopCenter).padding(horizontal=12.dp).fillMaxWidth()){PreviewHeader(compact)}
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
                ZoomOutControl()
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
                Text(tr(alert.title),style=MaterialTheme.typography.labelLarge,color=ComposeColor.White)
            }
        }
    }

    @Composable
    private fun GuidanceButtons(){
        val size=48.dp
        if(hideTools && !toolsRevealed && guidanceFollow)return
        MapControl({toggleOverview()},size){
            Icon(painterResource(if(guidanceFollow)R.drawable.ic_overview else R.drawable.ic_follow),tr(if(guidanceFollow)"Route overview" else "Follow driving view"))
        }
        if(navAlert==NavAlert.NETWORK || navAlert==NavAlert.OFF_ROUTE)
            MapControl({requestGuidanceRoute()},size){Icon(Icons.Default.Refresh,tr("Retry"))}
        Surface(shape=RoundedCornerShape(13.dp),color=MaterialTheme.colorScheme.surface,shadowElevation=3.dp){
            Box(Modifier.size(size).combinedClickable(onClick={panel("Navigation audio",false)},onLongClick={toggleVoice()},
                onLongClickLabel=tr("Toggle mute")),contentAlignment=Alignment.Center){
                if(voiceMode==GuidanceMode.ALERTS && effects && cueVolume>0f && cueSettings.values.any{it})Icon(Icons.Default.Notifications,tr("Alerts only"))
                else Icon(painterResource(if(voiceEnabled && voiceVolume>0f && speechReady)R.drawable.ic_voice_on else R.drawable.ic_voice_off),tr(voiceMode.label),
                    tint=MaterialTheme.colorScheme.primary)
            }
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
                        ManeuverBadge(turn.symbol,0,if(compact)22.dp else 24.dp)
                        if(turn.exit>0)Surface(Modifier.padding(start=3.dp),shape=androidx.compose.foundation.shape.CircleShape,
                            color=ComposeColor.White,contentColor=ComposeColor(0xFF15464B)){
                            Text(turn.exit.toString(),Modifier.padding(horizontal=5.dp,vertical=1.dp),style=MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun GuidanceStack(compact:Boolean){
        Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(5.dp)){
            val mark=arrivalMark
            if(mark!=null){
                Surface(Modifier.fillMaxWidth().clickable(enabled=quickPanel==null && proposedPlace==null && !routeStepsOpen){arrivalDetails=mark},shape=RoundedCornerShape(18.dp),
                    color=ComposeColor(0xFF126650),contentColor=ComposeColor.White){
                    Row(Modifier.heightIn(min=48.dp).padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically){
                        Text("⚑  "+tr("Arrived")+" · "+mark.name,Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text(mark.displayTime,style=MaterialTheme.typography.labelMedium)
                    }
                }
            }
            GuidanceInstructions(compact)
            TurnPreviewStrip(compact)
        }
    }

    @Composable
    private fun GuidanceInstructions(compact:Boolean){
        val alert=navAlert
        val guidanceColor by animateColorAsState(ComposeColor(alert.tint),tween(180),label="guidance status")
        Surface(Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.extraLarge,color=guidanceColor,contentColor=ComposeColor.White,shadowElevation=2.dp){
            Column(Modifier.clickable(enabled=quickPanel==null && !changeOpen && proposedPlace==null){routeStepsOpen=true}.padding(horizontal=10.dp,vertical=if(compact)7.dp else 10.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                if(alert==NavAlert.NONE){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        ManeuverBadge(turnIcon.text,fixedExit,if(compact)46.dp else 54.dp)
                        val title=turnTitle.ifEmpty{Language.instruction(uiLanguage(),guidanceLabel.text)}
                        Column(Modifier.weight(1f).padding(start=12.dp,end=5.dp)){
                            val distance=tr(instructionDistance.text)
                            val close=instructionDistance.text=="Now" || instructionDistance.text.removeSuffix(" m").toIntOrNull()?.let{it<=100}==true
                            val scale by animateFloatAsState(if(close)1.08f else 1f,tween(220),label="Turn proximity")
                            Text(distance,Modifier.graphicsLayer{scaleX=scale;scaleY=scale;transformOrigin=androidx.compose.ui.graphics.TransformOrigin(0f,.5f)},
                                fontSize=if(distance.length>9)20.sp else if(compact)28.sp else 36.sp,
                                lineHeight=if(compact)32.sp else 40.sp,fontWeight=FontWeight.ExtraBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                            Text(title,fontSize=if(compact || title.length>18)16.sp else 20.sp,
                                lineHeight=if(compact)19.sp else 23.sp,fontWeight=FontWeight.Bold,maxLines=2,overflow=TextOverflow.Ellipsis)
                        }
                        if(calls.active){val pulse by rememberInfiniteTransition(label="call").animateFloat(.45f,1f,infiniteRepeatable(tween(900),RepeatMode.Reverse),label="call lamp");Icon(Icons.Default.Call,if(calls.state==CallMonitor.State.RINGING)"Incoming call" else "Call in progress",Modifier.size(20.dp).alpha(if(calls.state==CallMonitor.State.RINGING)pulse else 1f))}
                    }
                    if(caution.isNotBlank())Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(8.dp),color=ComposeColor(0xFFFFD569),contentColor=ComposeColor(0xFF392800)){
                        Text(caution,Modifier.padding(horizontal=9.dp,vertical=3.dp),style=MaterialTheme.typography.labelLarge,fontWeight=FontWeight.Bold)
                    }
                    if(roadReference.isNotBlank()||roadExit.isNotBlank()||roadDestination.isNotBlank()){
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp),verticalAlignment=Alignment.CenterVertically){
                            roadReference.split(";","/").take(2).map{it.trim()}.filter{it.isNotEmpty()}.forEach{RoadReference(it)}
                            if(roadExit.isNotBlank())Surface(shape=RoundedCornerShape(7.dp),color=ComposeColor.White,contentColor=ComposeColor(0xFF15464B)){Text(tr("Exit")+" "+roadExit,Modifier.widthIn(max=105.dp).padding(horizontal=6.dp,vertical=3.dp),style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)}
                            if(roadDestination.isNotBlank())Text(tr(roadDestination),Modifier.weight(1f),style=MaterialTheme.typography.labelMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                        }
                    }
                    if(laneHints.isNotEmpty()&&laneHints.size<=8){
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(3.dp)){
                            laneHints.forEach{lane->Surface(Modifier.weight(1f).height(32.dp),shape=RoundedCornerShape(7.dp),color=if(lane.valid)ComposeColor(0xFF29877A)else ComposeColor.White.copy(alpha=.07f),contentColor=ComposeColor.White){
                                Row(Modifier.fillMaxSize().alpha(if(lane.valid)1f else .42f),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically){
                                    val arrows=lane.arrows
                                    val fork=when {
                                        arrows.size==2 && "↑" in arrows && "↱" in arrows -> "fork-right"
                                        arrows.size==2 && "↑" in arrows && "↰" in arrows -> "fork-left"
                                        else -> null
                                    }
                                    if(fork!=null)ManeuverArrow(fork,Modifier.size(24.dp))
                                    else arrows.take(3).forEach{symbol->ManeuverArrow(symbol,Modifier.size(if(arrows.size>1)16.dp else 23.dp))}
                                }
                            }}
                        }
                    }
                    nextSignal?.takeIf{it<.5 && roadNotice==null && fuelHint==null && caution.isBlank() && upcomingManeuverDistance()>.22}?.let{km->Text("Signal ahead · ${(km*1000).roundToInt()} m",style=MaterialTheme.typography.labelSmall)}
                }else{
                    Row(verticalAlignment=Alignment.CenterVertically){
                        ManeuverArrow(turnIcon.text,Modifier.size(if(compact)36.dp else 46.dp))
                        Column(Modifier.weight(1f).padding(start=8.dp)){Text(tr(alert.title),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold);Text(tr(alert.detail),style=MaterialTheme.typography.bodySmall,maxLines=2,overflow=TextOverflow.Ellipsis)}
                        if(calls.active)Icon(Icons.Default.Call,"Call in progress",Modifier.size(19.dp))
                        SignalLamp(alert)
                    }
                }
            }
        }
    }

    @Composable
    private fun SpeedReadout(){
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(3.dp)){
        if(navAlert==NavAlert.NONE && arrivalMark==null)roadLimit?.let{SpeedSign(it)}
        Column(horizontalAlignment=Alignment.CenterHorizontally){
            Text(speedChip.text.ifBlank{"— km/h"}.substringBefore(" "),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold,
                color=if(overspeed && navAlert==NavAlert.NONE)MaterialTheme.colorScheme.error else LocalContentColor.current)
            Text("km/h",style=MaterialTheme.typography.labelSmall)
        }}
    }

    @Composable
    private fun TripControls(compact:Boolean,landscape:Boolean){
        Column(Modifier.fillMaxWidth().padding(horizontal=7.dp,vertical=4.dp)){
            val atDestination=arrivalMark!=null && (parkingDestination==null || passedDestination || nearDestination)
            undoPlan?.let{old->
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(tr("Trip updated"),Modifier.weight(1f).padding(start=12.dp))
                    TextButton(enabled=!changeBusy && !routeBusy,onClick={
                        if(undoPlan==old && SystemClock.elapsedRealtime()<undoUntil && arrivalMark==null && !stopArrived)
                            changeRoute(old.destination,false,true,old.stops)
                        else undoPlan=null
                    }){Text(tr("Undo"))}
                }
            }
            if(atDestination)ParkingSuggestions() else RoadAdvisory()
            if(guidanceReady && !atDestination && navAlert==NavAlert.NONE){
                LinearProgressIndicator(progress={legProgress},modifier=Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=4.dp).height(4.dp))
            }
            if(showArrivalButton && arrivalMark==null && nearDestination && viaStop==null && queuedStops.isEmpty() && selected!=null)
                TextButton(onClick={markArrival()},modifier=Modifier.align(Alignment.CenterHorizontally)){Text(tr("Mark arrived"))}
            viaStop?.let{stop->Row(Modifier.fillMaxWidth().padding(horizontal=5.dp),verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){Text("Via ${stop.name}",style=MaterialTheme.typography.labelLarge,maxLines=1,overflow=TextOverflow.Ellipsis);if(!compact)Text(stopEstimate.ifBlank{"Then ${selected?.name.orEmpty()}"},style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)}
                TextButton(onClick={continueTrip()}){Text(tr(if(stopArrived)"Continue" else "Skip"))}
            }}
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                FilledTonalIconButton(onClick={finishRequested()},modifier=Modifier.size(48.dp),colors=IconButtonDefaults.filledTonalIconButtonColors(containerColor=ComposeColor(0xFFFFE5E3),contentColor=ComposeColor(0xFFA32C2C))){Icon(Icons.Default.Close,tr("End navigation"))}
                if(atDestination)TripButton()
                if(!landscape && !atDestination)Box(Modifier.padding(horizontal=4.dp)){SpeedReadout()}
                if(atDestination){
                    FilledTonalButton(onClick={confirmParking()},enabled=!parkedHere && !changeBusy,
                        modifier=Modifier.weight(1f).heightIn(min=48.dp),contentPadding=PaddingValues(horizontal=3.dp)){
                        Icon(Icons.Default.Check,tr("Parked here"),Modifier.size(18.dp))
                        if(!compact)Text(tr(if(parkedHere)"Saved" else "Parked"),maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                    IconButton(onClick={openNearby("Parking")}){Icon(painterResource(R.drawable.ic_parking),tr("Find parking"))}
                    IconButton(onClick={liveSummary=true}){Icon(Icons.Default.Info,tr("Trip information"))}
                }else{
                Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
                    Text(if(navAlert==NavAlert.NONE)etaLabel.text else "—",style=if(compact)MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold,maxLines=1)
                    Text(if(navAlert!=NavAlert.NONE)tr("Waiting for guidance") else guidanceDistance.text,style=MaterialTheme.typography.labelMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                TripButton()
                }
            }
        }
    }

    @Composable
    private fun TripButton(){
        FilledTonalIconButton(onClick={panel("Trip actions",false)},modifier=Modifier.size(48.dp)){
            Icon(Icons.Default.Add,tr("Trip actions"))
        }
    }

    @Composable
    private fun BoxScope.DrivingOverlay(){
        LaunchedEffect(screenResumed,hideTools,toolsRevealed,quickPanel){
            if(screenResumed && hideTools && toolsRevealed && quickPanel==null){delay(12000);toolsRevealed=false}
        }
        BoxWithConstraints(Modifier.fillMaxSize()){
            val landscape=maxWidth>=520.dp&&maxWidth>maxHeight
            val compact=maxHeight<380.dp
            val panelWidth=(maxWidth*.36f).coerceIn(272.dp,360.dp)
            val overlay=quickPanel!=null || changeOpen || review.isNotEmpty() || proposedPlace!=null || pickingPoint || routeStepsOpen || arrivalDetails!=null
            val right=quickPanel in listOf("Drive Hub","Navigation audio","Sound effects")
            LaunchedEffect(overlay,landscape,right,sheetExpanded,maxWidth,maxHeight){
                val amount=if(!overlay || pickingPoint)0f else if(landscape).56f else if(sheetExpanded || changeOpen).78f else .54f
                map.setSheetInsets(if(landscape)amount else 0f,if(landscape)0f else amount,right)
            }
            if(overlay){
                if(!landscape && maxHeight>530.dp && !sheetExpanded && !changeOpen && !routeStepsOpen){
                    Box(Modifier.align(Alignment.TopCenter).padding(top=8.dp,start=12.dp,end=12.dp).heightIn(max=maxHeight*.29f).verticalScroll(rememberScrollState())){GuidanceStack(true)}
                }
                return@BoxWithConstraints
            }
            val railHeight=maxHeight-16.dp
            val density=LocalDensity.current
            val margin=with(density){8.dp.roundToPx()}
            val topMargin=margin
            var controlsHeight by remember(landscape){mutableStateOf(84.dp)}
            val controlsEdge=if(landscape)Alignment.BottomEnd else if(leftHand)Alignment.BottomEnd else Alignment.BottomStart
            val controlsOffset=if(landscape)8.dp else controlsHeight+10.dp
            var guidanceHeight by remember(landscape){mutableStateOf(108.dp)}
            val middle=Modifier.fillMaxSize().padding(top=guidanceHeight+16.dp,bottom=controlsHeight+16.dp)
            if(showFuel && landscape && maxHeight>=272.dp && maxWidth-panelWidth>=240.dp)
                fuelHint?.let{FuelBadge(it,Modifier.align(Alignment.CenterStart).padding(start=panelWidth+18.dp,end=10.dp))}
            if(landscape){
                val topCardLimit=(maxHeight-24.dp-controlsHeight).coerceAtLeast(48.dp)
                Box(Modifier.align(Alignment.TopStart).padding(top=8.dp,start=12.dp).width(panelWidth).heightIn(max=topCardLimit).verticalScroll(rememberScrollState()).onSizeChanged{size->map.setDrivingInsets(top=topMargin,bottom=margin,left=size.width+margin*2)}){GuidanceStack(true)}
                Surface(Modifier.align(Alignment.BottomStart).padding(start=12.dp,bottom=8.dp).width(panelWidth).onSizeChanged{size->controlsHeight=with(density){size.height.toDp()}},shape=RoundedCornerShape(24.dp),color=MaterialTheme.colorScheme.surface,shadowElevation=4.dp){TripControls(true,true)}
                Box(Modifier.align(Alignment.TopEnd).padding(top=8.dp,end=12.dp)){DriveRail(railHeight,true)}
                Surface(Modifier.align(Alignment.BottomStart).padding(start=panelWidth+18.dp,bottom=12.dp),shape=RoundedCornerShape(24.dp),color=MaterialTheme.colorScheme.surface,shadowElevation=3.dp){Box(Modifier.padding(horizontal=14.dp,vertical=5.dp)){SpeedReadout()}}
            }else{
                Box(Modifier.align(Alignment.TopCenter).padding(top=8.dp,start=12.dp,end=12.dp).fillMaxWidth().heightIn(max=(maxHeight-controlsHeight-80.dp).coerceAtLeast(52.dp)).onSizeChanged{size->guidanceHeight=with(density){size.height.toDp()};map.setDrivingInsets(top=size.height+topMargin,left=0)}.verticalScroll(rememberScrollState())){GuidanceStack(compact || minimal)}
                val space=maxHeight-guidanceHeight-controlsHeight-32.dp
                Box(middle){
                    val edge=if(leftHand)Alignment.CenterStart else Alignment.CenterEnd
                    if(showFuel && space>=158.dp)fuelHint?.let{
                        FuelBadge(it,Modifier.align(if(leftHand)Alignment.CenterEnd else Alignment.CenterStart).padding(horizontal=10.dp))
                    }
                    Box(Modifier.align(edge).padding(horizontal=8.dp)){DriveRail(space,false)}
                }
                Surface(Modifier.align(Alignment.BottomCenter).padding(horizontal=12.dp,vertical=8.dp).fillMaxWidth().onSizeChanged{size->controlsHeight=with(density){size.height.toDp()};map.setDrivingInsets(bottom=size.height+margin)},shape=RoundedCornerShape(27.dp),color=MaterialTheme.colorScheme.surface,shadowElevation=4.dp){TripControls(compact,false)}
            }
            if(landscape && maxWidth-panelWidth>=370.dp)
                Briefing(Modifier.align(Alignment.TopCenter).padding(start=panelWidth+16.dp,end=130.dp,top=12.dp).widthIn(max=350.dp))
            else if(!landscape && maxHeight-guidanceHeight-controlsHeight>210.dp)
                Briefing(Modifier.align(Alignment.TopCenter).padding(top=guidanceHeight+16.dp,start=if(leftHand)78.dp else 14.dp,end=if(leftHand)14.dp else 78.dp).widthIn(max=360.dp))
            IconButton(onClick={panel("Map attribution",false)},
                modifier=Modifier.align(controlsEdge).padding(horizontal=6.dp).padding(bottom=controlsOffset).size(48.dp)){
                Surface(shape=androidx.compose.foundation.shape.CircleShape,shadowElevation=2.dp){
                    Icon(Icons.Default.Info,tr("Map attribution"),Modifier.padding(6.dp).size(18.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    @Composable
    private fun HistoryOverlay(){
        var deletion by remember { mutableStateOf<String?>(null) }
        val shown=remember(history,historyQuery){history.filter{it.destination.contains(historyQuery.trim(),ignoreCase=true)}}
        LaunchedEffect(historyQuery){historyScroll.scrollToItem(0)}
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.surface){
            Column(Modifier.padding(16.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    IconButton(onClick={historyOpen=false}){Icon(Icons.Default.ArrowBack,tr("Back"))}
                    Text(tr("Trip history"),Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                    if(!historyBusy && history.isNotEmpty() && historyQuery.isBlank())TextButton(onClick={deletion=""}){Text(tr("Clear all"))}
                }
                if(history.isNotEmpty()){
                    OutlinedTextField(historyQuery,{historyQuery=it},singleLine=true,modifier=Modifier.fillMaxWidth(),
                        label={Text(tr("Search trips"))},leadingIcon={Icon(Icons.Default.Search,null)},
                        trailingIcon={if(historyQuery.isNotEmpty())IconButton(onClick={historyQuery=""}){Icon(Icons.Default.Close,tr("Clear"))}})
                    Text("${shown.size} · ${number(shown.sumOf{it.distanceKm},1)} km",Modifier.padding(vertical=6.dp),style=MaterialTheme.typography.titleMedium)
                }
                Text(tr("Saved on this device · Last 100 trips"),style=MaterialTheme.typography.labelMedium)
                if(historyBusy)LinearProgressIndicator(Modifier.fillMaxWidth())
                else if(shown.isEmpty())Text(tr(if(history.isEmpty())"No recorded trips yet." else "No matches"),Modifier.padding(16.dp))
                LazyColumn(state=historyScroll,verticalArrangement=Arrangement.spacedBy(8.dp)){
                    items(if(historyBusy)emptyList() else shown,key={it.id}){trip->
                        ListItem(
                            headlineContent={Text(trip.destination,fontWeight=FontWeight.Bold)},
                            supportingContent={Text("${tr(trip.title)}\n${trip.timeRange}\n${trip.duration} · ${number(trip.distanceKm,1)} km")},
                            trailingContent={IconButton(onClick={deletion=trip.id}){Icon(Icons.Default.Delete,"Delete trip")}},
                            modifier=Modifier.clickable{showSummary(trip)})
                    }
                }
            }
        }
        deletion?.let { id ->
            AlertDialog(onDismissRequest={deletion=null},
                title={Text(tr(if(id.isEmpty())"Delete all trips?" else "Delete this trip?"))},
                confirmButton={TextButton(onClick={updateHistory { records -> if(id.isEmpty()) emptyList() else records.filterNot{it.id==id} };deletion=null}){Text(tr("Delete"))}},
                dismissButton={TextButton(onClick={deletion=null}){Text(tr("Cancel"))}})
        }
    }

    @Composable private fun TripFeedback(trip:TripSummary){
        var show by remember(trip.id){mutableStateOf(false)}
        var category by remember(trip.id){mutableStateOf("Toll plaza")}
        TextButton(onClick={show=true}){Text(tr("Report incorrect information"))}
        if(show)AlertDialog(onDismissRequest={show=false},title={Text(tr("Report incorrect information"))},
            text={
                Column(Modifier.verticalScroll(rememberScrollState())){
                    listOf("Toll plaza","Speed camera","Road speed limits","Directions","Fuel","Destination","Other").forEach{name->
                        Row(Modifier.fillMaxWidth().clickable{category=name}.padding(vertical=9.dp),verticalAlignment=Alignment.CenterVertically){
                            RadioButton(category==name,null)
                            Text(tr(name),Modifier.padding(start=12.dp))
                        }
                    }
                    Text(tr("Only the details below will be shared."),style=MaterialTheme.typography.labelMedium)
                    Text(feedbackText(trip,category),style=MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton={TextButton(onClick={
                val share=Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_TEXT,feedbackText(trip,category))}
                startActivity(Intent.createChooser(share,null));show=false
            }){Text(tr("Share"))}},
            dismissButton={TextButton(onClick={show=false}){Text(tr("Cancel"))}})
    }
    private fun feedbackText(trip:TripSummary,category:String):String{
        val kind=when(category){"Toll plaza"->"TOLL";"Speed camera"->"CAMERA";else->""}
        val notices=trip.evidence.lines().filter{kind.isNotEmpty() && (it.startsWith(kind) || kind=="CAMERA" && it.startsWith("RED"))}
        return (listOf("Laluan MY · "+category+" · Build "+(trip.reportedBuild.takeIf{it>0}?.toString()?:"—"))+notices).joinToString("\n")
    }

    @Composable
    private fun BoxScope.ArrivalOverlay(summary:TripSummary,live:Boolean=false){
        var expanded by remember(live,summary.arrival){mutableStateOf(true)}
        BoxWithConstraints(Modifier.fillMaxSize()){
            val landscape=maxWidth>=520.dp&&maxWidth>maxHeight
            Surface(Modifier.align(if(landscape)Alignment.CenterStart else Alignment.BottomCenter).padding(12.dp).fillMaxWidth(if(landscape).43f else 1f),shape=RoundedCornerShape(28.dp),color=MaterialTheme.colorScheme.surface,shadowElevation=8.dp){
                Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Surface(shape=androidx.compose.foundation.shape.CircleShape,color=if(summary.arrived)ComposeColor(0xFF17745F) else ComposeColor(0xFF96551E),contentColor=ComposeColor.White){Box(Modifier.size(46.dp),contentAlignment=Alignment.Center){Icon(if(summary.arrived)Icons.Default.Check else Icons.Default.Close,summary.title,Modifier.size(30.dp))}}
                        Column(Modifier.weight(1f).padding(start=12.dp)){Text(tr(if(live)"Arrived" else summary.title),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text(summary.destination,style=MaterialTheme.typography.bodyMedium,maxLines=2,overflow=TextOverflow.Ellipsis)}
                        IconButton(onClick={expanded=!expanded}){Icon(if(expanded)Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,"Toggle trip details")}
                        IconButton(onClick={if(live)liveSummary=false else showSummary(null)}){Icon(Icons.Default.Close,"Dismiss trip summary")}
                    }
                    if(expanded) {
                    if(!live)summary.arrival?.let{mark->
                        Text("⚑  "+tr("Arrived")+" · "+mark.displayTime,Modifier.clickable{arrivalDetails=mark},
                            color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelLarge)
                    }
                    if(!summary.crossesMidnight)Text(summary.date,style=MaterialTheme.typography.labelMedium)
                    val milestone=if(live)summary.arrival else null
                    val elapsed=milestone?.let{mark->summary.started?.let{(mark.time-it).coerceAtLeast(0)/1000}}
                    val duration=if(elapsed==null)summary.duration else if(elapsed<60)"$elapsed sec" else "${elapsed/60} min"
                    val values=listOf(summary.startTime to "Started",(if(live)summary.arrival?.displayTime.orEmpty() else summary.time) to (if(live)"Arrived" else "Ended"),
                        duration to "Trip time","${number(milestone?.km?:summary.distanceKm,1)} km" to "Tracked")
                    values.chunked(2).forEachIndexed { row, pair ->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            pair.forEachIndexed { column,(value,label) ->
                                Surface(Modifier.weight(1f),shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.secondaryContainer){
                                    Column(Modifier.padding(6.dp),horizontalAlignment=Alignment.CenterHorizontally){
                                        Text(value,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                                        if(row==0 && summary.crossesMidnight)Text(if(column==0)summary.startDate else summary.date,style=MaterialTheme.typography.labelSmall)
                                        Text(tr(label),style=MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                    if(!live)TripFeedback(summary)
                    if(!live)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        summary.target?.let{target->
                            FilledTonalButton(onClick={
                                historyOpen=false
                                selectDestination(Place(summary.destination,target),true)
                            },modifier=Modifier.weight(1f)){Text(tr("Route again"))}
                        }
                        if(summary.segments.any{it.isNotEmpty()})OutlinedButton(onClick={export(summary)},modifier=Modifier.weight(1f)){
                            Text(tr("Export GPX"))
                        }
                    }
                    }
                }
            }
        }
    }

    @Composable
    private fun BoxScope.AuxiliaryOverlay(mode:String,whileDriving:Boolean=false){
        val title=when(mode){
            "Navigation"->"Plan a route"; "Updates"->"Components & updates"
            "Nearby"->"Nearby facilities"; "R&R"->"Rest & service areas"
            "Live Cam"->"Highway cameras"; "Traffic"->"Traffic info"; "SOS"->"Roadside assistance"
            else->mode
        }
        val close:()->Unit={if(whileDriving)closePanels() else showMode("Map")}
        val full=!guidance && mode !in listOf("Map attribution","Nearby","R&R","Live Cam","Traffic","SOS","Drive Hub")
        LaluanSheet(tr(title),::tr,close,if(panelStack.isEmpty())null else ::panelBack,
            expanded=sheetExpanded,resize={sheetExpanded=it},full=full,
            compact=mode in listOf("Trip actions","Navigation audio","Drive Hub"),
            right=mode in listOf("Navigation audio","Sound effects","Drive Hub")){
            val depth=panelStack.size
            AnimatedContent(mode to depth,transitionSpec={
                val sign=if(targetState.second>=initialState.second)1 else -1
                (slideInHorizontally(tween(180)){sign*it/3}+fadeIn(tween(140))) togetherWith
                    (slideOutHorizontally(tween(150)){-sign*it/3}+fadeOut(tween(100)))
            },label="Panel navigation"){(page,_)->
                Column(Modifier.fillMaxSize()){
                    when(page){
                        "Navigation"->Planner()
                        "R&R"->RestDirectory()
                        "Live Cam"->CameraDirectory()
                        "Traffic"->TrafficDirectory()
                        "SOS"->Assistance()
                        "Settings"->SettingsPanel()
                        "About"->Page{AboutContent(software,::tr,{panel(it)},::productLink)}
                        "App updates"->Page{
                            LaunchedEffect(patches.unseen){patches.seen()}
                            PatchPanel()
                            SoftwareContent(software,::tr,{updateAllowed() && foregroundVisible && !isFinishing && !isDestroyed && quickPanel=="App updates"}){panel("What's new")}
                            ActionRow(Icons.Default.List,tr("Components & updates")){panel("Updates")}
                            ActionRow(Icons.Default.Share,"GitHub Releases"){productLink("$WEB/releases")}
                        }
                        "What's new","Navigation services","Map attribution","Credits","Terms & disclaimer","Open-source licences"->
                            Page{ProductDetails(page,::tr,::productLink)}
                        "Updates"->UpdatesPanel()
                        "Nearby"->FacilitiesPanel()
                        "Manage stops"->StopEditor()
                        "Trip actions"->TripActionsPanel()
                        "Navigation audio"->AudioPanel()
                        "Drive Hub"->Page{Hub()}
                        "Fuel prices","Trip cost","Fuel calculator"->Page{FuelPanel(page)}
                        "Weather","Water levels","Sources","Route alerts","Toll rates"->Page{HubDetails(page)}
                        else->PreferencePage(page)
                    }
                }
            }
        }
    }

    @Composable
    private fun Page(content:@Composable ColumnScope.()->Unit){
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=20.dp,vertical=10.dp),
            verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
    }

    private var draftSource:List<Place> = emptyList()
    private fun openStops(){
        draftSource=pendingStops()+(selected?:return)
        draft=draftSource
        panel("Manage stops")
    }

    private val facilityTypes=listOf("Fuel","EV charging","Parking","Food","R&R","ATM","Pharmacy")
    @Composable
    private fun TripActionsPanel(){
        val active=arrivalMark==null
        val stops=pendingStops()
        Page{
            ActionGroup{
                if(active && !stopArrived && stops.size<5)ActionRow(Icons.Default.Add,tr("Add stop")){openChange(action=PlaceAction.NEXT)}
                ActionRow(Icons.Default.LocationOn,tr(if(active)"Change destination" else "Next destination"),selected?.name.orEmpty()){
                    openChange(action=PlaceAction.REPLACE)
                }
                if(active && stops.isNotEmpty() && !stopArrived){
                    ActionRow(Icons.Default.List,tr("Manage stops")+" · "+stops.size,
                        if(stops.size>1)tr("Reorder") else stops.first().name){openStops()}
                }
                if(active && stops.isEmpty() && guidanceReady)
                    ActionRow(Icons.Default.Search,tr("Check other routes"),enabled=!changeBusy){
                        selected?.let{changeRoute(it,false,true,preview=true,compare=true)}
                    }
                if(!active && originalDestination!=null)
                    ActionRow(Icons.Default.Place,tr("Route back")){originalDestination?.let{changeRoute(it,false,false,preview=true)}}
            }
            SectionTitle(tr("Nearby facilities"))
            facilityTypes.chunked(4).forEach{types->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    types.forEach{type->
                        Surface(Modifier.weight(1f),shape=RoundedCornerShape(16.dp),color=MaterialTheme.colorScheme.primaryContainer){
                            Column(Modifier.clickable{openNearby(type)}.padding(vertical=10.dp),horizontalAlignment=Alignment.CenterHorizontally){
                                val icon=when(type){
                                    "Fuel"->R.drawable.ic_fuel;"EV charging"->R.drawable.ic_ev;"Parking"->R.drawable.ic_parking
                                    "Food"->R.drawable.ic_food;else->R.drawable.ic_nearby
                                }
                                when(type){
                                    "Pharmacy" -> Icon(Icons.Default.Add,null)
                                    "ATM" -> Icon(Icons.Default.AccountBox,null)
                                    "R&R" -> Icon(Icons.Default.Place,null)
                                    else->Icon(painterResource(icon),null)
                                }
                                Text(tr(if(type=="EV charging")"EV" else type),style=MaterialTheme.typography.labelMedium,
                                    textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                    }
                }
            }
            ActionGroup{
                ActionRow(Icons.Default.Settings,tr("Route preferences")){panel("Route preferences")}
                ActionRow(Icons.Default.List,tr("Upcoming turns")){closePanels();routeStepsOpen=true}
            }
        }
    }

    @Composable
    private fun Planner(){
        var forget by remember{mutableStateOf(false)}
        if(forget)AlertDialog(onDismissRequest={forget=false},
            title={Text(tr("Discard unfinished trip?"))},text={Text(savedTrip?.name.orEmpty())},
            confirmButton={TextButton(onClick={clearCheckpoint();forget=false}){Text(tr("Delete"))}},
            dismissButton={TextButton(onClick={forget=false}){Text(tr("Cancel"))}})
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
                IconButton(onClick={handleBack()}){Icon(Icons.Default.ArrowBack,tr("Back"))}
                OutlinedTextField(value=searchDraft,onValueChange={editSearch(it)},singleLine=true,placeholder={Text(assignPlace?.let{"Search for $it"}?:tr("Where to?"))},leadingIcon={Icon(Icons.Default.Search,null)},trailingIcon={if(searchDraft.isNotBlank())IconButton(onClick={editSearch("")}){Icon(Icons.Default.Clear,"Clear search")}},keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),keyboardActions=KeyboardActions(onSearch={focus.clearFocus();keyboard?.hide();if(selected==null)searchPlaces(searchDraft)}),shape=MaterialTheme.shapes.extraLarge,colors=OutlinedTextFieldDefaults.colors(unfocusedContainerColor=MaterialTheme.colorScheme.surfaceContainerHigh,focusedContainerColor=MaterialTheme.colorScheme.surfaceContainerHigh,unfocusedBorderColor=ComposeColor.Transparent),modifier=Modifier.weight(1f).focusRequester(requester).onFocusChanged{searchFocused=it.isFocused})
                IconButton(onClick={focus.clearFocus();keyboard?.hide();panel("Settings")}){Icon(painterResource(R.drawable.ic_settings),tr("Settings"))}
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
                    Text(tr(if(availablePlanningLocation())"Nearby first" else "Best match"),style=MaterialTheme.typography.labelMedium)
                    if(PlaceSearch.address(searchDraft)?.house!=null && option("deepAddress"))TextButton(onClick={focus.clearFocus();keyboard?.hide();searchPlaces(searchDraft,detailed=true,force=true)},enabled=!searchBusy){Text(tr("Deep search"))}
                }
            }
            if(searchBusy||routeBusy)LinearWavyProgressIndicator(Modifier.fillMaxWidth())
            LazyColumn(Modifier.weight(1f),state=plannerScroll,contentPadding=PaddingValues(bottom=15.dp)){
                selected?.let{place->item{ElevatedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp)){
                    Text(place.name,style=MaterialTheme.typography.titleMedium);Text(routeSummary.ifBlank{"Preparing route"})
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        if(!routeBusy && !pendingLocation && map.route.isEmpty())TextButton(onClick={calculateRoute(place)}){Text(tr("Retry route"))}
                        TextButton(onClick={beginPin(place,"Navigation")}){Text(tr("View on map"))}
                    }
                    if(map.route.isNotEmpty())TextButton(onClick={showMode("RoutePreview");fitRoute()}){Text(tr("Preview"))}
                }}}}
                if(searchDraft.isBlank() && assignPlace==null){
                    if(savedTrip!=null)item{ListItem(headlineContent={Text(tr("Resume trip"))},supportingContent={Text(savedTrip?.name.orEmpty())},
                        trailingContent={IconButton(onClick={forget=true}){Icon(Icons.Default.Delete,tr("Delete"))}},
                        modifier=Modifier.clickable{resumeTrip()})}
                    items(listOf("Home" to home,"Work" to work)){(slot,place)->
                        var menu by remember{mutableStateOf(false)}
                        ListItem(headlineContent={Text(place?.name?:"Set $slot")},supportingContent={Text(tr(slot))},leadingContent={Icon(if(slot=="Home")Icons.Default.Home else Icons.Default.Place,null)},trailingContent={
                            if(place!=null)Box{IconButton(onClick={menu=true}){Icon(Icons.Default.MoreVert,"Manage $slot")}
                                DropdownMenu(menu,{menu=false}){
                                    HabitMenu(place){menu=false}
                                    DropdownMenuItem(text={Text("Change address")},onClick={menu=false;openSearch(slot)})
                                    DropdownMenuItem(text={Text(tr("Adjust pin"))},onClick={menu=false;assignPlace=slot;beginPin(place)})
                                    DropdownMenuItem(text={Text(tr("Remove"))},onClick={menu=false;if(slot=="Home")home=null else work=null;writePlaces(slot,emptyList());refreshMarkers()})
                                }
                            }else Icon(Icons.Default.Add,"Set $slot")
                        },modifier=Modifier.clickable{if(place==null)openSearch(slot)else selectDestination(place,true)})
                    }
                    if(favorites.isNotEmpty())item{Text(tr("Favorites"),Modifier.padding(vertical=12.dp),style=MaterialTheme.typography.titleMedium)}
                    items(favorites){place->SavedPlaceRow(place,true)}
                    if(recent.isNotEmpty())item{Row(verticalAlignment=Alignment.CenterVertically){Text(tr("Recent"),Modifier.weight(1f),style=MaterialTheme.typography.titleMedium);TextButton(onClick={recent=emptyList();writePlaces("recent",recent);refreshMarkers()}){Text("Clear history")}}}
                    items(recent){place->SavedPlaceRow(place,false)}
                }
                if(assignPlace!=null && searchDraft.isBlank())item{TextButton(onClick={beginPin(Place(assignPlace!!,gpsLocation?:map.center))}){Text(tr("Choose on map"))}}
                if(searchStatus.isNotBlank())item{
                    Row(verticalAlignment=Alignment.CenterVertically){Text(tr(searchStatus),Modifier.weight(1f).padding(vertical=6.dp),style=MaterialTheme.typography.labelMedium)
                        if(searchStatus.startsWith("Online search unavailable") && searchDraft.isNotBlank() && selected==null)TextButton(onClick={searchPlaces(searchDraft)}){Text(tr("Retry search"))}
                    }
                }
                val results=if(searchDraft.isBlank() || selected!=null)emptyList()else searchMatches()
                if(searchDraft.isNotBlank() && selected==null && results.isEmpty() && !searchBusy)item{Column(Modifier.padding(12.dp)){Text("No exact mapped destination",style=MaterialTheme.typography.bodyMedium);Text("Try a street and postcode, a business name, coordinates or a Plus Code.",style=MaterialTheme.typography.bodySmall);TextButton(onClick={beginPin(Place(searchDraft,gpsLocation?:map.center,"Manually selected location","Map pin"))}){Text(tr("Choose location on map"))}}}
                if(assignPlace==null && results.any{it.first.point!=null})item{
                    TextButton(onClick={focus.clearFocus();keyboard?.hide();searchMap=true}){Text(tr("View on map"))}
                }
                items(results){(place,match)->
                    ListItem(headlineContent={Text(place.name,fontWeight=FontWeight.SemiBold)},supportingContent={Column{
                        if(place.detail.isNotBlank())Text(place.detail,maxLines=2,overflow=TextOverflow.Ellipsis)
                        Row(verticalAlignment=Alignment.CenterVertically){
                            val grade=when{
                                match==3->"Street only"
                                place.kind=="Building"->"Building match"
                                place.house.isNotBlank() && place.kind=="Address"->"Exact address"
                                else->place.kind.ifBlank{"Saved place"}
                            }
                            Text(tr(grade),style=MaterialTheme.typography.labelSmall,color=if(grade=="Estimated address")MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                            gpsLocation?.takeIf{availablePlanningLocation()}?.let{origin->place.point?.let{p->Text(" · ${number(distance(origin,p),1)} km straight-line",style=MaterialTheme.typography.labelSmall)}}
                        }
                        if(place.source.isNotBlank())Text(place.source,style=MaterialTheme.typography.labelSmall)
                        if(match==2)Text("Similar spelling · confirm destination",color=MaterialTheme.colorScheme.error)
                        if(match==3)Text("Exact address not found · road location",color=MaterialTheme.colorScheme.error)
                    }},leadingContent={Icon(Icons.Default.Place,null,tint=MaterialTheme.colorScheme.primary)},trailingContent={if(place.point!=null && assignPlace==null){if(match>=2 || place.kind=="Estimated address" || place.kind=="Road" || place.kind=="Area")IconButton(onClick={focus.clearFocus();keyboard?.hide();beginPin(place)}){Icon(Icons.Default.Place,"Confirm position")}else IconButton(onClick={favorite(place)}){Icon(if(favorites.any{samePlace(it,place)})Icons.Default.Star else Icons.Default.Add,"Favorite")}}},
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
                    HabitMenu(place){menu=false}
                    DropdownMenuItem(text={Text(tr("Rename"))},onClick={menu=false;name=place.name;rename=true})
                    DropdownMenuItem(text={Text(tr("Adjust pin"))},onClick={menu=false;favoriteEdit=place;beginPin(place)})
                }
                DropdownMenuItem(text={Text(tr("Remove"))},onClick={menu=false;if(isFavorite)favorite(place)else{recent=recent.filterNot{samePlace(it,place)};writePlaces("recent",recent);refreshMarkers()}})
            }
        }})
        if(rename)AlertDialog(onDismissRequest={rename=false},title={Text("Rename favorite")},text={OutlinedTextField(name,{name=it},singleLine=true)},confirmButton={TextButton(onClick={favorites=favorites.map{if(samePlace(it,place))it.copy(name=name.trim())else it};writePlaces("favorites",favorites);refreshMarkers();rename=false},enabled=name.isNotBlank()){Text(tr("Save"))}},dismissButton={TextButton(onClick={rename=false}){Text(tr("Cancel"))}})
    }
    @Composable
    private fun LanguageMenu(voice:Boolean){
        var expanded by remember{mutableStateOf(false)}
        val value=if(voice)voiceLanguage else language
        val defaultLabel=tr(if(voice)"Follow app language" else "System default")
        Row(verticalAlignment=Alignment.CenterVertically){
            Text(tr(if(voice)"Voice language" else "Language"),Modifier.weight(1f))
            Box{
                TextButton(onClick={expanded=true}){Text(Language.names[value]?:defaultLabel)}
                DropdownMenu(expanded,{expanded=false}){
                    (mapOf("system" to defaultLabel)+Language.names).forEach{(key,label)->
                        DropdownMenuItem(text={Text(tr(label))},onClick={
                            expanded=false
                            if(voice)voiceLanguage=key else language=key
                            getPreferences(MODE_PRIVATE).edit { putString(if(voice)"voiceLanguage" else "language",key) }
                            selectVoice()
                        })
                    }
                }
            }
        }
    }

    @Composable
    private fun SettingsPanel(){
        Page{
            SectionTitle(tr("Navigation"))
            ActionGroup{
                ActionRow(Icons.Default.Search,tr("Smart search")){panel("Smart search")}
                ActionRow(Icons.Default.Info,tr("Live information")){panel("Live information")}
                ActionRow(Icons.Default.Notifications,tr("Navigation alerts")){panel("Navigation alerts")}
                ActionRow(Icons.Default.Settings,tr("Smart guidance")){panel("Smart guidance")}
                ActionRow(Icons.Default.Home,tr("Smart commute")){panel("Smart commute")}
                ActionRow(Icons.Default.Place,tr("Last parking"),parked?.note.orEmpty()){panel("Last parking")}
                ActionRow(Icons.Default.Place,tr("Route preferences")){panel("Route preferences")}
                ActionRow(Icons.Default.Notifications,tr("Navigation audio"),tr(voiceMode.label)+" · "+tr(audioMode)){panel("Navigation audio")}
                ActionRow(Icons.Default.LocationOn,tr("Along-route facilities")){panel("Along-route facilities")}
                ActionRow(Icons.Default.Check,tr("Arrival & trips")){panel("Arrival & trips")}
            }
            SectionTitle(tr("Display"))
            ActionGroup{
                ActionRow(Icons.Default.Settings,tr("Appearance"),tr(themeMode)){panel("Appearance")}
                ActionRow(Icons.Default.Edit,tr("Language"),Language.names[language]?:tr("System default")){panel("Language")}
                ActionRow(Icons.Default.List,tr("Navigation layout")){panel("Navigation layout")}
            }
            SectionTitle(tr("Personal"))
            ActionGroup{
                ActionRow(Icons.Default.Star,tr("Saved places")){panel("Saved places")}
                if(currentMode=="Map")ActionRow(Icons.Default.List,tr("Trip history")){closePanels();openHistory()}
                ActionRow(Icons.Default.Lock,tr("Privacy & data")){panel("Privacy & data")}
            }
            SectionTitle(tr("System"))
            ActionGroup{
                ActionRow(Icons.Default.Info,tr("About"),BuildConfig.VERSION_NAME + if(software.badge || patches.pending!=null)" · "+tr("Update available") else ""){panel("About")}
            }
        }
    }

    private fun pref(name:String,value:Boolean){getPreferences(MODE_PRIVATE).edit{putBoolean(name,value)}}

    @Composable
    private fun PreferencePage(page:String){
        Page{
            when(page){
                "Smart guidance","Smart commute","Last parking"->SmartSettings(page)
                "Smart search","Live information","Navigation alerts"->LiveSettings(page)
                "Sound effects"->{
                    ToggleRow(tr("Sound effects"),effects){effects=it;pref("effects",it);if(!it)cues.stop()}
                    Text(tr("Effects volume")+" · "+(cueVolume*100).roundToInt()+"%")
                    Slider(cueVolume,{cueVolume=it},onValueChangeFinished={
                        getPreferences(MODE_PRIVATE).edit{putFloat("cueVolume",cueVolume)}
                        if(effects)cue(Cue.FOUND,true)
                    })
                    ActionGroup{
                        Cue.entries.forEach{event->
                            ToggleRow(tr(event.title),cueSettings[event]==true){
                                cueSettings[event]=it;pref("cue."+event.name,it)
                                if(it && effects)cue(event,true)
                            }
                        }
                    }
                }
                "Route preferences"->{
                    ActionGroup{
                        ToggleRow(tr("Auto-start navigation"),autoStart){autoStart=it;cancelCountdown();pref("autoStart",it)}
                        ToggleRow(tr("Prefer toll-free routes"),avoidTolls){avoidTolls=it;pref("avoidTolls",it)}
                        ToggleRow(tr("Avoid highways"),avoidHighways){avoidHighways=it;pref("avoidHighways",it)}
                    }
                    Text(tr("Starts after 5 seconds with a fresh, precise GPS fix."))
                    Text(tr("Routing preferences apply to the next route. Provider support varies."))
                    if(guidance && arrivalMark==null && !stopArrived)Button(onClick={
                        selected?.let{changeRoute(it,false,true,preview=true)}
                    },enabled=!changeBusy){Text(tr("Review route"))}
                }
                "Language"->{LanguageMenu(false);LanguageMenu(true)}
                "Appearance"->ActionGroup{
                    listOf("Auto","Day","Night").forEach{value->
                        ActionRow(Icons.Default.Settings,tr(value),chosen=themeMode==value){
                            themeMode=value;getPreferences(MODE_PRIVATE).edit{putString("themeMode",value)};updateTheme()
                        }
                    }
                }
                "Navigation layout"->ActionGroup{
                    ToggleRow(tr("Left-hand controls in portrait"),leftHand){leftHand=it;pref("leftHand",it)}
                    ToggleRow(tr("Compact guidance"),minimal){minimal=it;pref("minimal",it)}
                    ToggleRow(tr("Auto-hide map controls"),hideTools){hideTools=it;pref("hideTools",it);toolsRevealed=true}
                }
                "Arrival & trips"->{
                    ToggleRow(tr("Show arrival shortcut"),showArrivalButton){showArrivalButton=it;pref("showArrivalButton",it)}
                    Text(tr("Guidance stays active until you end the trip."))
                }
                "Along-route facilities"->{
                    ToggleRow(tr("Show fuel ahead"),showFuel){showFuel=it;pref("showFuel",it);clearFuel()}
                    SectionTitle(tr("Fuel brand"))
                    ActionGroup{
                        listOf("","petronas","shell","petron","caltex").forEach{brand->
                            ActionRow(Icons.Default.Place,if(brand.isBlank())tr("Any brand") else brand.replaceFirstChar{it.uppercase()},
                                chosen=brand==brandFilter){
                                brandFilter=brand;getPreferences(MODE_PRIVATE).edit{putString("brandFilter",brand)};clearFuel()
                            }
                        }
                    }
                }
                "Saved places"->{
                    val saved=(listOfNotNull(home,work)+favorites).distinctBy(::placeKey)
                    if(saved.isEmpty())Text(tr("No saved places"))
                    ActionGroup{
                        saved.forEach{p->
                            ActionRow(Icons.Default.Star,p.name,p.detail){
                                closePanels()
                                if(guidance){proposedPlace=p}else selectDestination(p,true)
                            }
                        }
                    }
                }
                "Privacy & data"->{
                    Text(tr("Trips are saved on this device. GPX exports include precise locations."))
                    Text(tr("Online searches and routes send locations to map providers."))
                    Text(tr("Update checks contact GitHub without sending saved places or trip history."))
                    Text(tr("Home, Work and favourites are stored on this device."))
                    ToggleRow(tr("Call status"),callStatusEnabled){enabled->
                        callStatusEnabled=enabled;pref("callStatus",enabled)
                        if(enabled && guidance)calls.refresh()else calls.close()
                    }
                }
            }
        }
    }

    @Composable
    private fun AudioPanel(){
        DisposableEffect(Unit){initVoice();onDispose{if(!guidance)stopVoice()}}
        Page{
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                GuidanceMode.entries.forEach{mode->
                    FilterChip(voiceMode==mode,onClick={selectMode(mode)},label={Text(tr(mode.label))})
                }
            }
            if(voiceEnabled && !speechReady)Text(tr("Offline voice unavailable"))
            if(voiceMode==GuidanceMode.ALERTS && (!effects || cueVolume==0f || cueSettings.values.none{it}))Text(tr("Sound effects are muted"))
            SectionTitle(tr("Media playback"))
            ActionGroup{
                listOf("Reduce media volume","Pause media","Mix audio").forEach{mode->
                    Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable{
                        stopVoice();audioMode=mode;getPreferences(MODE_PRIVATE).edit{putString("audioMode",mode)}
                    }.padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically){
                        RadioButton(audioMode==mode,null)
                        Text(tr(mode),Modifier.padding(start=12.dp))
                    }
                }
            }
            Text(tr("Voice volume")+" · "+(voiceVolume*100).roundToInt()+"%")
            Slider(voiceVolume,{voiceVolume=it},onValueChangeFinished={getPreferences(MODE_PRIVATE).edit{putFloat("voiceVolume",voiceVolume)}})
            ActionGroup{
                if(guidance)ActionRow(Icons.Default.PlayArrow,tr("Replay voice guidance"),
                    enabled=navAlert==NavAlert.NONE && !passedDestination && voiceEnabled && speechReady){say(guidanceLabel.text)}
                ActionRow(Icons.Default.Notifications,tr("Sound effects"),if(effects)(cueVolume*100).roundToInt().toString()+"%" else tr("Silent")){
                    panel("Sound effects")
                }
                ActionRow(Icons.Default.PlayArrow,tr("Test voice"),enabled=speechReady && voiceMode!=GuidanceMode.SILENT){
                    if(!say("In 100 metres, Turn left",preview=true))toast(tr("Offline voice unavailable"))
                }
            }
            LanguageMenu(true)
        }
    }

    @Composable
    private fun PatchPanel(){
        var history by remember{mutableStateOf(false)}
        val idle=updateAllowed() && !software.busy
        SectionTitle(tr("Patch version")+" · "+pack.title)
        if(pack.note.isNotBlank())Text(pack.note,style=MaterialTheme.typography.bodyMedium)
        if(patches.status.isNotEmpty())Text(tr(patches.status),color=MaterialTheme.colorScheme.primary)
        ActionGroup{
            ToggleRow(tr("Automatic patches"),patches.auto,patches::automatic)
            ToggleRow(tr("Wi-Fi only"),patches.wifi,patches::wifiOnly)
            if(patches.history.isNotBlank())ActionRow(Icons.Default.List,tr("Patch history")){history=!history}
        }
        if(history){
            Text(patches.history,style=MaterialTheme.typography.bodySmall)
            if(pack.number>0)OutlinedButton(enabled=idle,onClick={patches.rollback()}){Text(tr("Restore previous settings"))}
        }
        patches.pending?.let{result->
            if(patches.wifi && !software.onWifi())Text(tr("Waiting for Wi-Fi"))
            Button(enabled=idle && (!patches.wifi || software.onWifi()),onClick={software.applyPatch(true)}){Text(tr("Apply patch")+" · "+result.target.name.removeSuffix(".lmpatch"))}
        }
    }

    @Composable
    private fun UpdatesPanel(){
        var url by remember{mutableStateOf(updates.manifestUrl)}
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("App ${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE}")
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
        val key=if(type=="R&R")"highway" else "amenity"
        val filters=tags.joinToString(""){"&osm_tag="+URLEncoder.encode("$key:$it","UTF-8")}
        val response=JSONObject(fetch("$base/reverse?lat=${number(centre.lat)}&lon=${number(centre.lon)}&radius=12&limit=40$filters"))
        val features=response.getJSONArray("features")
        val matched=JSONArray()
        for(i in 0 until features.length()){
            val feature=features.getJSONObject(i)
            val properties=feature.optJSONObject("properties")?:continue
            if(properties.optString("osm_key")!=key || properties.optString("osm_value") !in tags)continue
            if(properties.optString("name").isBlank())properties.put("name",properties.optString("brand").ifBlank{type})
            matched.put(feature)
        }
        return parsePhoton(JSONObject().put("features",matched)).filter{place->place.point?.let{distance(centre,it)<=12.0}==true}
    }

    private fun fetchNearbyOverpass(around:String,type:String,tags:List<String>):List<Place>{
        val key=if(type=="R&R")"highway" else "amenity"
        val filter=tags.joinToString("|")
        val query="[out:json][timeout:12];nwr[\"$key\"~\"^($filter)$\"](around:$around);out center tags;"
        val elements=fetchOverpass(query).getJSONArray("elements")
        return (0 until elements.length()).mapNotNull{i->
            val e=elements.getJSONObject(i)
            val pos=e.optJSONObject("center")?:e
            val lat=pos.optDouble("lat");val lon=pos.optDouble("lon")
            if(!lat.isFinite()||!lon.isFinite()||abs(lat)>85||abs(lon)>180)null
            else {
                val tags=e.optJSONObject("tags")
                val label=tags?.optString("name").orEmpty().ifBlank{tags?.optString("brand").orEmpty()}.ifBlank{type}
                Place(label,GeoPoint(lat,lon),if(type=="R&R" && tags!=null)restServices(tags) else type,source="OpenStreetMap / Overpass")
            }
        }
    }

    private data class FuelChoice(val place:Place,val access:FuelAccess?,val seconds:Double?,val detour:Int?,val uTurn:Boolean=false)
    private var fuelChoices by mutableStateOf<List<FuelChoice>>(emptyList())
    private var automaticFuel by mutableStateOf<List<FuelChoice>>(emptyList())
    private var fuelHint by mutableStateOf<FuelHint?>(null)
    private var placeHint by mutableStateOf("")
    private var fuelScanAt=0L
    private var fuelScanKm=0.0
    @Volatile private var fuelGeneration=0
    private val fuelWorker=Executors.newSingleThreadExecutor()

    private fun clearFuel(){
        fuelGeneration++
        automaticFuel=emptyList()
        fuelHint=null
        fuelScanAt=0
    }

    private fun facilityCandidates(origin:GeoPoint,route:RouteProgress?,progress:Double,type:String):List<Place>{
        val samples=if(route==null)emptyList() else (0..15).map{
            route.remainingPath((progress+it).coerceAtMost(route.lengthKm),0.0).first()
        }.distinct()
        val around=if(samples.isEmpty())"12000,${number(origin.lat)},${number(origin.lon)}"
            else "1200,"+samples.joinToString(","){"${number(it.lat)},${number(it.lon)}"}
        val tags=facilityTags(type)
        val primary=runCatching{
            if(route!=null)fetchNearbyOverpass(around,type,tags) else fetchNearbyPhoton(origin,type,tags)
        }
        val stations=primary.getOrNull().orEmpty().ifEmpty{
            val backup=runCatching{if(route!=null)fetchNearbyPhoton(origin,type,tags) else fetchNearbyOverpass(around,type,tags)}
            if(primary.isFailure && backup.isFailure)throw java.io.IOException("Place providers unavailable")
            backup.getOrDefault(emptyList())
        }
        return stations.distinctBy(::placeKey).filter{place->
            if(route==null)true else route.project(place.point!!,progress-.1,progress+15)?.let{
                it.progressKm>progress && it.distanceKm<.8 && distance(it.point,place.point!!)<.8
            }==true
        }.sortedBy{place->route?.project(place.point!!,progress,progress+15)?.progressKm ?: distance(origin,place.point!!)}
    }

    private fun scanFuel(auto:Boolean){
        val gps=gpsLocation?.takeIf{if(guidance)freshLocation() && gpsAccuracy<=40 else availablePlanningLocation()}
        val destinationSearch=!auto && scope==Scope.DESTINATION && selected?.point!=null
        if(gps==null && guidance && !destinationSearch){
            if(!auto){facilityGeneration++;fuelChoices=emptyList();facilityStatus="Waiting for precise GPS"}
            return
        }
        val origin=if(destinationSearch)selected!!.point!! else gps?:map.center
        val type=if(auto)"Fuel" else facilityType
        val brand=brandFilter
        val scanRest=auto && option("restAhead")
        val scanGas=!auto || showFuel
        val route=if(guidance && guidanceReady && !passedDestination && arrivalMark==null && (auto || scope==Scope.ROUTE))tracker else null
        if(!auto && route==null && scope==Scope.ROUTE)scope=Scope.HERE
        val progress=trackedKm
        val targets=if(route!=null) (listOfNotNull(viaStop)+queuedStops+listOfNotNull(selected)).mapNotNull{it.point} else emptyList()
        val baseline=currentRemainingSeconds
        val spine=routeOptions.getOrNull(activeOption)?.nodes.orEmpty()
        val config=updates.config.osrm.trimEnd('/')
        val exclusions=listOfNotNull("toll".takeIf{avoidTolls},"motorway".takeIf{avoidHighways}).joinToString(",")
        val fix=lastGuidanceLocation
        val direction=if(guidance && fix!=null)rerouteDirection(fix.bearing.takeIf{fix.hasBearing()},fix.speed.takeIf{fix.hasSpeed()},
            fix.accuracy,SystemClock.elapsedRealtimeNanos()-fix.elapsedRealtimeNanos,
            fix.bearingAccuracyDegrees.takeIf{fix.hasBearingAccuracy()},targets.size) else ""
        val generation=if(auto)++fuelGeneration else ++facilityGeneration
        val requestedRoute=routeGeneration
        if(auto){fuelScanAt=SystemClock.elapsedRealtime();fuelScanKm=progress}
        else {facilityStatus="Checking road access…";fuelChoices=emptyList();facilityCentre=origin}
        fun current()=if(auto)generation==fuelGeneration else generation==facilityGeneration
        val executor=if(auto)fuelWorker else facilityWorker
        executor.execute{
            if(!current())return@execute
            val found=runCatching{if(scanGas)facilityCandidates(origin,route,progress,type) else emptyList()}
            val stopsAhead=if(scanRest && route!=null)runCatching{facilityCandidates(origin,route,progress,"R&R").take(1)}.getOrDefault(emptyList()) else emptyList()
            val candidates=found.getOrDefault(emptyList()).filter{!auto || brand.isBlank() || stationBrand(it.name)==brand}
            val choices=mutableListOf<FuelChoice>()
            for((index,place) in (stopsAhead+candidates.take(40)).withIndex()){
                if(!current())return@execute
                val fallback=FuelChoice(place,null,null,null)
                if(index>=4 || gps==null || destinationSearch){choices.add(fallback);continue}
                val result=runCatching{
                    val coordinates=(listOf(origin,place.point!!)+targets).joinToString(";"){"${number(it.lon)},${number(it.lat)}"}
                    val url="$config/route/v1/driving/$coordinates?steps=true&annotations=nodes&overview=false&geometries=geojson$direction"+
                        if(exclusions.isBlank())"" else "&exclude=$exclusions"
                    val response=JSONObject(fetch(url))
                    val option=response.getJSONArray("routes").getJSONObject(0)
                    val leg=option.getJSONArray("legs").getJSONObject(0)
                    val steps=leg.getJSONArray("steps")
                    val path=mutableListOf<GeoPoint>()
                    var exit=false
                    var uTurn=false
                    for(i in 0 until steps.length()){
                        val step=steps.getJSONObject(i)
                        val maneuver=step.getJSONObject("maneuver")
                        if(maneuver.optString("type")=="off ramp")exit=true
                        if(maneuver.optString("modifier")=="uturn")uTurn=true
                        val coords=step.getJSONObject("geometry").getJSONArray("coordinates")
                        for(j in 0 until coords.length()){
                            val pair=coords.getJSONArray(j)
                            path.add(GeoPoint(pair.getDouble(1),pair.getDouble(0)))
                        }
                    }
                    require(path.isNotEmpty() && distance(path.last(),place.point!!)<.09)
                    val branch=leg.roadNodes()
                    val access=if(route!=null && !uTurn && (!auto || sameApproach(spine,branch)))
                        fuelAccess(route,progress,path,place.point!!,exit) else null
                    val detour=if(route!=null && baseline>0)ceil((option.getDouble("duration")-baseline).coerceAtLeast(0.0)/60).toInt() else null
                    FuelChoice(place,access,leg.getDouble("duration"),detour,uTurn)
                }.getOrDefault(fallback)
                if(auto && index<stopsAhead.size){
                    val access=result.access
                    if(access!=null && (result.detour?:99)<=5)handler.post{
                        if(current() && !isDestroyed && requestedRoute==routeGeneration)
                            restHint=RoadNotice(Advisory.REST,access.km,place.name.take(24)+" "+place.detail.take(36))
                    }
                    continue
                }
                choices.add(result)
                if(auto && result.access!=null && (result.detour?:99)<=5){
                    val ready=choices.filter{it.access!=null && (it.detour?:99)<=5}
                    handler.post{if(current() && !isDestroyed)automaticFuel=ready}
                    if(ready.size>=2)break
                }
            }
            val sorted=if(route==null)choices.sortedBy{it.seconds?:Double.MAX_VALUE}
                else choices.sortedWith(compareBy<FuelChoice>{it.access==null}.thenBy{it.detour?:Int.MAX_VALUE}.thenBy{it.access?.km?:Double.MAX_VALUE})
            handler.post{
                if(!current() || isDestroyed)return@post
                if(route!=null && requestedRoute!=routeGeneration){
                    if(!auto && quickPanel=="Nearby")findFacilities()
                    return@post
                }
                if(auto)automaticFuel=sorted.filter{it.access!=null && (it.detour?:99)<=5}
                else{
                    fuelChoices=sorted
                    facilityStatus=when{
                        found.isFailure->"Facility services unavailable · retry"
                        sorted.isEmpty()->"No facilities found in available map data"
                        destinationSearch->"Near destination"
                        sorted.none{it.seconds!=null}->"Straight-line distance · access unverified"
                        route!=null->"Along route · estimated detour"
                        else->"Nearest · estimated driving time"
                    }
                }
            }
        }
    }

    private fun updateFuel(progress:Double,routeProgress:Double){
        if((!showFuel && !option("restAhead")) || !guidanceReady || navAlert!=NavAlert.NONE || stopArrived || !guidanceFollow){fuelHint=null;return}
        val now=SystemClock.elapsedRealtime()
        val passedLast=automaticFuel.isNotEmpty() && automaticFuel.none{it.access!!.km>progress}
        if(passedLast && now-fuelScanAt>=30000)automaticFuel=emptyList()
        if(fuelScanAt==0L || (passedLast && now-fuelScanAt>=30000) || (now-fuelScanAt>=60000 && progress-fuelScanKm>=1.5) || now-fuelScanAt>=300000)scanFuel(true)
        if(!showFuel){fuelHint=null;return}
        val choice=automaticFuel.filter{it.access!!.km>progress && (brandFilter.isEmpty() || stationBrand(it.place.name)==brandFilter)}.minByOrNull{it.access!!.km}
        val access=choice?.access
        val distance=if(access==null)0.0 else access.km-progress
        val turning=maneuvers.any{it.atKm-routeProgress in -.015.. .22 &&
            (it.junction!=null || it.type.lowercase(Locale.ROOT) in listOf("turn","roundabout","rotary","off ramp","fork","merge","end of road"))}
        fuelHint=if(choice!=null && access!=null && distance in .005..2.0 && !turning && gpsAccuracy<=25)
            FuelHint(choice.place.name,access,choice.detour?:0,fuelDistance(distance)) else null
    }

    @Composable
    private fun FuelBadge(hint:FuelHint,modifier:Modifier){
        val brand=when(stationBrand(hint.name)){
            "petronas"->R.drawable.fuel_petronas
            "petron"->R.drawable.fuel_petron
            "shell"->R.drawable.fuel_shell
            "caltex"->R.drawable.fuel_caltex
            else->null
        }
        val left=hint.access.side=="Left"
        Surface(modifier.size(48.dp).clickable{automaticFuel.firstOrNull{it.access==hint.access}?.let{chooseFacility(it,true)}},
            shape=RoundedCornerShape(12.dp),shadowElevation=4.dp,color=MaterialTheme.colorScheme.surface){
            Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                if(brand==null)Icon(painterResource(R.drawable.ic_fuel),hint.name,Modifier.size(22.dp))
                else Image(painterResource(brand),hint.name,Modifier.size(22.dp))
                Row(verticalAlignment=Alignment.CenterVertically){
                    if(left)FuelChevron(true)
                    Text(hint.distance.replace(" ",""),fontSize=10.sp,lineHeight=12.sp,maxLines=1,fontWeight=FontWeight.Bold)
                    if(!left)FuelChevron(false)
                }
            }
        }
    }

    private fun findFacilities(){
        resultIndex=-1
        facilityScroll=androidx.compose.foundation.lazy.LazyListState()
        scanFuel(false)
    }

    private fun describe(choice:FuelChoice):String{
        val a=choice.access
        val detour=choice.detour?.let{" · +$it min"}.orEmpty()
        val km=distance(facilityCentre?:map.center,choice.place.point!!)
        return when{
            a!=null -> fuelDistance((a.km-trackedKm).coerceAtLeast(0.0))+" "+tr("Ahead")+" · "+
                tr(if(a.exit)"Exit" else a.side?:"Access unverified")+detour
            choice.seconds!=null -> ceil(choice.seconds/60).toInt().toString()+" min"+when{
                choice.uTurn->" · "+tr("U-turn required")
                scope==Scope.ROUTE->" · "+tr("Access unverified")
                else->""
            }+detour
            else->number(km,1)+" km · "+tr("Straight-line distance · access unverified")
        }
    }
    private fun chooseFacility(choice:FuelChoice,isFuel:Boolean=facilityType=="Fuel"){
        if(!guidance){closePanels();selectDestination(choice.place,true);return}
        closeChange()
        placeHint=describe(choice)+if(isFuel && pumpSummary().isNotEmpty())" · "+pumpSummary()+" · "+tr("Weekly rates, not station quotes.") else ""
        proposedPlace=choice.place
    }
    @Composable
    private fun FacilitiesPanel(){
        LaunchedEffect(guidanceReady,arrivalMark,passedDestination){
            if(scope==Scope.ROUTE && (!guidanceReady || arrivalMark!=null || passedDestination)){
                scope=Scope.HERE
                findFacilities()
            }
        }
        Column(Modifier.fillMaxSize().padding(horizontal=16.dp)){
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                facilityTypes.forEach{type->FilterChip(facilityType==type,{facilityType=type;findFacilities()},label={Text(tr(type))})}
            }
            if(guidance)Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                Scope.entries.forEach{mode->
                    if(mode!=Scope.ROUTE || (guidanceReady && !passedDestination && arrivalMark==null))
                        FilterChip(scope==mode,{scope=mode;findFacilities()},label={Text(tr(mode.label))})
                }
            }
            Row(verticalAlignment=Alignment.CenterVertically){
                Text(tr(facilityStatus),Modifier.weight(1f),style=MaterialTheme.typography.labelMedium)
                TextButton(onClick={findFacilities()}){Text(tr("Refresh"))}
            }
            if(facilityStatus=="Checking road access…")LinearProgressIndicator(Modifier.fillMaxWidth())
            LazyColumn(Modifier.weight(1f),state=facilityScroll){
                if(facilityType=="Fuel" && option("fuelRates"))item{
                    ActionRow(Icons.Default.Info,tr("Fuel prices"),pumpSummary().ifEmpty{tr("Current prices unavailable")}){panel("Fuel prices")}
                }
                items(fuelChoices.size){index->
                    val choice=fuelChoices[index]
                    val place=choice.place
                    ListItem(headlineContent={Text("${index+1}. ${place.name}")},
                        supportingContent={Text(describe(choice))},
                        colors=ListItemDefaults.colors(containerColor=if(index==resultIndex)MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface),
                        modifier=Modifier.clickable{focusResult(index,place)},
                        trailingContent={TextButton(enabled=!changeBusy,onClick={chooseFacility(choice)}){
                            Text(tr(if(guidance)"Options" else "Route"))
                        }})
                }
                if(facilityType=="R&R")item{TextButton(onClick={panel("R&R");findRest()}){Text(tr("Rest & service areas"))}}
            }
        }
    }

    @Composable
    private fun BoxScope.RouteDetails(){
        val active=currentMode=="Guidance"
        val progress=tracker?.let{if(it.lengthKm>0)trackedKm/it.lengthKm*routeLengthKm else 0.0}?:0.0
        val steps=if(active)routeDetails.filter{it.atKm>=progress-.012}.take(3) else routeDetails
        LaluanSheet(tr(if(active)"Upcoming turns" else "Route steps"),::tr,
            {routeStepsOpen=false;sheetExpanded=false},expanded=sheetExpanded,resize={sheetExpanded=it}){
            Column(Modifier.padding(horizontal=16.dp)){
                LazyColumn(Modifier.weight(1f)){
                    item {
                        if(active && viaStop==null && queuedStops.isEmpty() && arrivalMark==null)
                            TextButton(onClick={routeStepsOpen=false;markArrival()}){Text(tr("Mark arrived"))}
                        if(active && navAlert!=NavAlert.NONE)Text(tr(navAlert.detail),color=MaterialTheme.colorScheme.error)
                        viaStop?.let{Text("Via ${it.name} · $stopEstimate",style=MaterialTheme.typography.labelMedium)}
                        if(active && viaStop!=null && !stopArrived)TextButton(onClick={
                            routeStepsOpen=false;openStops()
                        }){Text(tr("Manage stops"))}
                    }
                    items(steps){step->
                        ListItem(headlineContent={Text(Language.instruction(uiLanguage(),step.instruction))},supportingContent={Text(if(active)"${((step.atKm-progress).coerceAtLeast(0.0)*1000).roundToInt()} m ahead" else step.distance)},leadingContent={Surface(color=ComposeColor(0xFF13464B),shape=RoundedCornerShape(12.dp)){ManeuverArrow(step.symbol,Modifier.size(44.dp))}},modifier=Modifier.clickable{step.point?.let{if(active){leaveFollow()};map.focus(it,16);routeStepsOpen=false}})
                        HorizontalDivider()
                    }
                }
                if(active)TextButton(enabled=navAlert==NavAlert.NONE && !passedDestination && voiceEnabled && speechReady,onClick={say(guidanceLabel.text)}){Text(tr("Replay voice guidance"))}
                else Button(onClick={routeStepsOpen=false;cancelCountdown();startGuidance()},modifier=Modifier.fillMaxWidth()){Text(tr("Start navigation"))}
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
                        leadingContent={Icon(Icons.Default.Place,null)},trailingContent={if(currentMode=="Guidance" && place.point!=null)Text(tr("Options"),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary) else Icon(Icons.Default.ArrowForward,"Directions")},
                        modifier=Modifier.clickable{
                            if(currentMode=="Guidance"){
                                if(place.point!=null){closeChange();proposedPlace=place} else toast("Mapped coordinates unavailable")
                            }else if(place.point!=null)selectDestination(place,true)
                            else{quickPanel=null;showMode("Navigation");searchPlaces(place.name)}
                        })
                    HorizontalDivider()
                }
                if(currentMode!="Guidance")item{TextButton(onClick={if(query.isNotBlank()){quickPanel=null;showMode("Navigation");searchPlaces(query)}}){Text("Search map by name")}}
                item{TextButton(onClick={productLink("https://www.plus.com.my/our-facilities/")}){Text("PLUS directory")}}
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
        val warnings=activeWeather()
        LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            item{Text(tr("Live road information"),style=MaterialTheme.typography.titleMedium)}
            item{SourceCard("LLM",tr("Toll calculator"),"LLM"){productLink("https://www.llm.gov.my/")}}
            item{SourceCard("KLCC",tr("Available parking bays"),"KLCC Parking"){productLink("https://klccparking.com.my/")}}
            item{SourceCard("AwAS",tr("Camera locations"),"JPJ"){productLink("https://www.jpj.gov.my/pusat-media-3/informasi-perkhidmatan-jpj/penguatkuasaan/lokasipenguatkuasaankameraawas/")}}
            item{SourceCard("Public InfoBanjir",tr("Flood warnings"),"JPS"){productLink("https://publicinfobanjir.water.gov.my/")}}
            item{SourceCard("JKR",tr("Road closures"),"MyGovernment"){productLink("https://www.malaysia.gov.my/my/digital-services/semakan-maklumat-bencana-jalan-raya")}}
            item{
                TextButton(onClick={loadWeather()}){Text("MET Malaysia · "+tr("Weather warnings"))}
                Text(feedTime(Feed.WARNINGS))
                if(fresh(Feed.WARNINGS) && activeWeather().isEmpty())Text(tr("No active warnings returned"))
            }
            items(warnings.size){i->warnings.getOrNull(i)?.let{
                Text(it.title+" · "+it.until.toString().replace("T"," "),fontWeight=FontWeight.Bold)
                Text(it.text,style=MaterialTheme.typography.bodySmall)
            }}
            item{SourceCard("LLM","Malaysian Highway Authority","Official traffic page"){open("https://www.llm.gov.my/awam/traffic")}}
            item{SourceCard("PLUS","Expressway advisories","Official updates"){open("https://www.plus.com.my/")}}
            item{OutlinedButton(onClick={dial("1800887752")}){Text("Traffic hotline 1800-88-7752")}}
        }
    }

    @Composable
    private fun SourceCard(title:String,detail:String,actionLabel:String,action:()->Unit){
        ElevatedCard(Modifier.fillMaxWidth()){
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                Text(tr(title),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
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
                        (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(tr("Location"),"${number(point.lat)}, ${number(point.lon)}"))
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
                    IconButton(onClick={if(web.canGoBack())web.goBack() else closeSource()}){Icon(Icons.Default.ArrowBack,tr("Back"))}
                    Text(sourceUrl.toUri().host.orEmpty(),Modifier.weight(1f),maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.labelMedium)
                    IconButton(onClick={web.reload()}){Icon(Icons.Default.Refresh,tr("Retry"))}
                    IconButton(onClick={val url=web.url?:sourceUrl;if(allowedSource(url))startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_TEXT,url)},null))}){Icon(Icons.Default.Share,tr("Share"))}
                    IconButton(onClick={external(web.url?:sourceUrl)}){
                        Text("↗",fontSize=24.sp,modifier=Modifier.semantics{contentDescription=tr("Open externally")})
                    }
                    IconButton(onClick={closeSource()}){Icon(Icons.Default.Close,tr("Close"))}
                }
                if(sourceStatus.isNotEmpty())Text(sourceStatus,Modifier.padding(horizontal=12.dp,vertical=6.dp),style=MaterialTheme.typography.labelSmall)
                AndroidView(factory={web},modifier=Modifier.fillMaxWidth().weight(1f))
            }
        }
    }

    }

    private fun resetRouteResult(){resetRoadInfo();routeOptions=emptyList();activeOption=0;routeDetails=emptyList();nextSignal=null;map.setSignals(emptyList(),emptyList());map.setManeuvers(emptyList());routeSignalNodeIds=emptySet();clearJunctionHint();pendingRoute=null;routeGeneration++;routeBusy=false;routeSummary="";maneuvers=emptyList();routeLengthKm=0.0;routeDurationSeconds=0.0;map.route=emptyList();map.remainingRoute=null;map.guidancePosition=null;map.routeUncertain=false;map.approach=null;tracker=null;travelSteps=emptyList();trackedKm=0.0;trackedFixAt=0L;map.renderRoute()}
    private fun clearRoute(){searchMap=false;cancelCountdown();stopAtKm=null;stopEstimate="";resetRouteResult();if(!manualOrigin)routeOrigin=null;selected=null;map.destination=null;map.renderRoute()}
    private fun selectDestination(place: Place, calculate: Boolean=false,preferUsual:Boolean=true) {
        showSummary(null)
        if(assignPlace!=null && place.point!=null){beginPin(place);return}
        returningToCar=null;markerSelected=null;closePanels();cancelCountdown();resumePreview=false;if(currentMode!="Navigation"){manualOrigin=false;routeOrigin=null;routeUsesGps=false};viaStop=null;queuedStops=emptyList();stopArrived=false
        if(!manualOrigin){routeOrigin=null;sharedOriginName=null}
        searchDraft=place.name;searchQuery=place.name;searchResults=emptyList();searchStatus="";searchGeneration++;searchBusy=false
        selected=place;resetRouteResult();map.destination=place.point;map.renderRoute();hideKeyboard();showMode("Navigation")
        if(calculate && place.point!=null)calculateRoute(place,preferUsual=preferUsual)
    }
    private fun searchPlaces(query: String,detailed:Boolean=false,force:Boolean=false) {
        val term=query.trim();if(term.isBlank())return
        if(searchBusy && term==searchQuery && !force)return
        clearRoute();searchGeneration++
        searchQuery=term;searchDraft=term
        val parsedShare=if(SharedDestination.appearsToBeLocation(term))SharedDestination.parse(term)else null
        if(parsedShare?.start!=null){openShared(parsedShare);return}
        directPlace(term)?.let{searchResults=listOf(it);searchBusy=false;searchStatus="Exact coordinate area · confirm pin";return}
        if(containsLink(term) && parsedShare==null){
            searchResults=emptyList();searchBusy=false;searchStatus=tr("Share the location from Maps or enter a place name")
            return
        }
        val reference=gpsLocation?.takeIf{availablePlanningLocation()}
        val addressQuery=PlaceSearch.address(term)
        val biasAddress=addressQuery!=null && addressQuery.city==null && addressQuery.postcode==null && addressQuery.state==null && addressQuery.district==null
        if(!detailed && manualAddress(term)!=null){
            searchGeneration++;searchResults=emptyList();searchStatus=tr("User confirmed");searchBusy=false;return
        }
        val localSearch=reference!=null && addressQuery==null && PlaceSearch.postcode(term)==null && !term.contains(',')
        val bias=if(localSearch || biasAddress)searchBias() else ""
        val bounds=if(localSearch) {
            checkNotNull(reference)
            val lat=reference.lat
            val lon=reference.lon
            "&bbox="+listOf(lon-.11,lat-.11,lon+.11,lat+.11).joinToString(","){number(it,3)}
        }else ""
        val cacheKey=term.lowercase(Locale.US)+"|"+bias+"|"+detailed
        if(!force)searchCache[cacheKey]?.let{searchResults=it;searchStatus=if(localSearch)"Nearby first · straight-line distance" else "Best match first";searchBusy=false;return}
        val code=PlusCode.parse(term)
        val shared=parsedShare
        searchBusy=true;searchResults=emptyList();searchStatus="Searching mapped places…";val generation=++searchGeneration
        searchWorker.execute{
            try{
                if(generation!=searchGeneration)return@execute
                val results=if(shared!=null && shared.point==null){
                    val result=if(shared.link!=null)try{SharedDestination.expand(shared)}catch(_:Exception){null}else shared
                    if(result?.start!=null){
                        handler.post{if(generation==searchGeneration && !isDestroyed){searchBusy=false;openShared(result)}}
                        return@execute
                    }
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
                    val address=addressQuery
                    if(address!=null){
                        val params=listOfNotNull("street" to address.street,address.house?.let{"housenumber" to it},address.postcode?.let{"postcode" to it},address.city?.let{"city" to it},address.state?.let{"state" to it},address.district?.let{"district" to it}).joinToString("&"){(k,v)->"$k=${URLEncoder.encode(v,"UTF-8")}"}
                        val base=updates.config.photon.trimEnd('/').removeSuffix("/api")
                        val precise=try{parsePhoton(JSONObject(fetch("$base/structured?$params&countrycode=MY&limit=30$bias")))}catch(_:Exception){emptyList()}
                        val initial=if(precise.any{score(term,it)?.let{rank->rank<3}==true})precise
                        else{
                            waitSearchRate();if(generation!=searchGeneration)return@execute
                            val roadQuery=listOfNotNull(address.street,address.district,address.postcode,address.city,address.state).joinToString(" ")
                            (precise+runCatching{fetchPhoton(roadQuery,bias)}.getOrDefault(emptyList())).distinctBy(::placeKey)
                        }
                        if(detailed && option("deepAddress"))deeper(term,address,initial,reference,generation) else initial
                    }else{
                        val normalized=PlaceSearch.normalizedQuery(term)
                        val nearby=if(bounds.isNotEmpty())runCatching{fetchPhoton(normalized,bias+bounds)}.getOrDefault(emptyList()) else emptyList()
                        if(nearby.any{score(term,it)?.let{rank->rank<=1}==true})nearby
                        else {
                            if(bounds.isNotEmpty())waitSearchRate()
                            if(generation!=searchGeneration)return@execute
                            fetchPhoton(normalized,bias)
                        }
                    }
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
                        else->if(localSearch)"Nearby first · straight-line distance" else "Best match first"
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
        val best=runCatching{lm.getProviders(true)}.getOrDefault(emptyList()).mapNotNull{provider->try{lm.getLastKnownLocation(provider)}catch(_:SecurityException){null}}
            .filter{GeoPoint(it.latitude,it.longitude).valid && it.hasAccuracy() && it.accuracy in 0f..2000f && now-it.elapsedRealtimeNanos in 0L..600_000_000_000L}
            .minByOrNull{it.accuracy+(now-it.elapsedRealtimeNanos)/1_000_000_000.0*2}
        if(best!=null && (!availablePlanningLocation() || (best.elapsedRealtimeNanos/1_000_000L>gpsFixAt && (best.accuracy<=gpsAccuracy || !freshLocation() && best.accuracy<=40f)))){
            gpsLocation=GeoPoint(best.latitude,best.longitude);gpsFixAt=best.elapsedRealtimeNanos/1_000_000L;gpsAccuracy=best.accuracy;map.gps=gpsLocation
        }
    }

    private fun distanceBasis() = when {
        freshLocation() -> "current location"
        gpsLocation!=null -> "last known location"
        else -> "map centre"
    }

    private fun originLabel(): String = when {
        manualOrigin && sharedOriginName!=null -> "Shared start · "+sharedOriginName
        manualOrigin || (routeOrigin!=null && !routeUsesGps) -> routeOrigin?.let { "Map centre · ${number(it.lat,4)}, ${number(it.lon,4)}" } ?: "Map centre"
        routeOrigin!=null && routeUsesGps -> if(routeOriginApproximate)"Approximate start · ±${routeOriginAccuracy.roundToInt()} m" else "GPS start · ±${routeOriginAccuracy.roundToInt()} m"
        freshLocation() -> "Current location · ±${gpsAccuracy.roundToInt()} m"
        availablePlanningLocation() -> "Last known location · ±${gpsAccuracy.roundToInt()} m"
        pendingLocation -> "Finding current location…"
        else -> "Current location required"
    }

    private var quietLocation=false
    private fun requestLocation(silent:Boolean=false){
        if(!hasLocationPermission()){
            if(silent)return
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION),1)
            return
        }
        if(pendingLocation)return
        updateLastKnownLocation()
        quietLocation=silent
        lastLocationAttempt=SystemClock.elapsedRealtime()
        val lm=getSystemService(LOCATION_SERVICE) as LocationManager
        val fine=checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
        val providers=lm.getProviders(true).filter { (fine && it==LocationManager.GPS_PROVIDER) || it==LocationManager.NETWORK_PROVIDER }
        if(providers.isEmpty()){locationFailed("Enable location services.");return}
        pendingLocation=true;bestLocation=null;if(!silent)locationLabel.text="Finding location…"
        val listener=object:LocationListener{
            override fun onLocationChanged(location:Location){
                if(!pendingLocation || locationListener!==this)return
                val age=SystemClock.elapsedRealtimeNanos()-location.elapsedRealtimeNanos
                if(age !in 0L..15_000_000_000L || !location.hasAccuracy() || location.accuracy !in 0f..2000f ||
                    !GeoPoint(location.latitude,location.longitude).valid)return
                if(bestLocation==null || location.accuracy<bestLocation!!.accuracy)bestLocation=location
                if(!fine || location.accuracy<=40f || (silent && location.accuracy<=1000f && (location.accuracy<gpsAccuracy || !freshLocation())) || (pendingRoute!=null && location.accuracy<=2000f))receiveLocation(location)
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
        if(currentMode!="Navigation" && !quietLocation)toast(message)
    }

    private fun receiveLocation(location:Location){
        finishLocation()
        val p=GeoPoint(location.latitude,location.longitude)
        gpsLocation=p
        gpsFixAt=location.elapsedRealtimeNanos/1_000_000L
        gpsAccuracy=location.accuracy
        map.gps=p
        if(!quietLocation && sharedRoute==null && arrivalSummary==null && quickPanel!="Last parking" && map.route.isEmpty() && !manualOrigin && currentMode!="AdjustPin" && currentMode!="Navigation")map.focus(p,14) else map.renderRoute()
        locationLabel.text="Location acquired · ±${location.accuracy.toInt()} m"
        val waiting=pendingRoute
        pendingRoute=null
        if(waiting!=null && selected==waiting && currentMode=="Navigation" && !manualOrigin){if(availablePlanningLocation())calculateRoute(waiting)else routeSummary="Destination selected. Location is too uncertain for route planning."}
        else if(currentMode in listOf("SOS","R&R"))showMode(currentMode)
    }

    private fun finishLocation(){locationListener?.let{(getSystemService(LOCATION_SERVICE) as LocationManager).removeUpdates(it)};locationListener=null;pendingLocation=false;bestLocation=null}
    override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<String>,grantResults:IntArray){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults)
        if(requestCode==73)setOption("notifyTrip",grantResults.firstOrNull()==PackageManager.PERMISSION_GRANTED)
        if(requestCode==3 && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED)resumeTrip()
        if(requestCode==1){
            if(hasLocationPermission())requestLocation() else locationFailed("Location permission declined. Enable location to calculate a route.")
        }else if(requestCode==2){
            if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED)
                startGuidance(restoring=resumeGuidance&&currentMode=="Guidance")
            else {
                if(currentMode=="Guidance"){restoreGuidancePending=false;discardTrip();showMode("Map")}
                toast("Enable precise location to follow a route.")
            }
        }
    }
    private fun fetch(url:String):String {val c=URL(url).openConnection() as HttpURLConnection;c.connectTimeout=9000;c.readTimeout=18000;c.setRequestProperty("User-Agent","LaluanMY/${BuildConfig.VERSION_NAME} (Android personal prototype)");return try{if(c.responseCode!=200)throw IllegalStateException("HTTP ${c.responseCode}");c.inputStream.bufferedReader().use{it.readText()}}finally{c.disconnect()}}
    private fun distance(a:GeoPoint,b:GeoPoint):Double {val dlat=Math.toRadians(b.lat-a.lat);val dlon=Math.toRadians(b.lon-a.lon);val h=sin(dlat/2).pow(2)+cos(Math.toRadians(a.lat))*cos(Math.toRadians(b.lat))*sin(dlon/2).pow(2);return 6371*2*asin(sqrt(h.coerceIn(0.0,1.0)))}
    private fun restServices(tags:JSONObject):String {
        val names=mapOf("fuel" to "Fuel","toilets" to "WC","charging_station" to "EV","atm" to "ATM",
            "food_court" to "Food","restaurant" to "Food","prayer_room" to "Surau","surau" to "Surau","touch_n_go" to "TnG","parking" to "P")
        return names.filterKeys{tags.optString(it)=="yes"}.values.distinct().joinToString(" · ")
    }
    private fun findRest(){if(restBusy)return;val centre=gpsLocation?:map.center;restLastCentre=centre;restLastAt=System.currentTimeMillis();restBusy=true;restStatus="Searching nearby OpenStreetMap rest areas…";if(currentMode!="Guidance" && quickPanel==null)showMode("R&R")
        worker.execute { try {val q="[out:json][timeout:12];nwr[\"highway\"~\"^(services|rest_area)$\"](around:25000,${number(centre.lat)},${number(centre.lon)});out center tags;";val arr=fetchOverpass(q).getJSONArray("elements");val items=mutableListOf<Place>();for(i in 0 until arr.length()){val e=arr.getJSONObject(i);val tags=e.optJSONObject("tags")?:continue;val name=tags.optString("name");if(name.isBlank())continue;val pos=e.optJSONObject("center")?:e;val lat=pos.optDouble("lat");val lon=pos.optDouble("lon");if(!lat.isFinite()||!lon.isFinite())continue;val p=GeoPoint(lat,lon);items.add(Place(name,p,"${number(distance(centre,p),1)} km straight-line from search location "+restServices(tags)))};val result=items.distinctBy{it.name+it.point}.sortedBy{distance(centre,it.point!!)}.take(30);runOnUiThread{restBusy=false;restStops=result;restStatus=if(result.isEmpty())"No named areas returned · saved search directory" else "${result.size} areas · OpenStreetMap data";if(currentMode=="R&R")showMode("R&R")}}catch(_:Exception){runOnUiThread{restBusy=false;restStops=emptyList();restStatus="Nearby search unavailable · saved search directory";if(currentMode=="R&R")showMode("R&R")}} }
    }


    private fun continueTrip(){
        if(viaStop==null)return
        editStops(queuedStops)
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

    private val live by lazy{LiveRepository(this)}
    private var roadAlerts by mutableStateOf<List<RoadNotice>>(emptyList())
    private var conditions by mutableStateOf(LocalConditions())
    private var liveClock by mutableLongStateOf(0L)
    private fun enabledFeeds()=buildSet{
        if(option("forecast"))add(Feed.FORECAST)
        if(option("rainWarnings"))add(Feed.WARNINGS)
        if(option("waterLevels") || option("forecast") || option("rainWarnings") || option("floodAlerts"))add(Feed.WATER)
        if(option("floodAlerts"))add(Feed.FLOOD)
        if(option("rates"))add(Feed.TOLLS)
        if(option("fuelRates"))add(Feed.FUEL)
    }
    private fun fresh(feed:Feed):Boolean{
        liveClock
        return live.states[feed]?.fresh(feed,System.currentTimeMillis())==true
    }
    private fun forecastText(raw:String)=forecastTerms(raw).joinToString(" · "){tr(it)}
    private fun refreshLive(){
        liveClock=System.currentTimeMillis()
        live.refresh(enabledFeeds(),true,true)
    }

    @Composable private fun LiveEffects(){
        LaunchedEffect(screenResumed,live.fuel,preferenceRevision,guidance,currentMode,quickPanel,countdown,liveClock){
            if(screenResumed && !guidance && currentMode=="Map" && quickPanel==null && countdown==null &&
                !commutePending && idleMap() && option("weeklyFuel",false)){
                val rows=currentWeeks()
                val change=weekChange(rows,fuelSelection())
                if(change!=null && change!=0){
                    val key=rows.first().date.toEpochDay()
                    if(settings.getLong("fuelSeenDate",0L)<key){
                        settings.edit{putLong("fuelSeenDate",key)}
                        toast(pumpSummary()+" · "+tr("Weekly change")+" "+(if(change>0)"+" else "−")+kotlin.math.abs(change).priceText())
                    }
                }
            }
        }
        LaunchedEffect(screenResumed,preferenceRevision){
            while(screenResumed){
                liveClock=System.currentTimeMillis()
                live.refresh(enabledFeeds(),option("autoLive"))
                kotlinx.coroutines.delay(30000)
            }
        }
        liveClock
        val current=gpsLocation?.takeIf{(if(guidance)freshLocation() else availablePlanningLocation()) && gpsAccuracy in 0f..250f}
        val cell=current?.let{(it.lat*500).roundToInt() to (it.lon*500).roundToInt()}
        LaunchedEffect(screenResumed,cell,arrivalMark,tracker,liveClock,live.states.toMap(),preferenceRevision,selected?.point,routeDurationSeconds,guidance){
            if(!screenResumed)return@LaunchedEffect
            val now=malaysiaTime()
            val points=mutableListOf<Triple<String,GeoPoint,java.time.LocalDateTime>>()
            current?.let{points.add(Triple("Current location",it,now))}
            val duration=if(guidance && currentRemainingSeconds>0 && trackedFixAt!=0L)currentRemainingSeconds else routeDurationSeconds
            if(duration>0 && arrivalMark==null){
                tracker?.let{path->
                    val fraction=if(path.lengthKm>0)trackedKm/path.lengthKm else 0.0
                    val midpoint=midpointSeconds(duration,fraction,routeLengthKm,travelSteps)
                    path.remainingPath((trackedKm+path.lengthKm)/2,0.0).firstOrNull()?.let{
                        points.add(Triple("Along route",it,now.plusSeconds(midpoint)))
                    }
                }
                selected?.point?.let{points.add(Triple("Destination",it,now.plusSeconds(duration.toLong())))}
            }
            val feeds=enabledFeeds()
            val stations=live.levels
            val forecasts=if(Feed.FORECAST in feeds && fresh(Feed.FORECAST))live.forecast else emptyList()
            val warnings=if(Feed.WARNINGS in feeds && fresh(Feed.WARNINGS))live.alerts.map{it.localized(uiLanguage()=="ms")} else emptyList()
            val floods=if(Feed.FLOOD in feeds && fresh(Feed.FLOOD))live.floods else emptyList()
            val water=option("waterLevels") && fresh(Feed.WATER)
            conditions=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default){
                localConditions(points,now,stations,forecasts,warnings,floods,water)
            }
        }
    }

    private fun activeTiles():List<RoadNotice>{
        val items=mutableListOf<RoadNotice>()
        if(guidance){
            if(navAlert in listOf(NavAlert.GPS_WEAK,NavAlert.GPS_LOST))
                items.add(RoadNotice(Advisory.GPS,0.0,tr(navAlert.detail)))
            if(navAlert==NavAlert.NETWORK)items.add(RoadNotice(Advisory.NETWORK,0.0,tr(navAlert.detail)))
            if(navAlert==NavAlert.NONE && arrivalMark==null)items.addAll(roadAlerts.filter{enabledAlert(it.type)})
            if(arrivalMark!=null && !parkedHere && parkingList.isNotEmpty())items.add(RoadNotice(Advisory.PARKING,0.0,parkingList.size.toString()))
        }
        conditions.water.firstOrNull()?.let{(s,km)->items.add(RoadNotice(Advisory.WATER,km,"JPS · "+s.name+" · "+s.level))}
        conditions.zones.forEach{zone->
            val info=tr(zone.section)+" · "+zone.district+" · "+zone.whenAt.format(shortTime)
            if(zone.flood!=null)items.add(RoadNotice(Advisory.FLOOD,0.0,"JPS · "+info))
            if(zone.warning!=null)items.add(RoadNotice(Advisory.WEATHER,0.0,"MET · "+info))
            val raw=zone.prediction?.period(zone.whenAt.hour).orEmpty()
            val label=forecastLabel(raw)
            if(label=="Thunderstorms" || label=="Rain forecast")items.add(RoadNotice(Advisory.RAIN,0.0,"MET · "+info+" · "+forecastText(raw)))
        }
        return orderedAlerts(items)
    }
    private fun enabledAlert(type:Advisory)=when(type){
        Advisory.TOLL,Advisory.PAID->option("tollAlerts")
        Advisory.WORKS,Advisory.CLOSED->option("roadChanges")
        Advisory.CAMERA,Advisory.RED->option("mappedCameras")
        Advisory.SPEED,Advisory.LIMIT->option("speedSigns")
        Advisory.REST->option("restAhead")
        else->true
    }
    private fun tileLabel(item:RoadNotice)=when(item.type){
        Advisory.WATER->"JPS"
        Advisory.WEATHER,Advisory.RAIN->"MET"
        Advisory.FLOOD->"JPS"
        Advisory.PARKING->item.detail
        Advisory.GPS->"GPS"
        Advisory.SPEED->roadLimit?.toString().orEmpty()
        Advisory.LIMIT->item.detail.substringBefore(" ")
        else->if(item.distance>0)turnDistance(item.distance).replace(" ","") else ""
    }
    private fun openLive(){cancelCountdown();panel("Drive Hub",false)}

    @Composable private fun DriveRail(space:androidx.compose.ui.unit.Dp,wide:Boolean){
        preferenceRevision
        val alerts=activeTiles()
        val hidden=hideTools && !toolsRevealed && guidanceFollow
        val buttons=if(hidden)1 else if(navAlert==NavAlert.NETWORK || navAlert==NavAlert.OFF_ROUTE)4 else 3
        val rows=((space.value+5)/53).toInt().coerceAtLeast(1)
        val single=!wide && rows>=buttons+minOf(4,alerts.size)
        val (shown,extra)=tilesFor(if(single)rows-buttons else rows,alerts)
        @Composable fun badges(){
            shown.forEach{item->
                AlertTile(item.type,tileLabel(item),tr(item.type.title)+" "+item.detail){
                    hubDestination(alertDestination(item.type))
                }
            }
            if(extra>0)AlertTile(null,"+$extra",tr("Navigation alerts")){panel("Route alerts")}
        }
        @Composable fun controls(){QuickMenuPill();GuidanceButtons()}
        val gap=Arrangement.spacedBy(5.dp)
        if(single)Column(verticalArrangement=gap){badges();controls()}
        else if(rows>=buttons)Row(horizontalArrangement=gap){
            Column(verticalArrangement=gap){badges()}
            Column(verticalArrangement=gap){controls()}
        }else if(rows==1)Row(horizontalArrangement=gap){badges();QuickMenuPill()}
        else Column(verticalArrangement=gap,horizontalAlignment=Alignment.End){
            Row(horizontalArrangement=gap){controls()}
            Row(horizontalArrangement=gap){badges()}
        }
    }
    private fun feedTime(f:Feed):String{
        val state=live.states[f]?:return "—"
        liveClock
        val age=(System.currentTimeMillis()-state.time)/60000L
        val time=if(state.time>0)java.time.Instant.ofEpochMilli(state.time).atZone(java.time.ZoneId.of("Asia/Kuala_Lumpur")).format(shortTime) else "—"
        return when{
            state.busy->"…"
            f==Feed.TOLLS && state.time==0L && live.tariffs.isNotEmpty()->tr("Built-in rates")
            state.time==0L && state.failed->tr("Unavailable")
            f==Feed.FUEL && currentWeeks().isEmpty()->tr("Current prices unavailable")
            f==Feed.FUEL->(if(state.failed)tr("Refresh failed")+" · " else "")+tr("Fetched at")+" "+time
            state.time>0L && !fresh(f)->tr("Outdated")+" · "+time
            state.time<=0L->"—"
            else->(if(state.failed)tr("Refresh failed")+" · " else "")+when(age){
                0L->tr("Fetched just now")
                in 1L..59L->tr("Fetched # min ago").replace("#",age.toString())
                else->tr("Fetched at")+" "+time
            }
        }
    }
    @Composable private fun LiveStrip(){
        preferenceRevision
        if(!option("liveStrip"))return
        val here=conditions.zones.firstOrNull{it.section=="Current location"}
        val day=here?.prediction
        val enabled=enabledFeeds()
        if(enabled.isEmpty())return
        Surface(modifier=Modifier.padding(start=12.dp,end=12.dp,bottom=4.dp).clickable{openLive()},
            shape=RoundedCornerShape(9.dp),color=MaterialTheme.colorScheme.surface.copy(alpha=.95f),shadowElevation=1.dp){
            Row(Modifier.padding(horizontal=7.dp,vertical=3.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
                @Composable fun mark(type:Advisory,label:String){
                    DriveGlyph(type,MaterialTheme.colorScheme.primary,Modifier.size(19.dp,16.dp))
                    Text(label,fontSize=11.sp,lineHeight=15.sp,maxLines=1)
                }
                if(Feed.FORECAST in enabled || Feed.WARNINGS in enabled)
                    mark(Advisory.RAIN,"MET "+(if(day==null)"—" else day.low.toString()+"–"+day.high+"°")+(if(here?.warning!=null)" !" else ""))
                if(option("waterLevels") || Feed.FLOOD in enabled)
                    mark(Advisory.WATER,"JPS "+(if(conditions.water.isNotEmpty() || here?.flood!=null)"!" else if(here!=null && fresh(Feed.WATER) && (Feed.FLOOD !in enabled || fresh(Feed.FLOOD)))"·" else "—"))
                val price=pumpSummary()
                if(price.isNotEmpty() && here?.warning==null && here?.flood==null && conditions.water.isEmpty()){
                    Icon(painterResource(R.drawable.ic_fuel),tr("Fuel prices"),Modifier.size(15.dp))
                    Text(price,Modifier.weight(1f,fill=false),fontSize=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                Icon(Icons.Default.Info,tr("Drive Hub"),Modifier.size(14.dp))
            }
        }
    }
    @Composable private fun LiveSettings(page:String){
        preferenceRevision
        when(page){
            "Smart search"->{
                SmartSwitch("deepAddress",tr("Deep search"))
                SmartSwitch("streetLookup","Nominatim · "+tr("Street lookup"))
                SmartSwitch("estimateAddress",tr("Estimate missing numbers"))
                SmartSwitch("houseNumbers",tr("House numbers"))
                SmartSwitch("rememberAddress",tr("Save confirmed pins on this phone"),false)
                TextButton(onClick={clearDoors()}){Text(tr("Clear saved pins"))}
                Text("Deep search checks nearby OpenStreetMap addresses. An estimate needs confirmation. Zoom in to see mapped numbers.",style=MaterialTheme.typography.bodySmall)
            }
            "Navigation alerts"->{
                SmartSwitch("tripBrief",tr("Trip briefing"))
                if(option("tripBrief"))SmartSwitch("speakBrief",tr("Read briefing aloud"),false)
                SmartSwitch("speedSigns",tr("Road speed limits"))
                SmartSwitch("mappedCameras",tr("Mapped camera reminders"))
                SmartSwitch("restAhead",tr("Rest areas ahead"))
                SmartSwitch("roadChanges",tr("Mapped road changes"))
                SmartSwitch("tollAlerts",tr("Toll plaza"))
                SmartSwitch("rainWarnings",tr("District weather warnings"))
                SmartSwitch("floodAlerts",tr("Flood forecast"))
                SmartSwitch("waterLevels",tr("Water level"))
                Text("GPS and route status stay visible. Map reminders are advisory. Always follow local signs.",style=MaterialTheme.typography.bodySmall)
            }
            else->Information()
        }
    }

    @Composable private fun WeatherCard(z:DistrictForecast){
        val color=when(pack.accent){
            "teal"->ComposeColor(0xFF105953)
            "indigo"->ComposeColor(0xFF374776)
            else->ComposeColor(0xFF174E70)
        }
        Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(24.dp),color=color,contentColor=ComposeColor.White){
            Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text(tr(z.section)+" · "+z.whenAt.format(shortTime)+" MYT",style=MaterialTheme.typography.labelMedium)
                Text(z.district,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                val day=z.prediction
                if(day==null)Text(tr("Forecast unavailable"))
                else{
                    Text(tr("Daily range")+" · "+day.low+"–"+day.high+" °C",style=MaterialTheme.typography.titleMedium)
                    val slot=day.slot(z.whenAt.hour)
                    listOf("Morning","Afternoon","Night").forEachIndexed{i,period->
                        if(pack.periods || slot==null || slot==i){
                            Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(14.dp),color=ComposeColor.White.copy(alpha=if(i==slot).23f else .09f),contentColor=ComposeColor.White){
                                Row(Modifier.padding(10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                                    val label=forecastLabel(day.slots[i])
                                    Text(when(label){"No rain forecast"->if(i==2)"☾" else "☀";"Thunderstorms"->"⚡";"Rain forecast"->"☂";else->"·"},fontSize=21.sp)
                                    Column(Modifier.weight(1f)){
                                        Text(tr(period),style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.Bold)
                                        Text(forecastText(day.slots[i]),style=MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                    Text(tr("Forecast periods are approximate"),style=MaterialTheme.typography.labelSmall)
                }
                Text("MET Malaysia · "+feedTime(Feed.FORECAST),style=MaterialTheme.typography.labelSmall)
            }
        }
    }

    private fun fuelSelection():PumpRate{
        preferenceRevision
        return PumpRate.entries.firstOrNull{it.name==settings.getString("pumpRate",null)}?:PumpRate.PETROL
    }
    private fun currentWeeks():List<FuelWeek>{
        liveClock
        preferenceRevision
        if(!option("fuelRates"))return emptyList()
        return live.fuel.takeIf{it.firstOrNull()?.valid(malaysiaTime().toLocalDate())==true}.orEmpty()
    }
    private fun pumpSummary():String{
        val rate=fuelSelection()
        val value=currentWeeks().firstOrNull()?.sen?.get(rate)?:return ""
        return rate.grade+" "+rate.scheme.let{if(it.isEmpty())"" else "$it* "}+value.priceText()+"/L"
    }
    private fun consumption()=settings.getString("litres100","7.5")?:"7.5"
    private fun hubDestination(key:String){
        when(key){
            "Fuel","Parking"->if(key=="Fuel" && facilityType=="Fuel" && panelStack.lastOrNull()?.first=="Nearby")panelBack() else openNearby(key)
            "R&R"->{panel(key,false);findRest()}
            "Find my car"->parked?.let{locateCar(it)}?:panel("Last parking")
            else->panel(key)
        }
    }
    private fun alertDestination(type:Advisory)=when(type){
        Advisory.WEATHER,Advisory.RAIN->"Weather"
        Advisory.FLOOD,Advisory.WATER->"Water levels"
        Advisory.TOLL,Advisory.PAID->"Toll rates"
        Advisory.PARKING->"Parking"
        Advisory.REST->"R&R"
        else->"Route alerts"
    }
    @Composable private fun Hub(){
        preferenceRevision
        val top=activeTiles().firstOrNull()
        val here=conditions.zones.firstOrNull{it.section=="Current location"}
        val day=here?.prediction
        val highlight=top?.takeIf{guidance || it.type!=Advisory.RAIN}
        val urgent=highlight?.type in setOf(Advisory.WATER,Advisory.WEATHER,Advisory.FLOOD,Advisory.CLOSED,Advisory.SPEED)
        if(highlight!=null || day!=null){
            val dest=highlight?.let{alertDestination(it.type)}?:"Weather"
            Surface(onClick={hubDestination(dest)},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(20.dp),
                color=if(urgent)MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer){
                Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    DriveGlyph(highlight?.type?:Advisory.RAIN,LocalContentColor.current,Modifier.size(26.dp))
                    Column(Modifier.weight(1f)){
                        Text(highlight?.let{tr(it.type.title)}?:here?.district.orEmpty(),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                        Text(highlight?.detail?:day?.let{it.low.toString()+"–"+it.high+" °C · "+tr("Daily range")}.orEmpty(),style=MaterialTheme.typography.bodyMedium)
                    }
                    Icon(Icons.Default.KeyboardArrowRight,null)
                }
            }
        }
        val entries=if(guidance)listOf("Fuel","Parking","SOS","Weather","Water levels","Toll rates","Route alerts","Navigation audio","R&R")
            else listOf("Fuel prices","Toll rates","Traffic","Weather","Water levels","Live Cam")
        HubGrid(entries,::tr,::hubDestination)
        if(!guidance){
            SectionTitle(tr("Tools"))
            ActionGroup{
                ActionRow(Icons.Default.Edit,tr("Fuel calculator"),pumpSummary()){panel("Fuel calculator")}
                ActionRow(Icons.Default.List,tr("Trip cost"),consumption()+" L/100 km"){panel("Trip cost")}
                ActionRow(Icons.Default.Place,tr("Find my car"),parked?.note.orEmpty()){hubDestination("Find my car")}
                ActionRow(Icons.Default.Place,tr("Rest & service areas")){hubDestination("R&R")}
            }
        }
        ActionGroup{
            if(guidance){
                ActionRow(Icons.Default.Info,tr("Traffic info")){panel("Traffic")}
                ActionRow(Icons.Default.PlayArrow,tr("Highway cameras")){panel("Live Cam")}
            }else ActionRow(Icons.Default.Warning,tr("Roadside assistance")){panel("SOS")}
            ActionRow(Icons.Default.Info,tr("Sources"),"MET · JPS · MOF · LATAR"){panel("Sources")}
            ActionRow(Icons.Default.Settings,tr("Settings")){panel("Settings")}
        }
    }
    @Composable private fun FuelPanel(page:String){
        preferenceRevision
        if(!option("fuelRates")){SmartSwitch("fuelRates",tr("Fuel prices"));return}
        PriceTools(if(guidance)"Fuel prices" else page,currentWeeks(),fuelSelection(),option("dieselEast",false),
            consumption(),if(currentMode=="RoutePreview")routeLengthKm else 0.0,feedTime(Feed.FUEL),guidance,::tr,
            {rate,east,efficiency->
                settings.edit{putString("pumpRate",rate.name);putBoolean("dieselEast",east);putString("litres100",efficiency)}
                preferenceRevision++
                toast("Saved")
            },::hubDestination,{live.refresh(setOf(Feed.FUEL),true,true)},::productLink)
    }
    @Composable private fun HubDetails(page:String){
        preferenceRevision
        liveClock
        val zones=conditions.zones
        val now=malaysiaTime()
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text(now.format(shortTime)+" MYT",Modifier.weight(1f),style=MaterialTheme.typography.labelLarge)
            IconButton(onClick={refreshLive()}){Icon(Icons.Default.Refresh,tr("Refresh"))}
        }
        if(page=="Route alerts" || page=="Toll rates"){
            val entries=activeTiles().filter{page=="Route alerts" || it.type in setOf(Advisory.TOLL,Advisory.PAID)}
            if(entries.isEmpty() && page=="Route alerts")Text(tr("No current reminders"))
            if(entries.isNotEmpty())ActionGroup{
                entries.forEach{item->
                    val target=alertDestination(item.type)
                    Row(Modifier.fillMaxWidth().then(if(target==page)Modifier else Modifier.clickable{hubDestination(target)})
                        .padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                        DriveGlyph(item.type,MaterialTheme.colorScheme.primary,Modifier.size(30.dp))
                        Text(listOf(tr(item.type.title),item.detail,if(item.distance>0)turnDistance(item.distance) else "").filter{it.isNotEmpty()}.joinToString(" · "))
                    }
                }
            }
        }
        when(page){
            "Weather"->{
                if(!option("forecast"))SmartSwitch("forecast",tr("Local forecast"))
                if(zones.isEmpty())Text(tr("District unavailable"))
                zones.forEach{z->
                    (listOfNotNull(z.warning)+z.otherWarnings).forEach{
                        Text(z.district+" · MET · "+it.title+" · "+it.from.format(shortTime)+" – "+it.until.format(shortTime),color=MaterialTheme.colorScheme.error)
                    }
                    if(option("forecast"))WeatherCard(z)
                }
                if(option("rainWarnings"))Text("MET · "+tr("District weather warnings")+" · "+feedTime(Feed.WARNINGS))
            }
            "Water levels"->{
                if(!option("waterLevels"))SmartSwitch("waterLevels",tr("Water level"))
                if(!option("floodAlerts"))SmartSwitch("floodAlerts",tr("Flood forecast"))
                zones.forEach{z->z.flood?.let{Text(tr(z.section)+" · JPS · "+tr("Flood forecast")+" · "+it.area+" · "+it.start.format(shortTime)+" – "+it.end.format(shortTime))}}
                conditions.water.take(5).forEach{(station,km)->
                    Text("JPS · "+station.name+" · "+station.level+" · "+number(km,1)+" km · "+station.reading?.format(shortTime))
                }
                if(conditions.water.isEmpty() && zones.none{it.flood!=null})Text(tr("No current reminders"))
                listOf(Feed.FLOOD,Feed.WATER).filter{it in enabledFeeds()}.forEach{Text(it.title+" · "+feedTime(it))}
                Text(tr("District estimates only. Water alerts do not confirm flooded roads."),style=MaterialTheme.typography.bodySmall)
            }
            "Toll rates"->{
                if(!option("rates"))SmartSwitch("rates",tr("Toll rates"))
                else{
                    Text("LATAR · Class 1",style=MaterialTheme.typography.titleMedium)
                    Text(tr("Reference rates only"),style=MaterialTheme.typography.bodyMedium)
                    Text(if(pack.fees.isEmpty())"P.U. (A) 283/2026 · "+feedTime(Feed.TOLLS) else pack.title)
                    val table=pack.fees.ifEmpty{live.tariffs}.filter{now.toLocalDate() in it.from..it.until}
                    if(table.isEmpty())Text(tr("Unavailable"))
                    table.groupBy{it.sen}.forEach{(sen,plazas)->Text(sen.priceText()+" · "+plazas.joinToString(", "){it.plaza})}
                }
            }
            "Sources"->{
                enabledFeeds().forEach{feed->Text(feed.title+" · "+feedTime(feed),style=MaterialTheme.typography.bodyMedium)}
                TextButton(onClick={productLink(FUEL_SOURCE)}){Text("MOF · data.gov.my · CC BY 4.0")}
                ActionRow(Icons.Default.Settings,tr("Live information")){panel("Live information")}
            }
        }
    }
    @Composable private fun Information(){
        SmartSwitch("liveStrip",tr("Show on map"))
        SmartSwitch("autoLive",tr("Refresh while app is open"))
        SmartSwitch("forecast",tr("Local forecast"))
        SmartSwitch("rates",tr("Toll rates"))
        SmartSwitch("fuelRates",tr("Fuel prices"))
        if(!guidance && option("fuelRates")){
            SmartSwitch("weeklyFuel",tr("Weekly price reminder"),false)
            ActionRow(Icons.Default.Edit,tr("Fuel prices"),pumpSummary()){panel("Fuel prices")}
        }
        ActionRow(Icons.Default.Settings,tr("Navigation alerts")){panel("Navigation alerts")}
        ActionRow(Icons.Default.Info,tr("Sources")){panel("Sources")}
    }

    private var briefUntil by mutableLongStateOf(0L)
    private fun briefingText():String{
        val alerts=activeTiles().filter{it.type in setOf(Advisory.FLOOD,Advisory.WATER,Advisory.WEATHER,
            Advisory.RAIN,Advisory.TOLL,Advisory.CAMERA,Advisory.RED,Advisory.CLOSED,Advisory.WORKS)}
        val lines=alerts.take(2).map{
            when{
                it.type==Advisory.RAIN->it.detail.substringAfter(" · ")
                it.distance>0 && it.type!=Advisory.WATER->tr(it.type.title)+" · "+turnDistance(it.distance)
                else->tr(it.type.title)+" · "+it.detail.substringAfter(" · ")
            }
        }
        if(lines.isNotEmpty())return lines.joinToString("\n")
        val z=conditions.zones.firstOrNull{it.prediction?.slot(it.whenAt.hour)!=null}?:return ""
        return z.district+" · "+forecastText(z.prediction!!.period(z.whenAt.hour))
    }
    @Composable private fun Briefing(modifier:Modifier){
        val end=briefUntil
        if(end<=0)return
        val text=briefingText()
        LaunchedEffect(end){
            delay((end-SystemClock.elapsedRealtime()).coerceAtLeast(0))
            briefUntil=0
        }
        if(text.isEmpty() || !guidance || !guidanceFollow || arrivalMark!=null || navAlert!=NavAlert.NONE ||
            quickPanel!=null || upcomingManeuverDistance()<.30)return
        LaunchedEffect(end,text){
            delay(600)
            if(briefUntil==end && option("speakBrief",false) && guidanceReady && upcomingManeuverDistance()>.8 &&
                speech?.isSpeaking==false && voiceEnabled && navAlert==NavAlert.NONE && !briefSpoken)briefSpoken=say(text)
        }
        Surface(modifier,shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surface,shadowElevation=4.dp){
            Row(Modifier.padding(start=14.dp,end=4.dp,top=6.dp,bottom=6.dp),verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){
                    Text(tr("Trip briefing"),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
                    Text(text,style=MaterialTheme.typography.bodyMedium,maxLines=2,overflow=TextOverflow.Ellipsis)
                }
                TextButton(onClick={briefUntil=0}){Text(tr("Skip"))}
            }
        }
    }
    private var briefSpoken=false

    private val passedRoadIds=mutableMapOf<String,Long>()
    private val recentNotices=linkedSetOf<String>()
    private var routePaid=emptyList<RoadSpan>()
    private var roadData=RoadData()
    private var roadNotice by mutableStateOf<RoadNotice?>(null)
    private var roadLimit by mutableStateOf<Int?>(null)
    private var overspeed by mutableStateOf(false)
    private var speedGate=SpeedAlert()
    private val roadLock=RoadLock()
    private var lastNoticeAt=0L
    private var announcedSpeed=false
    private var restHint:RoadNotice?=null
    private var roadToken=0
    private fun resetRoadInfo(){
        roadToken++
        routePaid=emptyList()
        signalPoints=emptyList()
        signalLastAt=0
        roadData=RoadData()
        roadLimit=null;overspeed=false;roadNotice=null;roadAlerts=emptyList();restHint=null
        speedGate=SpeedAlert();announcedSpeed=false;roadLock.reset()
        map.tollSegments=emptyList()
        map.tollTracker=null
    }
    private fun loadWeather(){
        live.refresh(setOf(Feed.WARNINGS),true,true)
    }
    private fun activeWeather():List<WeatherItem>{
        if(!fresh(Feed.WARNINGS))return emptyList()
        val now=malaysiaTime()
        return live.alerts.filter{now>=it.from && now<it.until && (it.issued==null || it.issued<=now)}.map{it.localized(uiLanguage()=="ms")}
    }
    private fun updateRoadNotice(fix:Location,progress:Double,matched:Boolean){
        val busy=navAlert!=NavAlert.NONE || stopArrived || !guidanceReady || arrivalMark!=null ||
            !matched || !guidanceFollow
        val list=mutableListOf<RoadNotice>()
        val data=roadData
        val active=data.limits.filter{trackedKm in it.first}.map{it.second}.distinct().singleOrNull()
        roadLimit=active.takeIf{!busy && option("speedSigns")}
        overspeed=speedGate.sample(lastValidFixAt,if(fix.hasSpeed())fix.speed*3.6 else null,roadLimit)
        if(!overspeed)announcedSpeed=false
        if(overspeed)list.add(RoadNotice(Advisory.SPEED,0.0))
        val near=maneuvers.any{it.atKm-progress in -.02..max(.22,fix.speed*.012) &&
            it.type.lowercase(Locale.ROOT) !in listOf("depart","arrive","notification","continue")}
        if(roadLimit!=null){
            data.nextLimit(trackedKm,roadLimit!!)?.let{
                list.add(RoadNotice(Advisory.LIMIT,it.first.start-trackedKm,"${it.second} km/h"))
            }
        }
        val rules=pack
        val now=SystemClock.elapsedRealtime()
        passedRoadIds.entries.removeAll{now-it.value>120000}
        data.ahead.forEach{item->
            val left=item.distance-trackedKm
            if(item.sourceId.isNotBlank() && !busy && left in -.10.. .005)passedRoadIds.putIfAbsent(item.sourceId,now)
            val limit=when(item.type){
                Advisory.TOLL->rules.tollMetres
                Advisory.CAMERA,Advisory.RED->rules.cameraMetres
                else->550
            }
            if(item.sourceId !in passedRoadIds && left in .010..limit/1000.0 && enabledAlert(item.type))
                list.add(item.copy(distance=left))
        }
        if(option("restAhead"))restHint?.let{if(it.distance-trackedKm in .02..3.0)list.add(it.copy(distance=it.distance-trackedKm))}
        list.removeAll{!enabledAlert(it.type)}
        roadAlerts=if(busy)emptyList() else orderedAlerts(list)
        roadAlerts.filter{it.sourceId.isNotEmpty()}.forEach{
            if(recentNotices.size<16)recentNotices.add(it.type.name+" · OSM "+it.sourceId)
        }
        roadNotice=chooseNotice(busy || near,roadAlerts)
        if(roadNotice?.type==Advisory.SPEED && !announcedSpeed && lastValidFixAt-lastNoticeAt>30000){
            cue(Cue.SPEED)
            lastNoticeAt=lastValidFixAt
            announcedSpeed=true
        }
    }

    @Composable private fun RoadAdvisory(){
        val notice=roadNotice?:return
        if(navAlert!=NavAlert.NONE || stopArrived || arrivalMark!=null || caution.isNotEmpty())return
        val toll=notice.type==Advisory.PAID || notice.type==Advisory.TOLL
        val bg=when{
            toll->ComposeColor(0xFF6636AA)
            notice.type==Advisory.REST->ComposeColor(0xFF00685B)
            else->ComposeColor(0xFF97420D)
        }
        val text=listOf(tr(notice.type.title),notice.detail,if(notice.distance>0)turnDistance(notice.distance) else "")
            .filter{it.isNotEmpty()}.joinToString(" · ")
        Surface(Modifier.fillMaxWidth(),color=bg,contentColor=ComposeColor.White,shape=MaterialTheme.shapes.medium){
            Text(text,Modifier.padding(horizontal=12.dp,vertical=5.dp),style=MaterialTheme.typography.labelLarge,
                fontWeight=FontWeight.Bold,maxLines=2,overflow=TextOverflow.Ellipsis)
        }
    }

    private fun fetchSignals(point:GeoPoint){
        val now=SystemClock.elapsedRealtime()
        val route=tracker?:return
        if(!guidanceReady || signalBusy || (signalLastAt!=0L && (now-signalLastAt<60000L ||
            signalCentre?.let{distance(it,point)<1.0}==true && now-signalLastAt<600000L)))return
        val token=roadToken
        val spine=routeOptions.getOrNull(activeOption)?.nodes.orEmpty()
        val km=trackedKm
        val rules=pack
        val tariffs=rules.fees.ifEmpty{live.tariffs}.takeIf{option("rates")}.orEmpty()
        val basePaid=routePaid
        val corridor=(0..10).map{route.remainingPath(km+it*.30,0.0).first()}.distinct()
            .joinToString(","){"${number(it.lat)},${number(it.lon)}"}
        val nearby="(around:210,$corridor)"
        signalBusy=true;signalLastAt=now;signalCentre=point
        signalWorker.execute{
            val elements=runCatching{
                fetchOverpass("[out:json][timeout:15];(node[highway~\"^(traffic_signals|speed_camera|toll_gantry)$\"]$nearby;"+
                    "node[barrier=toll_booth]$nearby;node[enforcement]$nearby;rel[type=enforcement]$nearby;);out geom;"+
                    "(way[highway][~\"^(maxspeed|bridge|layer|tunnel|toll|construction)\"~\".\"]$nearby;way[highway=construction]$nearby;way[highway][~\"^(motor_vehicle|motorcar|access)$\"~\"^no$\"]$nearby;);out geom;").getJSONArray("elements")
            }.recoverCatching{
                fetchOverpass("[out:json][timeout:10];node[highway=traffic_signals]$nearby;out body;").getJSONArray("elements")
            }.getOrNull()
            val data=elements?.let{runCatching{readRoads(it,route,spine,km,tariffs,rules.tolerance,rules.hidden)}.getOrNull()}
            val locations=(0 until (elements?.length()?:0)).mapNotNull{i->
                val e=elements?.optJSONObject(i)?:return@mapNotNull null
                if(e.optJSONObject("tags")?.optString("highway")!="traffic_signals")return@mapNotNull null
                val p=GeoPoint(e.optDouble("lat"),e.optDouble("lon"))
                if(p.valid)e.optLong("id") to p else null
            }
            handler.post{
                signalBusy=false
                if(isDestroyed || token!=roadToken || !guidance)return@post
                signalPoints=locations
                roadData=data?:RoadData()
                map.tollSegments=mergedSpans(basePaid+roadData.paid)
                signalStatus=if(elements==null)"Signal locations unavailable" else ""
                updateSignals()
            }
        }
    }


    private fun updateSignals(){
        val progress=tracker
        val active=if(currentMode=="Guidance" && guidanceReady && navAlert==NavAlert.NONE && progress!=null)
            progress.upcomingSignals(signalPoints.filter{it.first in routeSignalNodeIds}.map{it.second},trackedKm)else emptyList()
        nextSignal=active.minOfOrNull{it.second}
        map.setSignals(emptyList(),active.map{it.first})
        if(navAlert!=NavAlert.NONE || currentMode!="Guidance"){
            fuelHint=null;roadNotice=null;roadAlerts=emptyList();roadLimit=null;overspeed=false
            map.setManeuvers(emptyList());clearJunctionHint()}
    }

    private fun refreshAlternatives(){
        map.setAlternatives(if(currentMode!="RoutePreview")emptyMap() else
            routeOptions.indices.filter{it!=activeOption}.associateWith{routeOptions[it].path})
    }
    private fun chooseAlternative(index:Int){
        val option=routeOptions.getOrNull(index)?:return
        cancelCountdown()
        activeOption=index
        applyOption(option)
        refreshAlternatives()
        fitRoute()
    }

    private fun fitRoute() {
        if(map.route.size<2)return
        val selectedPath=map.route
        val paths=if(currentMode=="RoutePreview" && routeOptions.size>1)
            routeOptions.flatMap{it.path} else selectedPath
        val points=paths+listOfNotNull(routeOrigin,selected?.point)
        map.post {
            if(!isDestroyed && map.route===selectedPath && (currentMode=="RoutePreview" ||
                currentMode=="Guidance" && !guidanceFollow))map.fit(points)
        }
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
        require(path.size>=2 && path.all{it.valid})
        val details=mutableListOf<StepDetail>()
        val turns=mutableListOf<Maneuver>()
        val times=mutableListOf<TravelStep>()
        var accumulatedKm=0.0
        val routeNodes=mutableSetOf<Long>()
        val spine=mutableListOf<Long>()
        val paid=mutableListOf<RoadSpan>()
        val legs=route.getJSONArray("legs")
        require(legs.length()==stops.size+1)
        for(li in 0 until legs.length()){
            val leg=legs.getJSONObject(li)
            leg.optJSONObject("annotation")?.optJSONArray("nodes")?.let{nodes->for(i in 0 until nodes.length())nodes.optLong(i).takeIf{it>0}?.let{routeNodes.add(it)}}
            val ids=leg.roadNodes()
            if(ids.isNotEmpty() && spine.lastOrNull()==ids.first())spine.addAll(ids.drop(1)) else spine.addAll(ids)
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
                require(metres.isFinite() && metres>=0.0 && step.getDouble("duration").let{it.isFinite() && it>=0.0})
                val instruction=if(type.equals("Arrive",true)&&li<legs.length()-1)"Arrive at stop" else maneuverInstruction(type,direction,name,maneuver.optInt("exit",0))
                val location=maneuver.optJSONArray("location")
                val point=location?.let{GeoPoint(it.getDouble(1),it.getDouble(0))}?.takeIf{it.valid}
                val symbol=turnSymbol(type,direction)
                val junctions=parseJunctions(step,accumulatedKm,metres/1000)
                paid.addAll(step.paidSections(accumulatedKm,metres/1000))
                val exit=maneuver.optInt("exit",0)
                val roundabout=type.lowercase(Locale.ROOT) in listOf("roundabout","rotary","roundabout turn") && exit>0
                val left=direction.contains("left",true) || roundabout
                val turn=direction.contains("left",true)||direction.contains("right",true)
                val approach=sideEntrancePositions(previousJunctions,previousStart,accumulatedKm,left)
                val junction=when{
                    roundabout->{
                        val nextType=steps.optJSONObject(si+1)?.optJSONObject("maneuver")?.optString("type")
                        val exitKm=(accumulatedKm+metres/1000).takeIf{nextType in listOf("exit roundabout","exit rotary")}
                        JunctionContext(accumulatedKm,approach,exitKm)
                    }
                    turn && type.lowercase(Locale.ROOT) in listOf("turn","end of road","fork","off ramp","on ramp") && previousJunctions.isNotEmpty()->JunctionContext(accumulatedKm,approach)
                    else->null
                }
                details.add(StepDetail(instruction,symbol,if(metres>=1000)number(metres/1000,1)+" km" else "${metres.roundToInt()} m",point,accumulatedKm))
                val lanes=step.optJSONArray("intersections")?.optJSONObject(0)?.optJSONArray("lanes")?.let{array->
                    (0 until array.length()).mapNotNull{index->val lane=array.optJSONObject(index)?:return@mapNotNull null;val indications=lane.optJSONArray("indications")?:return@mapNotNull null;LaneHint((0 until indications.length()).map{indications.optString(it)}.takeIf{values->values.all{it in listOf("left","right","slight left","slight right","sharp left","sharp right","straight","uturn")}}?.map{turnSymbol("turn",it)}?.distinct().orEmpty(),lane.optBoolean("valid",false))}
                }.orEmpty()
                if(!type.equals("Depart",true))turns.add(Maneuver(accumulatedKm,instruction,symbol,name,point,junction,if(roundabout)exit else 0,if(roundabout)step.optJSONObject("geometry")?.optJSONArray("coordinates")?.let{coords->coords.optJSONArray(coords.length()-1)?.let{GeoPoint(it.optDouble(1),it.optDouble(0))}} else null,type,step.optString("ref"),step.optString("destinations"),step.optString("exits"),lanes.takeIf{list->list.isNotEmpty()&&list.any{it.valid}&&list.all{it.arrows.isNotEmpty()}}.orEmpty()))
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
            require(snapped.valid && distance(stop,snapped)<=1.0)
            if(index==0)firstPoint=snapped
        }
        return RouteOption(path,details,turns,times,km,seconds,firstLegKm,firstPoint,routeNodes,(0 until legs.length()).map{ i->legs.getJSONObject(i).let{it.getDouble("distance")/1000 to it.getDouble("duration")} },spine,mergedSpans(paid),if(paid.isEmpty())TollState.UNKNOWN else TollState.PAID)
    }
    private var passedDestination by mutableStateOf(false)
    private var legProgress by mutableFloatStateOf(0f)
    private var previewCandidates = emptyList<UpcomingTurn>()
    private var routeMarkers = emptyList<Pair<Double, MapManeuver>>()
    private val previewSymbols = setOf("↰","↱","↖","↗","↶","⟳","sharp-left","sharp-right")
    private fun applyOption(option:RouteOption){
        passedDestination=false
        markerGate.reset()
        clearFuel()
        val km=option.km;val seconds=option.seconds
        routeDetails=option.details;stopAtKm=option.stopKm;snappedStop=option.stopPoint
        stopEstimate=option.stopKm?.let{"${number(it,1)} km to stop"}?:""
        detourSummary=directRemainingKm?.let{"Detour: %+.1f km".format(Locale.US,km-it)+(directRemainingSeconds?.let{baseline->" · %+.0f min".format(Locale.US,(seconds-baseline)/60)}?:"")}?:""
        routeSummary="${number(km,1)} km by road · ${(seconds/60).roundToInt().coerceAtLeast(1)} min est. (no live traffic)"
        approaching=null;maneuvers=option.turns;routeSignalNodeIds=option.signalNodeIds;clearJunctionHint();map.setSignals(emptyList(),emptyList());map.setManeuvers(emptyList());routeLengthKm=km;routeDurationSeconds=seconds;travelSteps=option.times
        legProgress=0f
        previewCandidates=maneuvers.filter{it.type.lowercase(Locale.ROOT) !in listOf("exit roundabout","exit rotary") && it.symbol in previewSymbols}.map{UpcomingTurn(it.atKm,it.junction?.exitKm?:it.atKm,it.symbol,it.exit)}
        routeMarkers=maneuvers.flatMap{turn->
            listOfNotNull(turn.point?.let{turn.atKm to MapManeuver(it,turn.symbol,turn.exit)},turn.exitPoint?.takeIf{it.lat.isFinite()&&it.lon.isFinite()}?.let{p->turn.junction?.exitKm?.let{it to MapManeuver(p,"⟳",turn.exit)}})
        }.filter{it.second.symbol in previewSymbols}.sortedBy{it.first}
        tracker=RouteProgress(option.path);trackedKm=0.0;trackedFixAt=0L
        resetRoadInfo()
        map.route=option.path
        map.tollSegments=option.paid.map{RoadSpan(it.start*tracker!!.lengthKm/km.coerceAtLeast(.001),it.end*tracker!!.lengthKm/km.coerceAtLeast(.001))}
        routePaid=map.tollSegments
        map.tollTracker=tracker
        map.tollProgress=0.0
        map.remainingRoute=null;map.routeUncertain=false;map.destination=selected?.point;map.approach=null
        spokenManeuver=-1.0;spokenStage=0;map.renderRoute()
    }
    private fun requestOptions(origin:GeoPoint,end:GeoPoint,stops:List<GeoPoint>,alternatives:String,exclusions:String,direction:String):List<RouteOption>{
        val omit=exclusions.split(",")
        fun load(exclude:String)=fetchOptions(origin,end,stops,alternatives,exclude,direction)
        if("toll" !in omit)return load(exclusions)
        val preferred=runCatching{load(exclusions)}.getOrDefault(emptyList()).map{
            if(it.paid.isEmpty())it.copy(toll=TollState.AVOIDED) else it
        }
        if(preferred.isNotEmpty() && alternatives.isEmpty())return preferred
        val ordinary=runCatching{load(omit.filterNot{it=="toll"}.joinToString(","))}
            .getOrElse{if(preferred.isEmpty())throw it else emptyList()}
        return (preferred+ordinary).distinctBy{it.path}.also{require(it.isNotEmpty())}
    }

    private fun fetchOptions(origin:GeoPoint,end:GeoPoint,stops:List<GeoPoint>,alternatives:String,exclusions:String,direction:String):List<RouteOption>{
        val pathQuery="route/v1/driving/${number(origin.lon)},${number(origin.lat)};${stops.joinToString(""){"${number(it.lon)},${number(it.lat)};"}}${number(end.lon)},${number(end.lat)}?overview=full&geometries=geojson&steps=true&annotations=nodes&generate_hints=false"+alternatives+(if(exclusions.isNotEmpty())"&exclude=$exclusions" else "")
        fun request(query: String): JSONObject {
            val response = try { fetch("${updates.config.osrm.trimEnd('/')}/$query") }
            catch (_: Exception) {
                Thread.sleep(1200)
                fetch("https://routing.openstreetmap.de/routed-car/$query")
            }
            return JSONObject(response)
        }
        val directed = request(pathQuery + direction)
        val result = if (direction.isNotEmpty() && directed.optString("code") in setOf("NoSegment", "NoRoute"))
            request(pathQuery) else directed
        if(result.optString("code")!="Ok")throw IllegalStateException("No route returned")
        val routes=result.getJSONArray("routes")
        val options=(0 until routes.length()).mapNotNull{index->
            try{parseRoute(routes.getJSONObject(index),origin,end,stops)}catch(_:Exception){null}
        }
        require(options.isNotEmpty())
        return options
    }

    private fun calculateRoute(place: Place, forGuidance: Boolean = false,preferUsual:Boolean=true) {
        val end=place.point ?: return
        val stops=(listOfNotNull(viaStop)+queuedStops).mapNotNull{it.point}
        val trackedBeforeReroute=trace.distanceKm
        val alternatives=if(stops.isEmpty())"&alternatives=true" else ""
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
        val direction = if (forGuidance) lastGuidanceLocation?.let { fix ->
            rerouteDirection(fix.bearing.takeIf { fix.hasBearing() }, fix.speed.takeIf { fix.hasSpeed() },
                fix.accuracy, SystemClock.elapsedRealtimeNanos() - fix.elapsedRealtimeNanos,
                fix.bearingAccuracyDegrees.takeIf { fix.hasBearingAccuracy() }, stops.size)
        }.orEmpty() else ""
        val habitKey=if(!forGuidance && stops.isEmpty() && !manualOrigin && preferUsual)
            savedKey(place)?.takeIf(::learningEnabled) else null
        val generation=++routeGeneration
        if(forGuidance){
            navAlert=NavAlert.REROUTING;updateSignals()
            guidanceReady=false
            map.routeUncertain=true;map.renderRoute();stopVoice();followingInstruction.text=""
            if(trackedBeforeReroute>0 && !say("Recalculating route"))cue(Cue.DEVIATION)
            turnIcon.text="↻";instructionDistance.text="Rerouting";guidanceLabel.text="Calculating from current GPS…"
            etaLabel.text="—";guidanceDistance.text="Updating route"
        }else routeSummary="Calculating route…"
        if(!forGuidance)showMode("Navigation")
        routeWorker.execute {
            try {
                val options=requestOptions(origin,end,stops,alternatives,exclusions,direction)
                val fastest=options.indices.minByOrNull{options[it].seconds} ?: 0
                val usual=if(habitKey!=null && options.size>1) runCatching{
                    usualRoute(tripStore.read(),habitKey,origin,options.map{it.path})
                }.getOrDefault(-1) else -1
                val preferred=if(usual>=0 && closeEnough(options[usual].seconds,options[fastest].seconds))usual else fastest
                val forward=if(forGuidance)forwardOption(options.map{it.seconds},options.map{route->
                    route.turns.any{it.symbol=="↶" && it.atKm<=.25}
                },preferred) else preferred
                val chosen=preferRoute(options.map{it.seconds to it.toll},forward,"toll" in exclusions)
                runOnUiThread {
                    if(generation!=routeGeneration || isDestroyed)return@runOnUiThread
                    routeBusy=false;routeOptions=options;activeOption=chosen
                    fastestIndex=fastest;usualIndex=usual
                    applyOption(options[chosen])
                    if(forGuidance && guidance){
                        if(guidanceRequested && trackedBeforeReroute>0)cue(Cue.ROUTED)
                        guidanceReady=true;reusablePreview=false;guidanceJoined=false;offRouteSamples=0;lastOffRouteFixAt=0L;lastRerouteAt=SystemClock.elapsedRealtime()
                        guidanceLabel.text="Route ready"
                        guidanceDistance.text=routeSummary
                        lastGuidanceLocation?.let{updateGuidance(it,replay=true)}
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
                        navAlert=NavAlert.NETWORK;guidanceReady=false
                        // A temporary routing outage need not prevent rejoining the original road.
                        reusablePreview=tracker!=null && map.route.isNotEmpty() && !manualOrigin && !routeOriginApproximate
                        map.routeUncertain=true;map.renderRoute();lastRerouteAt=SystemClock.elapsedRealtime();instructionDistance.text="Route unavailable";guidanceLabel.text="Retry when safe";guidanceDistance.text="Previous route shown; guidance paused"
                    }else{
                        routeSummary=if(exclusions.isNotEmpty())"Route unavailable with selected avoidance preferences. Check Settings or retry." else "Route unavailable. Try again when connected.";map.route=emptyList();map.approach=null;map.renderRoute()
                        if(commuting!=null){cancelCountdown();resumePreview=false}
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
        modifier.equals("sharp left",true)->"sharp-left"
        modifier.equals("sharp right",true)->"sharp-right"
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

    private fun voiceCode()=if(voiceLanguage=="system")uiLanguage() else voiceLanguage

    private fun selectVoice(){
        val engine=speech?:return
        stopVoice()
        val code=voiceCode()
        val candidates=runCatching{engine.voices.orEmpty().filter{!it.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty()}.sortedByDescending{it.quality}}.getOrDefault(emptyList())
        val chosen=candidates.firstOrNull{Language.code(it.locale)==code}
            ?: candidates.firstOrNull{code.startsWith("zh") && it.locale.language=="zh"}
        speechReady=chosen!=null && runCatching{engine.setVoice(chosen)==TextToSpeech.SUCCESS}.getOrDefault(false)
        spokenStage=0
    }

    private fun initVoice(){
        if(speech!=null)return
        speech=TextToSpeech(this){status->
            handler.post{
                if(isDestroyed)return@post
                val engine=speech ?: return@post
                if(status==TextToSpeech.SUCCESS){
                    selectVoice()
                    engine.setOnUtteranceProgressListener(object:UtteranceProgressListener(){
                        override fun onStart(utteranceId:String?){}
                        override fun onDone(utteranceId:String?){handler.post{audio.release(utteranceId)}}
                        override fun onError(utteranceId:String?){handler.post{audio.release(utteranceId)}}
                        override fun onStop(utteranceId:String?,interrupted:Boolean){handler.post{audio.release(utteranceId)}}
                    })
                    engine.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                }
                if(!speechReady && guidance && voiceEnabled)toast("Offline voice unavailable")
            }
        }
    }

    private fun say(message:String,preview:Boolean=false):Boolean{
        if(voiceMode==GuidanceMode.SILENT || (!preview && (!guidance || !voiceEnabled)))return false
        if(!speechReady || calls.audioBusy() || (!foregroundVisible && (preview || !TripForegroundService.running)))return false
        val id="nav-${SystemClock.elapsedRealtimeNanos()}"
        if(voiceVolume<=0f)return false
        cues.stop()
        if(!runCatching{audio.acquire(id,audioMode)}.getOrDefault(false))return false
        val ok=runCatching{speech?.speak(Language.instruction(voiceCode(),message),TextToSpeech.QUEUE_FLUSH,Bundle().apply{putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME,voiceVolume)},id)==TextToSpeech.SUCCESS}.getOrDefault(false)
        if(!ok)audio.release(id)
        return ok
    }

    private fun speakManeuver(maneuver:Maneuver,distanceKm:Double){
        if(spokenManeuver!=maneuver.atKm){spokenManeuver=maneuver.atKm;spokenStage=0;prompts.reset()}
        val speed=lastGuidanceLocation?.takeIf{it.hasSpeed()}?.speed?.toDouble()
        val restart=prompts.sample(lastValidFixAt,distanceKm*1000,speed,gpsAccuracy<=20)
        val stage=prompts.stage(distanceKm*1000,option("adaptiveVoice"),risk.complex)
        if(stage>spokenStage || (restart && option("restartVoice") && maneuver.symbol in previewSymbols)){
            val message=if(stage==3)maneuver.instruction else "In ${(distanceKm*1000/10).roundToInt()*10} metres, ${maneuver.instruction}"
            if(say(message))spokenStage=max(spokenStage,stage) else if(stage==3 && voiceMode==GuidanceMode.ALERTS){cue(Cue.TURN);spokenStage=stage}
        }
    }
    private fun requestGuidanceRoute(){
        clearFuel()
        resetArrival()
        if(!guidance){startGuidance();return}
        if(routeBusy){routeGeneration++;routeBusy=false}
        clearJunctionHint();map.setManeuvers(emptyList());fuelHint=null
        navAlert=NavAlert.REROUTING;guidanceReady=false;guidanceRequested=false;reusablePreview=false;guidanceJoined=false;offRouteSamples=0;lastOffRouteFixAt=0L;map.routeUncertain=true;map.renderRoute()
        turnIcon.text="↻";instructionDistance.text="Rerouting";guidanceLabel.text="Waiting for current GPS";followingInstruction.text="";etaLabel.text="—";guidanceDistance.text="Updating route"
        val fix=lastGuidanceLocation
        if(fix!=null&&SystemClock.elapsedRealtimeNanos()-fix.elapsedRealtimeNanos<15_000_000_000L)updateGuidance(fix,replay=true)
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
        val stepDistanceKm=if(guidanceReady && !passedDestination)upcomingManeuverDistance() else Double.MAX_VALUE
        val metres=stepDistanceKm*1000
        if(initial)roadCamera.reset()
        val lens=roadCamera.aim(now,speed.toDouble(),metres,risk,location.accuracy.toDouble(),
            arrivalMark!=null && parkingDestination==null,option("smartZoom"),option("smartAngle"),map.fitLimit(point.lat,metres))
        map.courseBearing=course;map.followDriving(point,course,lens)
    }
    private fun upcomingManeuverDistance():Double{
        val geometry=tracker?.lengthKm?:return Double.MAX_VALUE
        val progress=if(geometry>0)trackedKm/geometry*routeLengthKm else 0.0
        maneuvers.firstOrNull{it.junction?.inside(progress)==true}?.junction?.exitKm?.let{return max(0.0,it-progress)}
        return maneuvers.firstOrNull{it.atKm>=progress-.012}?.let{(it.atKm-progress).coerceAtLeast(0.0)}?: Double.MAX_VALUE
    }
    private fun startCompass(){
        val manager=getSystemService(SENSOR_SERVICE) as SensorManager;val sensor=manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)?:return
        val listener=object:SensorEventListener{
            override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int){}
            private val rotation=FloatArray(9)
            private val adjusted=FloatArray(9)
            private val values=FloatArray(3)
            private var lastOrientation=0L
            override fun onSensorChanged(event:SensorEvent){
                if(!guidance || event.timestamp-lastOrientation<150_000_000L)return
                lastOrientation=event.timestamp
                SensorManager.getRotationMatrixFromVector(rotation,event.values)
                val axes=when(map.display?.rotation){
                    android.view.Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                    android.view.Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                    android.view.Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                    else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                }
                if(!SensorManager.remapCoordinateSystem(rotation,axes.first,axes.second,adjusted))return
                SensorManager.getOrientation(adjusted,values)
                if(!values[0].isFinite())return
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
        val departureTrip=commuting
        val preserveFollow=if(restoring)guidanceFollow else true
        if(!resumeGuidance && !restoring){
            checkpointError=false
            setArrival(null);parkingDestination=null;suppressMark=false
            trace=TripTrace()
            recentNotices.clear()
            passedRoadIds.clear()
            trace.started=System.currentTimeMillis()
            trace.savedKey=selected?.let(::savedKey)?.takeIf{learningEnabled(it) && viaStop==null && queuedStops.isEmpty()}
            tripStartedAt=SystemClock.elapsedRealtime();tripTravelledKm=0.0;tripLastPosition=null}
        briefSpoken=false
        briefUntil=if(option("tripBrief") && commuting==null && !restoring && !resumeGuidance)
            SystemClock.elapsedRealtime()+pack.previewSeconds*1000L else 0L
        cancelCountdown();routeStepsOpen=false;quickPanel=null;finishLocation();stopGuidance();guidancePanel();showMode("Guidance");guidance=true
        CommuteReminder.clear(this)
        provisional=false;parkingSuppressed=false;lastStopped=null
        if(!restoring){toolsRevealed=true;cues.reset();cue(Cue.START)}
        if(callStatusEnabled)calls.refresh()
        selected?.let{recent=(listOf(it)+recent.filterNot{old->samePlace(it,old)}).take(30);writePlaces("recent",recent)};checkpoint()
        initVoice();spokenManeuver=-1.0;spokenStage=0;roadCamera.reset();approaching=null;missedThisTrip.clear();park.reset(restoring && tripTravelledKm>.1)
        resumeGuidance=false
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        lastValidFixAt=SystemClock.elapsedRealtime()
        fixContinuity=FixContinuity()
        handler.removeCallbacks(gpsWatchdog)
        handler.postDelayed(gpsWatchdog,2000)
        guidanceReady=false;guidanceRequested=false;guidanceFollow=preserveFollow;guidanceJoined=false;lastGuidanceLocation=null;course=null;offRouteSamples=0;lastOffRouteFixAt=0L;map.approach=null;map.guidancePosition=null;map.routeUncertain=true;map.remainingRoute=tracker?.remainingPath(trackedKm);gpsLocation?.let{map.focus(it,16)};if(!guidanceFollow && map.route.size>=2)fitRoute();startCompass()
        awaitingCommute=departureTrip
        departureMotion.reset(departureTrip!=null)
        val waitingDeparture=departureTrip!=null && (routeOriginApproximate || !freshLocation() || gpsAccuracy>40)
        reusablePreview=tracker!=null && !manualOrigin && !routeOriginApproximate && !waitingDeparture
        lastRerouteAt=0L
        val lm=getSystemService(LOCATION_SERVICE) as LocationManager
        if(!runCatching{lm.isProviderEnabled(LocationManager.GPS_PROVIDER)}.getOrDefault(false)){navAlert=NavAlert.GPS_LOST;guidanceLabel.text="Enable GPS to follow the route."}
        val listener=object:LocationListener{
            override fun onLocationChanged(location:Location){if(guidance)updateGuidance(location)}
            override fun onProviderEnabled(provider:String){}
            override fun onProviderDisabled(provider:String){trace.gap();resetArrival();clearJunctionHint();map.setManeuvers(emptyList());lastValidFixAt=0L;navAlert=NavAlert.GPS_LOST;instructionDistance.text="GPS unavailable";guidanceLabel.text="Waiting for a reliable position";etaLabel.text="—"}
            override fun onStatusChanged(provider:String?,status:Int,extras:Bundle?){}
        }
        guidanceListener=listener
        try{if(foregroundVisible)startForegroundService(Intent(this,TripForegroundService::class.java))}catch(_:Exception){}
        try{
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000L,0f,listener,Looper.getMainLooper())
        }
        catch(_:Exception){stopGuidance();showMode(if(map.route.size>=2)"RoutePreview" else "Navigation");if(map.route.size>=2)fitRoute();toast("Unable to start GPS route tracking.")}
    }
    private fun updateGuidance(location: Location, replay:Boolean=false){
        if(!guidance || (!replay && lastGuidanceLocation?.let{location.elapsedRealtimeNanos<=it.elapsedRealtimeNanos}==true))return
        val p=GeoPoint(location.latitude,location.longitude)
        if(!p.valid || (location.hasSpeed() && !location.speed.isFinite()) ||
            (location.hasBearing() && !location.bearing.isFinite()))return
        val fixAge=SystemClock.elapsedRealtimeNanos()-location.elapsedRealtimeNanos
        if(!guidance)return
        if(!location.hasAccuracy() || !location.accuracy.isFinite() || location.accuracy !in 0f..40f || fixAge !in 0L..15_000_000_000L){
            trace.gap();park.gap();prompts.interrupt();markerGate.reset();clearJunctionHint();fuelHint=null;map.setManeuvers(emptyList())
            navAlert=if(fixAge !in 0L..15_000_000_000L)NavAlert.GPS_LOST else NavAlert.GPS_WEAK
            updateSignals()
            nearDestination=viaStop==null && queuedStops.isEmpty() && selected?.point?.let{
                distance(GeoPoint(location.latitude,location.longitude),it)<.08
            }==true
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
        if(!replay && !fixContinuity.accept(p,location.elapsedRealtimeNanos/1_000_000L,location.accuracy))return
        arrivalConfirmed=false
        trace.add(p,location.elapsedRealtimeNanos/1_000_000L,location.accuracy,location.speed.takeIf{location.hasSpeed()})
        tripTravelledKm=trace.distanceKm
        nearDestination=false
        tripLastPosition=p
        val now=SystemClock.elapsedRealtime()
        if(now-lastSnapshotAt>=20000L)saveTrace()
        lastValidFixAt=location.elapsedRealtimeNanos/1_000_000L
        if(navAlert==NavAlert.GPS_WEAK || navAlert==NavAlert.GPS_LOST)navAlert=if(routeBusy)NavAlert.REROUTING else if(!guidanceReady && guidanceRequested)NavAlert.NETWORK else NavAlert.CHECK_ROAD
        fetchSignals(p)
        gpsLocation=p;gpsFixAt=lastValidFixAt;gpsAccuracy=location.accuracy;map.gps=p;lastGuidanceLocation=location
        if(!replay)trackParking(p,location)
        speedChip.text=if(location.hasSpeed())"${(location.speed*3.6f).roundToInt()} km/h" else "— km/h"
        locationLabel.text="GPS · ±${location.accuracy.toInt()} m"
        map.guidancePosition=p
        if(stopArrived && viaStop!=null){clearJunctionHint();navAlert=NavAlert.NONE;instructionDistance.text="Arrived at stop";guidanceLabel.text=viaStop?.name.orEmpty();followingInstruction.text="";etaLabel.text="—";guidanceDistance.text="Ready to continue";map.renderRoute();return}
        if(!guidanceReady){if(guidanceFollow)followCamera(location) else map.renderRoute()}

        if(!guidanceReady && reusablePreview && !routeBusy){
            reusablePreview=navAlert==NavAlert.NETWORK
            val preview=tracker
            val projection=preview?.project(p,(trackedKm-.12).coerceAtLeast(0.0),trackedKm+.15)
            if(projection!=null && projection.distanceKm<=max(.025,location.accuracy*.0015) && projection.progressKm>=trackedKm-.035){
                guidanceReady=true;reusablePreview=false;guidanceJoined=true;trackedKm=max(trackedKm,projection.progressKm)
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
        // A started screen without usable directions is still retryable.
        awaitingCommute?.let{markCommute(it);awaitingCommute=null}
        val departing=departureMotion.waiting(p,location.speed.takeIf{location.hasSpeed()},location.accuracy)
        val target=selected?.point
        if(arrivalMark!=null && viaStop==null && target!=null &&
            (passedDestination || trackedKm>=activeTracker.lengthKm-.085 && distance(p,map.route.last())>.075)){
            passedDestination=true
            clearJunctionHint()
            navAlert=NavAlert.NONE
            map.routeUncertain=false
            map.approach=null
            if(spokenStage!=4 && audio.speaking)stopVoice()
            spokenStage=4
            map.remainingRoute=emptyList()
            map.setManeuvers(emptyList())
            map.setSignals(emptyList(),emptyList())
            val heading=location.bearing.takeIf{location.hasBearing() && location.speed>1f} ?: deviceHeading
            val bearing=location.bearingTo(Location("destination").apply{latitude=target.lat;longitude=target.lon})
            roadDestination=relativeDirection(bearing,heading)
            val km=distance(p,target)
            instructionDistance.text=if(km>=1)"${number(km,1)} km" else "${(km*1000).roundToInt()} m"
            guidanceLabel.text=selected?.name.orEmpty()
            turnIcon.text="◆"
            followingInstruction.text=""
            if(guidanceFollow)followCamera(location) else map.renderRoute()
            return
        }
        val elapsed=if(trackedFixAt==0L)1.0 else ((lastValidFixAt-trackedFixAt)/1000.0).coerceIn(0.0,15.0)
        val reach=if(trackedFixAt==0L && trackedKm==0.0)
            (.10+distance(p,map.route.first())).coerceAtMost(1.0) else .06 + elapsed*.055
        val projection=activeTracker.project(p, trackedKm-.10, trackedKm+reach)
        val threshold=max(.025,location.accuracy/1000.0*1.5)
        val nearRamp=maneuvers.any{it.type.lowercase(Locale.ROOT) in listOf("off ramp","fork","merge") && abs(it.atKm-trackedKm)<.12}
        val complex=roadData.elevated.any{trackedKm in it} || nearRamp
        val confirmations=(if(location.accuracy<=15f)2 else 3)+if(complex)2 else 0
        val ahead=projection?.let{activeTracker.highlight(it.progressKm,it.progressKm+.035)}
        val expected=ahead?.takeIf{it.size>=2 && distance(it.first(),it.last())>.018}?.let{heading(it.first(),it.last())}
        val wrongWay=roadLock.mismatch(lastValidFixAt,expected,location.bearing.takeIf{location.hasBearing() &&
            (!location.hasBearingAccuracy() || location.bearingAccuracyDegrees<=30f)},location.speed.takeIf{location.hasSpeed()},location.accuracy)
        val reversing=projection!=null && location.hasSpeed() && location.speed>3f && projection.progressKm<trackedKm-.035
        if(projection==null || projection.distanceKm>threshold || reversing || wrongWay){
            markerGate.reset()
            if(departing){
                clearJunctionHint()
                map.setManeuvers(emptyList())
                navAlert=NavAlert.DEPARTURE
                offRouteSamples=0
                map.routeUncertain=true
                if(guidanceFollow)followCamera(location) else map.renderRoute()
                return
            }
            if(!replay && lastValidFixAt>lastOffRouteFixAt){offRouteSamples++;lastOffRouteFixAt=lastValidFixAt}
            clearJunctionHint();map.setManeuvers(emptyList());fuelHint=null
            map.approach=null;map.routeUncertain=true
            stopVoice();followingInstruction.text=""
            if(guidanceFollow)followCamera(location) else map.renderRoute()
            turnIcon.text="⌖"
            navAlert=if(offRouteSamples>=confirmations)NavAlert.OFF_ROUTE else NavAlert.CHECK_ROAD
            updateSignals()
            instructionDistance.text=if(offRouteSamples>=confirmations)"Off route" else "Checking GPS"
            guidanceLabel.text=if(offRouteSamples>=confirmations)"Finding the planned road" else "Confirming road position"
            etaLabel.text="—"
            guidanceDistance.text="Waiting for route position"
            if(offRouteSamples>=confirmations && location.hasSpeed() && location.speed>1.5f &&
                !routeBusy && now-lastRerouteAt>(if(complex)14_000L else 9_000L)){
                if(!replay && location.accuracy<=15 && arrivalMark==null && guidanceJoined)recordDiversion()
                lastRerouteAt=now
                requestGuidanceRoute()
            }
            return
        }
        navAlert=NavAlert.NONE;guidanceJoined=true;offRouteSamples=0;lastOffRouteFixAt=0L;map.approach=null;map.routeUncertain=false
        trackedKm=max(trackedKm,projection.progressKm);trackedFixAt=lastValidFixAt;map.tollProgress=trackedKm
        map.remainingRoute=activeTracker.remainingPath(trackedKm, if(guidanceFollow) 6.0 else Double.POSITIVE_INFINITY)
        legProgress=if(activeTracker.lengthKm>0)(trackedKm/activeTracker.lengthKm).toFloat().coerceIn(0f,1f) else 1f
        updateSignals()
        if(projection.distanceKm<=.025)map.guidancePosition=projection.point
        val routeProgress=if(activeTracker.lengthKm>0) trackedKm/activeTracker.lengthKm*routeLengthKm else 0.0
        val remainingKm=(routeLengthKm-routeProgress).coerceAtLeast(0.0)
        val estimatedSeconds=if(travelSteps.isNotEmpty())RouteProgress.remainingSeconds(routeProgress,travelSteps)
            else if(routeLengthKm>0)routeDurationSeconds*remainingKm/routeLengthKm else 0.0
        currentRemainingKm=remainingKm;currentRemainingSeconds=estimatedSeconds
        val endpointDistance=distance(p,map.route.last())
        val targetDistance=selected?.point?.let{distance(p,it)}?:Double.MAX_VALUE
        if(endpointDistance>.15)suppressMark=false
        if(!suppressMark && arrivalMark==null && viaStop==null && queuedStops.isEmpty() &&
            markerGate.update(lastValidFixAt,remainingKm,endpointDistance,targetDistance,location.accuracy)){
            markArrival()
        }
        if(remainingKm<=.5 || arrivalMark!=null)scanParking()
        if(remainingKm<=.2 && guidanceFollow && map.zoom>=17)updateDoorLabels(selected?.point?:p,map.zoom)
        val gap=if(expected!=null && location.hasBearing() && location.hasSpeed() && location.speed>5f &&
            (!location.hasBearingAccuracy() || location.bearingAccuracyDegrees<=30f))directionGap(expected,location.bearing.toDouble()) else null
        val matched=roadEvidence(projection.distanceKm,location.accuracy,gap,complex)
        updateRoadNotice(location,routeProgress,matched)
        if(arrivalMark==null)updateFuel(trackedKm,routeProgress) else fuelHint=null
        if(roadNotice!=null || !matched ||
            fuelHint?.let{hint->roadData.elevated.any{hint.access.km in it} && !hint.access.exit}==true)fuelHint=null
        stopAtKm?.let{km->
            val left=(km-routeProgress).coerceAtLeast(0.0)
            val secondsToStop=(estimatedSeconds-RouteProgress.remainingSeconds(km,travelSteps)).coerceAtLeast(0.0)
            stopEstimate="${ceil(secondsToStop/60).toInt()} min · ${number(left,1)} km to stop"
            if(viaStop!=null && left<.07 && snappedStop?.let{distance(p,it)<.12}==true){
                if(guidanceFollow)followCamera(location) else map.renderRoute()
                stopArrived=true;undoPlan=null;trace.stops.add(p);checkpoint();clearJunctionHint();map.setManeuvers(emptyList());navAlert=NavAlert.NONE;instructionDistance.text="Arrived at stop";guidanceLabel.text=viaStop?.name.orEmpty();followingInstruction.text="";etaLabel.text="—";guidanceDistance.text="Ready to continue";if(!say("Arrived at your stop"))cue(Cue.STOP);return
            }
        }
        val minutes=ceil(estimatedSeconds/60).toInt().coerceAtLeast(0)
        val eta=android.text.format.DateFormat.getTimeFormat(this).format(Date(System.currentTimeMillis()+estimatedSeconds.toLong()*1000))
        val hasToll=option("tollAlerts") && roadAlerts.any{it.type==Advisory.TOLL}
        etaLabel.text=eta;guidanceDistance.text=(if(hasToll)tr("Toll")+" · " else "")+"$minutes min  ·  ${number(remainingKm,1)} km"
        val upcomingMarkers=routeMarkers.asSequence().dropWhile{it.first<routeProgress+.012}
            .takeWhile{it.first<=routeProgress+2.5}.take(3).map{it.second}.toList()
        val next=maneuvers.firstOrNull{it.junction?.inside(routeProgress)==true} ?: maneuvers.firstOrNull{it.atKm>=routeProgress-.012}
        when{
            remainingKm<.035 && distance(p,map.route.last())<.06->{
                fixedExit=0;turnTitle="";caution="";risk=JunctionRisk();prompts.interrupt();insideRoundabout=false;turnPreviews=emptyList();roadReference="";roadExit="";laneHints=emptyList();roadDestination=selected?.point?.let{destinationSide(map.route,it)}?.let{"Destination on the ${it.lowercase()}"}.orEmpty()
                map.setManeuvers(emptyList());turnIcon.text="◆";instructionDistance.text="Arriving";guidanceLabel.text=selected?.name ?: "Near destination";stopArrived=false;followingInstruction.text=""
                nearDestination=viaStop==null && queuedStops.isEmpty()
                arrivalConfirmed=nearDestination && arrivalConfirmation.update(lastValidFixAt,remainingKm,distance(p,map.route.last()),selected?.point?.let{distance(p,it)}?:Double.MAX_VALUE,location.accuracy,location.speed.takeIf{location.hasSpeed()})
                if(arrivalMark!=null)instructionDistance.text=if(parkingDestination!=null)"Destination" else "Arrived"
                if(spokenStage<4 && say("You are near your destination"))spokenStage=4
            }
            next!=null->{
                arrivalConfirmation.reset()
                val hint=next.junction
                insideRoundabout=hint?.inside(routeProgress)==true
                fixedExit=next.exit

                val d=((if(insideRoundabout)hint?.exitKm?:next.atKm else next.atKm)-routeProgress).coerceAtLeast(0.0)
                turnIcon.text=next.symbol
                instructionDistance.text=turnDistance(d)
                guidanceLabel.text=next.instruction
                val boundary=next.junction?.exitKm?:next.atKm
                turnPreviews=previewTurns(previewCandidates,boundary,routeProgress)
                turnTitle=tr(if(next.symbol=="◆" && d>.15)"Straight" else visualTurn(next.type,next.symbol,next.exit))
                val target=(if(insideRoundabout)boundary else next.atKm)*activeTracker.lengthKm/routeLengthKm.coerceAtLeast(.001)
                val point=if(insideRoundabout)next.exitPoint?.takeIf{it.valid}?:next.point else next.point
                val primary=point?.takeIf{d<=2.5 && next.symbol in previewSymbols}?.let{MapManeuver(it,next.symbol,next.exit)}
                val key=primary?.takeIf{option("learnTurns",false) && d<=.5}?.let{
                    val from=activeTracker.highlight(max(0.0,target-.06),target).firstOrNull()?:return@let null
                    missedKey(it.point,heading(from,it.point),it.symbol)
                }
                if(!replay && key!=null && d<=.07 && location.accuracy<=15){
                    approaching=key;approachAt=lastValidFixAt
                }
                val learned=key!=null && settings.getStringSet("turnRepeated",emptySet()).orEmpty().contains(key)
                val gap=previewCandidates.firstOrNull{it.atKm>boundary+.005}?.atKm?.minus(boundary)
                risk=if(primary==null)JunctionRisk() else junctionRisk(hint?.approach,next.atKm,gap,
                    next.type.lowercase(Locale.ROOT) in listOf("off ramp","fork","merge"),learned)
                val near=d<=max(.12,location.speed*.008)
                val bright=primary!=null && option("turnHighlight") && near && location.accuracy<=20
                val path=if(bright)activeTracker.highlight(max(trackedKm,target-.045),target+.05) else emptyList()
                map.setManeuvers(upcomingMarkers,primary,if(bright)1.08f else if(d<.45).92f else .72f,bright,path)
                caution=when{
                    !option("junctionAlert") || !risk.complex || location.accuracy>20 || d>max(.16,location.speed*.012)->""
                    risk.learned->tr("Check this turn")
                    risk.dense->tr("Close turns ahead")
                    else->tr("Check the junction")
                }
                roadReference=next.ref;roadDestination=listOf(next.road,next.sign).filter{it.isNotBlank() && it!=next.ref}.distinct().joinToString(" · ");roadExit=next.roadExit
                laneHints=next.lanes.takeIf{d<=.65 && !insideRoundabout}.orEmpty()
                followingInstruction.text=""
                if(!departing || spokenStage==0)speakManeuver(next,d)
            }
            else->{clearJunctionHint();map.setManeuvers(emptyList());turnIcon.text="↑";instructionDistance.text="Continue";guidanceLabel.text="Following planned route";followingInstruction.text=""}
        }
        if(guidanceFollow)followCamera(location) else map.renderRoute()
    }

    private fun clearJunctionHint(){fixedExit=0;turnTitle="";caution="";risk=JunctionRisk();prompts.interrupt();insideRoundabout=false;turnPreviews=emptyList();roadReference="";roadDestination="";roadExit="";laneHints=emptyList();arrivalConfirmation.reset();arrivalConfirmed=false;nearDestination=false}
    private fun resetArrival(){markerGate.reset();arrivalConfirmation.reset();arrivalConfirmed=false;nearDestination=false}

    private fun stopGuidance(){
        map.setSheetInsets(0f,0f,false)
        map.parking(emptyList())
        closePanels()
        resumeAfterResult=false
        clearFuel()
        trace.gap();confirmArrival=false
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
        cancelRead()
        restoreGuidancePending=false
        restorePreviewPending=false
        undoPlan=null;closePanels()
        liveSummary=false;setArrival(null);parkingDestination=null;arrivalDetails=null;suppressMark=false
        resumeGuidance=false
        cancelCountdown();pinPlace=null;favoriteEdit=null;markerSelected=null;assignPlace=null;routeStepsOpen=false;stopAtKm=null;stopEstimate="";detourSummary="";directRemainingKm=null;directRemainingSeconds=null
        quickPanel=null;sheetExpanded=false;viaStop=null;queuedStops=emptyList();stopArrived=false;nextSignal=null
        stopGuidance()
        clearRoute()
        manualOrigin=false;routeOrigin=null;routeUsesGps=false;sharedOriginName=null
        searchGeneration++;searchBusy=false;searchQuery="";searchDraft="";searchStatus="";searchResults=emptyList()
        hideKeyboard()
    }

    private fun finishRequested() {
        if(arrivalMark!=null){completeTrip(true);return}
        val nearLastFix = viaStop==null && queuedStops.isEmpty() && lastGuidanceLocation?.let { fix ->
            selected?.point?.let { distance(GeoPoint(fix.latitude,fix.longitude),it)<.08 }
        }==true
        when {
            arrivalConfirmed && SystemClock.elapsedRealtime()-lastValidFixAt in 0L..15000L -> completeTrip(true)
            nearDestination || (navAlert!=NavAlert.NONE && nearLastFix) -> confirmArrival=true
            else -> completeTrip(false)
        }
    }

    private fun completeTrip(arrived:Boolean,show:Boolean=true) {
        // Only the selected commute consumes its slot. An unrelated trip is independent.
        if(option("commute",false) && arrived){
            settings.schedule().current(java.time.LocalDateTime.now())?.let{trip->
                val destination=if(trip.work)work else home
                val target=originalDestination ?: selected
                if(destination!=null && target!=null && samePlace(destination,target))markCommute(trip)
            }
        }
        // Do not immediately launch another trip when the user just ended one.
        quietSlot=settings.schedule().current(java.time.LocalDateTime.now())?.slot
        finishParking()
        val finish=gpsLocation?.takeIf{freshLocation() && gpsAccuracy<=40}
        val trip=if(currentMode=="Guidance" || guidance || resumeGuidance) trace.summary(selected?.name.orEmpty(),
            ((SystemClock.elapsedRealtime()-tripStartedAt)/1000).coerceAtLeast(0),arrived,finish)
                ?.copy(target=originalDestination?.point?:selected?.point, evidence=recentNotices.joinToString("\n"), reportedBuild=BuildConfig.VERSION_CODE) else null
        clearCheckpoint()
        endTrip()
        cue(Cue.END)
        trace=TripTrace()
        if(trip!=null){
            updateHistory { (listOf(trip) + it).take(100) }
            if(show)showSummary(trip)
        }
    }
    private fun endTrip(returnMode:String="Map"){
        discardTrip()
        plannerReturnMode="Map"
        showMode(returnMode)
        gpsLocation?.let{map.focus(it,14)}
    }
    override fun onStart(){
        super.onStart();foregroundVisible=true;map.start()
    }
    override fun onStop(){
        foregroundVisible=false
        if(!guidance || !TripForegroundService.running)stopVoice()
        if(guidance){
            if(changeBusy || review.isNotEmpty())changeBack()
            checkpoint()
            if(!TripForegroundService.running){
                val wasFollowing=guidanceFollow
                resumeGuidance=true;stopGuidance();guidanceFollow=wasFollowing;navAlert=NavAlert.PAUSED
                instructionDistance.text="Paused";guidanceLabel.text="Guidance resumes when you return"
            }
        }
        map.stop();super.onStop()
    }
    override fun onLowMemory(){super.onLowMemory();map.lowMemory()}
    override fun onSaveInstanceState(outState:Bundle){
        outState.putString("exportId",exportId)
        captureTrip()?.let{trip->
            outState.putString("tripMode",trip.mode)
            outState.putString("tripDestination",encodePlace(trip.destination).toString())
            outState.putString("tripStops",JSONArray(trip.stops.map{encodePlace(it)}).toString())
            outState.putBoolean("tripStopArrived",trip.arrivedAtStop)
            outState.putLong("tripStartedAt",trip.startedAt)
            trip.trace.arrival?.let{mark->
                outState.putString("arrivalName",mark.name)
                outState.putDouble("arrivalLat",mark.point.lat)
                outState.putDouble("arrivalLon",mark.point.lon)
                outState.putDouble("arrivalKm",mark.km)
                outState.putLong("arrivalTime",mark.time)
                originalDestination?.let{outState.putString("originalDestination",encodePlace(it).toString())}
            }
            trip.trace.started?.let{outState.putLong("tripWallStart",it)}
            outState.putDouble("tripTravelled",trip.travelled)
            if(trip.mode=="Guidance" && !recovering)checkpoint()
        }
        super.onSaveInstanceState(outState);map.save(outState)
    }
    private val refreshInsets=Runnable {
        val decor=window.decorView
        if (!isDestroyed && decor.isAttachedToWindow) ViewCompat.requestApplyInsets(decor)
    }
    private fun refreshWindowBounds(){
        val decor=window.decorView
        decor.removeCallbacks(refreshInsets)
        decor.postOnAnimation(refreshInsets)
    }
    override fun onWindowFocusChanged(hasFocus:Boolean){
        super.onWindowFocusChanged(hasFocus)
        if(hasFocus)refreshWindowBounds() else cancelCountdown()
    }
    override fun onConfigurationChanged(newConfig:Configuration){
        super.onConfigurationChanged(newConfig)
        refreshWindowBounds()
        val oldVoice=voiceCode()
        phoneLanguage=Language.resolve(newConfig.locales)
        if(oldVoice!=voiceCode())selectVoice()
        cancelCountdown()
        updateTheme()
        if(review.isNotEmpty())map.post{review.getOrNull(reviewIndex)?.let{map.fit(it.path)}}
        else if(currentMode=="RoutePreview" || currentMode=="Guidance" && !guidanceFollow)fitRoute()
    }
    override fun onPause(){
        software.patchIdle=false
        screenResumed=false
        if(quietLocation && pendingLocation && pendingRoute==null)finishLocation()
        map.pause()
        launchShared=false
        cancelCountdown()
        if(guidance)checkpoint()
        super.onPause()
    }
    override fun onResume(){
        super.onResume();foregroundVisible=true
        software.trip(currentMode=="Guidance")
        screenResumed=true
        quietSlot=null
        refreshWindowBounds()
        if(currentMode=="Guidance")toolsRevealed=true
        updateTheme()
        map.resume()
        if(callStatusEnabled && guidance)calls.refresh()
        checkComponents()
        if(recovering)return
        if((restoreGuidancePending || resumeGuidance) && currentMode=="Guidance" && !guidance){
            restoreGuidancePending=false
            startGuidance(restoring=true)
        }
        else if(restorePreviewPending){restorePreviewPending=false;resumePreview=true;selected?.let{calculateRoute(it)}}
    }
    private fun handleLaunchIntent(intent:Intent?){
        launchShared=intent?.action==Intent.ACTION_VIEW || intent?.action==Intent.ACTION_SEND
        if(launchShared){cancelCountdown();returningToCar=null}
        if(intent?.action=="com.laluan.my.END_TRIP")intent.action=null
        else consumeSharedIntent(intent)
    }
    override fun onNewIntent(intent:Intent){super.onNewIntent(intent);setIntent(intent);handleLaunchIntent(intent)}
    private fun handleBack(){
        if(sourceView!=null){
            if(sourceView!!.canGoBack())sourceView!!.goBack() else closeSource()
            return
        }
        if(arrivalDetails!=null){arrivalDetails=null;return}
        if(changeOpen || pickingPoint || proposedPlace!=null || changeBusy || review.isNotEmpty()){changeBack();return}
        if(searchMap && quickPanel==null){searchMap=false;return}
        if(quickPanel=="Map attribution"){panelBack();return}
        if(liveSummary){liveSummary=false;return}
        if(arrivalSummary!=null){showSummary(null);return}
        if(historyOpen){historyOpen=false;return}
        if(pinNearbyOpen){pinNearbyOpen=false;return}
        if(routeStepsOpen){routeStepsOpen=false;sheetExpanded=false;return}
        if(cameraSelected!=null){cameraSelected=null;return}
        if(quickPanel!=null){panelBack();return}
        when(currentMode){
            "SharedRoute"->endTrip()
            "AdjustPin"->{pinPlace=null;pinNearbyGeneration++;favoriteEdit=null;if(pinReturn=="RoutePreview"){showMode("RoutePreview");fitRoute()}else showMode(pinReturn)}
            "Guidance"->{
                if(!guidanceFollow && guidance){guidanceFollow=true;overviewButton.text="Overview";lastGuidanceLocation?.let{followCamera(it,true)}}
                else moveTaskToBack(true)
            }
            "RoutePreview"->{openSearch(focusInput=false);clearSearchFocus++}
            "Navigation"->{if(searchFocused){clearSearchFocus++;hideKeyboard();searchFocused=false}else if(assignPlace!=null){assignPlace=null;openSearch(focusInput=false);clearSearchFocus++}else{discardTrip();showMode(plannerReturnMode)}}
            "Map"->if(markerSelected!=null)markerSelected=null else if(selected!=null)endTrip() else moveTaskToBack(true)
            else->showMode("Map")
        }
    }
    override fun onDestroy(){
        window.decorView.removeCallbacks(refreshInsets)
        labelsWorker.shutdownNow()
        cancelRead()
        activeNetwork?.let{try{getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(it)}catch(_:Exception){}};stopGuidance();updates.close();cues.close();localWorker.shutdownNow();live.close();fuelWorker.shutdownNow();facilityWorker.shutdownNow();placeWorker.shutdownNow();shareWorker.shutdownNow();speech?.shutdown();speech=null;closeSource();finishLocation();worker.shutdownNow();searchWorker.shutdownNow();routeWorker.shutdownNow();signalWorker.shutdownNow();map.close();handler.removeCallbacksAndMessages(null);try{HttpResponseCache.getInstalled()?.flush()}catch(_:Exception){};super.onDestroy()}
}
