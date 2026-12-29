package com.laluan.my

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

internal class NavigationCues(context:Context,private val focus:GuidanceAudio){
    private val pool=SoundPool.Builder().setMaxStreams(1).setAudioAttributes(AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    private val samples=mapOf(Cue.START to R.raw.cue_start,Cue.TURN to R.raw.cue_turn,
        Cue.DEVIATION to R.raw.cue_deviation,Cue.ROUTED to R.raw.cue_routed,Cue.LOST to R.raw.cue_lost,
        Cue.FOUND to R.raw.cue_found,Cue.STOP to R.raw.cue_stop,Cue.ARRIVAL to R.raw.cue_arrival,
        Cue.SPEED to R.raw.cue_turn,Cue.FUEL to R.raw.cue_fuel,Cue.END to R.raw.cue_end).mapValues { pool.load(context,it.value,1) }
    private val handler=Handler(Looper.getMainLooper())
    private var gate=CueGate()
    private var stream=0
    private var owner:String?=null
    fun reset(){gate=CueGate()}
    fun stop(){
        handler.removeCallbacksAndMessages(null)
        if(stream!=0) pool.stop(stream)
        stream=0
        owner?.let{focus.release(it)}
        owner=null
    }
    fun play(event:Cue,volume:Float,media:String,preview:Boolean=false){
        val now=SystemClock.elapsedRealtime()
        if(volume<=0 || focus.speaking || (!preview && !gate.allow(event,now)))return
        stop()
        val id="cue-$now"
        if(!runCatching{focus.acquire(id,media)}.getOrDefault(false))return
        owner=id
        stream=pool.play(samples.getValue(event),volume,volume,1,0,1f)
        if(stream==0)stop() else handler.postDelayed({stop()},390)
    }
    fun close(){stop();pool.release()}
}
