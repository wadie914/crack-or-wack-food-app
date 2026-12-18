package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.GeminiAiService
import com.example.data.model.AiDishRecognitionResult
import com.example.data.model.AuthorMode
import com.example.data.model.FlavorDna
import com.example.data.model.GranularScores
import com.example.data.model.LocationPrivacyMode
import com.example.data.model.ReviewVisibility
import com.example.data.model.SpatialPin
import com.example.data.model.UserProfile
import com.example.data.model.VenuePlace
import com.example.data.model.VerdictType
import com.example.data.model.ViralDish
import com.example.data.places.GooglePlacesService
import com.example.data.repository.CrackOrWackRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReviewDraftState(
    val targetDish: ViralDish? = null,
    val dishName: String = "",
    val cuisineTag: String = "Night Market",
    val venue: VenuePlace = VenuePlace(
        name = "",
        address = "",
        neighborhood = "Arts District",
        cuisineTag = "Restaurant"
    ),
    val nearbyVenues: List<VenuePlace> = emptyList(),
    val isSearchingPlaces: Boolean = false,
    val placesNotice: String? = null,
    val photoRefs: List<String> = listOf("drawable:scallops"),
    val scanFrameRefs: List<String> = emptyList(),
    val restaurantProfilePhotos: List<String> = emptyList(),
    val isLoadingVenuePhotos: Boolean = false,
    val granularScores: GranularScores = GranularScores(
        taste = 5.0,
        freshness = 5.0,
        doneness = 5.0,
        presentation = 5.0
    ),
    val flavorDna: FlavorDna = FlavorDna(),
    val manualVerdictOverride: VerdictType? = null,
    val notes: String = "",
    val spatialPins: List<SpatialPin> = emptyList(),
    val selectedTags: Set<String> = setOf("#UmamiBomb"),
    val visibility: ReviewVisibility = ReviewVisibility.PUBLIC,
    val locationMode: LocationPrivacyMode = LocationPrivacyMode.EXACT_VENUE,
    val anonymousCritique: Boolean = false,
    val aiAnalyzing: Boolean = false,
    val aiRecognition: AiDishRecognitionResult? = null,
    val aiError: String? = null,
    val isSubmitting: Boolean = false,
    val submitError: String? = null,
    val submittedDishId: String? = null
) {
    val compositeScore: Double
        get() = granularScores.weightedComposite()

    val effectiveVerdict: VerdictType
        get() = manualVerdictOverride ?: VerdictType.fromCompositeScore(compositeScore)

    val hasMotionLoop: Boolean
        get() = scanFrameRefs.size > 1

    val attachedPhotos: List<String>
        get() = photoRefs
            .filterNot { it.startsWith("drawable:") }
            .filter { it.isNotBlank() }
            .distinct()

    val activePreviewRefs: List<String>
        get() {
            if (scanFrameRefs.size > 1) return scanFrameRefs
            val userAttached = attachedPhotos
            if (userAttached.isNotEmpty()) return userAttached
            if (restaurantProfilePhotos.isNotEmpty()) return restaurantProfilePhotos.take(2)
            return photoRefs.ifEmpty { listOf("drawable:scallops") }
        }
}

