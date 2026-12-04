package com.felixbrucker.gmapsroute.data.parser

import com.felixbrucker.gmapsroute.domain.model.LatLng
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.security.SecureRandom
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

data class ParsedPlace(
    val name: String,
    val address: String? = null,
    val location: LatLng,
)

data class ParsedMapsList(
    val title: String,
    val places: List<ParsedPlace>,
)

@Singleton
class GoogleMapsListParser @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val moshi: Moshi,
) {
    suspend fun parseSharedText(sharedText: String): ParsedMapsList = withContext(Dispatchers.IO) {
        val url = extractUrl(sharedText)
            ?: throw IllegalArgumentException("No Google Maps URL found in shared text.")

        val (listTitle, places) = fetchEntityList(url)
        ParsedMapsList(title = listTitle, places = places)
    }

    private fun extractUrl(text: String): String? {
        val match = URL_REGEX.find(text)
        return match?.value
    }

    private fun resolveUrl(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_USER_AGENT)
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            return response.request.url.toString()
        }
    }

    private fun fetchEntityList(url: String): Pair<String, List<ParsedPlace>> {
        val finalUrl = resolveUrl(url)

        val listIdMatch = Regex("!2s(-?[\\w-]+)!").find(finalUrl)
            ?: Regex("/placelists/list/(-?[\\w-]+)").find(finalUrl)
        val listId = listIdMatch?.groupValues?.get(1)
            ?: throw IllegalArgumentException(
                "Couldn't find a list id in the resolved URL:\n$finalUrl\n" +
                    "Make sure the link points at a Maps list (a 'placelists/list/...' URL), not a single place or a plain map view."
            )

        val tokenMatch = Regex("token%3D([\\w-]+)").find(finalUrl)
            ?: Regex("[?&]token=([\\w-]+)").find(finalUrl)
        val token = tokenMatch?.groupValues?.get(1)

        var listPageUrl = "https://www.google.com/maps/placelists/list/$listId"
        if (!token.isNullOrEmpty()) {
            listPageUrl += "?token=$token"
        }

        val randomBytes = ByteArray(12)
        SecureRandom().nextBytes(randomBytes)
        val session = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes)

        val encodedListUrl = java.net.URLEncoder.encode(listPageUrl, "UTF-8").replace("+", "%20")
        val pb = "!2e2!3e2!4i500!6m3!1s$session!15i204459!28e2!13s$encodedListUrl!16b1"

        val httpUrl = finalUrl.toHttpUrl()
        val host = if (httpUrl.host.contains("google.com") || httpUrl.host == "localhost" || httpUrl.host == "127.0.0.1") httpUrl.host else "www.google.com"
        val scheme = httpUrl.scheme
        val port = httpUrl.port
        val authority = if (port != -1 && port != 80 && port != 443) "$host:$port" else host
        val apiUrl = "$scheme://$authority/maps/preview/entitylist/getlist?authuser=0&hl=en&gl=in&pb=$pb"

        val request = Request.Builder()
            .url(apiUrl)
            .header("User-Agent", DESKTOP_USER_AGENT)
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code} fetching Google Maps entity list")
            }
            var text = response.body.string().trim()
            if (text.startsWith(")]}'")) {
                text = text.removePrefix(")]}'").trim()
            }

            val listType = Types.newParameterizedType(List::class.java, Any::class.java)
            val adapter = moshi.adapter<List<Any?>>(listType)
            val root = adapter.fromJson(okio.Buffer().writeUtf8(text)) ?: throw IOException("Invalid JSON response")

            val firstElement = root.getOrNull(0) as? List<*>
                ?: throw IOException("Invalid entity list response structure")

            val listTitle = (firstElement.getOrNull(4) as? String)?.takeIf { it.isNotBlank() }
                ?: "Unnamed List"

            val rawPlacesArray = firstElement.getOrNull(8) as? List<*>
                ?: throw IOException("No places found in entity list response")

            val places = extractPlacesFromJsonList(rawPlacesArray)
            return listTitle to places
        }
    }

    private fun extractPlacesFromJsonList(list: List<*>): List<ParsedPlace> {
        val results = mutableListOf<ParsedPlace>()
        for (item in list) {
            val placeEntry = item as? List<*> ?: continue
            val name = (placeEntry.getOrNull(2) as? String)?.trim() ?: continue
            if (name.length !in 2..100) continue

            val details = placeEntry.getOrNull(1) as? List<*>
            val address = (details?.getOrNull(4) as? String)?.trim()

            val latLngList = details?.getOrNull(5) as? List<*>
            val lat = (latLngList?.getOrNull(2) as? Number)?.toDouble()
            val lng = (latLngList?.getOrNull(3) as? Number)?.toDouble()

            if (lat != null && lng != null && isValidCoordinate(lat, lng)) {
                results.add(
                    ParsedPlace(
                        name = name,
                        address = address.takeIf { !it.isNullOrBlank() },
                        location = LatLng(latitude = lat, longitude = lng),
                    )
                )
            }
        }
        return deduplicatePlaces(results)
    }

    private fun isValidCoordinate(lat: Double, lng: Double): Boolean {
        if (lat.isNaN() || lng.isNaN()) return false
        if (abs(lat) < 0.0001 && abs(lng) < 0.0001) return false
        return lat in -90.0..90.0 && lng in -180.0..180.0
    }

    private fun deduplicatePlaces(places: List<ParsedPlace>): List<ParsedPlace> {
        val seenCoords = mutableSetOf<String>()
        val unique = mutableListOf<ParsedPlace>()
        for (place in places) {
            val key = "%.5f,%.5f".format(place.location.latitude, place.location.longitude)
            if (seenCoords.add(key)) {
                unique.add(place)
            }
        }
        return unique
    }

    private companion object {
        val URL_REGEX = Regex("https?://[^\\s]+")
        const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }
}
