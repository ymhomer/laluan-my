package com.laluan.my
import java.io.*
import java.net.*
import java.nio.file.Files
import android.content.Context
object BuildConfig{const val VERSION_NAME="test"}
fun main(args:Array<String>){
    val dir=File(args.single())
    val here=Context(Files.createTempDirectory(dir.toPath(),"cache-replay").toFile())
    val calls=java.util.concurrent.atomic.AtomicInteger(0)
    val fail=java.util.concurrent.atomic.AtomicBoolean(false)
    URL.setURLStreamHandlerFactory { protocol ->
        check(protocol=="https")
        object:URLStreamHandler(){
            override fun openConnection(url:URL):URLConnection=object:HttpURLConnection(url){
                override fun connect(){}
                override fun disconnect(){}
                override fun usingProxy()=false
                override fun getResponseCode():Int{
                    calls.incrementAndGet()
                    return if(fail.get())503 else 200
                }
                override fun getInputStream()=when{
                    url.path.endsWith("/forecast/")->File(dir,"forecast.json")
                    url.path.endsWith("/warning/")->File(dir,"warning.json")
                    url.path.endsWith("getdisse.php")->File(dir,"flood.json")
                    url.path.endsWith("latestreadingstrendabc.json")->File(dir,"levels.json")
                    url.path.endsWith("fuelprice.csv")->File(dir,"fuel.csv").apply{
                        writeText("series_type,date,ron95,ron97,diesel\nlevel,"+malaysiaTime().toLocalDate()+",3.37,3.70,4.22")
                    }
                    else->File("app/src/main/assets/rates-my.json")
                }.inputStream()
            }
        }
    }
    val feeds=Feed.entries.toSet()
    fun replay(online:Boolean){
        val instance=LiveRepository(here)
        try{
            instance.refresh(feeds,online,false)
            val end=System.currentTimeMillis()+30000
            while(instance.states.values.any{it.busy} && System.currentTimeMillis()<end)Thread.sleep(50)
            check(instance.states.size==feeds.size && instance.states.values.none{it.busy})
            check(instance.tariffs.size==7 && instance.fuel.first().sen[PumpRate.PETROL]==337)
            check(instance.forecast.isNotEmpty() && instance.alerts.isNotEmpty() && instance.levels.isNotEmpty()){instance.states}
            if(online && !fail.get())check(instance.states.all{(key,v)->v.fresh(key,System.currentTimeMillis())})
            if(!online)check(instance.states.values.all{it.cached})
            if(fail.get())check(instance.states.values.all{it.failed && it.cached})
            instance.refresh(feeds,online,false)
            check(instance.states.values.none{it.busy})
        }finally{instance.close()}
    }
    replay(true)
    check(calls.get()==feeds.size)
    replay(false)
    check(calls.get()==feeds.size)
    here.cacheDir.listFiles()!!.forEach{file->
        val feed=feeds.single{file.name=="live-"+it.name+".json"}
        check(file.setLastModified(System.currentTimeMillis()-feed.minutes*61000L))
    }
    fail.set(true)
    replay(true)
    check(calls.get()==2*feeds.size)
    val t=System.currentTimeMillis()
    val state=FeedState(t)
    check(!state.fresh(Feed.FORECAST,t-1) && state.fresh(Feed.FORECAST,t+3599999) && !state.fresh(Feed.FORECAST,t+3600000))
    val gauges=File(here.cacheDir,"live-WATER.json")
    check(gauges.setLastModified(t-7200000L))
    val offline=LiveRepository(here)
    try{
        offline.refresh(setOf(Feed.WATER),false)
        val until=System.currentTimeMillis()+10000L
        while(offline.states[Feed.WATER]?.busy==true && System.currentTimeMillis()<until)Thread.sleep(10)
        check(offline.levels.single().let{it.district=="Pontian" && it.reading==null && it.metres==null})
        check(offline.states[Feed.WATER]!!.time==0L && calls.get()==2*feeds.size)
    }finally{offline.close()}
    println("PASS: negative age, one-hour forecast boundary and offline district without stale readings")
    println("PASS: live repository JVM simulation with synthetic feeds, initial refresh, offline restore, stale cache with HTTP 503, retry suppression and tariff fallback")
}
