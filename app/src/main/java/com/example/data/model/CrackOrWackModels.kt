package com.example.data.model

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class VerdictType {
    CRACK, MID, WACK;

    companion object {
        fun fromRaw(raw: String?): VerdictType =
            entries.firstOrNull { it.name == raw } ?: MID

        fun fromCompositeScore(score: Double): VerdictType = when {
            score >= 7.5 -> CRACK
            score >= 5.0 -> MID
            else -> WACK
        }
    }
}

enum class AuthorMode {
    REAL, AVATAR, ANONYMOUS;

    companion object {
        fun fromRaw(raw: String?): AuthorMode =
            entries.firstOrNull { it.name == raw } ?: REAL
    }
}

enum class ReviewVisibility(val label: String) {
    PUBLIC("Public Feed"),
    TASTE_TWINS("Taste Twins Only"),
    PRIVATE("Private Food Journal");

    companion object {
        fun fromRaw(raw: String?): ReviewVisibility =
            entries.firstOrNull { it.name == raw } ?: PUBLIC
    }
}

enum class LocationPrivacyMode(val label: String) {
    EXACT_VENUE("Exact Venue Pin"),
    NEIGHBORHOOD("Neighborhood Blur"),
    HIDDEN("Hidden / Home-Cooked");

    companion object {
        fun fromRaw(raw: String?): LocationPrivacyMode =
            entries.firstOrNull { it.name == raw } ?: EXACT_VENUE
    }
}

