package com.stride.location.util

import com.stride.location.engine.CoordinateConverter
import com.stride.location.engine.GeoPoint
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.InputStream
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Standard GPX 1.1 import & export utility (compatible with GoGoGo / 影梭 and standard GPS tracks).
 * GPX files store WGS84 coordinates; Stride automatically converts between WGS84 and BD09.
 */
object GpxUtils {

    fun exportToGpx(routeName: String, bd09Points: List<GeoPoint>): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val now = sdf.format(Date())
        val escapedName = routeName
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")

        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine("""<gpx version="1.1" creator="Stride" xmlns="http://www.topografix.com/GPX/1/1">""")
        sb.appendLine("  <metadata>")
        sb.appendLine("    <name>$escapedName</name>")
        sb.appendLine("    <time>$now</time>")
        sb.appendLine("  </metadata>")
        sb.appendLine("  <trk>")
        sb.appendLine("    <name>$escapedName</name>")
        sb.appendLine("    <trkseg>")
        for (pt in bd09Points) {
            val wgs = CoordinateConverter.bd09ToWgs84(pt.lat, pt.lng)
            sb.appendLine(
                String.format(
                    Locale.US,
                    """      <trkpt lat="%.7f" lon="%.7f"></trkpt>""",
                    wgs.lat,
                    wgs.lng
                )
            )
        }
        sb.appendLine("    </trkseg>")
        sb.appendLine("  </trk>")
        sb.appendLine("</gpx>")
        return sb.toString()
    }

    fun parseGpxToBd09(input: InputStream): Pair<String, List<GeoPoint>> {
        val text = input.bufferedReader().use { it.readText() }
        return parseGpxStringToBd09(text)
    }

    fun parseGpxStringToBd09(gpxXml: String): Pair<String, List<GeoPoint>> {
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(StringReader(gpxXml))

        var routeName = "导入路线"
        val points = mutableListOf<GeoPoint>()
        var eventType = parser.eventType
        var insideName = false

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.lowercase(Locale.US)) {
                        "name" -> insideName = true
                        "trkpt", "rtept", "wpt" -> {
                            val lat = parser.getAttributeValue(null, "lat")?.toDoubleOrNull()
                            val lon = parser.getAttributeValue(null, "lon")?.toDoubleOrNull()
                            if (lat != null && lon != null) {
                                val bd = CoordinateConverter.wgs84ToBd09(lat, lon)
                                points.add(GeoPoint(bd.lat, bd.lng))
                            }
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideName && parser.text.isNotBlank()) {
                        routeName = parser.text.trim()
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("name", ignoreCase = true)) {
                        insideName = false
                    }
                }
            }
            eventType = parser.next()
        }
        return routeName to points
    }
}
