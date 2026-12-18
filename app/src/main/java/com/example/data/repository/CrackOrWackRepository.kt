package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AdminBadgeCatalog
import com.example.data.model.AuthorMode
import com.example.data.model.DishReview
import com.example.data.model.FlavorDna
import com.example.data.model.GranularScores
import com.example.data.model.LocationPrivacyMode
import com.example.data.model.PublicFoodieProfile
import com.example.data.model.ReviewVisibility
import com.example.data.model.SpatialPin
import com.example.data.model.UserProfile
import com.example.data.model.VenuePlace
import com.example.data.model.VerdictType
import com.example.data.model.ViralDish
import com.example.data.model.computeUnlockedBadges
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

class CrackOrWackRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observePublicProfiles(): Flow<List<PublicFoodieProfile>> = flow {
        val uid = requireUserId()
        val path = "publicProfiles"
        emitAll(
            db.collection("publicProfiles")
                .whereEqualTo("publicScope", "PUBLIC")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PublicFoodieProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.reviewCount }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeFollowingIds(userId: String): Flow<Set<String>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "follows"
        emitAll(
            db.collection("follows")
                .whereEqualTo("followerId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { it.getString("targetUserId") }.toSet()
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeFollowerIds(userId: String): Flow<Set<String>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "follows"
        emitAll(
            db.collection("follows")
                .whereEqualTo("targetUserId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { it.getString("followerId") }.toSet()
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun toggleFollow(targetUserId: String, currentlyFollowing: Boolean): Result<Boolean> {
        var path = "follows"
        return try {
            val uid = requireUserId()
            require(targetUserId.isNotBlank() && targetUserId != uid) { "Cannot follow yourself" }
            val followId = "${uid}_${targetUserId}"
            val ref = db.collection("follows").document(followId)
            path = ref.path
            if (currentlyFollowing) {
                ref.delete().await()
                Result.success(false)
            } else {
                ref.set(
                    mapOf(
                        "followerId" to uid,
                        "targetUserId" to targetUserId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (currentlyFollowing) OperationType.DELETE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserAdminBadges(
        targetUserId: String,
        badges: List<String>
    ): Result<List<String>> {
        var path = "publicProfiles/$targetUserId"
        return try {
            requireUserId()
            require(AdminBadgeCatalog.isAdminEmail(auth.currentUser?.email)) {
                "Only verified Admin accounts can award or remove official badges."
            }
            require(targetUserId.isNotBlank()) { "Target user ID must not be blank" }
            val sanitized = badges
                .map { it.trim().take(40) }
                .filter { it.isNotBlank() }
                .distinct()
                .take(20)
            val ref = db.collection("publicProfiles").document(targetUserId)
            path = ref.path
            ref.update(
                mapOf(
                    "adminBadges" to sanitized,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(sanitized)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeViralDishes(): Flow<List<ViralDish>> = flow {
        val uid = requireUserId()
        val path = "viralDishes"
        emitAll(
            db.collection("viralDishes")
                .whereEqualTo("feedScope", "PUBLIC")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ViralDish::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.trendingVelocity }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePublicReviews(): Flow<List<DishReview>> = flow {
        val uid = requireUserId()
        val path = "dishReviews"
        emitAll(
            db.collection("dishReviews")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DishReview::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeTasteTwinReviews(): Flow<List<DishReview>> = flow {
        val uid = requireUserId()
        val path = "dishReviews"
        emitAll(
            db.collection("dishReviews")
                .whereEqualTo("visibility", "TASTE_TWINS")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DishReview::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeUserReviews(userId: String): Flow<List<DishReview>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "dishReviews"
        emitAll(
            db.collection("dishReviews")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DishReview::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfileExists(
        displayName: String,
        photoUrl: String
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val existing = ref.get().await()
            if (!existing.exists()) {
                val safeName = displayName.trim().ifBlank { "Night-Market Taster" }.take(60)
                val handleSeed = safeName.lowercase().replace(Regex("[^a-z0-9]"), "").take(16).ifBlank { "foodie" }
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "avatarHandle" to "@${handleSeed}_eats".take(36),
                    "activeMode" to AuthorMode.REAL.name,
                    "bio" to "Evaluating individual plates from Pure Crack to Wack.",
                    "homeCity" to "Los Angeles, CA",
                    "favoriteCuisines" to listOf("Japanese", "Korean", "Street Tacos"),
                    "realPhotoUrl" to photoUrl.take(500),
                    "mascotAvatarPath" to "",
                    "mascotPrompt" to "",
                    "unlockedBadges" to listOf("Night-Market Initiate"),
                    "flavorDna" to FlavorDna().toFirestoreMap(),
                    "calibrated" to false,
                    "reviewCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            // Ensure corresponding public profile exists for Community Foodies discovery
            val isVerifiedAdmin = AdminBadgeCatalog.isAdminEmail(auth.currentUser?.email)
            val publicRef = db.collection("publicProfiles").document(uid)
            val existingPublic = publicRef.get().await()
            if (!existingPublic.exists()) {
                val userSnap = if (existing.exists()) existing else ref.get().await()
                val userObj = userSnap.toObject(UserProfile::class.java)
                val safeName = (userObj?.displayName ?: displayName).trim().ifBlank { "Night-Market Taster" }.take(60)
                val handleSeed = safeName.lowercase().replace(Regex("[^a-z0-9]"), "").take(16).ifBlank { "foodie" }
                val publicPayload = mapOf(
                    "userId" to uid,
                    "publicScope" to "PUBLIC",
                    "displayName" to safeName,
                    "avatarHandle" to (userObj?.avatarHandle?.ifBlank { "@${handleSeed}_eats" } ?: "@${handleSeed}_eats").take(36),
                    "activeMode" to if (userObj?.activeMode == "AVATAR") "AVATAR" else "REAL",
                    "bio" to (userObj?.bio ?: "Evaluating individual plates from Pure Crack to Wack.").take(240),
                    "homeCity" to (userObj?.homeCity ?: "Los Angeles, CA").take(80),
                    "favoriteCuisines" to (userObj?.favoriteCuisines ?: listOf("Japanese", "Korean", "Street Tacos")).take(10),
                    "realPhotoUrl" to (userObj?.realPhotoUrl ?: photoUrl).take(500),
                    "mascotAvatarPath" to (userObj?.mascotAvatarPath ?: "").take(500),
                    "unlockedBadges" to (userObj?.unlockedBadges ?: listOf("Night-Market Initiate")).take(20),
                    "isAdmin" to isVerifiedAdmin,
                    "adminBadges" to emptyList<String>(),
                    "flavorDna" to (userObj?.flavorDnaModel() ?: FlavorDna()).toFirestoreMap(),
                    "reviewCount" to (userObj?.reviewCount ?: 0L).coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docPath = publicRef.path
                publicRef.set(publicPayload).await()
            } else if (isVerifiedAdmin && existingPublic.getBoolean("isAdmin") != true) {
                docPath = publicRef.path
                publicRef.update(
                    mapOf(
                        "isAdmin" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun seedStarterDishesIfEmpty(): Result<Unit> {
        val path = "viralDishes"
        return try {
            val uid = requireUserId()
            val existing = db.collection("viralDishes")
                .whereEqualTo("feedScope", "PUBLIC")
                .limit(1)
                .get()
                .await()
            if (!existing.isEmpty) return Result.success(Unit)

            val starterDishes = localPreviewDishes(uid)
            for (dish in starterDishes) {
                val dishRef = db.collection("viralDishes").document(dish.id)
                val payload = mapOf(
                    "createdBy" to uid,
                    "feedScope" to "PUBLIC",
                    "dishName" to dish.dishName,
                    "placeId" to dish.placeId,
                    "restaurantName" to dish.restaurantName,
                    "address" to dish.address,
                    "neighborhood" to dish.neighborhood,
                    "mapsUrl" to dish.mapsUrl,
                    "cuisineTag" to dish.cuisineTag,
                    "coverPhotoRef" to dish.coverPhotoRef,
                    "crackCount" to dish.crackCount,
                    "wackCount" to dish.wackCount,
                    "reviewCount" to dish.reviewCount,
                    "crackRatio" to dish.crackRatio,
                    "averageCompositeScore" to dish.averageCompositeScore,
                    "axisAverages" to dish.axisAverages,
                    "flavorAverages" to dish.flavorAverages,
                    "aiConsensusSummary" to dish.aiConsensusSummary,
                    "trendingVelocity" to dish.trendingVelocity,
                    "primaryTags" to dish.primaryTags,
                    "latitude" to dish.latitude,
                    "longitude" to dish.longitude,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                dishRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeCalibration(flavorDna: FlavorDna): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "flavorDna" to flavorDna.toFirestoreMap(),
                    "calibrated" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            runCatching {
                db.collection("publicProfiles").document(uid).update(
                    mapOf(
                        "flavorDna" to flavorDna.toFirestoreMap(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        displayName: String,
        avatarHandle: String,
        activeMode: AuthorMode,
        bio: String,
        homeCity: String,
        favoriteCuisines: List<String>,
        mascotAvatarPath: String? = null,
        mascotPrompt: String? = null
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            val mode = if (activeMode == AuthorMode.AVATAR) "AVATAR" else "REAL"
            val updates = mutableMapOf<String, Any>(
                "displayName" to displayName.trim().ifBlank { "Foodie" }.take(60),
                "avatarHandle" to avatarHandle.trim().ifBlank { "@foodie" }.take(36),
                "activeMode" to mode,
                "bio" to bio.trim().take(240),
                "homeCity" to homeCity.trim().take(80),
                "favoriteCuisines" to favoriteCuisines.map { it.trim() }.filter { it.isNotBlank() }.take(10),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (mascotAvatarPath != null) {
                updates["mascotAvatarPath"] = mascotAvatarPath.take(500)
            }
            if (mascotPrompt != null) {
                updates["mascotPrompt"] = mascotPrompt.take(200)
            }
            ref.update(updates).await()
            val publicUpdates = updates.filterKeys { it != "mascotPrompt" }
            runCatching {
                db.collection("publicProfiles").document(uid).update(publicUpdates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitDishReview(
        existingDish: ViralDish?,
        dishName: String,
        venue: VenuePlace,
        coverPhotoRef: String,
        photoUrls: List<String>,
        scanFrameUrls: List<String>,
        granularScores: GranularScores,
        flavorDna: FlavorDna,
        verdict: VerdictType,
        manualOverride: Boolean,
        notes: String,
        spatialPins: List<SpatialPin>,
        trendingTags: List<String>,
        visibility: ReviewVisibility,
        locationMode: LocationPrivacyMode,
        authorMode: AuthorMode,
        userProfile: UserProfile?
    ): Result<String> {
        var opPath = "dishReviews"
        return try {
            val uid = requireUserId()
            val cleanDishName = dishName.trim().ifBlank { "Signature Dish" }.take(100)
            val resolvedRestaurant = when (locationMode) {
                LocationPrivacyMode.EXACT_VENUE -> venue.name.trim().ifBlank { "Local Kitchen" }.take(100)
                LocationPrivacyMode.NEIGHBORHOOD -> venue.neighborhood.trim().ifBlank { "Local Neighborhood" }.take(100)
                LocationPrivacyMode.HIDDEN -> "Home-Cooked / Private Kitchen"
            }
            val composite = granularScores.weightedComposite()

            val dishId: String
            if (existingDish != null && existingDish.id.isNotBlank()) {
                dishId = existingDish.id
                // Update community aggregates for public/taste-twin reviews
                if (visibility != ReviewVisibility.PRIVATE) {
                    val newReviewCount = existingDish.reviewCount + 1L
                    val newCrackCount = existingDish.crackCount + if (verdict == VerdictType.CRACK) 1L else 0L
                    val newWackCount = existingDish.wackCount + if (verdict == VerdictType.WACK) 1L else 0L
                    val totalBinary = (newCrackCount + newWackCount).coerceAtLeast(1L)
                    val newCrackRatio = (newCrackCount.toDouble() / totalBinary.toDouble()).coerceIn(0.0, 1.0)
                    val prevWeight = existingDish.reviewCount.coerceAtLeast(1L).toDouble()
                    val newAvgComposite = (((existingDish.averageCompositeScore * prevWeight) + composite) / (prevWeight + 1.0))
                        .let { (it * 10.0).roundToInt() / 10.0 }
                        .coerceIn(1.0, 10.0)

                    val prevAxis = existingDish.granularModel()
                    val updatedAxis = GranularScores(
                        taste = (((prevAxis.taste * prevWeight) + granularScores.taste) / (prevWeight + 1.0)).coerceIn(1.0, 10.0),
                        freshness = (((prevAxis.freshness * prevWeight) + granularScores.freshness) / (prevWeight + 1.0)).coerceIn(1.0, 10.0),
                        doneness = (((prevAxis.doneness * prevWeight) + granularScores.doneness) / (prevWeight + 1.0)).coerceIn(1.0, 10.0),
                        presentation = (((prevAxis.presentation * prevWeight) + granularScores.presentation) / (prevWeight + 1.0)).coerceIn(1.0, 10.0)
                    )
                    val prevFlavor = existingDish.flavorModel()
                    val updatedFlavor = FlavorDna(
                        umami = (((prevFlavor.umami * prevWeight) + flavorDna.umami) / (prevWeight + 1.0)).coerceIn(1.0, 10.0),
                        heat = (((prevFlavor.heat * prevWeight) + flavorDna.heat) / (prevWeight + 1.0)).coerceIn(1.0, 10.0),
                        acid = (((prevFlavor.acid * prevWeight) + flavorDna.acid) / (prevWeight + 1.0)).coerceIn(1.0, 10.0),
                        sweet = (((prevFlavor.sweet * prevWeight) + flavorDna.sweet) / (prevWeight + 1.0)).coerceIn(1.0, 10.0),
                        crunch = (((prevFlavor.crunch * prevWeight) + flavorDna.crunch) / (prevWeight + 1.0)).coerceIn(1.0, 10.0)
                    )
                    val mergedTags = (existingDish.primaryTags + trendingTags).distinct().take(12)
                    val nextVelocity = (existingDish.trendingVelocity + 2.5).coerceAtMost(100.0)

                    opPath = "viralDishes/$dishId"
                    db.collection("viralDishes").document(dishId).update(
                        mapOf(
                            "crackCount" to newCrackCount,
                            "wackCount" to newWackCount,
                            "reviewCount" to newReviewCount,
                            "crackRatio" to newCrackRatio,
                            "averageCompositeScore" to newAvgComposite,
                            "axisAverages" to updatedAxis.toFirestoreMap(),
                            "flavorAverages" to updatedFlavor.toFirestoreMap(),
                            "trendingVelocity" to nextVelocity,
                            "primaryTags" to mergedTags,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                val newDishRef = db.collection("viralDishes").document()
                dishId = newDishRef.id
                opPath = newDishRef.path
                val initialCrack = if (verdict == VerdictType.CRACK) 1L else 0L
                val initialWack = if (verdict == VerdictType.WACK) 1L else 0L
                val ratio = when {
                    initialCrack > 0 -> 1.0
                    initialWack > 0 -> 0.0
                    else -> 0.5
                }
                val newDishPayload = mapOf(
                    "createdBy" to uid,
                    "feedScope" to "PUBLIC",
                    "dishName" to cleanDishName,
                    "placeId" to venue.placeId.take(120),
                    "restaurantName" to resolvedRestaurant,
                    "address" to if (locationMode == LocationPrivacyMode.EXACT_VENUE) venue.address.take(200) else "",
                    "neighborhood" to if (locationMode == LocationPrivacyMode.HIDDEN) "Private Kitchen" else venue.neighborhood.take(100),
                    "mapsUrl" to if (locationMode == LocationPrivacyMode.EXACT_VENUE) venue.mapsUrl.take(400) else "",
                    "cuisineTag" to venue.cuisineTag.take(60),
                    "coverPhotoRef" to coverPhotoRef.ifBlank { "drawable:scallops" }.take(500),
                    "crackCount" to initialCrack,
                    "wackCount" to initialWack,
                    "reviewCount" to 1L,
                    "crackRatio" to ratio,
                    "averageCompositeScore" to composite,
                    "axisAverages" to granularScores.toFirestoreMap(),
                    "flavorAverages" to flavorDna.toFirestoreMap(),
                    "aiConsensusSummary" to "Fresh drop on the board! Tap Refresh Consensus to synthesize Gemini flavor insights.",
                    "trendingVelocity" to 82.0,
                    "primaryTags" to trendingTags.distinct().take(12),
                    "latitude" to venue.latitude.coerceIn(-90.0, 90.0),
                    "longitude" to venue.longitude.coerceIn(-180.0, 180.0),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                newDishRef.set(newDishPayload).await()
            }

            val authorName = when (authorMode) {
                AuthorMode.REAL -> (userProfile?.displayName ?: auth.currentUser?.displayName ?: "Verified Foodie").take(60)
                AuthorMode.AVATAR -> (userProfile?.avatarHandle ?: "@night_market_mascot").take(60)
                AuthorMode.ANONYMOUS -> "Anonymous Critic"
            }
            val authorAvatar = when (authorMode) {
                AuthorMode.REAL -> (userProfile?.realPhotoUrl ?: "").take(500)
                AuthorMode.AVATAR -> (userProfile?.mascotAvatarPath ?: "").take(500)
                AuthorMode.ANONYMOUS -> ""
            }

            val reviewRef = db.collection("dishReviews").document()
            opPath = reviewRef.path
            val reviewPayload = mapOf(
                "dishId" to dishId,
                "dishName" to cleanDishName,
                "restaurantName" to resolvedRestaurant,
                "userId" to uid,
                "authorDisplayName" to authorName,
                "authorAvatarRef" to authorAvatar,
                "authorMode" to authorMode.name,
                "verdict" to verdict.name,
                "manualOverride" to manualOverride,
                "compositeScore" to composite,
                "granularScores" to granularScores.toFirestoreMap(),
                "flavorRadar" to flavorDna.toFirestoreMap(),
                "notes" to notes.trim().take(600),
                "spatialPins" to spatialPins.take(10).map { it.toFirestoreMap() },
                "photoUrls" to photoUrls.take(8).map { it.take(500) },
                "scanFrameUrls" to scanFrameUrls.take(12).map { it.take(500) },
                "trendingTags" to trendingTags.distinct().take(10),
                "visibility" to visibility.name,
                "locationMode" to locationMode.name,
                "cosignCount" to 0L,
                "callWackCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            reviewRef.set(reviewPayload).await()

            // Increment user review count and unlock foodie badges
            val nextReviewCount = (userProfile?.reviewCount ?: 0L) + 1L
            val nextBadges = computeUnlockedBadges(
                reviewCount = nextReviewCount,
                has3dScan = scanFrameUrls.isNotEmpty() || (userProfile?.unlockedBadges?.contains("360° Plate Scanner") == true),
                hasPins = spatialPins.isNotEmpty() || (userProfile?.unlockedBadges?.contains("Bite-Level Critic") == true)
            )
            opPath = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "reviewCount" to nextReviewCount,
                    "unlockedBadges" to nextBadges,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            runCatching {
                db.collection("publicProfiles").document(uid).update(
                    mapOf(
                        "reviewCount" to nextReviewCount,
                        "unlockedBadges" to nextBadges,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(dishId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, opPath)
            Result.failure(e)
        }
    }

    suspend fun reactToReview(
        review: DishReview,
        cosignCrack: Boolean
    ): Result<Unit> {
        var path = "dishReviews/${review.id}"
        return try {
            val uid = requireUserId()
            require(review.id.isNotBlank()) { "Review ID is required" }
            val reactionType = if (cosignCrack) "COSIGN_CRACK" else "CALL_WACK"
            val reactionRef = db.collection("dishReviews")
                .document(review.id)
                .collection("reactions")
                .document(uid)
            val existingSnap = reactionRef.get().await()
            val previousReaction = existingSnap.getString("reaction")
            if (previousReaction == reactionType) {
                return Result.success(Unit)
            }

            var nextCosign = review.cosignCount
            var nextCallWack = review.callWackCount
            if (previousReaction == "COSIGN_CRACK") nextCosign = (nextCosign - 1L).coerceAtLeast(0L)
            if (previousReaction == "CALL_WACK") nextCallWack = (nextCallWack - 1L).coerceAtLeast(0L)
            if (cosignCrack) nextCosign += 1L else nextCallWack += 1L

            path = reactionRef.path
            if (existingSnap.exists()) {
                reactionRef.update(
                    mapOf(
                        "reaction" to reactionType,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                reactionRef.set(
                    mapOf(
                        "userId" to uid,
                        "reviewId" to review.id,
                        "reaction" to reactionType,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            path = "dishReviews/${review.id}"
            db.collection("dishReviews").document(review.id).update(
                mapOf(
                    "cosignCount" to nextCosign,
                    "callWackCount" to nextCallWack,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDishAiConsensus(dishId: String, summary: String): Result<Unit> {
        val path = "viralDishes/$dishId"
        return try {
            requireUserId()
            require(dishId.isNotBlank()) { "Dish ID is required" }
            db.collection("viralDishes").document(dishId).update(
                mapOf(
                    "aiConsensusSummary" to summary.trim().take(800),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun exportUserDataJson(profile: UserProfile?, userReviews: List<DishReview>): String {
        val root = JSONObject()
        root.put("exportedAt", System.currentTimeMillis())
        root.put("app", "Crack or Wack")
        if (profile != null) {
            root.put("profile", JSONObject().apply {
                put("userId", profile.userId)
                put("displayName", profile.displayName)
                put("avatarHandle", profile.avatarHandle)
                put("activeMode", profile.activeMode)
                put("homeCity", profile.homeCity)
                put("bio", profile.bio)
                put("flavorDna", JSONObject(profile.flavorDna))
                put("unlockedBadges", JSONArray(profile.unlockedBadges))
            })
        }
        val reviewsArr = JSONArray()
        for (rev in userReviews) {
            reviewsArr.put(JSONObject().apply {
                put("reviewId", rev.id)
                put("dishName", rev.dishName)
                put("restaurantName", rev.restaurantName)
                put("verdict", rev.verdict)
                put("compositeScore", rev.compositeScore)
                put("visibility", rev.visibility)
                put("locationMode", rev.locationMode)
                put("notes", rev.notes)
                put("granularScores", JSONObject(rev.granularScores))
            })
        }
        root.put("reviews", reviewsArr)
        return root.toString(2)
    }

    suspend fun deleteAllUserData(): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "dishReviews"
            val reviewsSnap = db.collection("dishReviews")
                .whereEqualTo("userId", uid)
                .get()
                .await()
            for (doc in reviewsSnap.documents) {
                doc.reference.delete().await()
            }
            path = "follows"
            runCatching {
                val followsSnap = db.collection("follows")
                    .whereEqualTo("followerId", uid)
                    .get()
                    .await()
                for (doc in followsSnap.documents) {
                    doc.reference.delete().await()
                }
            }
            path = "publicProfiles/$uid"
            runCatching { db.collection("publicProfiles").document(uid).delete().await() }
            path = "users/$uid"
            db.collection("users").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        // Local-only showcase dishes used both to seed an empty community board and for unauthenticated local preview
        fun localPreviewDishes(creatorUid: String = "preview_curator"): List<ViralDish> = listOf(
            ViralDish(
                id = "dish_hokkaido_scallops",
                createdBy = creatorUid,
                feedScope = "PUBLIC",
                dishName = "Brown-Butter Hokkaido Scallops",
                placeId = "place_kuro_arts",
                restaurantName = "Kuro Night Kitchen",
                address = "412 Mateo St, Los Angeles, CA 90013",
                neighborhood = "Arts District",
                mapsUrl = "https://www.google.com/maps/search/?api=1&query=Kuro+Night+Kitchen+Los+Angeles",
                cuisineTag = "Japanese Fusion",
                coverPhotoRef = "drawable:scallops",
                crackCount = 42,
                wackCount = 4,
                reviewCount = 46,
                crackRatio = 0.91,
                averageCompositeScore = 8.8,
                axisAverages = GranularScores(taste = 9.5, freshness = 7.0, doneness = 9.0, presentation = 8.5).toFirestoreMap(),
                flavorAverages = FlavorDna(umami = 9.5, heat = 3.0, acid = 6.5, sweet = 6.0, crunch = 6.5).toFirestoreMap(),
                aiConsensusSummary = "Why It's Crack: Glass-crisp golden crust with translucent sweet scallop centers and nutty porcini jus. Watch-out: snap peas can dip in freshness late at night.",
                trendingVelocity = 96.0,
                primaryTags = listOf("#UmamiBomb", "#WorthTheLine", "#HiddenGem"),
                latitude = 34.0407,
                longitude = -118.2351
            ),
            ViralDish(
                id = "dish_birria_tonkotsu_ramen",
                createdBy = creatorUid,
                feedScope = "PUBLIC",
                dishName = "Chili-Oil Birria Tonkotsu Ramen",
                placeId = "place_neon_broth",
                restaurantName = "Neon Broth Alley",
                address = "819 E 3rd St, Los Angeles, CA 90013",
                neighborhood = "Little Tokyo",
                mapsUrl = "https://www.google.com/maps/search/?api=1&query=Little+Tokyo+Ramen+Los+Angeles",
                cuisineTag = "Ramen · Fusion",
                coverPhotoRef = "drawable:ramen",
                crackCount = 58,
                wackCount = 9,
                reviewCount = 67,
                crackRatio = 0.87,
                averageCompositeScore = 8.6,
                axisAverages = GranularScores(taste = 9.0, freshness = 8.5, doneness = 8.5, presentation = 8.0).toFirestoreMap(),
                flavorAverages = FlavorDna(umami = 9.5, heat = 8.5, acid = 7.0, sweet = 3.5, crunch = 5.5).toFirestoreMap(),
                aiConsensusSummary = "Why It's Crack: Rich 18-hour smoky consommé-tonkotsu hybrid and jammy ajitama egg. Why Some Call Wack: chili oil can overpower delicate noodles if you skip lime.",
                trendingVelocity = 93.0,
                primaryTags = listOf("#TikTokMadeMeEatIt", "#UmamiBomb", "#LateNightCraving"),
                latitude = 34.0488,
                longitude = -118.2395
            ),
            ViralDish(
                id = "dish_gochujang_wings",
                createdBy = creatorUid,
                feedScope = "PUBLIC",
                dishName = "Double-Fried Gochujang Honey Wings",
                placeId = "place_seoul_crunch",
                restaurantName = "Seoul Crunch Club",
                address = "3465 W 6th St, Los Angeles, CA 90020",
                neighborhood = "Koreatown",
                mapsUrl = "https://www.google.com/maps/search/?api=1&query=Koreatown+Fried+Chicken+Los+Angeles",
                cuisineTag = "Korean Street Food",
                coverPhotoRef = "drawable:chicken",
                crackCount = 39,
                wackCount = 5,
                reviewCount = 44,
                crackRatio = 0.89,
                averageCompositeScore = 9.1,
                axisAverages = GranularScores(taste = 9.5, freshness = 9.0, doneness = 9.0, presentation = 8.5).toFirestoreMap(),
                flavorAverages = FlavorDna(umami = 8.0, heat = 7.5, acid = 6.0, sweet = 7.5, crunch = 10.0).toFirestoreMap(),
                aiConsensusSummary = "Why It's Crack: Audible glass-shatter crust that stays crunchy under sticky gochujang glaze, balanced by snappy pickled daikon cubes.",
                trendingVelocity = 91.0,
                primaryTags = listOf("#CrispyLevel10", "#WorthTheLine", "#SauceBoss"),
                latitude = 34.0635,
                longitude = -118.2981
            ),
            ViralDish(
                id = "dish_wagyu_smashburger",
                createdBy = creatorUid,
                feedScope = "PUBLIC",
                dishName = "Double Lacy Wagyu Smashburger",
                placeId = "place_griddle_midnight",
                restaurantName = "Midnight Griddle Co.",
                address = "1640 Sunset Blvd, Los Angeles, CA 90026",
                neighborhood = "Echo Park",
                mapsUrl = "https://www.google.com/maps/search/?api=1&query=Echo+Park+Smashburger+Los+Angeles",
                cuisineTag = "Gastropub",
                coverPhotoRef = "drawable:burger",
                crackCount = 19,
                wackCount = 23,
                reviewCount = 42,
                crackRatio = 0.45,
                averageCompositeScore = 5.4,
                axisAverages = GranularScores(taste = 6.5, freshness = 5.0, doneness = 4.5, presentation = 5.5).toFirestoreMap(),
                flavorAverages = FlavorDna(umami = 8.0, heat = 2.5, acid = 5.5, sweet = 4.5, crunch = 6.0).toFirestoreMap(),
                aiConsensusSummary = "Why It's Divided: Crispy beef skirt and yuzu pickles hit hard, but 55% of tasters called Wack on lukewarm soggy fries and a 45-minute hype line.",
                trendingVelocity = 88.0,
                primaryTags = listOf("#Overhyped", "#TikTokMadeMeEatIt"),
                latitude = 34.0772,
                longitude = -118.2578
            )
        )

        fun localPreviewReviews(): List<DishReview> = listOf(
            DishReview(
                id = "preview_rev_1",
                dishId = "dish_hokkaido_scallops",
                dishName = "Brown-Butter Hokkaido Scallops",
                restaurantName = "Kuro Night Kitchen",
                userId = "preview_chef_1",
                authorDisplayName = "@yuzu_slayer",
                authorMode = "AVATAR",
                verdict = "CRACK",
                compositeScore = 8.9,
                granularScores = GranularScores(taste = 9.5, freshness = 7.5, doneness = 9.0, presentation = 8.5).toFirestoreMap(),
                flavorRadar = FlavorDna(umami = 9.5, heat = 3.0, acid = 6.5, sweet = 6.0, crunch = 6.5).toFirestoreMap(),
                notes = "Hard caramelized sear without rubbery edges. The mushroom emulsion tastes like liquid velvet.",
                spatialPins = listOf(
                    SpatialPin(0.48, 0.46, "Golden sear = Crack", "CRACK").toFirestoreMap(),
                    SpatialPin(0.68, 0.62, "Snap peas slightly soft", "WACK").toFirestoreMap()
                ),
                photoUrls = listOf("drawable:scallops"),
                trendingTags = listOf("#UmamiBomb", "#WorthTheLine"),
                visibility = "PUBLIC",
                locationMode = "EXACT_VENUE",
                cosignCount = 19,
                callWackCount = 1
            ),
            DishReview(
                id = "preview_rev_2",
                dishId = "dish_wagyu_smashburger",
                dishName = "Double Lacy Wagyu Smashburger",
                restaurantName = "Midnight Griddle Co.",
                userId = "preview_chef_2",
                authorDisplayName = "Maya Lin",
                authorMode = "REAL",
                verdict = "WACK",
                compositeScore = 4.4,
                granularScores = GranularScores(taste = 5.5, freshness = 4.0, doneness = 3.5, presentation = 4.5).toFirestoreMap(),
                flavorRadar = FlavorDna(umami = 7.5, heat = 2.0, acid = 5.0, sweet = 4.5, crunch = 3.5).toFirestoreMap(),
                notes = "Patty edges were charred bitter and the shoestring fries arrived limp. Viral line is not worth it.",
                spatialPins = listOf(
                    SpatialPin(0.26, 0.58, "Soggy fries = Wack", "WACK").toFirestoreMap(),
                    SpatialPin(0.58, 0.48, "Yuzu pickles = Crack", "CRACK").toFirestoreMap()
                ),
                photoUrls = listOf("drawable:burger"),
                trendingTags = listOf("#Overhyped", "#TikTokMadeMeEatIt"),
                visibility = "PUBLIC",
                locationMode = "EXACT_VENUE",
                cosignCount = 14,
                callWackCount = 6
            )
        )

        fun localPreviewProfiles(): List<PublicFoodieProfile> = listOf(
            PublicFoodieProfile(
                id = "preview_chef_1",
                userId = "preview_chef_1",
                publicScope = "PUBLIC",
                displayName = "Kenji Takahashi",
                avatarHandle = "@yuzu_slayer",
                activeMode = "AVATAR",
                bio = "Late-night ramen hunter & crisp-skin connoisseur. Zero mercy for soggy fries.",
                homeCity = "Los Angeles, CA",
                favoriteCuisines = listOf("Japanese", "Ramen", "Korean Street Food"),
                unlockedBadges = listOf("Night-Market Initiate", "Flavor Scout", "360° Plate Scanner", "Bite-Level Critic"),
                flavorDna = FlavorDna(umami = 9.5, heat = 7.5, acid = 6.5, sweet = 4.5, crunch = 9.0).toFirestoreMap(),
                reviewCount = 24
            ),
            PublicFoodieProfile(
                id = "preview_chef_2",
                userId = "preview_chef_2",
                publicScope = "PUBLIC",
                displayName = "Maya Lin",
                avatarHandle = "@acid_and_heat",
                activeMode = "REAL",
                bio = "Rating individual plates so you never waste a 45-minute wait on overhyped Wack.",
                homeCity = "Pasadena, CA",
                favoriteCuisines = listOf("Sichuan", "Thai", "Gastropub"),
                unlockedBadges = listOf("Night-Market Initiate", "First Verdict", "Umami Cartographer"),
                flavorDna = FlavorDna(umami = 8.0, heat = 8.5, acid = 9.0, sweet = 4.0, crunch = 7.5).toFirestoreMap(),
                reviewCount = 17
            )
        )
    }
}
