package com.laluan.my

import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.net.URL
import java.net.HttpURLConnection
import java.security.MessageDigest
import java.util.concurrent.Executors

/** Versioned, data-only service configuration. No downloaded executable code is loaded. */
internal class ComponentUpdates(private val prefs: SharedPreferences) {
    data class Config(val version: Long, val photon: String, val osrm: String, val overpass: String, val day: String, val night: String)
    companion object {
        val defaults = Config(0, "https://photon.komoot.io/api/", "https://router.project-osrm.org", "https://overpass-api.de/api/interpreter", "https://tiles.openfreemap.org/styles/liberty", "https://tiles.openfreemap.org/styles/dark")
        fun safeUrl(value: String): Boolean = try {
            val url = URL(value)
            url.protocol == "https" && url.host.isNotBlank() && url.userInfo == null && url.ref == null && url.query == null
        } catch (_: Exception) { false }
        fun parse(raw: String): Config {
            val json = JSONObject(raw)
            require(json.getInt("schema") == 1)
            val version = json.getLong("version")
            require(version >= 0)
            val config = Config(version, json.getString("photon"), json.getString("osrm"), json.getString("overpass"), json.getString("day"), json.getString("night"))
            require(listOf(config.photon, config.osrm, config.overpass, config.day, config.night).all(::safeUrl))
            return config
        }
    }
    private val handler = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private var closed = false
    private var generation = 0
    @Volatile var config = read("componentActive") ?: defaults
        private set
    var version by mutableStateOf(config.version)
        private set
    var automatic by mutableStateOf(prefs.getBoolean("componentAuto", true))
        private set
    var manifestUrl by mutableStateOf(prefs.getString("componentManifest", "").orEmpty())
        private set
    var status by mutableStateOf(if (manifestUrl.isBlank()) "Update source not configured" else "Ready")
        private set
    var lastUpdated by mutableStateOf(prefs.getLong("componentUpdated", 0))
        private set
    private var pending = prefs.getString("componentPending", null)
    private var busy = false
    private fun read(key: String): Config? = try { prefs.getString(key, null)?.let(::parse) } catch (_: Exception) { null }
    fun changeAutomatic(value: Boolean) { automatic = value; prefs.edit().putBoolean("componentAuto", value).apply(); if (!value) { generation++; busy = false; pending = null; prefs.edit().remove("componentPending").apply(); status = "Automatic updates off" } }
    fun setSource(value: String): Boolean {
        val url = value.trim()
        if (url.isNotEmpty() && !safeUrl(url)) return false
        generation++; busy = false; pending = null
        manifestUrl = url; prefs.edit().putString("componentManifest", url).remove("componentPending").apply()
        status = if (url.isBlank()) "Update source not configured" else "Ready"
        return true
    }
    private fun getJson(url: String, limit: Int): JSONObject {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 8000
        connection.readTimeout = 10000
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("User-Agent", "LaluanMY/0.9.0-alpha.2")
        return try {
            require(connection.responseCode == 200)
            val raw = connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    require(output.size() + count <= limit)
                    output.write(buffer, 0, count)
                }
                output.toString("UTF-8")
            }
            JSONObject(raw)
        } finally { connection.disconnect() }
    }
    private fun validateChangedServices(next: Config, old: Config) {
        if (next.photon != old.photon) require(getJson(next.photon + "?q=Kuala%20Lumpur&countrycode=MY&limit=1", 262144).optJSONArray("features") != null)
        if (next.osrm != old.osrm) require(getJson(next.osrm.trimEnd('/') + "/nearest/v1/driving/101.69,3.14?number=1", 262144).optString("code") == "Ok")
        if (next.overpass != old.overpass) {
            val query = java.net.URLEncoder.encode("[out:json][timeout:5];node(3.14,101.69,3.1401,101.6901);out count;", "UTF-8")
            require(getJson(next.overpass + "?data=" + query, 262144).optJSONArray("elements") != null)
        }
        listOf(next.day to old.day, next.night to old.night).forEach { (style, previous) ->
            if (style != previous) { val document = getJson(style, 2097152); require(document.optInt("version") == 8 && document.optJSONObject("sources") != null) }
        }
    }
    fun check(manual: Boolean = false) {
        if (busy || closed || (!automatic && !manual)) return
        if (manifestUrl.isBlank()) { status = "Update source not configured"; return }
        val now = System.currentTimeMillis()
        if (!manual && now - prefs.getLong("componentChecked", 0) < 6 * 60 * 60 * 1000L) return
        prefs.edit().putLong("componentChecked", now).apply()
        busy = true; status = "Checking…"
        val source = manifestUrl; val ticket = ++generation
        worker.execute {
            try {
                val envelope = getJson(source, 65536)
                val payload = envelope.getString("payload")
                val hash = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 255) }
                require(hash.equals(envelope.getString("sha256"), true))
                val next = parse(payload)
                val current = config
                if (next.version > current.version) validateChangedServices(next, current)
                handler.post {
                    if (closed || ticket != generation) return@post
                    busy = false
                    if (next.version > config.version) {
                        pending = payload; prefs.edit().putString("componentPending", payload).apply(); status = "Update ready"
                    } else status = "Up to date"
                }
            } catch (_: Exception) {
                handler.post { if (!closed && ticket == generation) { busy = false; status = "Update unavailable · current data retained" } }
            }
        }
    }
    fun applyWhenIdle(): Boolean {
        val value = pending ?: return false
        val next = try { parse(value) } catch (_: Exception) { pending = null; prefs.edit().remove("componentPending").apply(); return false }
        if (next.version <= config.version) { pending = null; prefs.edit().remove("componentPending").apply(); return false }
        lastUpdated = System.currentTimeMillis()
        prefs.edit().putString("componentPrevious", prefs.getString("componentActive", null)).putString("componentActive", value).remove("componentPending").putLong("componentUpdated", lastUpdated).apply()
        pending = null; config = next; version = next.version; status = "Updated"; return true
    }
    fun restore(): Boolean {
        generation++; busy = false
        val old = read("componentPrevious") ?: defaults
        val raw = prefs.getString("componentPrevious", null)
        prefs.edit().putString("componentActive", raw).remove("componentPrevious").remove("componentPending").apply()
        pending = null; config = old; version = old.version; automatic = false; prefs.edit().putBoolean("componentAuto", false).apply(); status = "Previous configuration restored · automatic updates off"; return true
    }
    fun close() { closed = true; worker.shutdownNow() }
}
