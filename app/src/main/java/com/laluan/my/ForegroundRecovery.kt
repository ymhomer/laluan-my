package com.laluan.my

/** Main-thread transitions. Only a matching, still-active read can restore a trip. */
internal class TripReadGate {
    private var sequence = 0L
    private var pending: Long? = null

    fun begin(): Long {
        check(pending == null)
        return (++sequence).also { pending = it }
    }

    fun finish(ticket: Long): Boolean {
        if (pending != ticket) return false
        pending = null
        return true
    }

    fun cancel() { pending = null }
}

/** A pause does not always lead to a stop, for example when a dialog covers the activity. */
internal class MapLifecycle(
    private val startView: () -> Unit,
    private val resumeView: () -> Unit,
    private val pauseView: () -> Unit,
    private val stopView: () -> Unit,
    private val destroyView: () -> Unit
) {
    private var started = false
    var resumed = false
        private set
    var closed = false
        private set

    fun start() {
        if (started || closed) return
        started = true
        startView()
    }
    fun resume() {
        if (!started || resumed || closed) return
        resumed = true
        resumeView()
    }
    fun pause() {
        if (!resumed) return
        resumed = false
        pauseView()
    }
    fun stop() {
        if (!started) return
        pause()
        started = false
        stopView()
    }
    fun close() {
        if (closed) return
        stop()
        closed = true
        destroyView()
    }
}
