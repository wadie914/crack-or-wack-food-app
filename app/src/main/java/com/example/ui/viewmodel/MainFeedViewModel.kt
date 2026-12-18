package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.GeminiAiService
import com.example.data.model.DishReview
import com.example.data.model.FlavorDna
import com.example.data.model.PublicFoodieProfile
import com.example.data.model.UserProfile
import com.example.data.model.VenueAggregate
import com.example.data.model.VenuePlace
import com.example.data.model.ViralDish
import com.example.data.places.GooglePlacesService
import com.example.data.repository.CrackOrWackRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class FeedTab(val label: String) {
    TRENDING("Trending"),
    FOLLOWING("Following"),
    NEAR_ME("Near Me"),
    TASTE_TWINS("Twins")
}

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

sealed interface ConsensusUiState {
    data object Idle : ConsensusUiState
    data object Loading : ConsensusUiState
    data class Success(val dishId: String, val summary: String) : ConsensusUiState
    data class Error(val message: String) : ConsensusUiState
}

class MainFeedViewModel(
    private val repository: CrackOrWackRepository,
    private val aiService: GeminiAiService,
    private val placesService: GooglePlacesService,
    private val currentUserId: String,
    private val initialDisplayName: String,
    private val initialPhotoUrl: String
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(FeedTab.TRENDING)
    val selectedTab: StateFlow<FeedTab> = _selectedTab.asStateFlow()

    private val _selectedTag = MutableStateFlow<String?>(null)
    val selectedTag: StateFlow<String?> = _selectedTag.asStateFlow()

    private val _userLatLng = MutableStateFlow<Pair<Double, Double>?>(null)
    val userLatLng: StateFlow<Pair<Double, Double>?> = _userLatLng.asStateFlow()

    private val _nearbyMapPlaces = MutableStateFlow<List<VenuePlace>>(emptyList())
    val nearbyMapPlaces: StateFlow<List<VenuePlace>> = _nearbyMapPlaces.asStateFlow()

    private val _isLoadingMapPlaces = MutableStateFlow(false)
    val isLoadingMapPlaces: StateFlow<Boolean> = _isLoadingMapPlaces.asStateFlow()

    private val _mapStatusMessage = MutableStateFlow<String?>(null)
    val mapStatusMessage: StateFlow<String?> = _mapStatusMessage.asStateFlow()

    private val _consensusState = MutableStateFlow<ConsensusUiState>(ConsensusUiState.Idle)
    val consensusState: StateFlow<ConsensusUiState> = _consensusState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    val userProfileState: StateFlow<DataUiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .map<UserProfile?, DataUiState<UserProfile?>> { DataUiState.Success(it) }
            .catch { error ->
                val fsErr = unwrapFirestoreError(error)
                if (fsErr == null && error is CancellationException) throw error
                emit(DataUiState.Error((fsErr ?: error).message ?: "Failed to load profile"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val viralDishesState: StateFlow<DataUiState<List<ViralDish>>> =
        repository.observeViralDishes()
            .map<List<ViralDish>, DataUiState<List<ViralDish>>> { DataUiState.Success(it) }
            .catch { error ->
                val fsErr = unwrapFirestoreError(error)
                if (fsErr == null && error is CancellationException) throw error
                emit(DataUiState.Error((fsErr ?: error).message ?: "Failed to load viral dishes"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val communityReviewsState: StateFlow<DataUiState<List<DishReview>>> =
        combine(
            repository.observePublicReviews(),
            repository.observeTasteTwinReviews()
        ) { pub, twins ->
            (pub + twins).distinctBy { it.id }
        }
            .map<List<DishReview>, DataUiState<List<DishReview>>> { DataUiState.Success(it) }
            .catch { error ->
                val fsErr = unwrapFirestoreError(error)
                if (fsErr == null && error is CancellationException) throw error
                emit(DataUiState.Error((fsErr ?: error).message ?: "Failed to load reviews"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val userReviewsState: StateFlow<DataUiState<List<DishReview>>> =
        repository.observeUserReviews(currentUserId)
            .map<List<DishReview>, DataUiState<List<DishReview>>> { DataUiState.Success(it) }
            .catch { error ->
                val fsErr = unwrapFirestoreError(error)
                if (fsErr == null && error is CancellationException) throw error
                emit(DataUiState.Error((fsErr ?: error).message ?: "Failed to load your reviews"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val publicProfilesState: StateFlow<DataUiState<List<PublicFoodieProfile>>> =
        repository.observePublicProfiles()
            .map<List<PublicFoodieProfile>, DataUiState<List<PublicFoodieProfile>>> { DataUiState.Success(it) }
            .catch { error ->
                val fsErr = unwrapFirestoreError(error)
                if (fsErr == null && error is CancellationException) throw error
                emit(DataUiState.Error((fsErr ?: error).message ?: "Failed to load community profiles"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val followingIds: StateFlow<Set<String>> =
        repository.observeFollowingIds(currentUserId)
            .catch { error ->
                val fsErr = unwrapFirestoreError(error)
                if (fsErr == null && error is CancellationException) throw error
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val followerIds: StateFlow<Set<String>> =
        repository.observeFollowerIds(currentUserId)
            .catch { error ->
                val fsErr = unwrapFirestoreError(error)
                if (fsErr == null && error is CancellationException) throw error
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    init {
        viewModelScope.launch {
            repository.ensureUserProfileExists(initialDisplayName, initialPhotoUrl)
            repository.seedStarterDishesIfEmpty()
        }
    }

    fun selectTab(tab: FeedTab) {
        _selectedTab.value = tab
    }

    fun toggleTagFilter(tag: String) {
        _selectedTag.value = if (_selectedTag.value == tag) null else tag
    }

    fun updateUserLocation(lat: Double, lng: Double) {
        _userLatLng.value = lat to lng
    }

    fun locateAndLoadNearbyRestaurants() {
        viewModelScope.launch {
            _isLoadingMapPlaces.value = true
            _mapStatusMessage.value = null
            val loc = placesService.fetchCurrentLocation()
            val lat = loc?.latitude ?: _userLatLng.value?.first ?: 34.0522
            val lng = loc?.longitude ?: _userLatLng.value?.second ?: -118.2437
            _userLatLng.value = lat to lng
            loadNearbyRestaurantsForCoords(lat, lng)
        }
    }

    fun loadNearbyRestaurantsForCoords(lat: Double, lng: Double) {
        viewModelScope.launch {
            _isLoadingMapPlaces.value = true
            _mapStatusMessage.value = null
            val result = placesService.searchNearbyRestaurants(lat, lng)
            result.onSuccess { places ->
                _nearbyMapPlaces.value = places
                _mapStatusMessage.value = if (places.isEmpty()) {
                    "No restaurants found in this radius. Try panning or searching."
                } else {
                    "Found ${places.size} restaurants around you"
                }
            }.onFailure { err ->
                _mapStatusMessage.value = err.localizedMessage
                    ?: "Tap refresh to search restaurants around this map area."
            }
            _isLoadingMapPlaces.value = false
        }
    }

    fun searchRestaurantsForMap(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            _isLoadingMapPlaces.value = true
            _mapStatusMessage.value = null
            val coords = _userLatLng.value
            val result = placesService.searchPlacesText(trimmed, coords?.first, coords?.second)
            result.onSuccess { places ->
                _nearbyMapPlaces.value = places
                _mapStatusMessage.value = if (places.isEmpty()) {
                    "No restaurants matched \"$trimmed\"."
                } else {
                    "Showing ${places.size} results for \"$trimmed\"."
                }
            }.onFailure { err ->
                _mapStatusMessage.value = err.localizedMessage ?: "Place search unavailable."
            }
            _isLoadingMapPlaces.value = false
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun completeFlavorCalibration(flavorDna: FlavorDna) {
        viewModelScope.launch {
            val res = repository.completeCalibration(flavorDna)
            res.onSuccess {
                _statusBanner.value = "Flavor DNA calibrated! Taste Twin matching unlocked."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to save Flavor DNA."
            }
        }
    }

    fun toggleFollow(targetUserId: String, targetLabel: String) {
        val currentlyFollowing = followingIds.value.contains(targetUserId)
        viewModelScope.launch {
            val res = repository.toggleFollow(targetUserId, currentlyFollowing)
            res.onSuccess { nowFollowing ->
                _statusBanner.value = if (nowFollowing) {
                    "Following $targetLabel — their restaurant ratings now appear in Following!"
                } else {
                    "Unfollowed $targetLabel."
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Unable to update follow status."
            }
        }
    }

    fun toggleAdminBadge(
        targetUserId: String,
        targetLabel: String,
        currentBadges: List<String>,
        badgeTitle: String
    ) {
        val clean = badgeTitle.trim().take(40)
        if (clean.isBlank()) return
        val hasBadge = currentBadges.any { it.equals(clean, ignoreCase = true) }
        val updated = if (hasBadge) {
            currentBadges.filterNot { it.equals(clean, ignoreCase = true) }
        } else {
            (currentBadges + clean).distinct().take(20)
        }
        viewModelScope.launch {
            val res = repository.updateUserAdminBadges(targetUserId, updated)
            res.onSuccess {
                _statusBanner.value = if (hasBadge) {
                    "Removed \"$clean\" from $targetLabel."
                } else {
                    "Awarded \"$clean\" to $targetLabel!"
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Unable to update badges."
            }
        }
    }

    fun reactToReview(review: DishReview, cosignCrack: Boolean) {
        viewModelScope.launch {
            val res = repository.reactToReview(review, cosignCrack)
            res.onSuccess {
                _statusBanner.value = if (cosignCrack) "Co-Signed Crack!" else "Called Wack!"
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Could not record reaction."
            }
        }
    }

    fun refreshGeminiConsensus(dish: ViralDish, dishReviews: List<DishReview>) {
        val viewerDna = (userProfileState.value as? DataUiState.Success)?.data?.flavorDnaModel() ?: FlavorDna()
        viewModelScope.launch {
            _consensusState.value = ConsensusUiState.Loading
            try {
                val summary = aiService.synthesizeConsensus(dish, dishReviews, viewerDna)
                repository.updateDishAiConsensus(dish.id, summary)
                _consensusState.value = ConsensusUiState.Success(dish.id, summary)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Consensus synthesis timed out", e)
                _consensusState.value = ConsensusUiState.Error("Gemini consensus timed out. Tap to retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Consensus synthesis failed", e)
                _consensusState.value = ConsensusUiState.Error(e.localizedMessage ?: "Failed to synthesize consensus.")
            }
        }
    }

    fun buildVenueAggregates(dishes: List<ViralDish>): List<VenueAggregate> {
        return dishes.groupBy { it.placeId.ifBlank { it.restaurantName.lowercase() } }
            .map { (key, list) ->
                val lead = list.first()
                val totalReviews = list.sumOf { it.reviewCount }.coerceAtLeast(1L)
                val totalCrack = list.sumOf { it.crackCount }
                val totalWack = list.sumOf { it.wackCount }
                val ratio = totalCrack.toDouble() / (totalCrack + totalWack).coerceAtLeast(1L).toDouble()
                val avgScore = list.map { it.averageCompositeScore }.average()
                val avgFlavor = FlavorDna(
                    umami = list.map { it.flavorModel().umami }.average(),
                    heat = list.map { it.flavorModel().heat }.average(),
                    acid = list.map { it.flavorModel().acid }.average(),
                    sweet = list.map { it.flavorModel().sweet }.average(),
                    crunch = list.map { it.flavorModel().crunch }.average()
                )
                VenueAggregate(
                    venueKey = key,
                    placeId = lead.placeId,
                    restaurantName = lead.restaurantName,
                    address = lead.address,
                    neighborhood = lead.neighborhood,
                    mapsUrl = lead.mapsUrl.ifBlank {
                        GooglePlacesService.buildMapsDeepLink(lead.restaurantName, lead.address, lead.placeId)
                    },
                    cuisineTag = lead.cuisineTag,
                    crackRatio = ratio.coerceIn(0.0, 1.0),
                    averageCompositeScore = avgScore.coerceIn(1.0, 10.0),
                    totalReviews = totalReviews,
                    averageFlavorDna = avgFlavor,
                    dishes = list.sortedByDescending { it.averageCompositeScore },
                    latitude = lead.latitude,
                    longitude = lead.longitude
                )
            }
            .sortedByDescending { it.averageCompositeScore }
    }

    fun sortDishesForTab(
        dishes: List<ViralDish>,
        tab: FeedTab,
        tagFilter: String?,
        viewerDna: FlavorDna,
        coords: Pair<Double, Double>?
    ): List<ViralDish> {
        val filtered = if (tagFilter != null) {
            dishes.filter { dish ->
                dish.primaryTags.any { it.equals(tagFilter, ignoreCase = true) }
            }
        } else dishes

        return when (tab) {
            FeedTab.TRENDING -> filtered.sortedByDescending { it.trendingVelocity }
            FeedTab.FOLLOWING -> filtered.sortedByDescending { it.updatedAt?.seconds ?: 0L }
            FeedTab.TASTE_TWINS -> filtered.sortedByDescending { viewerDna.tasteTwinMatchPercent(it.flavorModel()) }
            FeedTab.NEAR_ME -> {
                if (coords != null) {
                    filtered.sortedBy {
                        GooglePlacesService.haversineMeters(coords.first, coords.second, it.latitude, it.longitude)
                    }
                } else {
                    filtered.sortedByDescending { it.reviewCount }
                }
            }
        }
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    companion object {
        private const val TAG = "MainFeedVM"

        fun provideFactory(
            repository: CrackOrWackRepository,
            aiService: GeminiAiService,
            placesService: GooglePlacesService,
            currentUserId: String,
            displayName: String,
            photoUrl: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                MainFeedViewModel(
                    repository = repository,
                    aiService = aiService,
                    placesService = placesService,
                    currentUserId = currentUserId,
                    initialDisplayName = displayName,
                    initialPhotoUrl = photoUrl
                )
            }
        }
    }
}
