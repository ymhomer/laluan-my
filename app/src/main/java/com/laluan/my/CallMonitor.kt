package com.laluan.my

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Observes only the system audio mode during a trip; no phone-state permission. */
internal class CallMonitor(context: Context, private val changed: () -> Unit) {
    enum class State { IDLE, RINGING, COMMUNICATION }
    private val manager = context.getSystemService(AudioManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    var state by mutableStateOf(State.IDLE)
        private set
    val active get() = state != State.IDLE
    private var monitoring = false
    private fun readMode(): State = try {
        when (manager.mode) {
            AudioManager.MODE_RINGTONE -> State.RINGING
            AudioManager.MODE_IN_CALL, AudioManager.MODE_IN_COMMUNICATION -> State.COMMUNICATION
            else -> State.IDLE
        }
    } catch (_: Exception) { State.IDLE }
    fun audioBusy(): Boolean = readMode() != State.IDLE
    private val poll = object : Runnable {
        override fun run() {
            if (!monitoring) return
            val next = readMode()
            if (state != next) { state = next; changed() }
            handler.postDelayed(this, 750)
        }
    }
    fun refresh() {
        if (monitoring) return
        monitoring = true; poll.run()
    }
    fun close() {
        monitoring = false; handler.removeCallbacks(poll)
        state = State.IDLE
    }
}
