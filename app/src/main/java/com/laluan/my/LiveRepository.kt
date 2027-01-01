package com.laluan.my

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.AtomicFile
import androidx.compose.runtime.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.net.HttpURLConnection
import java.util.concurrent.Executors

internal enum class Feed(val title:String,val minutes:Int,val url:String){
    FORECAST("MET Malaysia · Forecast",60,"https://api.data.gov.my/weather/forecast/?contains=Ds@location__location_id&limit=2000"),
    WARNINGS("MET Malaysia · Alerts",10,"https://api.data.gov.my/weather/warning/?limit=100"),
    WATER("JPS · Water levels",15,"https://publicinfobanjir.water.gov.my/wp-content/themes/enlighten/data/latestreadingstrendabc.json"),
    FLOOD("JPS · Flood forecast",15,"https://publicinfobanjir.water.gov.my/wp-content/themes/enlighten/query/getdisse.php"),
    FUEL("MOF · data.gov.my",360,"https://storage.data.gov.my/commodities/fuelprice.csv"),
    TOLLS("LATAR · Class 1",1440,"https://raw.githubusercontent.com/ymhomer/laluan-my/main/app/src/main/assets/rates-my.json")
}

internal data class FeedState(val time:Long=0,val failed:Boolean=false,val busy:Boolean=false,val cached:Boolean=false){
    fun fresh(feed:Feed,now:Long)=time>0 && now-time in 0L until feed.minutes*60000L
}
internal class LiveRepository(context:Context){
    private val app=context.applicationContext
    private val worker=Executors.newFixedThreadPool(2)
    private val main=Handler(Looper.getMainLooper())
    private val attempts=mutableMapOf<Feed,Long>()
    private val failures=mutableMapOf<Feed,Int>()
    private val loaded=mutableSetOf<Feed>()
    @Volatile private var closed=false
    val states=mutableStateMapOf<Feed,FeedState>()
    var forecast by mutableStateOf<List<Prediction>>(emptyList());private set
    var alerts by mutableStateOf<List<WeatherItem>>(emptyList());private set
    var levels by mutableStateOf<List<Station>>(emptyList());private set
    var floods by mutableStateOf<List<FloodBulletin>>(emptyList());private set
    var fuel by mutableStateOf<List<FuelWeek>>(emptyList());private set
    var tariffs by mutableStateOf<List<Tariff>>(emptyList());private set
    private fun fetch(feed:Feed):String{
        val c=URL(feed.url).openConnection() as HttpURLConnection
        c.connectTimeout=6000
        c.readTimeout=10000
        c.useCaches=false
        c.instanceFollowRedirects=false
        c.setRequestProperty("User-Agent","LaluanMY/"+BuildConfig.VERSION_NAME)
        try{
            require(c.responseCode==200)
            val max=if(feed==Feed.TOLLS)128000 else 4_000_000
            require(c.contentLengthLong<=max)
            val bytes=c.inputStream.use{source->
                val out=java.io.ByteArrayOutputStream()
                val buffer=ByteArray(16384)
                while(true){
                    val count=source.read(buffer)
                    if(count<0)break
                    require(!closed && out.size()+count<=max)
                    out.write(buffer,0,count)
                }
                out.toByteArray()
            }
            return String(bytes,Charsets.UTF_8)
        }finally{c.disconnect()}
    }

    // Validate away from the UI thread. Only a fully parsed feed may replace its cache.
    private fun parse(feed:Feed,raw:String):()->Unit=when(feed){
        Feed.FORECAST->{
            val rows=forecasts(JSONArray(raw))
            require(rows.any{it.date==malaysiaTime().toLocalDate()})
            ({forecast=rows})
        }
        Feed.WARNINGS->{
            val array=JSONArray(raw)
            val rows=weatherItems(array,false)
            require(rows.isNotEmpty() || (0 until array.length()).all{
                array.optJSONObject(it)?.optString("heading_en").equals("No Advisory",true)
            })
            ({alerts=rows})
        }
        Feed.WATER->{
            val rows=stations(JSONArray(raw))
            val time=malaysiaTime()
            require(rows.any{it.current(time)})
            ({levels=rows})
        }
        Feed.FLOOD->{
            val entries=floodBulletins(JSONArray(raw))
            ({floods=entries})
        }
        Feed.FUEL->{
            val rows=fuelWeeks(raw,malaysiaTime().toLocalDate())
            ({fuel=rows})
        }
        Feed.TOLLS->{
            val table=rates(JSONObject(raw))
            ({tariffs=table})
        }
    }

