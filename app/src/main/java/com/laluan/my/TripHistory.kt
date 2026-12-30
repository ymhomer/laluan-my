package com.laluan.my

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.UUID

internal data class ArrivalMark(val name:String,val point:GeoPoint,val time:Long,val km:Double) {
    val displayTime get() = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(time))
}

internal data class TripSummary(
    val destination: String, val seconds: Long, val distanceKm: Double,
    val ended: Long, val arrived: Boolean, val segments: List<List<GeoPoint>>,
    val stops: List<GeoPoint>, val id: String = UUID.randomUUID().toString(),
    val started: Long? = null, val savedKey: String? = null,
    val arrival: ArrivalMark? = null, val finish: GeoPoint? = null, val target: GeoPoint? = null,
    val activePlan:String? = null, val evidence:String="",val reportedBuild:Int=0
) {
    val title get() = if (arrived) "Trip complete" else "Ended early"
    val duration get() = if (seconds < 60) "$seconds sec" else "${seconds / 60} min"
    val time get() = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(ended))
    private val startMillis get() = started ?: (ended - seconds * 1000)
    val startDate get() = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(startMillis))
    val crossesMidnight get() = startDate != date
    val startTime get() = (if (started == null) "Approx. " else "") +
        DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(startMillis))
    val timeRange get() = if (crossesMidnight) "$startDate $startTime → $date $time" else "$date · $startTime → $time"
    val date get() = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(ended))
}

internal class TripTrace {
    private val segments = mutableListOf<MutableList<GeoPoint>>()
    val stops = mutableListOf<GeoPoint>()
    var arrival: ArrivalMark? = null
    var started: Long? = null
    var savedKey: String? = null
    var distanceKm = 0.0
        private set
    private var lastAt = 0L
    private var split = true

    fun restore(snapshot: TripSummary) {
        segments.clear()
        snapshot.segments.forEach { segments.add(it.toMutableList()) }
        stops.clear()
        stops.addAll(snapshot.stops)
        started = snapshot.started
        savedKey = snapshot.savedKey
        distanceKm = snapshot.distanceKm
        arrival = snapshot.arrival
        lastAt = 0L
        gap()
    }

    fun gap() { split = true }

    fun add(point: GeoPoint, at: Long, accuracy: Float, speed: Float?) {
        if (at <= lastAt || !point.valid || accuracy !in 0f..40f) return
        val last = segments.lastOrNull()?.lastOrNull()
        val km = last?.let { RouteProgress.distance(it, point) } ?: 0.0
        val elapsed = at - lastAt
        lastAt = at
        if (split || elapsed > 15000 || km > .3 || km > .025 + elapsed * .00006) {
            segments.add(mutableListOf(point))
            split = false
        } else if (km >= maxOf(.005, accuracy / 1000.0) && (speed == null || speed > .8f)) {
            segments.last().add(point)
            distanceKm += km
        }
    }

    fun summary(name: String, seconds: Long, arrived: Boolean, finish:GeoPoint?=null): TripSummary? {
        if (!arrived && arrival==null && distanceKm == 0.0) return null
        return snapshot(name, seconds, arrived, finish)
    }

    fun snapshot(name: String, seconds: Long, arrived: Boolean = false, finish: GeoPoint? = null): TripSummary {
        return TripSummary(arrival?.name?:name, seconds, distanceKm, System.currentTimeMillis(), arrived || arrival!=null,
            segments.map { it.toList() }, stops.toList(), started=started, savedKey=savedKey, arrival=arrival, finish=finish)
    }
}

internal class TripStore(context: Context, filename: String = "trip-history.json") {
    companion object {
        // Serialize read-modify-write operations across activity recreation.
        val io = java.util.concurrent.Executors.newSingleThreadExecutor()
    }
    private val file = AtomicFile(File(context.noBackupFilesDir, filename))
    private fun encode(points: List<GeoPoint>) = JSONArray().apply {
        points.forEach { put(JSONArray().put(it.lat).put(it.lon)) }
    }
    private fun decode(array: JSONArray) = List(array.length()) { i ->
        val pair = array.getJSONArray(i)
        GeoPoint(pair.getDouble(0), pair.getDouble(1))
    }

    fun clear() = file.delete()

    @Synchronized fun read(): List<TripSummary> {
        if (!file.baseFile.exists() && !File(file.baseFile.path + ".bak").exists()) return emptyList()
        val records = JSONArray(file.readFully().decodeToString())
        return List(records.length()) { i ->
            val item = records.getJSONObject(i)
            val lines = item.getJSONArray("segments")
            TripSummary(item.getString("name"), item.getLong("seconds"), item.getDouble("km"),
                item.getLong("ended"), item.getBoolean("arrived"),
                List(lines.length()) { decode(lines.getJSONArray(it)) },
                decode(item.getJSONArray("stops")), item.getString("id"),
                item.optLong("started").takeIf { it > 0 }, item.optString("savedKey").takeIf { it.isNotBlank() },
                item.optJSONObject("arrival")?.let { mark -> ArrivalMark(mark.getString("name"),
                    GeoPoint(mark.getDouble("lat"),mark.getDouble("lon")),mark.getLong("time"),mark.getDouble("km")) },
                item.optJSONArray("finish")?.let{GeoPoint(it.getDouble(0),it.getDouble(1))},
                item.optJSONArray("target")?.let{GeoPoint(it.getDouble(0),it.getDouble(1))}?.takeIf { it.valid },
                item.optString("activePlan").takeIf { it.isNotEmpty() },item.optString("evidence").take(600),item.optInt("reportedBuild"))
        }
    }

    @Synchronized fun write(records: List<TripSummary>) {
        val items = JSONArray()
        for (trip in records) {
            val lines = JSONArray()
            trip.segments.forEach { lines.put(encode(it)) }
            items.put(JSONObject().put("id", trip.id).put("name", trip.destination)
                .put("seconds", trip.seconds).put("km", trip.distanceKm).put("ended", trip.ended)
                .put("activePlan",trip.activePlan).put("evidence",trip.evidence).put("reportedBuild",trip.reportedBuild)
                .put("target",trip.target?.let{JSONArray().put(it.lat).put(it.lon)})
                .put("finish",trip.finish?.let{JSONArray().put(it.lat).put(it.lon)})
                .put("arrival",trip.arrival?.let{JSONObject().put("name",it.name).put("time",it.time)
                    .put("km",it.km).put("lat",it.point.lat).put("lon",it.point.lon)})
                .put("started",trip.started).put("savedKey",trip.savedKey)
                .put("arrived", trip.arrived).put("segments", lines).put("stops", encode(trip.stops)))
        }
        val stream = file.startWrite()
        try {
            stream.write(items.toString().encodeToByteArray())
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
    }
}
