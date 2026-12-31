package com.laluan.my

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.app.Application
import android.os.storage.StorageManager
import androidx.core.net.toUri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.*
import androidx.core.content.FileProvider
import androidx.core.content.edit
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest
import java.util.zip.ZipFile

/** GitHub release assets are the catalogue. Trust for installation comes from the installed signer. */
internal class AppUpdates private constructor(private val app:Application) {
    companion object {
        private var shared:AppUpdates?=null
        @Synchronized fun get(application:Application)=shared ?: AppUpdates(application).also{shared=it}
    }
    private val prefs=app.getSharedPreferences("software", Context.MODE_PRIVATE)
    val patches=PatchUpdates(prefs)
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private val verifiedDir=File(app.filesDir,"verified-apk")
    private fun apk(r:AppRelease)=File(verifiedDir,r.sha+".apk")
    private fun partial(r:AppRelease)=File(app.filesDir,"update-"+r.sha+".part.apk")
    private var task:Job?=null
    var release by mutableStateOf(prefs.getString("release",null)?.let{raw->
        runCatching { parseRelease(JSONObject(raw)) }.getOrNull()?.takeIf {
            recommended(listOf(it),BuildConfig.VERSION_NAME,BuildConfig.VERSION_CODE)!=null
        }
    });private set
    var automatic by mutableStateOf(prefs.getBoolean("automatic",true));private set
    var wifiAuto by mutableStateOf(prefs.getBoolean("wifiAuto",false));private set
    var lastCheck by mutableLongStateOf(prefs.getLong("checked."+BuildConfig.VERSION_CODE,0));private set
    private var skipped by mutableIntStateOf(prefs.getInt("skipped",0))
    private var later by mutableLongStateOf(prefs.getLong("later",0))
    var badge by mutableStateOf(false);private set
    var status by mutableStateOf("");private set
    var busy by mutableStateOf(false);private set
    var downloading by mutableStateOf(false);private set
    var speed by mutableLongStateOf(0);private set
    var bytes by mutableLongStateOf(0);private set
    var ready by mutableStateOf(false);private set
    private var nextAttempt=0L
    private var retryDownload=0L
    private var paused=prefs.getBoolean("paused",false)
    @Volatile private var blocked=false

    private val cleanup:Job
    init {
        refresh()
        // Remove the APK used for this upgrade even if automatic checks are disabled.
        val cached=release
        cleanup=scope.launch(Dispatchers.IO){cleanupUpdates { cleanDownloads(cached) }}
    }
    private fun cleanDownloads(keep:AppRelease?){
        app.filesDir.listFiles()?.filter{it.name.matches(Regex("diff-[0-9a-f]{64}[.](tmp|part)")) &&
            (it.name.endsWith(".tmp") || it.name!="diff-"+keep?.sha+".part")}?.forEach{it.delete()}
        verifiedDir.listFiles()?.filter{it.name.matches(Regex("[0-9a-f]{64}[.]apk")) && it!=keep?.let(::apk)}?.forEach{it.delete()}
        app.filesDir.listFiles()?.filter{it.name.matches(Regex("update-[0-9a-f]{64}[.]part[.]apk")) && it!=keep?.let(::partial)}?.forEach{it.delete()}
    }
    private fun refresh() {
        val r=release
        ready=r!=null && apk(r).length()==r.size
        bytes=when { r==null->0L; ready->r.size; else->partial(r).length() }
        badge=r!=null && r.build!=skipped && System.currentTimeMillis()>=later
    }
    fun auto(value:Boolean){automatic=value;prefs.edit{putBoolean("automatic",value)}}
    fun wifi(value:Boolean){wifiAuto=value;prefs.edit{putBoolean("wifiAuto",value)}}
    fun dismiss(skip:Boolean){
        if(busy)return
        skipped=if(skip)release?.build ?: 0 else 0
        later=if(skip)0 else System.currentTimeMillis()+86400000L
        prefs.edit { putInt("skipped",skipped);putLong("later",later) }
        status=if(skip)"Version skipped" else "Reminder in 24 hours"
        refresh()
    }
    fun pause(){
        if(!downloading)return
        paused=true
        prefs.edit{putBoolean("paused",true)}
        task?.cancel()
    }
    fun onWifi():Boolean{
        val network=app.getSystemService(ConnectivityManager::class.java) ?: return false
        return network.getNetworkCapabilities(network.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)==true
    }
    fun trip(active:Boolean){
        blocked=active
        if(active && downloading)task?.cancel()
    }
    @Volatile var patchIdle=false
    private var retryPatch=0L
    private var retryCatalogue=false
    fun idle(){
        if(busy || blocked)return
        val now=System.currentTimeMillis()
        refresh()
        if(patchIdle && automatic && patches.auto && patches.pending!=null && now>=retryPatch && (!patches.wifi || onWifi()))applyPatch()
        else if(automatic && now>=nextAttempt && (retryCatalogue || now-lastCheck !in 0L until 21600000L))check()
        else if(automatic && wifiAuto && badge && !paused && !ready && now>=retryDownload && onWifi())download(true)
    }

