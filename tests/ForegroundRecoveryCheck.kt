package com.laluan.my

fun main() {
    val events=mutableListOf<String>()
    fun renderer()=MapLifecycle(
        {events.add("start")},{events.add("resume")},{events.add("pause")},
        {events.add("stop")},{events.add("destroy")}
    )
    val map=renderer()
    map.start()
    map.start()
    check(!map.resumed)
    repeat(500) {
        map.resume()
        map.resume()
        check(map.resumed)
        map.pause()
        map.pause()
        check(!map.resumed)
    }
    check(events==listOf("start")+List(500){listOf("resume","pause")}.flatten())
    events.clear()
    map.resume()
    map.stop()
    map.stop()
    map.resume()
    check(!map.resumed)
    map.start()
    map.resume()
    map.close()
    map.close()
    map.start()
    map.resume()
    check(map.closed && !map.resumed)
    check(events==listOf("resume","pause","stop","start","resume","pause","stop","destroy"))
    events.clear()
    renderer().apply { start();stop();close() }
    check(events==listOf("start","stop","destroy"))
    println("PASS: 500 short interruptions, repeated callbacks, stop and return, destruction and late resume")

    val reads=TripReadGate()
    repeat(500) {
        val first=reads.begin()
        check(runCatching{reads.begin()}.isFailure)
        if(it%2==0)reads.cancel() else check(reads.finish(first)) // timeout
        val retry=reads.begin()
        check(!reads.finish(first)) // stale read must not dismiss the retry
        check(reads.finish(retry))
        check(!reads.finish(retry)) // queued timeout after successful read
        reads.cancel()
    }
    println("PASS: 500 cancel or timeout, retry and stale trip read sequences")
}