    private fun reusable(feed:Feed,state:FeedState,now:Long):Boolean{
        if(!state.fresh(feed,now))return false
        if(feed!=Feed.FUEL)return true
        val day=malaysiaTime().toLocalDate()
        return fuel.firstOrNull()?.valid(day)==true
    }
    fun refresh(enabled:Set<Feed>,online:Boolean,force:Boolean=false){
        if(closed)return
        for(feed in enabled){
            val now=System.currentTimeMillis()
            val prior=states[feed]?:FeedState()
            val backoff=if((failures[feed]?:0)==0)60000L else (120000L shl (failures.getValue(feed)-1).coerceIn(0,6)).coerceAtMost(feed.minutes*60000L)
            if(prior.busy || now-(attempts[feed]?:0L) in 0L until (if(force)60000L else backoff))continue
            val initial=loaded.add(feed)
            if(!initial && (!online || (!force && reusable(feed,prior,now))))continue
            val reusableForRefresh=reusable(feed,prior,now)
            states[feed]=prior.copy(busy=true)
            worker.execute{
                val file=AtomicFile(File(app.cacheDir,"live-"+feed.name+".json"))
                val saved=file.baseFile.lastModified()
                var previous=prior
                if(initial){
                    val restore=if(saved>0 && now-saved in 0..(if(feed==Feed.FUEL)604800000L else feed.minutes*120000L))
                        runCatching{parse(feed,String(file.readFully(),Charsets.UTF_8))}.getOrNull() else null
                    if(restore==null && feed==Feed.WATER && saved>0 && now-saved in 0..86400000L){
                        // Coordinates remain useful offline. Never revive old measurements.
                        val points=runCatching{stations(JSONArray(String(file.readFully(),Charsets.UTF_8)))
                            .map{it.copy(level="",reading=null,metres=null)}}.getOrNull()
                        if(!points.isNullOrEmpty())main.post{if(!closed)levels=points}
                    }
                    if(restore!=null){
                        previous=FeedState(saved,cached=true)
                        main.post{if(!closed){
                            restore()
                            states[feed]=previous.copy(busy=true)
                        }}
                    }else if(feed==Feed.TOLLS){
                        val built=runCatching{parse(feed,app.assets.open("rates-my.json").bufferedReader().use{it.readText()})}.getOrNull()
                        main.post{if(!closed)built?.invoke()}
                    }
                }
                val useCache=if(initial)previous.fresh(feed,System.currentTimeMillis()) else reusableForRefresh
                val result=if(online && (force || !useCache))runCatching{
                    val raw=fetch(feed)
                    val update=parse(feed,raw)
                    runCatching{
                        val stream=file.startWrite()
                        try{stream.write(raw.toByteArray());file.finishWrite(stream)}
                        catch(e:Exception){file.failWrite(stream)}
                    }
                    update
                } else null
                main.post{
                    if(!closed){
                        if(result!=null)attempts[feed]=System.currentTimeMillis()
                        if(result!=null)failures[feed]=if(result.isSuccess)0 else (failures[feed]?:0)+1
                        result?.getOrNull()?.invoke()
                        states[feed]=if(result?.isSuccess==true)FeedState(System.currentTimeMillis())
                            else previous.copy(failed=result?.isFailure==true,busy=false,cached=previous.time>0)
                    }
                }
            }
        }
    }
    fun close(){closed=true;worker.shutdownNow();main.removeCallbacksAndMessages(null)}
}
