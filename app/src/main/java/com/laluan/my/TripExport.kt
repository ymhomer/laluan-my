package com.laluan.my

import java.util.Locale

/** Export only recorded positions. Each loss of GPS starts a separate GPX segment. */
internal fun TripSummary.toGpx(): String = buildString {
    fun escape(text: String) = text.filter { it >= ' ' && it != '\uFFFE' && it != '\uFFFF' }
        .replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")
    fun GeoPoint.attributes() = String.format(Locale.ROOT, "lat=\"%.7f\" lon=\"%.7f\"",lat,lon)
    fun waypoint(p:GeoPoint?, label:String) {
        if (p != null && p.valid) appendLine("""  <wpt ${p.attributes()}><name>${escape(label)}</name></wpt>""")
    }
    appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
    appendLine("""<gpx version="1.1" creator="Laluan MY" xmlns="http://www.topografix.com/GPX/1/1">""")
    stops.forEachIndexed { i, point -> waypoint(point,"Stop ${i+1}") }
    waypoint(arrival?.point,"Arrival")
    waypoint(finish,"Finish")
    appendLine("  <trk><name>${escape(destination)}</name>")
    segments.forEach { segment ->
        if(segment.isNotEmpty()) {
            appendLine("    <trkseg>")
            segment.forEach { point ->
                require(point.valid)
                appendLine("""      <trkpt ${point.attributes()}/>""")
            }
            appendLine("    </trkseg>")
        }
    }
    appendLine("  </trk>")
    appendLine("</gpx>")
}