class ReviewSheetViewModel(
    private val repository: CrackOrWackRepository,
    private val aiService: GeminiAiService,
    private val placesService: GooglePlacesService
) : ViewModel() {

    private val _draft = MutableStateFlow(ReviewDraftState())
    val draft: StateFlow<ReviewDraftState> = _draft.asStateFlow()

    private var venuePhotoJob: Job? = null

    fun prefillForExistingDish(dish: ViralDish) {
        val venue = VenuePlace(
            placeId = dish.placeId,
            name = dish.restaurantName,
            address = dish.address,
            neighborhood = dish.neighborhood,
            cuisineTag = dish.cuisineTag,
            mapsUrl = dish.mapsUrl,
            latitude = dish.latitude,
            longitude = dish.longitude
        )
        _draft.value = ReviewDraftState(
            targetDish = dish,
            dishName = dish.dishName,
            cuisineTag = dish.cuisineTag,
            venue = venue,
            photoRefs = listOf(dish.coverPhotoRef),
            granularScores = GranularScores(taste = 8.5, freshness = 8.0, doneness = 8.5, presentation = 8.0),
            flavorDna = dish.flavorModel(),
            selectedTags = dish.primaryTags.take(3).toSet()
        )
        loadProfilePhotosForVenue(venue)
    }

    fun resetForNewDish() {
        venuePhotoJob?.cancel()
        _draft.value = ReviewDraftState()
    }

    fun updateDishName(name: String) {
        _draft.update { it.copy(dishName = name.take(100), submitError = null) }
    }

    fun updateGranularScores(scores: GranularScores) {
        _draft.update { it.copy(granularScores = scores) }
    }

    fun updateFlavorDna(dna: FlavorDna) {
        _draft.update { it.copy(flavorDna = dna) }
    }

    fun setManualVerdictOverride(verdict: VerdictType?) {
        _draft.update { it.copy(manualVerdictOverride = verdict) }
    }

    fun updateNotes(notes: String) {
        _draft.update { it.copy(notes = notes.take(600)) }
    }

    fun updateVisibility(visibility: ReviewVisibility) {
        _draft.update { it.copy(visibility = visibility) }
    }

    fun updateLocationMode(mode: LocationPrivacyMode) {
        _draft.update { it.copy(locationMode = mode) }
    }

    fun setAnonymousCritique(anonymous: Boolean) {
        _draft.update { it.copy(anonymousCritique = anonymous) }
    }

    fun toggleTag(tag: String) {
        _draft.update { state ->
            val updated = state.selectedTags.toMutableSet()
            if (!updated.add(tag)) updated.remove(tag)
            state.copy(selectedTags = updated.take(8).toSet())
        }
    }

    fun selectVenue(venue: VenuePlace) {
        _draft.update { state ->
            state.copy(
                venue = venue,
                cuisineTag = venue.cuisineTag.ifBlank { state.cuisineTag },
                placesNotice = null,
                restaurantProfilePhotos = venue.photoUrls.take(2)
            )
        }
        loadProfilePhotosForVenue(venue)
    }

    fun updateManualVenue(name: String, address: String, neighborhood: String) {
        _draft.update { state ->
            val mapsUrl = GooglePlacesService.buildMapsDeepLink(name, address, state.venue.placeId)
            val changedName = !state.venue.name.equals(name.take(100), ignoreCase = true)
            state.copy(
                venue = state.venue.copy(
                    name = name.take(100),
                    address = address.take(200),
                    neighborhood = neighborhood.take(100),
                    mapsUrl = mapsUrl
                ),
                restaurantProfilePhotos = if (changedName) emptyList() else state.restaurantProfilePhotos,
                submitError = null
            )
        }
    }

    fun fetchProfilePhotosForCurrentVenue() {
        loadProfilePhotosForVenue(_draft.value.venue)
    }

    private fun loadProfilePhotosForVenue(venue: VenuePlace) {
        venuePhotoJob?.cancel()
        if (venue.name.isBlank() && venue.placeId.isBlank()) {
            _draft.update { it.copy(restaurantProfilePhotos = emptyList(), isLoadingVenuePhotos = false) }
            return
        }
        if (venue.photoUrls.size >= 2) {
            _draft.update {
                it.copy(
                    restaurantProfilePhotos = venue.photoUrls.take(2),
                    isLoadingVenuePhotos = false
                )
            }
            return
        }
        venuePhotoJob = viewModelScope.launch {
            _draft.update {
                it.copy(
                    restaurantProfilePhotos = venue.photoUrls.take(2),
                    isLoadingVenuePhotos = true
                )
            }
            val fetched = placesService.fetchRestaurantProfilePhotos(
                placeId = venue.placeId,
                restaurantName = venue.name,
                address = venue.address,
                latitude = venue.latitude,
                longitude = venue.longitude,
                maxPhotos = 2
            )
            val merged = (venue.photoUrls + fetched).filter { it.isNotBlank() }.distinct().take(2)
            _draft.update { state ->
                state.copy(
                    restaurantProfilePhotos = merged,
                    isLoadingVenuePhotos = false
                )
            }
        }
    }

    fun addPhotoPath(path: String) {
        if (path.isBlank()) return
        _draft.update { state ->
            val existing = state.photoRefs.filterNot { it.startsWith("drawable:") }
            state.copy(photoRefs = (listOf(path) + existing).distinct().take(8))
        }
    }

    fun addPhotoPaths(paths: List<String>) {
        val clean = paths.filter { it.isNotBlank() }
        if (clean.isEmpty()) return
        _draft.update { state ->
            val existing = state.photoRefs.filterNot { it.startsWith("drawable:") }
            state.copy(photoRefs = (clean + existing).distinct().take(8))
        }
    }

    fun removePhotoPath(path: String) {
        _draft.update { state ->
            val nextPhotos = state.photoRefs.filterNot { it == path }
            val nextScans = state.scanFrameRefs.filterNot { it == path }
            state.copy(
                photoRefs = nextPhotos.ifEmpty { listOf("drawable:scallops") },
                scanFrameRefs = nextScans
            )
        }
    }

    fun clearMotionScan() {
        _draft.update { it.copy(scanFrameRefs = emptyList()) }
    }

    fun setPrimaryPhoto(path: String) {
        if (path.isBlank()) return
        _draft.update { state ->
            val rest = state.photoRefs.filterNot { it == path || it.startsWith("drawable:") }
            state.copy(photoRefs = (listOf(path) + rest).distinct().take(8))
        }
    }

    fun toggleRestaurantProfilePhoto(photoUrl: String) {
        if (photoUrl.isBlank()) return
        _draft.update { state ->
            val existing = state.photoRefs.filterNot { it.startsWith("drawable:") }
            val updated = if (photoUrl in existing) {
                existing.filterNot { it == photoUrl }
            } else {
                (listOf(photoUrl) + existing).distinct().take(8)
            }
            state.copy(photoRefs = updated.ifEmpty { listOf("drawable:scallops") })
        }
    }

    fun set3dScanFrames(frames: List<String>, isMotionLoop: Boolean = true) {
        val clean = frames.filter { it.isNotBlank() }
        if (clean.isEmpty()) return
        _draft.update { state ->
            val existingStill = state.photoRefs.filterNot { it.startsWith("drawable:") }
            if (isMotionLoop && clean.size > 1) {
                val updatedStill = if (existingStill.isEmpty()) listOf(clean.first()) else existingStill
                state.copy(
                    scanFrameRefs = clean.take(12),
                    photoRefs = updatedStill.distinct().take(8)
                )
            } else {
                state.copy(
                    photoRefs = (clean + existingStill).distinct().take(8)
                )
            }
        }
    }

    fun addSpatialPin(x: Double, y: Double, label: String, verdict: String) {
        if (label.isBlank()) return
        _draft.update { state ->
            val next = (state.spatialPins + SpatialPin(x, y, label.trim().take(80), verdict)).take(10)
            state.copy(spatialPins = next)
        }
    }

    fun removeSpatialPin(index: Int) {
        _draft.update { state ->
            state.copy(spatialPins = state.spatialPins.filterIndexed { i, _ -> i != index })
        }
    }

    fun detectNearbyRestaurants() {
        viewModelScope.launch {
            _draft.update { it.copy(isSearchingPlaces = true, placesNotice = null) }
            val location = placesService.fetchCurrentLocation()
            if (location == null) {
                _draft.update {
                    it.copy(
                        isSearchingPlaces = false,
                        placesNotice = "Location unavailable on this device. Search by name or type the restaurant below."
                    )
                }
                return@launch
            }
            val neighborhood = placesService.reverseGeocodeNeighborhood(location.latitude, location.longitude)
            val nearbyResult = placesService.searchNearbyRestaurants(location.latitude, location.longitude)
            nearbyResult.onSuccess { places ->
                val autoSelected = places.firstOrNull()
                _draft.update { state ->
                    val nextVenue = autoSelected ?: state.venue.copy(
                        neighborhood = neighborhood,
                        latitude = location.latitude,
                        longitude = location.longitude
                    )
                    state.copy(
                        isSearchingPlaces = false,
                        nearbyVenues = places,
                        venue = nextVenue,
                        restaurantProfilePhotos = nextVenue.photoUrls.take(2),
                        placesNotice = if (places.isEmpty()) "No nearby venues found; neighborhood set to $neighborhood." else null
                    )
                }
                if (autoSelected != null) {
                    loadProfilePhotosForVenue(autoSelected)
                }
            }.onFailure { err ->
                _draft.update { state ->
                    state.copy(
                        isSearchingPlaces = false,
                        venue = state.venue.copy(
                            neighborhood = neighborhood,
                            latitude = location.latitude,
                            longitude = location.longitude
                        ),
                        placesNotice = err.localizedMessage ?: "Places lookup unavailable; GPS neighborhood set to $neighborhood."
                    )
                }
            }
        }
    }

    fun searchPlacesByText(query: String) {
        viewModelScope.launch {
            _draft.update { it.copy(isSearchingPlaces = true, placesNotice = null) }
            val current = _draft.value.venue
            val result = placesService.searchPlacesText(query, current.latitude, current.longitude)
            result.onSuccess { places ->
                _draft.update {
                    it.copy(
                        isSearchingPlaces = false,
                        nearbyVenues = places,
                        placesNotice = if (places.isEmpty()) "No matches found for \"$query\"." else null
                    )
                }
            }.onFailure { err ->
                _draft.update {
                    it.copy(
                        isSearchingPlaces = false,
                        placesNotice = err.localizedMessage ?: "Places search unavailable."
                    )
                }
            }
        }
    }

    fun runGeminiDishAnalysis(bitmap: Bitmap) {
        viewModelScope.launch {
            _draft.update { it.copy(aiAnalyzing = true, aiError = null) }
            try {
                val res = aiService.analyzeDishPhoto(bitmap, _draft.value.dishName)
                _draft.update { state ->
                    state.copy(
                        aiAnalyzing = false,
                        aiRecognition = res,
                        dishName = if (state.dishName.isBlank()) res.dishName else state.dishName,
                        cuisineTag = res.cuisineTag,
                        flavorDna = res.suggestedFlavorDna,
                        selectedTags = (state.selectedTags + res.suggestedTags).take(8).toSet()
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini dish analysis timed out", e)
                _draft.update { it.copy(aiAnalyzing = false, aiError = "Dish scan timed out. Please try again.") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini dish analysis failed", e)
                _draft.update { it.copy(aiAnalyzing = false, aiError = e.localizedMessage ?: "Gemini dish analysis failed.") }
            }
        }
    }

    fun submitReview(userProfile: UserProfile?) {
        val state = _draft.value
        val typedDish = state.dishName.trim()
        val typedVenue = state.venue.name.trim()
        val cleanName = when {
            typedDish.isNotBlank() -> typedDish
            typedVenue.isNotBlank() -> "$typedVenue — Restaurant Rating"
            else -> ""
        }
        if (cleanName.isBlank()) {
            _draft.update { it.copy(submitError = "Enter a dish name or restaurant name before dropping your verdict.") }
            return
        }
        val effectiveVenueName = when (state.locationMode) {
            LocationPrivacyMode.EXACT_VENUE -> typedVenue.ifBlank { "Local Night-Market Kitchen" }
            LocationPrivacyMode.NEIGHBORHOOD -> state.venue.neighborhood.trim().ifBlank { "Local Neighborhood" }
            LocationPrivacyMode.HIDDEN -> "Home-Cooked / Private Kitchen"
        }
        val finalVenue = state.venue.copy(
            name = effectiveVenueName,
            mapsUrl = state.venue.mapsUrl.ifBlank {
                GooglePlacesService.buildMapsDeepLink(effectiveVenueName, state.venue.address, state.venue.placeId)
            }
        )
        val authorMode = when {
            state.anonymousCritique -> AuthorMode.ANONYMOUS
            userProfile?.resolvedAuthorMode() == AuthorMode.AVATAR -> AuthorMode.AVATAR
            else -> AuthorMode.REAL
        }
        val resolvedPhotos = state.activePreviewRefs.take(8)
        val coverRef = resolvedPhotos.firstOrNull() ?: "drawable:scallops"

        viewModelScope.launch {
            _draft.update { it.copy(isSubmitting = true, submitError = null) }
            val result = repository.submitDishReview(
                existingDish = state.targetDish,
                dishName = cleanName,
                venue = finalVenue,
                coverPhotoRef = coverRef,
                photoUrls = resolvedPhotos,
                scanFrameUrls = state.scanFrameRefs,
                granularScores = state.granularScores,
                flavorDna = state.flavorDna,
                verdict = state.effectiveVerdict,
                manualOverride = state.manualVerdictOverride != null,
                notes = state.notes,
                spatialPins = state.spatialPins,
                trendingTags = state.selectedTags.toList(),
                visibility = state.visibility,
                locationMode = state.locationMode,
                authorMode = authorMode,
                userProfile = userProfile
            )
            result.onSuccess { dishId ->
                _draft.update { it.copy(isSubmitting = false, submittedDishId = dishId) }
            }.onFailure { err ->
                _draft.update {
                    it.copy(
                        isSubmitting = false,
                        submitError = err.localizedMessage ?: "Failed to publish review."
                    )
                }
            }
        }
    }

    fun consumeSubmitted() {
        _draft.update { it.copy(submittedDishId = null) }
    }

    companion object {
        private const val TAG = "ReviewSheetVM"

        fun provideFactory(
            repository: CrackOrWackRepository,
            aiService: GeminiAiService,
            placesService: GooglePlacesService
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ReviewSheetViewModel(repository, aiService, placesService)
            }
        }
    }
}
