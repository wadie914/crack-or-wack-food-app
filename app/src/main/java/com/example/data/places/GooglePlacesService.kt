package com.example.data.places

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.net.Uri
import android.util.Log
import com.example.BuildConfig
import com.example.data.model.VenuePlace
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val TAG = "GooglePlacesService"
private const val PLACEHOLDER_PLACES_KEY = "MY_GOOGLE_PLACES_API_KEY"
private const val PLACEHOLDER_MAPS_KEY = "MY_MAPS_API_KEY"
private const val OSM_USER_AGENT = "CrackOrWackAndroid/5.0 (food-discovery-map)"

class GooglePlacesService(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(14, TimeUnit.SECONDS)
        .build()

    private val photoCache = ConcurrentHashMap<String, List<String>>()

    private fun effectivePlacesApiKey(): String {
        val placesKey = BuildConfig.GOOGLE_PLACES_API_KEY.trim()
        if (placesKey.isNotBlank() && placesKey != PLACEHOLDER_PLACES_KEY) {
            return placesKey
        }
        val mapsKey = BuildConfig.MAPS_API_KEY.trim()
        if (mapsKey.isNotBlank() && mapsKey != PLACEHOLDER_MAPS_KEY) {
            return mapsKey
        }
        return ""
    }

    fun hasConfiguredApiKey(): Boolean = effectivePlacesApiKey().isNotBlank()

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocation(): Location? = withContext(Dispatchers.IO) {
        try {
            val fused = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()
            fused.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token).await()
                ?: fused.lastLocation.await()
        } catch (e: Exception) {
            Log.w(TAG, "Unable to read fused location: ${e.message}")
            null
        }
    }

    suspend fun searchNearbyRestaurants(
        latitude: Double,
        longitude: Double
    ): Result<List<VenuePlace>> = withContext(Dispatchers.IO) {
        val apiKey = effectivePlacesApiKey()
        if (apiKey.isNotBlank()) {
            val googleResult = searchNearbyGooglePlaces(latitude, longitude, apiKey)
            if (googleResult.isSuccess && !googleResult.getOrNull().isNullOrEmpty()) {
                return@withContext googleResult
            }
            Log.w(TAG, "Google Places nearby fallback to OpenStreetMap: ${googleResult.exceptionOrNull()?.message}")
        }
        val osmResult = searchNearbyOpenStreetMap(latitude, longitude)
        if (osmResult.isSuccess && !osmResult.getOrNull().isNullOrEmpty()) {
            return@withContext osmResult
        }
        val photonResult = searchNearbyPhoton(latitude, longitude)
        if (photonResult.isSuccess && !photonResult.getOrNull().isNullOrEmpty()) {
            return@withContext photonResult
        }
        val nominatimResult = searchNearbyNominatimBounded(latitude, longitude)
        if (nominatimResult.isSuccess && !nominatimResult.getOrNull().isNullOrEmpty()) {
            return@withContext nominatimResult
        }
        Result.success(emptyList())
    }

    suspend fun searchPlacesText(
        query: String,
        biasLat: Double? = null,
        biasLng: Double? = null
    ): Result<List<VenuePlace>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext Result.success(emptyList())

        val apiKey = effectivePlacesApiKey()
        if (apiKey.isNotBlank()) {
            val googleResult = searchTextGooglePlaces(trimmed, biasLat, biasLng, apiKey)
            if (googleResult.isSuccess && !googleResult.getOrNull().isNullOrEmpty()) {
                return@withContext googleResult
            }
            Log.w(TAG, "Google Places text search fallback to OpenStreetMap: ${googleResult.exceptionOrNull()?.message}")
        }
        searchTextOpenStreetMap(trimmed, biasLat, biasLng)
    }

    private fun searchNearbyGooglePlaces(
        latitude: Double,
        longitude: Double,
        apiKey: String
    ): Result<List<VenuePlace>> {
        return try {
            val bodyJson = JSONObject().apply {
                put("includedTypes", JSONArray(listOf("restaurant", "cafe", "bakery", "bar")))
                put("maxResultCount", 12)
                put("locationRestriction", JSONObject().apply {
                    put("circle", JSONObject().apply {
                        put("center", JSONObject().apply {
                            put("latitude", latitude)
                            put("longitude", longitude)
                        })
                        put("radius", 1800.0)
                    })
                })
            }

            val request = Request.Builder()
                .url("https://places.googleapis.com/v1/places:searchNearby")
                .addHeader("X-Goog-Api-Key", apiKey)
                .addHeader(
                    "X-Goog-FieldMask",
                    "places.id,places.displayName,places.formattedAddress,places.shortFormattedAddress,places.primaryTypeDisplayName,places.googleMapsUri,places.location,places.photos"
                )
                .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return Result.failure(
                        IllegalStateException("Google Places Nearby error (${response.code}): ${raw.take(180)}")
                    )
                }
                val root = JSONObject(raw)
                val placesArr = root.optJSONArray("places") ?: JSONArray()
                val results = buildList {
                    for (i in 0 until placesArr.length()) {
                        val p = placesArr.optJSONObject(i) ?: continue
                        val name = p.optJSONObject("displayName")?.optString("text").orEmpty()
                        if (name.isBlank()) continue
                        val loc = p.optJSONObject("location")
                        val lat = loc?.optDouble("latitude", latitude) ?: latitude
                        val lng = loc?.optDouble("longitude", longitude) ?: longitude
                        val address = p.optString("formattedAddress").ifBlank { p.optString("shortFormattedAddress") }
                        val placeId = p.optString("id")
                        val cuisine = p.optJSONObject("primaryTypeDisplayName")?.optString("text")
                            ?.ifBlank { "Restaurant" } ?: "Restaurant"
                        val mapsUrl = p.optString("googleMapsUri").ifBlank {
                            buildMapsDeepLink(name, address, placeId)
                        }
                        val photoUrls = if (i < 6) {
                            resolveGooglePlacePhotos(p.optJSONArray("photos"), apiKey, maxPhotos = 2)
                        } else {
                            emptyList()
                        }
                        if (photoUrls.isNotEmpty() && placeId.isNotBlank()) {
                            photoCache[placeId] = photoUrls
                        }
                        add(
                            VenuePlace(
                                placeId = placeId,
                                name = name,
                                address = address,
                                neighborhood = extractNeighborhood(address),
                                cuisineTag = cuisine,
                                mapsUrl = mapsUrl,
                                latitude = lat,
                                longitude = lng,
                                distanceMeters = haversineMeters(latitude, longitude, lat, lng),
                                photoUrls = photoUrls
                            )
                        )
                    }
                }.sortedBy { it.distanceMeters ?: Int.MAX_VALUE }
                Result.success(results)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Google Places nearby search failed", e)
            Result.failure(e)
        }
    }

    private fun searchTextGooglePlaces(
        query: String,
        biasLat: Double?,
        biasLng: Double?,
        apiKey: String
    ): Result<List<VenuePlace>> {
        return try {
            val bodyJson = JSONObject().apply {
                put("textQuery", query)
                put("maxResultCount", 8)
                if (biasLat != null && biasLng != null) {
                    put("locationBias", JSONObject().apply {
                        put("circle", JSONObject().apply {
                            put("center", JSONObject().apply {
                                put("latitude", biasLat)
                                put("longitude", biasLng)
                            })
                            put("radius", 8000.0)
                        })
                    })
                }
            }
            val request = Request.Builder()
                .url("https://places.googleapis.com/v1/places:searchText")
                .addHeader("X-Goog-Api-Key", apiKey)
                .addHeader(
                    "X-Goog-FieldMask",
                    "places.id,places.displayName,places.formattedAddress,places.primaryTypeDisplayName,places.googleMapsUri,places.location,places.photos"
                )
                .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return Result.failure(
                        IllegalStateException("Google Places search failed (${response.code}).")
                    )
                }
                val root = JSONObject(raw)
                val placesArr = root.optJSONArray("places") ?: JSONArray()
                val results = buildList {
                    for (i in 0 until placesArr.length()) {
                        val p = placesArr.optJSONObject(i) ?: continue
                        val name = p.optJSONObject("displayName")?.optString("text").orEmpty()
                        if (name.isBlank()) continue
                        val loc = p.optJSONObject("location")
                        val lat = loc?.optDouble("latitude", biasLat ?: 34.0522) ?: (biasLat ?: 34.0522)
                        val lng = loc?.optDouble("longitude", biasLng ?: -118.2437) ?: (biasLng ?: -118.2437)
                        val address = p.optString("formattedAddress")
                        val placeId = p.optString("id")
                        val cuisine = p.optJSONObject("primaryTypeDisplayName")?.optString("text")
                            ?.ifBlank { "Restaurant" } ?: "Restaurant"
                        val mapsUrl = p.optString("googleMapsUri").ifBlank {
                            buildMapsDeepLink(name, address, placeId)
                        }
                        val photoUrls = if (i < 5) {
                            resolveGooglePlacePhotos(p.optJSONArray("photos"), apiKey, maxPhotos = 2)
                        } else {
                            emptyList()
                        }
                        if (photoUrls.isNotEmpty() && placeId.isNotBlank()) {
                            photoCache[placeId] = photoUrls
                        }
                        add(
                            VenuePlace(
                                placeId = placeId,
                                name = name,
                                address = address,
                                neighborhood = extractNeighborhood(address),
                                cuisineTag = cuisine,
                                mapsUrl = mapsUrl,
                                latitude = lat,
                                longitude = lng,
                                distanceMeters = if (biasLat != null && biasLng != null) {
                                    haversineMeters(biasLat, biasLng, lat, lng)
                                } else null,
                                photoUrls = photoUrls
                            )
                        )
                    }
                }
                Result.success(results)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Google Places text search failed", e)
            Result.failure(e)
        }
    }

    /**
     * Real-time zero-key restaurant discovery via OpenStreetMap Overpass API.
     * Automatically finds real restaurants, cafes, bakeries, fast-food & bars around the user's GPS.
     */
    private fun searchNearbyOpenStreetMap(
        latitude: Double,
        longitude: Double
    ): Result<List<VenuePlace>> {
        val overpassQuery = """
            [out:json][timeout:10];
            (
              node["amenity"~"^(restaurant|fast_food|cafe|bakery|bar|pub)$"]["name"](around:2000,$latitude,$longitude);
              way["amenity"~"^(restaurant|fast_food|cafe|bakery|bar|pub)$"]["name"](around:2000,$latitude,$longitude);
            );
            out center 25;
        """.trimIndent()

        val endpoints = listOf(
            "https://overpass-api.de/api/interpreter",
            "https://maps.mail.ru/osm/tools/overpass/api/interpreter"
        )

        var lastError: Exception? = null
        for (endpoint in endpoints) {
            try {
                val formBody = FormBody.Builder()
                    .add("data", overpassQuery)
                    .build()
                val request = Request.Builder()
                    .url(endpoint)
                    .header("User-Agent", OSM_USER_AGENT)
                    .header("Accept", "application/json")
                    .post(formBody)
                    .build()

                client.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful || !raw.trimStart().startsWith("{")) {
                        Log.w(TAG, "Overpass $endpoint returned non-JSON (HTTP ${response.code})")
                        return@use
                    }
                    val root = JSONObject(raw)
                    val elements = root.optJSONArray("elements") ?: JSONArray()
                    val seenNames = mutableSetOf<String>()
                    val places = buildList {
                        for (i in 0 until elements.length()) {
                            val el = elements.optJSONObject(i) ?: continue
                            val tags = el.optJSONObject("tags") ?: continue
                            val name = tags.optString("name").trim()
                            if (name.isBlank() || !seenNames.add(name.lowercase(Locale.US))) continue

                            val center = el.optJSONObject("center")
                            val lat = el.optDouble("lat", Double.NaN).takeIf { !it.isNaN() }
                                ?: center?.optDouble("lat", Double.NaN)?.takeIf { !it.isNaN() }
                                ?: continue
                            val lng = el.optDouble("lon", Double.NaN).takeIf { !it.isNaN() }
                                ?: center?.optDouble("lon", Double.NaN)?.takeIf { !it.isNaN() }
                                ?: continue

                            val house = tags.optString("addr:housenumber").trim()
                            val street = tags.optString("addr:street").trim()
                            val suburb = tags.optString("addr:suburb").trim()
                            val city = tags.optString("addr:city").trim()
                            val streetLine = listOf(house, street).filter { it.isNotBlank() }.joinToString(" ")
                            val address = listOf(streetLine, suburb, city)
                                .filter { it.isNotBlank() }
                                .joinToString(", ")
                                .ifBlank { "Nearby restaurant" }
                            val neighborhood = suburb.ifBlank { city.ifBlank { "Near You" } }
                            val cuisineRaw = tags.optString("cuisine").trim()
                            val amenityRaw = tags.optString("amenity").trim()
                            val cuisine = formatCuisineLabel(cuisineRaw, amenityRaw)
                            val osmId = "osm_${el.optString("type", "node")}_${el.optLong("id")}"
                            val osmPhotos = extractOsmTagPhotos(tags)

                            add(
                                VenuePlace(
                                    placeId = osmId,
                                    name = name,
                                    address = address,
                                    neighborhood = neighborhood,
                                    cuisineTag = cuisine,
                                    mapsUrl = buildMapsDeepLink(name, if (address == "Nearby restaurant") "" else address),
                                    latitude = lat,
                                    longitude = lng,
                                    distanceMeters = haversineMeters(latitude, longitude, lat, lng),
                                    photoUrls = osmPhotos
                                )
                            )
                        }
                    }.sortedBy { it.distanceMeters ?: Int.MAX_VALUE }.take(18)

                    return Result.success(places)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Overpass endpoint $endpoint failed: ${e.message}")
                lastError = e
            }
        }
        return Result.failure(lastError ?: IllegalStateException("Nearby Overpass unavailable"))
    }

    /**
     * Fast zero-key fallback via Komoot Photon API for real nearby restaurants around user GPS.
     */
    private fun searchNearbyPhoton(
        latitude: Double,
        longitude: Double
    ): Result<List<VenuePlace>> {
        return try {
            val url = "https://photon.komoot.io/api/?q=restaurant&lat=$latitude&lon=$longitude&osm_tag=amenity:restaurant&limit=15"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", OSM_USER_AGENT)
                .header("Accept", "application/json")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful || !raw.trimStart().startsWith("{")) {
                    return Result.failure(IllegalStateException("Photon unavailable"))
                }
                val root = JSONObject(raw)
                val features = root.optJSONArray("features") ?: JSONArray()
                val seen = mutableSetOf<String>()
                val places = buildList {
                    for (i in 0 until features.length()) {
                        val f = features.optJSONObject(i) ?: continue
                        val props = f.optJSONObject("properties") ?: continue
                        val geom = f.optJSONObject("geometry") ?: continue
                        val coords = geom.optJSONArray("coordinates") ?: continue
                        if (coords.length() < 2) continue

                        val lng = coords.optDouble(0, Double.NaN)
                        val lat = coords.optDouble(1, Double.NaN)
                        if (lat.isNaN() || lng.isNaN()) continue
                        val dist = haversineMeters(latitude, longitude, lat, lng)
                        if (dist > 15000) continue

                        val name = props.optString("name").trim()
                        if (name.isBlank() || !seen.add(name.lowercase(Locale.US))) continue

                        val house = props.optString("housenumber").trim()
                        val street = props.optString("street").trim()
                        val district = props.optString("district").trim()
                        val city = props.optString("city").trim()
                        val streetLine = listOf(house, street).filter { it.isNotBlank() }.joinToString(" ")
                        val address = listOf(streetLine, district, city)
                            .filter { it.isNotBlank() }
                            .joinToString(", ")
                            .ifBlank { "Nearby restaurant" }
                        val neighborhood = district.ifBlank { city.ifBlank { "Near You" } }
                        val osmValue = props.optString("osm_value").ifBlank { "Restaurant" }
                        val osmId = "osm_photon_${props.optLong("osm_id", i.toLong())}"

                        add(
                            VenuePlace(
                                placeId = osmId,
                                name = name,
                                address = address,
                                neighborhood = neighborhood,
                                cuisineTag = formatCuisineLabel("", osmValue),
                                mapsUrl = buildMapsDeepLink(name, if (address == "Nearby restaurant") "" else address),
                                latitude = lat,
                                longitude = lng,
                                distanceMeters = dist
                            )
                        )
                    }
                }.sortedBy { it.distanceMeters ?: Int.MAX_VALUE }
                Result.success(places)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Photon nearby search failed: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Secondary zero-key fallback via OpenStreetMap Nominatim bounded viewbox search.
     */
    private fun searchNearbyNominatimBounded(
        latitude: Double,
        longitude: Double
    ): Result<List<VenuePlace>> {
        return try {
            val delta = 0.045
            val left = longitude - delta
            val top = latitude + delta
            val right = longitude + delta
            val bottom = latitude - delta
            val url = "https://nominatim.openstreetmap.org/search?format=jsonv2&addressdetails=1&limit=15&q=restaurant&bounded=1&viewbox=$left,$top,$right,$bottom"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", OSM_USER_AGENT)
                .header("Accept", "application/json")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful || !raw.trimStart().startsWith("[")) {
                    return Result.failure(IllegalStateException("Nominatim bounded unavailable"))
                }
                val arr = JSONArray(raw)
                val seen = mutableSetOf<String>()
                val places = buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        val displayName = item.optString("display_name")
                        val name = item.optString("name").ifBlank { displayName.substringBefore(",").trim() }
                        if (name.isBlank() || !seen.add(name.lowercase(Locale.US))) continue
                        val lat = item.optString("lat").toDoubleOrNull() ?: continue
                        val lng = item.optString("lon").toDoubleOrNull() ?: continue
                        val addrObj = item.optJSONObject("address")
                        val suburb = addrObj?.optString("suburb").orEmpty()
                            .ifBlank { addrObj?.optString("neighbourhood").orEmpty() }
                            .ifBlank { addrObj?.optString("city").orEmpty() }
                            .ifBlank { "Near You" }
                        add(
                            VenuePlace(
                                placeId = "osm_nom_${item.optLong("place_id")}",
                                name = name,
                                address = displayName,
                                neighborhood = suburb,
                                cuisineTag = "Restaurant",
                                mapsUrl = buildMapsDeepLink(name, displayName),
                                latitude = lat,
                                longitude = lng,
                                distanceMeters = haversineMeters(latitude, longitude, lat, lng)
                            )
                        )
                    }
                }.sortedBy { it.distanceMeters ?: Int.MAX_VALUE }
                Result.success(places)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Nominatim bounded search failed: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Real-time zero-key restaurant search via OpenStreetMap Nominatim.
     */
    private fun searchTextOpenStreetMap(
        query: String,
        biasLat: Double?,
        biasLng: Double?
    ): Result<List<VenuePlace>> {
        return try {
            val urlBuilder = StringBuilder("https://nominatim.openstreetmap.org/search?format=jsonv2&addressdetails=1&limit=10&q=")
            urlBuilder.append(Uri.encode(query))
            if (biasLat != null && biasLng != null) {
                val delta = 0.25
                val left = biasLng - delta
                val top = biasLat + delta
                val right = biasLng + delta
                val bottom = biasLat - delta
                urlBuilder.append("&viewbox=$left,$top,$right,$bottom")
            }

            val request = Request.Builder()
                .url(urlBuilder.toString())
                .header("User-Agent", OSM_USER_AGENT)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return Result.failure(IllegalStateException("Search returned HTTP ${response.code}"))
                }
                val arr = JSONArray(raw)
                val results = buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        val displayName = item.optString("display_name")
                        val rawName = item.optString("name").ifBlank {
                            displayName.substringBefore(",").trim()
                        }
                        if (rawName.isBlank()) continue
                        val lat = item.optString("lat").toDoubleOrNull() ?: continue
                        val lng = item.optString("lon").toDoubleOrNull() ?: continue
                        val addrObj = item.optJSONObject("address")
                        val suburb = addrObj?.optString("suburb").orEmpty()
                            .ifBlank { addrObj?.optString("neighbourhood").orEmpty() }
                            .ifBlank { addrObj?.optString("city").orEmpty() }
                            .ifBlank { addrObj?.optString("town").orEmpty() }
                            .ifBlank { extractNeighborhood(displayName) }
                        val typeLabel = item.optString("type").replace('_', ' ')
                            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
                            .ifBlank { "Restaurant" }

                        add(
                            VenuePlace(
                                placeId = "osm_nom_${item.optLong("place_id")}",
                                name = rawName,
                                address = displayName,
                                neighborhood = suburb,
                                cuisineTag = typeLabel,
                                mapsUrl = buildMapsDeepLink(rawName, displayName),
                                latitude = lat,
                                longitude = lng,
                                distanceMeters = if (biasLat != null && biasLng != null) {
                                    haversineMeters(biasLat, biasLng, lat, lng)
                                } else null
                            )
                        )
                    }
                }
                Result.success(results)
            }
        } catch (e: Exception) {
            Log.e(TAG, "OSM Nominatim search failed", e)
            Result.failure(e)
        }
    }

    /**
     * Fetches 1-2 real profile photos for an existing restaurant:
     * 1) Google Business Profile photos via Google Places API (New) using key-free photoUri redirects.
     * 2) Public Wikimedia/Wikipedia fallback if Google Places key is not configured or has no photos.
     */
    suspend fun fetchRestaurantProfilePhotos(
        placeId: String = "",
        restaurantName: String = "",
        address: String = "",
        latitude: Double? = null,
        longitude: Double? = null,
        maxPhotos: Int = 2
    ): List<String> = withContext(Dispatchers.IO) {
        val cleanId = placeId.trim()
        val cleanName = restaurantName.trim()
        if (cleanId.isBlank() && cleanName.isBlank()) return@withContext emptyList()

        val cacheKey = cleanId.ifBlank { cleanName.lowercase(Locale.US) }
        photoCache[cacheKey]?.take(maxPhotos)?.let { cached ->
            if (cached.isNotEmpty()) return@withContext cached
        }

        val collected = mutableListOf<String>()
        val apiKey = effectivePlacesApiKey()

        // Tier 1: Google Business Profile Photos (Places API New)
        if (apiKey.isNotBlank()) {
            val isRealGooglePlaceId = cleanId.isNotBlank() &&
                !cleanId.startsWith("osm_") &&
                !cleanId.startsWith("place_")

            if (isRealGooglePlaceId) {
                collected += fetchGooglePlaceDetailsPhotos(cleanId, apiKey, maxPhotos)
            }
            if (collected.size < maxPhotos && cleanName.isNotBlank()) {
                val query = listOf(cleanName, address).filter { it.isNotBlank() }.joinToString(" ")
                val matched = searchTextGooglePlaces(query, latitude, longitude, apiKey).getOrNull().orEmpty()
                matched.firstOrNull()?.photoUrls?.forEach { url ->
                    if (url !in collected && collected.size < maxPhotos) {
                        collected.add(url)
                    }
                }
            }
        }

        // Tier 2: Zero-key public Wikimedia / Wikipedia fallback for existing restaurants
        if (collected.size < maxPhotos && cleanName.isNotBlank()) {
            val wikiPhotos = fetchWikimediaRestaurantPhotos(cleanName, maxPhotos - collected.size)
            wikiPhotos.forEach { url ->
                if (url !in collected && collected.size < maxPhotos) {
                    collected.add(url)
                }
            }
        }

        val finalList = collected.distinct().take(maxPhotos)
        if (finalList.isNotEmpty()) {
            photoCache[cacheKey] = finalList
        }
        finalList
    }

    private fun fetchGooglePlaceDetailsPhotos(
        placeId: String,
        apiKey: String,
        maxPhotos: Int
    ): List<String> {
        return try {
            val request = Request.Builder()
                .url("https://places.googleapis.com/v1/places/${Uri.encode(placeId)}")
                .addHeader("X-Goog-Api-Key", apiKey)
                .addHeader("X-Goog-FieldMask", "photos")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) return emptyList()
                val root = JSONObject(raw)
                resolveGooglePlacePhotos(root.optJSONArray("photos"), apiKey, maxPhotos)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Google Place Details photo fetch failed: ${e.message}")
            emptyList()
        }
    }

    private fun resolveGooglePlacePhotos(
        photosArr: JSONArray?,
        apiKey: String,
        maxPhotos: Int
    ): List<String> {
        if (photosArr == null || photosArr.length() == 0) return emptyList()
        val resolved = mutableListOf<String>()
        for (i in 0 until photosArr.length()) {
            if (resolved.size >= maxPhotos) break
            val photoObj = photosArr.optJSONObject(i) ?: continue
            val photoName = photoObj.optString("name").trim()
            if (photoName.isBlank()) continue
            val uri = resolveGooglePhotoMediaUri(photoName, apiKey)
            if (!uri.isNullOrBlank()) {
                resolved.add(uri)
            }
        }
        return resolved
    }

    /**
     * Resolves a Google Places Photo resource name into a clean, key-free lh3.googleusercontent.com photoUri
     * using skipHttpRedirect=true so no API key is ever persisted in Firestore.
     */
    private fun resolveGooglePhotoMediaUri(photoName: String, apiKey: String): String? {
        return try {
            val request = Request.Builder()
                .url("https://places.googleapis.com/v1/$photoName/media?maxWidthPx=900&skipHttpRedirect=true")
                .addHeader("X-Goog-Api-Key", apiKey)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) return null
                val uri = JSONObject(raw).optString("photoUri").trim()
                uri.takeIf { it.startsWith("https://") && it.length <= 490 }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to resolve Google photoUri: ${e.message}")
            null
        }
    }

    private fun extractOsmTagPhotos(tags: JSONObject): List<String> {
        val urls = mutableListOf<String>()
        val img = tags.optString("image").trim()
        if (img.startsWith("https://") && img.length <= 490) {
            urls.add(img)
        }
        val commons = tags.optString("wikimedia_commons").trim()
        if (commons.startsWith("File:", ignoreCase = true)) {
            val fileName = commons.substringAfter(":").trim()
            if (fileName.isNotBlank()) {
                urls.add("https://commons.wikimedia.org/wiki/Special:FilePath/${Uri.encode(fileName)}?width=900")
            }
        }
        return urls.distinct().take(2)
    }

    private fun fetchWikimediaRestaurantPhotos(restaurantName: String, limit: Int): List<String> {
        if (limit <= 0) return emptyList()
        val found = mutableListOf<String>()

        // 1. Wikipedia PageImages search for known restaurants/chains
        runCatching {
            val wikiUrl = "https://en.wikipedia.org/w/api.php?action=query&generator=search" +
                "&gsrsearch=${Uri.encode("$restaurantName restaurant")}&gsrlimit=4" +
                "&prop=pageimages&piprop=thumbnail&pithumbsize=900&format=json"
            val req = Request.Builder()
                .url(wikiUrl)
                .header("User-Agent", OSM_USER_AGENT)
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful || !raw.trimStart().startsWith("{")) return@use
                val pages = JSONObject(raw).optJSONObject("query")?.optJSONObject("pages") ?: return@use
                val keys = pages.keys()
                while (keys.hasNext() && found.size < limit) {
                    val page = pages.optJSONObject(keys.next()) ?: continue
                    val title = page.optString("title").lowercase(Locale.US)
                    val thumb = page.optJSONObject("thumbnail")?.optString("source").orEmpty()
                    val nameToken = restaurantName.lowercase(Locale.US).split(" ").firstOrNull { it.length >= 3 }.orEmpty()
                    val isPhoto = thumb.startsWith("https://") &&
                        !thumb.endsWith(".svg", ignoreCase = true) &&
                        !thumb.contains(".svg.", ignoreCase = true) &&
                        !thumb.contains("logo", ignoreCase = true) &&
                        thumb.length <= 490
                    if (isPhoto && (nameToken.isBlank() || title.contains(nameToken))) {
                        found.add(thumb)
                    }
                }
            }
        }

        // 2. Wikimedia Commons file search for additional real restaurant exterior/interior/dish photos
        if (found.size < limit) {
            runCatching {
                val commonsUrl = "https://commons.wikimedia.org/w/api.php?action=query&generator=search" +
                    "&gsrnamespace=6&gsrsearch=${Uri.encode("$restaurantName restaurant")}&gsrlimit=6" +
                    "&prop=imageinfo&iiprop=url|mime&iiurlwidth=900&format=json"
                val req = Request.Builder()
                    .url(commonsUrl)
                    .header("User-Agent", OSM_USER_AGENT)
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful || !raw.trimStart().startsWith("{")) return@use
                    val pages = JSONObject(raw).optJSONObject("query")?.optJSONObject("pages") ?: return@use
                    val keys = pages.keys()
                    while (keys.hasNext() && found.size < limit) {
                        val page = pages.optJSONObject(keys.next()) ?: continue
                        val infoArr = page.optJSONArray("imageinfo") ?: continue
                        val info = infoArr.optJSONObject(0) ?: continue
                        val mime = info.optString("mime").lowercase(Locale.US)
                        if (mime != "image/jpeg" && mime != "image/webp" && mime != "image/png") continue
                        val thumb = info.optString("thumburl").ifBlank { info.optString("url") }
                        if (thumb.startsWith("https://") &&
                            !thumb.contains("logo", ignoreCase = true) &&
                            thumb.length <= 490 &&
                            thumb !in found
                        ) {
                            found.add(thumb)
                        }
                    }
                }
            }
        }

        return found.distinct().take(limit)
    }

    @Suppress("DEPRECATION")
    suspend fun reverseGeocodeNeighborhood(latitude: Double, longitude: Double): String =
        withContext(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                val addresses = geocoder.getFromLocation(latitude, longitude, 1)
                val addr = addresses?.firstOrNull()
                addr?.subLocality ?: addr?.locality ?: addr?.subAdminArea ?: "Nearby District"
            } catch (_: Exception) {
                "Nearby District"
            }
        }

    companion object {
        fun buildMapsDeepLink(name: String, address: String, placeId: String = ""): String {
            val encodedQuery = Uri.encode("$name $address".trim())
            return if (placeId.isNotBlank() && !placeId.startsWith("osm_")) {
                "https://www.google.com/maps/search/?api=1&query=$encodedQuery&query_place_id=${Uri.encode(placeId)}"
            } else {
                "https://www.google.com/maps/search/?api=1&query=$encodedQuery"
            }
        }

        fun buildNearbyRestaurantsMapsLink(latitude: Double, longitude: Double): String {
            return "https://www.google.com/maps/search/restaurants/@$latitude,$longitude,15z"
        }

        private fun formatCuisineLabel(cuisineRaw: String, amenityRaw: String): String {
            val primary = cuisineRaw.split(';', ',').firstOrNull { it.isNotBlank() }?.trim()
                ?: amenityRaw.trim()
            if (primary.isBlank()) return "Restaurant"
            return primary.replace('_', ' ')
                .split(' ')
                .filter { it.isNotBlank() }
                .joinToString(" ") { word ->
                    word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
                }
        }

        private fun extractNeighborhood(address: String): String {
            val parts = address.split(",").map { it.trim() }.filter { it.isNotBlank() }
            return when {
                parts.size >= 2 -> parts[1]
                parts.isNotEmpty() -> parts[0]
                else -> "Local District"
            }
        }

        fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Int {
            val r = 6371000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return (r * c).toInt()
        }
    }
}