@Keep
@IgnoreExtraProperties
data class GranularScores(
    val taste: Double = 5.0,
    val freshness: Double = 5.0,
    val doneness: Double = 5.0,
    val presentation: Double = 5.0
) {
    // Taste 40%, Freshness 25%, Doneness 20%, Presentation 15%
    fun weightedComposite(): Double {
        val raw = (taste * 0.40) + (freshness * 0.25) + (doneness * 0.20) + (presentation * 0.15)
        return ((raw * 10.0).roundToInt() / 10.0).coerceIn(1.0, 10.0)
    }

    fun toFirestoreMap(): Map<String, Double> = mapOf(
        "taste" to taste.coerceIn(1.0, 10.0),
        "freshness" to freshness.coerceIn(1.0, 10.0),
        "doneness" to doneness.coerceIn(1.0, 10.0),
        "presentation" to presentation.coerceIn(1.0, 10.0)
    )

    companion object {
        fun fromMap(map: Map<String, Any?>?): GranularScores {
            if (map == null) return GranularScores()
            return GranularScores(
                taste = ((map["taste"] as? Number)?.toDouble() ?: 5.0).coerceIn(1.0, 10.0),
                freshness = ((map["freshness"] as? Number)?.toDouble() ?: 5.0).coerceIn(1.0, 10.0),
                doneness = ((map["doneness"] as? Number)?.toDouble() ?: 5.0).coerceIn(1.0, 10.0),
                presentation = ((map["presentation"] as? Number)?.toDouble() ?: 5.0).coerceIn(1.0, 10.0)
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class FlavorDna(
    val umami: Double = 6.5,
    val heat: Double = 5.5,
    val acid: Double = 6.0,
    val sweet: Double = 5.0,
    val crunch: Double = 7.0
) {
    fun toFirestoreMap(): Map<String, Double> = mapOf(
        "umami" to umami.coerceIn(1.0, 10.0),
        "heat" to heat.coerceIn(1.0, 10.0),
        "acid" to acid.coerceIn(1.0, 10.0),
        "sweet" to sweet.coerceIn(1.0, 10.0),
        "crunch" to crunch.coerceIn(1.0, 10.0)
    )

    fun asList(): List<Double> = listOf(umami, heat, acid, sweet, crunch)

    fun tasteTwinMatchPercent(other: FlavorDna): Int {
        val a = asList()
        val b = other.asList()
        var sumSq = 0.0
        for (i in a.indices) {
            val d = a[i] - b[i]
            sumSq += d * d
        }
        val dist = sqrt(sumSq)
        val maxDist = sqrt(5.0 * 9.0 * 9.0)
        return ((1.0 - (dist / maxDist)) * 100.0).roundToInt().coerceIn(45, 99)
    }

    companion object {
        val AXIS_LABELS = listOf("Umami", "Heat", "Acid", "Sweet", "Crunch")

        fun fromMap(map: Map<String, Any?>?): FlavorDna {
            if (map == null) return FlavorDna()
            return FlavorDna(
                umami = ((map["umami"] as? Number)?.toDouble() ?: 6.5).coerceIn(1.0, 10.0),
                heat = ((map["heat"] as? Number)?.toDouble() ?: 5.5).coerceIn(1.0, 10.0),
                acid = ((map["acid"] as? Number)?.toDouble() ?: 6.0).coerceIn(1.0, 10.0),
                sweet = ((map["sweet"] as? Number)?.toDouble() ?: 5.0).coerceIn(1.0, 10.0),
                crunch = ((map["crunch"] as? Number)?.toDouble() ?: 7.0).coerceIn(1.0, 10.0)
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class SpatialPin(
    val x: Double = 0.5,
    val y: Double = 0.5,
    val label: String = "",
    val verdict: String = "CRACK"
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "x" to x.coerceIn(0.05, 0.95),
        "y" to y.coerceIn(0.05, 0.95),
        "label" to label.trim().take(80),
        "verdict" to if (verdict == "WACK") "WACK" else "CRACK"
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): SpatialPin = SpatialPin(
            x = ((map["x"] as? Number)?.toDouble() ?: 0.5).coerceIn(0.05, 0.95),
            y = ((map["y"] as? Number)?.toDouble() ?: 0.5).coerceIn(0.05, 0.95),
            label = (map["label"] as? String).orEmpty(),
            verdict = if ((map["verdict"] as? String) == "WACK") "WACK" else "CRACK"
        )
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Night-Market Taster",
    val avatarHandle: String = "@yuzu_critic",
    val activeMode: String = "REAL",
    val bio: String = "Hunting pure Crack plates and exposing overhyped Wack bites.",
    val homeCity: String = "Los Angeles, CA",
    val favoriteCuisines: List<String> = listOf("Japanese", "Korean", "Street Tacos"),
    val realPhotoUrl: String = "",
    val mascotAvatarPath: String = "",
    val mascotPrompt: String = "",
    val unlockedBadges: List<String> = listOf("Night-Market Initiate"),
    val flavorDna: Map<String, Double> = FlavorDna().toFirestoreMap(),
    val calibrated: Boolean = false,
    val reviewCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun flavorDnaModel(): FlavorDna = FlavorDna.fromMap(flavorDna)
    fun resolvedAuthorMode(): AuthorMode = AuthorMode.fromRaw(activeMode)
}

@Keep
@IgnoreExtraProperties
data class PublicFoodieProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val publicScope: String = "PUBLIC",
    val displayName: String = "Night-Market Taster",
    val avatarHandle: String = "@yuzu_critic",
    val activeMode: String = "REAL",
    val bio: String = "",
    val homeCity: String = "",
    val favoriteCuisines: List<String> = emptyList(),
    val realPhotoUrl: String = "",
    val mascotAvatarPath: String = "",
    val unlockedBadges: List<String> = listOf("Night-Market Initiate"),
    val isAdmin: Boolean = false,
    val adminBadges: List<String> = emptyList(),
    val flavorDna: Map<String, Double> = FlavorDna().toFirestoreMap(),
    val reviewCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun flavorDnaModel(): FlavorDna = FlavorDna.fromMap(flavorDna)
    fun resolvedAuthorMode(): AuthorMode = AuthorMode.fromRaw(activeMode)
    fun publicTitle(): String = if (resolvedAuthorMode() == AuthorMode.AVATAR) {
        avatarHandle.ifBlank { displayName }
    } else {
        displayName.ifBlank { avatarHandle }
    }
    fun publicSubtitle(): String = if (resolvedAuthorMode() == AuthorMode.AVATAR) {
        "Mascot Persona · ${homeCity.ifBlank { "Night-Market Explorer" }}"
    } else {
        "${avatarHandle.ifBlank { "Verified Foodie" }} · ${homeCity.ifBlank { "Night-Market Explorer" }}"
    }
}

@Keep
@IgnoreExtraProperties
data class ViralDish(
    @DocumentId val id: String = "",
    val createdBy: String = "",
    val feedScope: String = "PUBLIC",
    val dishName: String = "",
    val placeId: String = "",
    val restaurantName: String = "",
    val address: String = "",
    val neighborhood: String = "",
    val mapsUrl: String = "",
    val cuisineTag: String = "",
    val coverPhotoRef: String = "drawable:scallops",
    val crackCount: Long = 0L,
    val wackCount: Long = 0L,
    val reviewCount: Long = 0L,
    val crackRatio: Double = 0.5,
    val averageCompositeScore: Double = 7.5,
    val axisAverages: Map<String, Double> = GranularScores().toFirestoreMap(),
    val flavorAverages: Map<String, Double> = FlavorDna().toFirestoreMap(),
    val aiConsensusSummary: String = "",
    val trendingVelocity: Double = 75.0,
    val primaryTags: List<String> = emptyList(),
    val latitude: Double = 34.0522,
    val longitude: Double = -118.2437,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun granularModel(): GranularScores = GranularScores.fromMap(axisAverages)
    fun flavorModel(): FlavorDna = FlavorDna.fromMap(flavorAverages)
    fun verdict(): VerdictType = VerdictType.fromCompositeScore(averageCompositeScore)
}

@Keep
@IgnoreExtraProperties
data class DishReview(
    @DocumentId val id: String = "",
    val dishId: String = "",
    val dishName: String = "",
    val restaurantName: String = "",
    val userId: String = "",
    val authorDisplayName: String = "",
    val authorAvatarRef: String = "",
    val authorMode: String = "REAL",
    val verdict: String = "CRACK",
    val manualOverride: Boolean = false,
    val compositeScore: Double = 8.0,
    val granularScores: Map<String, Double> = GranularScores().toFirestoreMap(),
    val flavorRadar: Map<String, Double> = FlavorDna().toFirestoreMap(),
    val notes: String = "",
    val spatialPins: List<Map<String, Any>> = emptyList(),
    val photoUrls: List<String> = emptyList(),
    val scanFrameUrls: List<String> = emptyList(),
    val trendingTags: List<String> = emptyList(),
    val visibility: String = "PUBLIC",
    val locationMode: String = "EXACT_VENUE",
    val cosignCount: Long = 0L,
    val callWackCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun granularModel(): GranularScores = GranularScores.fromMap(granularScores)
    fun flavorModel(): FlavorDna = FlavorDna.fromMap(flavorRadar)
    fun parsedVerdict(): VerdictType = VerdictType.fromRaw(verdict)
    fun parsedAuthorMode(): AuthorMode = AuthorMode.fromRaw(authorMode)
    fun parsedVisibility(): ReviewVisibility = ReviewVisibility.fromRaw(visibility)
    fun parsedLocationMode(): LocationPrivacyMode = LocationPrivacyMode.fromRaw(locationMode)
    fun parsedPins(): List<SpatialPin> = spatialPins.map { SpatialPin.fromMap(it) }
}

data class VenuePlace(
    val placeId: String = "",
    val name: String = "",
    val address: String = "",
    val neighborhood: String = "",
    val cuisineTag: String = "Restaurant",
    val mapsUrl: String = "",
    val latitude: Double = 34.0522,
    val longitude: Double = -118.2437,
    val distanceMeters: Int? = null,
    val photoUrls: List<String> = emptyList()
)

data class VenueAggregate(
    val venueKey: String,
    val placeId: String,
    val restaurantName: String,
    val address: String,
    val neighborhood: String,
    val mapsUrl: String,
    val cuisineTag: String,
    val crackRatio: Double,
    val averageCompositeScore: Double,
    val totalReviews: Long,
    val averageFlavorDna: FlavorDna,
    val dishes: List<ViralDish>,
    val latitude: Double = dishes.firstOrNull()?.latitude ?: 34.0522,
    val longitude: Double = dishes.firstOrNull()?.longitude ?: -118.2437,
    val profilePhotoUrls: List<String> = emptyList()
) {
    fun previewPhotos(limit: Int = 4): List<String> =
        (profilePhotoUrls + dishes.map { it.coverPhotoRef })
            .filter { it.isNotBlank() }
            .distinct()
            .take(limit)
}

data class AiDishRecognitionResult(
    val dishName: String,
    val cuisineTag: String,
    val ingredients: List<String>,
    val suggestedFlavorDna: FlavorDna,
    val suggestedTags: List<String>,
    val tastingHint: String
)

object DishMediaResolver {
    @DrawableRes
    fun drawableForKey(ref: String?): Int? = when (ref) {
        "drawable:scallops" -> R.drawable.img_dish_scallops_1797517155330
        "drawable:ramen" -> R.drawable.img_dish_ramen_1797517156929
        "drawable:chicken" -> R.drawable.img_dish_chicken_1797517155711
        "drawable:burger" -> R.drawable.img_dish_burger_1797517158179
        else -> null
    }

    val TRENDING_TAGS = listOf(
        "#TikTokMadeMeEatIt",
        "#WorthTheLine",
        "#Overhyped",
        "#HiddenGem",
        "#UmamiBomb",
        "#CrispyLevel10",
        "#LateNightCraving",
        "#SauceBoss"
    )
}

fun snapToHalfStep(value: Float): Double {
    val snapped = (value * 2.0f).roundToInt() / 2.0
    return snapped.coerceIn(1.0, 10.0)
}

fun formatScore(score: Double): String = String.format("%.1f", score)

fun computeUnlockedBadges(reviewCount: Long, has3dScan: Boolean, hasPins: Boolean): List<String> {
    val badges = mutableListOf("Night-Market Initiate")
    if (reviewCount >= 1) badges.add("First Verdict")
    if (reviewCount >= 3) badges.add("Flavor Scout")
    if (reviewCount >= 5) badges.add("Umami Cartographer")
    if (has3dScan) badges.add("360° Plate Scanner")
    if (hasPins) badges.add("Bite-Level Critic")
    return badges.distinct().take(20)
}

fun absDelta(a: Double, b: Double): Double = abs(a - b)

object AdminBadgeCatalog {
    const val ADMIN_EMAIL = "wadie914@gmail.com"

    fun isAdminEmail(email: String?): Boolean =
        email?.trim()?.equals(ADMIN_EMAIL, ignoreCase = true) == true

    data class PresetBadge(
        val title: String,
        val description: String,
        val styleKey: String
    )

    val OFFICIAL_BADGES = listOf(
        PresetBadge(
            title = "Badge of Honor",
            description = "Elite taste authority recognized by Admin",
            styleKey = "HONOR"
        ),
        PresetBadge(
            title = "Fat Minded",
            description = "Unapologetic appetite & elite late-night cravings",
            styleKey = "FAT_MINDED"
        ),
        PresetBadge(
            title = "Dangerous to Restaurants",
            description = "Kitchens fear this critic's brutally honest verdicts",
            styleKey = "DANGEROUS"
        ),
        PresetBadge(
            title = "Certified Taste Legend",
            description = "Consistently drops top-tier Crack discoveries",
            styleKey = "HONOR"
        ),
        PresetBadge(
            title = "Wack Detector",
            description = "Exposes overhyped plates before anyone else",
            styleKey = "DANGEROUS"
        ),
        PresetBadge(
            title = "VIP Night-Market Critic",
            description = "Inner-circle Crack or Wack taste inspector",
            styleKey = "FAT_MINDED"
        )
    )
}

