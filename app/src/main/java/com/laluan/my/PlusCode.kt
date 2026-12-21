package com.laluan.my

import java.util.Locale
import kotlin.math.floor
import kotlin.math.pow

/** Open Location Code decoding from the public specification. No Google service is used. */
internal object PlusCode {
    private const val alphabet = "23456789CFGHJMPQRVWX"
    private val pairSizes = doubleArrayOf(20.0, 1.0, .05, .0025, .000125)
    private val pattern = Regex("^([23456789CFGHJMPQRVWX]{2,8}\\+[23456789CFGHJMPQRVWX]{2,7})(?:[,\\s]+(.+))?$", RegexOption.IGNORE_CASE)
    data class Input(val code: String, val locality: String) {
        val full get() = code.indexOf('+') == 8
    }
    fun parse(value: String): Input? {
        val match = pattern.matchEntire(value.trim()) ?: return null
        val code = match.groupValues[1].uppercase(Locale.ROOT)
        if (code.indexOf('+') % 2 != 0) return null
        return Input(code, match.groupValues[2].trim())
    }
    fun decode(code: String): GeoPoint? {
        val input = parse(code) ?: return null
        if (!input.full) return null
        val chars = input.code.replace("+", "")
        if (chars.length !in 10..15 || alphabet.indexOf(chars[0]) >= 9 || alphabet.indexOf(chars[1]) >= 18) return null
        var lat = -90.0
        var lon = -180.0
        var latSize = .000125
        var lonSize = .000125
        for (pair in 0..4) {
            val size = pairSizes[pair]
            lat += alphabet.indexOf(chars[pair * 2]) * size
            lon += alphabet.indexOf(chars[pair * 2 + 1]) * size
        }
        for (i in 10 until chars.length) {
            val index = alphabet.indexOf(chars[i])
            latSize /= 5
            lonSize /= 4
            lat += (index / 4) * latSize
            lon += (index % 4) * lonSize
        }
        return GeoPoint(lat + latSize / 2, lon + lonSize / 2)
    }
    fun recover(input: Input, reference: GeoPoint): GeoPoint? {
        if (input.full) return decode(input.code)
        if (!reference.lat.isFinite() || !reference.lon.isFinite() || reference.lat !in -90.0..90.0 || reference.lon !in -180.0..180.0) return null
        val missing = 8 - input.code.indexOf('+')
        var lat = reference.lat.coerceAtMost(89.999999) + 90
        var lon = (reference.lon + 180) % 360
        val prefix = StringBuilder()
        for (pair in 0 until missing / 2) {
            val size = pairSizes[pair]
            val a = floor(lat / size).toInt().coerceIn(0,19)
            val b = floor(lon / size).toInt().coerceIn(0,19)
            prefix.append(alphabet[a]).append(alphabet[b])
            lat -= a * size; lon -= b * size
        }
        val point = decode(prefix.toString() + input.code) ?: return null
        val resolution = 20.0.pow(2 - missing / 2)
        var adjustedLat = point.lat
        var adjustedLon = point.lon
        if (reference.lat - adjustedLat > resolution / 2 && adjustedLat + resolution <= 90) adjustedLat += resolution
        else if (adjustedLat - reference.lat > resolution / 2 && adjustedLat - resolution >= -90) adjustedLat -= resolution
        if (reference.lon - adjustedLon > resolution / 2) adjustedLon += resolution
        else if (adjustedLon - reference.lon > resolution / 2) adjustedLon -= resolution
        adjustedLon = ((adjustedLon + 180) % 360 + 360) % 360 - 180
        return GeoPoint(adjustedLat, adjustedLon)
    }
}