    private fun parseRelease(o:JSONObject):AppRelease? {
        if(o.optBoolean("draft",true) || o.optString("published_at").length<10)return null
        val assets=o.optJSONArray("assets") ?: return null
        val matches=(0 until assets.length()).mapNotNull{ index->
            val a=assets.optJSONObject(index) ?: return@mapNotNull null
            if(a.optString("state")!="uploaded")return@mapNotNull null
            releaseAsset(o.optString("tag_name"),o.getBoolean("prerelease"),a.optString("name"),
                a.optLong("size"),a.optString("digest"),o.optString("published_at"),o.optString("body"))
        }
        return matches.maxByOrNull{it.build}
    }
    private fun connection(uri:URI):HttpURLConnection {
        return (uri.toURL().openConnection() as HttpURLConnection).apply{
            instanceFollowRedirects=false
            useCaches=false
            connectTimeout=10000
            readTimeout=18000
            setRequestProperty("User-Agent","LaluanMY/"+BuildConfig.VERSION_NAME)
            setRequestProperty("Accept-Encoding","identity")
        }
    }
    private fun catalogue():Triple<AppRelease?,String?,List<String>>{
        val c=connection(URI("https://api.github.com/repos/$REPO/releases?per_page=100"))
        try {
            checkCatalogueResponse(c.responseCode,c.getHeaderField("X-RateLimit-Remaining"))
            val raw=c.inputStream.bufferedReader(Charsets.UTF_8).use{input->
                val buffer=CharArray(8192)
                buildString {
                    while(true){
                        val n=input.read(buffer)
                        if(n<0)break
                        require(length+n<=4_000_000)
                        append(buffer,0,n)
                    }
                }
            }
            val array=JSONArray(raw)
            val items=(0 until array.length()).mapNotNull{
                val o=array.getJSONObject(it)
                parseRelease(o)?.let{r->r to o}
            }
            val tags=signedTags(array)
            if(array.length()>0 && items.isEmpty() && tags.isEmpty())throw CatalogueRejected()
            val best=recommended(items.map{it.first},BuildConfig.VERSION_NAME,BuildConfig.VERSION_CODE)
            val record=items.firstOrNull{it.first==best}?.second?.apply{put("body",best?.notes)}?.toString()
            return Triple(best,record,tags)
        } finally { c.disconnect() }
    }
    private suspend fun fetchCatalogue()=withContext(Dispatchers.IO) {
        try { catalogue() }
        catch(e:java.io.IOException) {
            if(!retryCheck(e))throw e
            delay(1200)
            catalogue()
        }
    }

