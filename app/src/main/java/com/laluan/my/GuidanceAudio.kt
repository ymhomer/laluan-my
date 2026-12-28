package com.laluan.my

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager

/** Owns only transient navigation audio focus. The OS restores media playback/volume. */
internal class GuidanceAudio(context: Context, private val interrupted: () -> Unit) {
    private val manager = context.getSystemService(AudioManager::class.java)
    private var request: AudioFocusRequest? = null
    private var owner: String? = null
    val speaking get() = owner?.startsWith("nav-")==true
    fun acquire(id: String, mode: String): Boolean {
        release()
        if (mode == "Mute guidance") return false
        owner = id
        if (mode == "Mix audio") return true
        val focus = AudioFocusRequest.Builder(if (mode == "Pause media") AudioManager.AUDIOFOCUS_GAIN_TRANSIENT else AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setOnAudioFocusChangeListener { change -> if (change < 0 && owner == id) { interrupted(); release() } }
            .build()
        if (manager.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) { owner = null; return false }
        request = focus
        return true
    }
    fun release(id: String? = null) {
        if (id != null && owner != id) return
        val old = request
        request = null; owner = null
        if (old != null) manager.abandonAudioFocusRequest(old)
    }
}
