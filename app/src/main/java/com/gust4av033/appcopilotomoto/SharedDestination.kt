package com.gust4av033.appcopilotomoto

import java.net.HttpURLConnection
import java.net.URI
import java.net.URLDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal sealed interface SharedDestination {
    data class Point(val target: TargetDestination) : SharedDestination
    data class Address(val query: String) : SharedDestination
    data class ShortLink(val url: URI) : SharedDestination
}

internal object SharedDestinationParser {
    private val link = Regex("""(?:https://|geo:)[^\s<>]+""", RegexOption.IGNORE_CASE)
    private val coordinates = Regex("""([+-]?\d+(?:\.\d+)?)\s*,\s*([+-]?\d+(?:\.\d+)?)(?:\s*\(([^()]*)\))?""")
    private val placeCoordinates = Regex("""!3d(-?\d+(?:\.\d+)?)!4d(-?\d+(?:\.\d+)?)""")
    private val mapHosts = setOf("google.com", "www.google.com", "maps.google.com")
    private val shortHosts = setOf("maps.app.goo.gl", "goo.gl")

    fun parse(raw: String, pointLabel: String): SharedDestination? {
        if (raw.length > 8_192) return null
        val text = raw.trim()
        val candidate = link.find(text)?.value ?: return addressOrPoint(text, pointLabel)
        if (candidate.startsWith("geo:", ignoreCase = true)) {
            val geo = candidate.substring(4)
            val point = point(geo.substringBefore('?').substringBefore(';'), pointLabel)
            val query = parameter(geo.substringAfter('?', ""), "q")
            if (query != null) return addressOrPoint(query, pointLabel)
            return point?.takeUnless { it.target.latitude == 0.0 && it.target.longitude == 0.0 }
        }
        val uri = runCatching { URI(candidate) }.getOrNull() ?: return null
        return parseMapUrl(uri, pointLabel)
    }

    private fun parseMapUrl(uri: URI, pointLabel: String): SharedDestination? {
        val host = httpsHost(uri) ?: return null
        val path = uri.path.orEmpty()
        if (host == "maps.app.goo.gl" && path.length > 1 || host == "goo.gl" && path.startsWith("/maps/"))
            return SharedDestination.ShortLink(uri)
        if (host !in mapHosts || !(path == "/maps" || path.startsWith("/maps/") ||
                    host == "maps.google.com" && path in setOf("", "/"))) return null
        val parts = uri.rawPath.orEmpty().split('/').filter(String::isNotEmpty)
        val mode = parts.getOrNull(1)
        val directions = mode == "dir" || parameter(uri.rawQuery, "daddr") != null
        val query = if (directions) parameter(uri.rawQuery, "destination") ?: parameter(uri.rawQuery, "daddr")
            else parameter(uri.rawQuery, "query") ?: parameter(uri.rawQuery, "q")
        if (query != null) return addressOrPoint(query, pointLabel)
        if (directions) {
            // Origin and viewport coordinates are not destination evidence.
            val stops = uri.rawPath.orEmpty().removePrefix("/maps/dir/").trimEnd('/').split('/')
                .takeWhile { !it.startsWith("@") && !it.startsWith("data=") }
            return stops.lastOrNull()?.takeIf { mode == "dir" && stops.size >= 2 }
                ?.let(::decode)?.let { addressOrPoint(it, pointLabel) }
        }
        if (mode == "place") {
            val pairs = placeCoordinates.findAll(path).map { it.groupValues[1] + "," + it.groupValues[2] }
                .distinct().toList()
            val name = parts.getOrNull(2)?.let(::decode)?.takeIf(::validAddress)
            if (pairs.size == 1) point(pairs.single(), name ?: pointLabel)?.let { return it }
            return name?.let { addressOrPoint(it, pointLabel) }
        }
        return null
    }

    /** Only the user-confirmed short URL is resolved. No GPS or trip context is attached. */
    suspend fun expand(link: SharedDestination.ShortLink, pointLabel: String): SharedDestination? =
        withContext(Dispatchers.IO) {
            runCatching {
                var uri = link.url
                repeat(4) {
                    val host = httpsHost(uri)
                    if (host !in shortHosts) return@runCatching parseMapUrl(uri, pointLabel)
                    val connection = uri.toURL().openConnection() as HttpURLConnection
                    try {
                        connection.instanceFollowRedirects = false
                        connection.connectTimeout = 3_000
                        connection.readTimeout = 3_000
                        if (connection.responseCode !in setOf(301, 302, 303, 307, 308)) return@runCatching null
                        val redirect = connection.getHeaderField("Location") ?: return@runCatching null
                        uri = uri.resolve(redirect)
                    } finally {
                        connection.disconnect()
                    }
                }
                parseMapUrl(uri, pointLabel)?.takeUnless { it is SharedDestination.ShortLink }
            }.getOrNull()
        }

    private fun httpsHost(uri: URI): String? = uri.host?.lowercase()?.takeIf {
        uri.scheme.equals("https", ignoreCase = true) && uri.rawUserInfo == null && uri.port in setOf(-1, 443)
    }

    private fun parameter(query: String?, key: String): String? =
        query?.split('&')?.firstOrNull { it.substringBefore('=') == key }
            ?.substringAfter('=', "")?.let(::decode)?.takeIf(String::isNotBlank)

    private fun decode(value: String): String? =
        runCatching { URLDecoder.decode(value, "UTF-8") }.getOrNull()

    private fun addressOrPoint(value: String, pointLabel: String): SharedDestination? {
        val text = value.trim()
        if (coordinates.matches(text)) return point(text, pointLabel)
        return text.takeIf(::validAddress)?.let(SharedDestination::Address)
    }

    private fun point(text: String, pointLabel: String): SharedDestination.Point? {
        val match = coordinates.matchEntire(text.trim()) ?: return null
        val lat = match.groupValues[1].toDoubleOrNull() ?: return null
        val lon = match.groupValues[2].toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        val label = match.groupValues[3].trim().takeIf(::validAddress) ?: pointLabel
        return SharedDestination.Point(TargetDestination(label, lat, lon))
    }

    private fun validAddress(text: String): Boolean =
        PlaceSearchParser.valid(text) && !text.contains("://") && text.none(Char::isISOControl)
}
