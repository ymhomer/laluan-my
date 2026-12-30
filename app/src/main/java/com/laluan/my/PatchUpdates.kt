package com.laluan.my

import android.content.SharedPreferences
import androidx.compose.runtime.*
import androidx.core.content.edit
import java.net.URI
import java.net.HttpURLConnection
import java.util.Base64
import org.json.JSONArray
import org.json.JSONObject

internal data class SignedRelease(val tag:String,val json:JSONObject,val raw:ByteArray,val signature:ByteArray)
internal data class PatchResult(val data:SignedRelease,val target:PatchMeta)
internal data class PatchBundle(val pack:Pack,val record:String)

internal fun signedTags(releases:JSONArray):List<String> = (0 until releases.length()).mapNotNull{index->
    val entry=releases.optJSONObject(index)?:return@mapNotNull null
    if(entry.optBoolean("draft",true) || entry.optString("published_at").length<10)return@mapNotNull null
    val tag=entry.optString("tag_name")
    if(!tag.matches(Regex("patch-b[0-9]{1,8}-p[0-9]{3,6}")) && (!tag.startsWith("v") || track(tag.drop(1))==null))return@mapNotNull null
    val assets=entry.optJSONArray("assets")?:return@mapNotNull null
    val names=(0 until assets.length()).mapNotNull{assets.optJSONObject(it)?.takeIf{a->a.optString("state")=="uploaded"}?.optString("name")}
    tag.takeIf{"update.json" in names && "update.sig" in names}
}.distinct()

internal fun releaseBytes(tag:String,name:String,limit:Int):ByteArray{
    var uri=URI("$WEB/releases/download/$tag/$name")
    repeat(5){
        require(trustedDownload(uri))
        val c=uri.toURL().openConnection() as HttpURLConnection
        try{
            c.instanceFollowRedirects=false
            c.connectTimeout=6000
            c.readTimeout=9000
            c.useCaches=false
            c.setRequestProperty("Accept-Encoding","identity")
            if(c.responseCode in listOf(301,302,303,307,308)){
                uri=uri.resolve(requireNotNull(c.getHeaderField("Location")))
                return@repeat
            }
            require(c.responseCode==200 && c.contentLengthLong<=limit)
            return c.inputStream.use{source->
                val bytes=ByteArray(limit+1)
                var at=0
                while(at<=limit){
                    val n=source.read(bytes,at,bytes.size-at)
                    if(n<0)break
                    at+=n
                }
                require(at in 1..limit)
                bytes.copyOf(at)
            }
        }finally{c.disconnect()}
    }
    error("Redirect limit")
}

internal fun signedRelease(tag:String):SignedRelease{
    val bytes=releaseBytes(tag,"update.json",16384)
    val signature=releaseBytes(tag,"update.sig",80)
    return SignedRelease(tag,PatchPolicy.manifest(bytes,signature,tag),bytes,signature)
}

internal class PatchUpdates(private val prefs:SharedPreferences){
    private val build=BuildConfig.VERSION_CODE
    private val channel=track(BuildConfig.VERSION_NAME)!!.name
    private val prefix="pack.$build."
    private fun restore(key:String):Pack?=runCatching{
        val pieces=requireNotNull(prefs.getString(prefix+key,null)).split(':')
        fun read(i:Int)=Base64.getDecoder().decode(pieces[i])
        val manifest=PatchPolicy.manifest(read(1),read(2),pieces[0])
        PatchPolicy.decode(requireNotNull(PatchPolicy.patch(manifest,build,channel)),read(3))
    }.getOrNull()
    var active by mutableStateOf(restore("active")?:restore("backup")?:Pack());private set
    private val highest get()=prefs.getInt(prefix+"high",0)
    var auto by mutableStateOf(prefs.getBoolean("packAuto",true));private set
    var wifi by mutableStateOf(prefs.getBoolean("packWifi",false));private set
    var unseen by mutableStateOf(prefs.getBoolean(prefix+"new",false));private set
    var pending by mutableStateOf<PatchResult?>(null);private set
    var status by mutableStateOf("");private set
    var history by mutableStateOf(prefs.getString(prefix+"log","").orEmpty());private set
    fun statusFailure(){status="Verification failed"}
    fun seen(){unseen=false;prefs.edit{putBoolean(prefix+"new",false)}}
    fun automatic(value:Boolean){auto=value;prefs.edit{putBoolean("packAuto",value)}}
    fun wifiOnly(value:Boolean){wifi=value;prefs.edit{putBoolean("packWifi",value)}}
    fun newest(tags:List<String>):PatchResult?{
        val found=tags.take(8).mapNotNull{
            val release=signedRelease(it)
            PatchPolicy.patch(release.json,build,channel)?.let{m->PatchResult(release,m)}
        }
        return found.maxByOrNull{it.target.version}?.takeIf{it.target.version>highest}
    }
    fun offer(result:PatchResult?){pending=result;status=if(result!=null)"Update available" else ""}
    fun download(result:PatchResult):PatchBundle{
        val (data,meta)=result
        val bytes=releaseBytes(data.tag,meta.name,meta.bytes)
        val pack=PatchPolicy.decode(meta,bytes)
        val record=data.tag+":"+listOf(data.raw,data.signature,bytes).joinToString(":"){Base64.getEncoder().encodeToString(it)}
        return PatchBundle(pack,record)
    }
    fun apply(bundle:PatchBundle){
        val pack=bundle.pack
        require(pack.number>highest)
        val log=(pack.title+" · "+pack.note+"\n"+history).trim().lines().take(12).joinToString("\n")
        val previous=prefs.getString(prefix+"active",null)
        prefs.edit{
            putString(prefix+"backup",previous)
            putString(prefix+"active",bundle.record)
            putInt(prefix+"high",pack.number)
            putBoolean(prefix+"new",true)
            putString(prefix+"log",log)
        }
        active=pack;unseen=true;pending=null;status="Patch applied";history=log
    }
    fun rollback(){
        val previous=restore("backup")
        val record=if(previous!=null)prefs.getString(prefix+"backup",null) else null
        prefs.edit{putString(prefix+"active",record);remove(prefix+"backup");remove(prefix+"new")}
        active=previous?:Pack()
        unseen=false;status="Restored previous settings"
    }
}
