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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val TAG = "GooglePlacesService"
private const val PLACEHOLDER_KEY = "MY_GOOGLE_PLACES_API_KEY"

class GooglePlacesService(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun hasConfiguredApiKey(): Boolean {
        val key = BuildConfig.GOOGLE_PLACES_API_KEY
        return key.isNotBlank() && key != PLACEHOLDER_KEY
    }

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
        if (!hasConfiguredApiKey()) {
            return@withContext Result.failure(
                IllegalStateException("Add GOOGLE_PLACES_API_KEY in AI Studio Secrets for live Google Places Nearby detection.")
            )
        }
        try {
            val bodyJson = JSONObject().apply {
                put("includedTypes", JSONArray(listOf("restaurant", "cafe", "bakery", "bar")))
                put("maxResultCount", 8)
                put("locationRestriction", JSONObject().apply {
                    put("circle", JSONObject().apply {
                        put("center", JSONObject().apply {
                            put("latitude", latitude)
                            put("longitude", longitude)
                        })
                        put("radius", 1200.0)
                    })
                })
            }

            val request = Request.Builder()
                .url("https://places.googleapis.com/v1/places:searchNearby")
                .addHeader("X-Goog-Api-Key", BuildConfig.GOOGLE_PLACES_API_KEY)
                .addHeader(
                    "X-Goog-FieldMask",
                    "places.id,places.displayName,places.formattedAddress,places.shortFormattedAddress,places.primaryTypeDisplayName,places.googleMapsUri,places.location"
                )
                .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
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
                                distanceMeters = haversineMeters(latitude, longitude, lat, lng)
                            )
                        )
                    }
                }
                Result.success(results)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Nearby search failed", e)
            Result.failure(e)
        }
    }

    suspend fun searchPlacesText(
        query: String,
        biasLat: Double? = null,
        biasLng: Double? = null
    ): Result<List<VenuePlace>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext Result.success(emptyList())
        if (!hasConfiguredApiKey()) {
            return@withContext Result.failure(
                IllegalStateException("Configure GOOGLE_PLACES_API_KEY in AI Studio Secrets for live Google Places search, or enter the venue manually below.")
            )
        }
        try {
            val bodyJson = JSONObject().apply {
                put("textQuery", trimmed)
                put("maxResultCount", 6)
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
                .addHeader("X-Goog-Api-Key", BuildConfig.GOOGLE_PLACES_API_KEY)
                .addHeader(
                    "X-Goog-FieldMask",
                    "places.id,places.displayName,places.formattedAddress,places.primaryTypeDisplayName,places.googleMapsUri,places.location"
                )
                .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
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
                        add(
                            VenuePlace(
                                placeId = placeId,
                                name = name,
                                address = address,
                                neighborhood = extractNeighborhood(address),
                                cuisineTag = cuisine,
                                mapsUrl = mapsUrl,
                                latitude = lat,
                                longitude = lng
                            )
                        )
                    }
                }
                Result.success(results)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Places text search failed", e)
            Result.failure(e)
        }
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
            return if (placeId.isNotBlank()) {
                "https://www.google.com/maps/search/?api=1&query=$encodedQuery&query_place_id=${Uri.encode(placeId)}"
            } else {
                "https://www.google.com/maps/search/?api=1&query=$encodedQuery"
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