    fun check(){
        if(busy || blocked)return
        busy=true
        val previous=status
        status="Checking for updates"
        task=scope.launch {
            try{
                val (candidate,raw,tags)=try { fetchCatalogue() }
                catch(e:CancellationException) { status=previous; throw e }
                catch(e:Exception) {
                    nextAttempt=System.currentTimeMillis()+900000L
                    status=checkResult(e,false)
                    return@launch
                }
                val changed=candidate?.sha!=release?.sha
                if(changed){skipped=0;later=0;paused=false}
                release=candidate
                lastCheck=System.currentTimeMillis()
                prefs.edit {
                    if(changed){remove("skipped");remove("later");remove("paused")}
                    putLong("checked."+BuildConfig.VERSION_CODE,lastCheck)
                    putString("release",raw)
                }
                refresh()
                status=checkResult(null,candidate!=null)
                try{
                    val result=withContext(Dispatchers.IO){patches.newest(tags)}
                    patches.offer(result)
                    if(result!=null)status="Update available"
                    retryPatch=0
                    retryCatalogue=false
                }catch(e:CancellationException){throw e}
                catch(_:Exception){
                    patches.statusFailure()
                    if(candidate==null)status="App up to date. Patch check failed."
                    retryCatalogue=true
                    nextAttempt=System.currentTimeMillis()+900000L
                }
                cleanup.join()
                withContext(Dispatchers.IO){cleanupUpdates { cleanDownloads(candidate) }}
            } finally {busy=false}
        }
    }

    fun applyPatch(manual:Boolean=false){
        val result=patches.pending?:return
        if(busy || blocked || (patches.wifi && !onWifi()))return
        retryPatch=System.currentTimeMillis()+900000L
        busy=true
        task=scope.launch{
            try{
                val bundle=withContext(Dispatchers.IO){patches.download(result)}
                if(!blocked && patchIdle && (manual || automatic && patches.auto) && (!patches.wifi || onWifi())){
                    patches.apply(bundle)
                    status=checkResult(null,release!=null)
                }
            }catch(e:CancellationException){throw e}
            catch(_:Exception){patches.statusFailure()}
            finally{busy=false}
        }
    }
    private suspend fun transfer(r:AppRelease,wifiOnly:Boolean,part:File=partial(r),url:String=r.url,total:Long=r.size) {
        if(part.length()>total)require(part.delete())
        val offset=part.length()
        if(offset==total)return
        val available=runCatching {
            val storage=requireNotNull(app.getSystemService(StorageManager::class.java))
            storage.getAllocatableBytes(storage.getUuidForPath(app.filesDir))
        }.getOrElse { android.os.StatFs(app.filesDir.path).availableBytes }
        require(available>total-offset+8_388_608L)
        var uri=URI(url)
        repeat(5){
            currentCoroutineContext().ensureActive()
            if(blocked || (wifiOnly && !onWifi()))throw CancellationException()
            require(trustedDownload(uri))
            val c=connection(uri)
            if(offset>0)c.setRequestProperty("Range","bytes=$offset-")
            try{
                val code=c.responseCode
                if(code in listOf(301,302,303,307,308)){
                    uri=uri.resolve(requireNotNull(c.getHeaderField("Location")))
                    return@repeat
                }
                if(code==416){part.delete();error("Invalid partial download")}
                var count=resumeOffset(code,c.getHeaderField("Content-Range"),offset,total)
                require(c.contentLengthLong<0 || c.contentLengthLong==total-count)
                c.inputStream.use{input->
                    FileOutputStream(part,count!=0L).use{out->
                        val buffer=ByteArray(65536)
                        var time=SystemClock.elapsedRealtime()
                        var prev=count
                        while(true){
                            currentCoroutineContext().ensureActive()
                            if(blocked)throw CancellationException()
                            val n=input.read(buffer)
                            if(n<0)break
                            require(count+n<=total)
                            out.write(buffer,0,n)
                            count+=n
                            val now=SystemClock.elapsedRealtime()
                            if(now-time>=400){
                                if(wifiOnly && !onWifi())throw CancellationException()
                                val rate=(count-prev)*1000/(now-time)
                                withContext(Dispatchers.Main){bytes=count;speed=rate}
                                time=now;prev=count
                            }
                        }
                        out.fd.sync()
                    }
                }
                require(count==total)
                return
            }finally{c.disconnect()}
        }
        error("Redirect limit")
    }

    private suspend fun delta(r:AppRelease,wifiOnly:Boolean):Boolean{
        if(partial(r).exists())return false
        val tag="v"+r.name
        val file=File(app.filesDir,"diff-"+r.sha+".part")
        val tmp=File(app.filesDir,"diff-"+r.sha+".tmp")
        try{
            val signed=signedRelease(tag).json
            val d=signed.optJSONObject("delta")?:return false
            if(d.optLong("fromBuild")!=BuildConfig.VERSION_CODE.toLong() ||
                d.optString("target")!=r.sha || d.optLong("size") !in 1 until r.size*3/5)return false
            val base=File(app.applicationInfo.sourceDir)
            if(fileDigest(base)!=d.optString("base"))return false
            val name="build"+BuildConfig.VERSION_CODE+"-to-"+r.build+".delta"
            transfer(r,wifiOnly,file,"$WEB/releases/download/$tag/$name",d.optLong("size"))
            require(fileDigest(file)==d.optString("sha256"))
            val ctx=currentCoroutineContext()
            rebuild(base,file,tmp,r.size){ctx.ensureActive();if(blocked)throw CancellationException()}
            require(verify(tmp,r) && tmp.renameTo(partial(r)))
            file.delete()
            return true
        }catch(e:CancellationException){throw e}
        catch(_:Exception){file.delete();return false}
        finally{tmp.delete()}
    }

    @Suppress("DEPRECATION")
    private fun verify(file:File,r:AppRelease):Boolean=runCatching {
        require(file.length()==r.size)
        val sha=MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input->
            val buf=ByteArray(65536)
            while(true){val n=input.read(buf);if(n<0)break;sha.update(buf,0,n)}
        }
        require(sha.digest().joinToString(""){"%02x".format(it)}==r.sha)
        val pm=app.packageManager
        val flags=if(Build.VERSION.SDK_INT>=28)PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val info=pm.getPackageArchiveInfo(file.path,flags) ?: return false
        val current=pm.getPackageInfo(app.packageName,flags)
        fun signers(item:PackageInfo) =
            (if(Build.VERSION.SDK_INT>=28)item.signingInfo?.apkContentsSigners else item.signatures)?.toSet().orEmpty()
        require(info.packageName==app.packageName && info.versionName==r.name)
        require(PackageInfoCompat.getLongVersionCode(info)==r.build.toLong() && r.build>BuildConfig.VERSION_CODE)
        require(info.applicationInfo!!.minSdkVersion<=Build.VERSION.SDK_INT)
        require(signers(current).isNotEmpty() && signers(info)==signers(current))
        ZipFile(file).use{z->
            val abis=z.entries().asSequence().map{it.name}.filter{it.startsWith("lib/") && it.endsWith(".so")}.map{it.split('/')[1]}.toSet()
            require(abis.isEmpty() || Build.SUPPORTED_ABIS.any{it in abis})
        }
        true
    }.getOrDefault(false)

    fun download(wifiOnly:Boolean=false){
        val r=release ?: return
        if(busy || blocked || ready)return
        busy=true;downloading=true;speed=0;paused=false
        prefs.edit { remove("paused") }
        retryDownload=System.currentTimeMillis()+900000L
        status="Downloading"
        task=scope.launch{
            try{
                withContext(Dispatchers.IO){
                    cleanup.join()
                    if(!delta(r,wifiOnly))transfer(r,wifiOnly)
                    ensureActive()
                    val part=partial(r)
                    if(!verify(part,r)){part.delete();return@withContext}
                    verifiedDir.mkdirs()
                    require(part.renameTo(apk(r)))
                }
                refresh()
                status=if(ready)"Ready to install" else "Verification failed"
                if(!ready){paused=true;prefs.edit{putBoolean("paused",true)}}
            }catch(_:CancellationException){status="Download paused"}
            catch(_:Exception){status="Download interrupted"}
            finally{downloading=false;busy=false;refresh()}
        }
    }

    suspend fun install(context:Context,allowed:()->Boolean){
        val r=release ?: return
        if(busy || blocked || !allowed() || !ready)return
        busy=true
        try{
            val file=apk(r)
            status="Verifying update"
            if(!withContext(Dispatchers.IO){verify(file,r)}){
                file.delete();refresh();status="Verification failed";return
            }
            if(!allowed() || blocked)return
            if(!app.packageManager.canRequestPackageInstalls()){
                status="Allow installation, then tap Install again"
                context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,("package:"+app.packageName).toUri()))
                return
            }
            val uri=FileProvider.getUriForFile(app,app.packageName+".updates",file)
            context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            status="Ready to install"
        }catch(e:CancellationException){throw e}
        catch(_:Exception){status="Installer unavailable"}
        finally {busy=false}
    }
}
