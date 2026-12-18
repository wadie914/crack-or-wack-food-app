package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ai.GeminiAiService
import com.example.data.firebase.authStateFlow
import com.example.data.firebase.configureAppCheck
import com.example.data.firebase.signOutGoogle
import com.example.data.model.AdminBadgeCatalog
import com.example.data.model.DishReview
import com.example.data.model.FlavorDna
import com.example.data.model.PublicFoodieProfile
import com.example.data.model.VenueAggregate
import com.example.data.model.VenuePlace
import com.example.data.model.ViralDish
import com.example.data.places.GooglePlacesService
import com.example.data.repository.CrackOrWackRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CommunityProfilesScreen
import com.example.ui.screens.FlavorCalibrationScreen
import com.example.ui.screens.FoodMapScreen
import com.example.ui.screens.HomeFeedScreen
import com.example.ui.screens.PlateScannerScreen
import com.example.ui.screens.ProfileStudioScreen
import com.example.ui.screens.PublicUserProfileScreen
import com.example.ui.screens.RateDishScreen
import com.example.ui.screens.VenueBottomSheet
import com.example.ui.screens.VenuesDirectoryScreen
import com.example.ui.screens.ViralDishScreen
import com.example.ui.theme.CharredUbe
import com.example.ui.theme.CharredUbeDeep
import com.example.ui.theme.CrackOrWackTheme
import com.example.ui.theme.ElectricYuzu
import com.example.ui.theme.ElectricYuzuContainer
import com.example.ui.theme.SesameMist
import com.example.ui.theme.SmokedSlate
import com.example.ui.viewmodel.ConsensusUiState
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.FeedTab
import com.example.ui.viewmodel.MainFeedViewModel
import com.example.ui.viewmodel.MascotGenUiState
import com.example.ui.viewmodel.ProfileStudioViewModel
import com.example.ui.viewmodel.ReviewDraftState
import com.example.ui.viewmodel.ReviewSheetViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class AppDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    FEED("feed", "Feed", Icons.Filled.LocalFireDepartment, Icons.Outlined.LocalFireDepartment),
    RATE("rate", "Rate", Icons.Filled.AddCircle, Icons.Outlined.AddCircleOutline),
    VENUES("venues", "Venues", Icons.Filled.Place, Icons.Outlined.Place),
    FOOD_MAP("food_map", "Map", Icons.Filled.Map, Icons.Outlined.Map),
    STUDIO("studio", "Studio", Icons.Filled.Person, Icons.Outlined.PersonOutline)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE Compose UI or Firebase ops
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            CrackOrWackTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = CharredUbe
                ) {
                    CrackOrWackAppRoot()
                }
            }
        }
    }
}

@Composable
private fun CrackOrWackAppRoot() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var guestPreviewMode by remember { mutableStateOf(false) }

    val user = currentUser
    when {
        user != null -> {
            // Authenticated session: key by UID so sign-out/account switch tears down listeners cleanly
            key(user.uid) {
                AuthenticatedAppShell(
                    firebaseUser = user,
                    onSignedOut = { guestPreviewMode = false }
                )
            }
        }
        guestPreviewMode -> {
            // Strictly local-only preview with ZERO Firestore calls
            LocalGuestPreviewShell(
                onRequestSignIn = { guestPreviewMode = false }
            )
        }
        else -> {
            AuthScreen(
                onAuthSuccess = { guestPreviewMode = false },
                onContinueGuestPreview = { guestPreviewMode = true }
            )
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    firebaseUser: FirebaseUser,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val uid = firebaseUser.uid
    val databaseId = remember(appContext) { appContext.getString(R.string.firestore_database_id) }
    val repository = remember(uid, databaseId) {
        CrackOrWackRepository(FirebaseFirestore.getInstance(databaseId))
    }
    val aiService = remember { GeminiAiService() }
    val placesService = remember(appContext) { GooglePlacesService(appContext) }

    val feedViewModel: MainFeedViewModel = viewModel(
        key = "feed_$uid",
        factory = MainFeedViewModel.provideFactory(
            repository = repository,
            aiService = aiService,
            placesService = placesService,
            currentUserId = uid,
            displayName = firebaseUser.displayName.orEmpty(),
            photoUrl = firebaseUser.photoUrl?.toString().orEmpty()
        )
    )
    val reviewViewModel: ReviewSheetViewModel = viewModel(
        key = "review_$uid",
        factory = ReviewSheetViewModel.provideFactory(repository, aiService, placesService)
    )
    val studioViewModel: ProfileStudioViewModel = viewModel(
        key = "studio_$uid",
        factory = ProfileStudioViewModel.provideFactory(repository, aiService)
    )

    val profileState by feedViewModel.userProfileState.collectAsStateWithLifecycle()
    val dishesState by feedViewModel.viralDishesState.collectAsStateWithLifecycle()
    val communityReviewsState by feedViewModel.communityReviewsState.collectAsStateWithLifecycle()
    val userReviewsState by feedViewModel.userReviewsState.collectAsStateWithLifecycle()
    val publicProfilesState by feedViewModel.publicProfilesState.collectAsStateWithLifecycle()
    val followingIds by feedViewModel.followingIds.collectAsStateWithLifecycle()
    val followerIds by feedViewModel.followerIds.collectAsStateWithLifecycle()
    val selectedTab by feedViewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedTag by feedViewModel.selectedTag.collectAsStateWithLifecycle()
    val userLatLng by feedViewModel.userLatLng.collectAsStateWithLifecycle()
    val nearbyMapPlaces by feedViewModel.nearbyMapPlaces.collectAsStateWithLifecycle()
    val isLoadingMapPlaces by feedViewModel.isLoadingMapPlaces.collectAsStateWithLifecycle()
    val mapStatusMessage by feedViewModel.mapStatusMessage.collectAsStateWithLifecycle()
    val consensusState by feedViewModel.consensusState.collectAsStateWithLifecycle()
    val statusBanner by feedViewModel.statusBanner.collectAsStateWithLifecycle()

    val draft by reviewViewModel.draft.collectAsStateWithLifecycle()
    val mascotState by studioViewModel.mascotState.collectAsStateWithLifecycle()
    val studioFeedback by studioViewModel.feedbackMessage.collectAsStateWithLifecycle()
    val exportedJson by studioViewModel.exportedJson.collectAsStateWithLifecycle()

    var currentDestination by remember { mutableStateOf(AppDestination.FEED) }
    var activeDishId by remember { mutableStateOf<String?>(null) }
    var activeVenueSheet by remember { mutableStateOf<VenueAggregate?>(null) }
    var showCommunityProfiles by remember { mutableStateOf(false) }
    var selectedPublicProfile by remember { mutableStateOf<PublicFoodieProfile?>(null) }
    var show3dScanner by remember { mutableStateOf(false) }
    var scannerLaunchMode by remember { mutableStateOf(com.example.ui.screens.PlateCaptureMode.MOTION_360) }
    var showManualCalibration by remember { mutableStateOf(false) }
    var dismissedInitialCalibration by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        statusBanner?.let {
            snackbarHostState.showSnackbar(it)
            feedViewModel.clearStatusBanner()
        }
    }

    LaunchedEffect(draft.submittedDishId) {
        val dishId = draft.submittedDishId
        if (dishId != null) {
            reviewViewModel.consumeSubmitted()
            reviewViewModel.resetForNewDish()
            activeDishId = dishId
            currentDestination = AppDestination.FEED
            snackbarHostState.showSnackbar("Verdict published to Crack or Wack!")
        }
    }

    val profile = (profileState as? DataUiState.Success)?.data
    val allDishes = (dishesState as? DataUiState.Success)?.data.orEmpty()
    val communityReviews = (communityReviewsState as? DataUiState.Success)?.data.orEmpty()
    val userReviews = (userReviewsState as? DataUiState.Success)?.data.orEmpty()
    val rawPublicProfiles = (publicProfilesState as? DataUiState.Success)?.data.orEmpty()
    val publicProfiles = remember(rawPublicProfiles, communityReviews) {
        mergeCommunityProfiles(rawPublicProfiles, communityReviews)
    }
    val viewerDna = profile?.flavorDnaModel() ?: FlavorDna()
    val venues = remember(allDishes) { feedViewModel.buildVenueAggregates(allDishes) }

    // Full-screen 360° Plate Motion & Multi-Photo Camera overlay
    if (show3dScanner) {
        PlateScannerScreen(
            initialMode = scannerLaunchMode,
            onScanComplete = { frames, isMotion ->
                reviewViewModel.set3dScanFrames(frames, isMotionLoop = isMotion)
                show3dScanner = false
            },
            onClose = { show3dScanner = false }
        )
        return
    }

    // 3-Dish Interactive Flavor Calibration onboarding quiz (or manual recalibration)
    val shouldShowCalibration = showManualCalibration ||
        (profile != null && !profile.calibrated && !dismissedInitialCalibration)
    if (shouldShowCalibration) {
        FlavorCalibrationScreen(
            onComplete = { dna ->
                feedViewModel.completeFlavorCalibration(dna)
                showManualCalibration = false
                dismissedInitialCalibration = true
            },
            onSkip = {
                showManualCalibration = false
                dismissedInitialCalibration = true
            }
        )
        return
    }

    val isCurrentUserAdmin = remember(firebaseUser.email) {
        AdminBadgeCatalog.isAdminEmail(firebaseUser.email)
    }
    val myPublicProfile = remember(publicProfiles, uid) {
        publicProfiles.firstOrNull { it.userId == uid }
    }

    // Full-screen Public User Profile detail view (synced live from Firestore stream)
    val viewedProfile = selectedPublicProfile?.let { sel ->
        publicProfiles.firstOrNull { it.userId == sel.userId } ?: sel
    }
    if (viewedProfile != null) {
        val authoredReviews = remember(communityReviews, userReviews, viewedProfile.userId) {
            (communityReviews + userReviews)
                .distinctBy { it.id }
                .filter { it.userId == viewedProfile.userId }
        }
        PublicUserProfileScreen(
            profile = viewedProfile,
            authoredReviews = authoredReviews,
            viewerUserId = uid,
            viewerFlavorDna = viewerDna,
            isViewerAdmin = isCurrentUserAdmin,
            isFollowing = viewedProfile.userId in followingIds,
            followsYou = viewedProfile.userId in followerIds,
            onToggleFollow = { feedViewModel.toggleFollow(viewedProfile.userId, viewedProfile.publicTitle()) },
            onToggleAdminBadge = { badgeTitle ->
                feedViewModel.toggleAdminBadge(
                    targetUserId = viewedProfile.userId,
                    targetLabel = viewedProfile.publicTitle(),
                    currentBadges = viewedProfile.adminBadges,
                    badgeTitle = badgeTitle
                )
            },
            onOpenDishById = { dishId ->
                selectedPublicProfile = null
                showCommunityProfiles = false
                activeDishId = dishId
            },
            onBack = { selectedPublicProfile = null }
        )
        return
    }

    // Full-screen Community Foodies directory
    if (showCommunityProfiles) {
        CommunityProfilesScreen(
            profiles = publicProfiles,
            viewerUserId = uid,
            viewerFlavorDna = viewerDna,
            isViewerAdmin = isCurrentUserAdmin,
            followingIds = followingIds,
            followerIds = followerIds,
            onToggleFollow = { target -> feedViewModel.toggleFollow(target.userId, target.publicTitle()) },
            onSelectProfile = { selectedPublicProfile = it },
            onBack = { showCommunityProfiles = false }
        )
        return
    }

    // Full-screen ViralDishScreen detail view
    val activeDish = activeDishId?.let { id -> allDishes.firstOrNull { it.id == id } }
    if (activeDish != null) {
        val dishReviews = remember(communityReviews, userReviews, activeDish.id) {
            (communityReviews + userReviews)
                .distinctBy { it.id }
                .filter { it.dishId == activeDish.id }
        }
        val reviewerLabel = when {
            profile == null -> firebaseUser.displayName ?: "Foodie"
            profile.activeMode == "AVATAR" -> profile.avatarHandle
            else -> profile.displayName
        }
        ViralDishScreen(
            dish = activeDish,
            reviews = dishReviews,
            viewerFlavorDna = viewerDna,
            reviewerLabel = reviewerLabel,
            consensusState = consensusState,
            isGuestPreview = false,
            onBack = { activeDishId = null },
            onOpenVenueSheet = {
                activeVenueSheet = venues.firstOrNull {
                    it.placeId == activeDish.placeId || it.restaurantName == activeDish.restaurantName
                }
            },
            onRateThisDish = {
                reviewViewModel.prefillForExistingDish(activeDish)
                activeDishId = null
                currentDestination = AppDestination.RATE
            },
            onRefreshConsensus = {
                feedViewModel.refreshGeminiConsensus(activeDish, dishReviews)
            },
            onReactToReview = { rev, cosign ->
                feedViewModel.reactToReview(rev, cosign)
            },
            onOpenAuthorProfile = { rev ->
                if (rev.authorMode != "ANONYMOUS" && rev.userId.isNotBlank()) {
                    selectedPublicProfile = findOrSynthesizeProfile(rev, publicProfiles)
                }
            }
        )

        activeVenueSheet?.let { venue ->
            VenueBottomSheet(
                venue = venue,
                onDismiss = { activeVenueSheet = null },
                onSelectDish = { selected -> activeDishId = selected.id },
                placesService = placesService
            )
        }
        return
    }

    // Adaptive Layout: NavigationRail on Expanded tablets/foldables, NavigationBar on Compact phones
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 840.dp

        val mainContent: @Composable (Modifier) -> Unit = { contentModifier ->
            when (currentDestination) {
                AppDestination.FEED -> {
                    when (dishesState) {
                        is DataUiState.Loading -> {
                            Box(
                                modifier = contentModifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = ElectricYuzu)
                            }
                        }
                        is DataUiState.Error -> {
                            Box(
                                modifier = contentModifier.fillMaxSize().padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = (dishesState as DataUiState.Error).message,
                                    color = SesameMist
                                )
                            }
                        }
                        is DataUiState.Success -> {
                            val sorted = remember(allDishes, selectedTab, selectedTag, viewerDna, userLatLng) {
                                feedViewModel.sortDishesForTab(allDishes, selectedTab, selectedTag, viewerDna, userLatLng)
                            }
                            val followingReviews = remember(communityReviews, followingIds) {
                                communityReviews.filter { rev ->
                                    rev.userId in followingIds && rev.authorMode != "ANONYMOUS"
                                }
                            }
                            HomeFeedScreen(
                                dishes = sorted,
                                followingReviews = followingReviews,
                                followerIds = followerIds,
                                selectedTab = selectedTab,
                                selectedTag = selectedTag,
                                viewerFlavorDna = viewerDna,
                                isGuestPreview = false,
                                onSelectTab = feedViewModel::selectTab,
                                onToggleTag = feedViewModel::toggleTagFilter,
                                onOpenDish = { dish -> activeDishId = dish.id },
                                onOpenDishById = { dishId -> activeDishId = dishId },
                                onOpenReviewAuthor = { rev ->
                                    selectedPublicProfile = findOrSynthesizeProfile(rev, publicProfiles)
                                },
                                onOpenVenuePin = { dish ->
                                    activeVenueSheet = venues.firstOrNull {
                                        it.placeId == dish.placeId || it.restaurantName == dish.restaurantName
                                    }
                                },
                                onOpenCommunityProfiles = { showCommunityProfiles = true },
                                onRequestSignIn = {},
                                modifier = contentModifier
                            )
                        }
                    }
                }

                AppDestination.RATE -> {
                    RateDishScreen(
                        draft = draft,
                        isGuestPreview = false,
                        onUpdateDishName = reviewViewModel::updateDishName,
                        onUpdateGranularScores = reviewViewModel::updateGranularScores,
                        onUpdateFlavorDna = reviewViewModel::updateFlavorDna,
                        onSetManualVerdict = reviewViewModel::setManualVerdictOverride,
                        onUpdateNotes = reviewViewModel::updateNotes,
                        onUpdateVisibility = reviewViewModel::updateVisibility,
                        onUpdateLocationMode = reviewViewModel::updateLocationMode,
                        onSetAnonymous = reviewViewModel::setAnonymousCritique,
                        onToggleTag = reviewViewModel::toggleTag,
                        onAddPhotoPath = reviewViewModel::addPhotoPath,
                        onRemovePhotoPath = reviewViewModel::removePhotoPath,
                        onClearMotionScan = reviewViewModel::clearMotionScan,
                        onSelectPrimaryPhoto = reviewViewModel::setPrimaryPhoto,
                        onToggleRestaurantProfilePhoto = reviewViewModel::toggleRestaurantProfilePhoto,
                        onFetchVenuePhotos = reviewViewModel::fetchProfilePhotosForCurrentVenue,
                        onAddSpatialPin = reviewViewModel::addSpatialPin,
                        onRemoveSpatialPin = reviewViewModel::removeSpatialPin,
                        onOpen3dScanner = {
                            scannerLaunchMode = com.example.ui.screens.PlateCaptureMode.MOTION_360
                            show3dScanner = true
                        },
                        onOpenMultiPhotoCamera = {
                            scannerLaunchMode = com.example.ui.screens.PlateCaptureMode.MULTI_PHOTO
                            show3dScanner = true
                        },
                        onDetectNearbyPlaces = reviewViewModel::detectNearbyRestaurants,
                        onSearchPlaces = reviewViewModel::searchPlacesByText,
                        onSelectVenue = reviewViewModel::selectVenue,
                        onUpdateManualVenue = reviewViewModel::updateManualVenue,
                        onAnalyzePhotoWithGemini = reviewViewModel::runGeminiDishAnalysis,
                        onSubmit = { reviewViewModel.submitReview(profile) },
                        onRequestSignIn = {},
                        modifier = contentModifier
                    )
                }

                AppDestination.VENUES -> {
                    VenuesDirectoryScreen(
                        venues = venues,
                        onSelectVenue = { activeVenueSheet = it },
                        placesService = placesService,
                        modifier = contentModifier
                    )
                }

                AppDestination.FOOD_MAP -> {
                    FoodMapScreen(
                        venues = venues,
                        nearbyPlaces = nearbyMapPlaces,
                        userLatLng = userLatLng,
                        isLoadingNearby = isLoadingMapPlaces,
                        mapStatusMessage = mapStatusMessage,
                        isGuestPreview = false,
                        onLocateAndLoadNearby = feedViewModel::locateAndLoadNearbyRestaurants,
                        onSearchArea = feedViewModel::loadNearbyRestaurantsForCoords,
                        onSearchQuery = feedViewModel::searchRestaurantsForMap,
                        onInspectVenue = { activeVenueSheet = it },
                        onRateAtPlace = { place ->
                            reviewViewModel.selectVenue(place)
                            currentDestination = AppDestination.RATE
                        },
                        modifier = contentModifier
                    )
                }

                AppDestination.STUDIO -> {
                    ProfileStudioScreen(
                        profile = profile,
                        userReviews = userReviews,
                        mascotState = mascotState,
                        feedbackMessage = studioFeedback,
                        exportedJson = exportedJson,
                        isGuestPreview = false,
                        isAdmin = isCurrentUserAdmin,
                        adminBadges = myPublicProfile?.adminBadges.orEmpty(),
                        onSaveProfile = { name, handle, mode, bio, city, cuisines ->
                            studioViewModel.saveProfile(name, handle, mode, bio, city, cuisines)
                        },
                        onGenerateMascot = { concept ->
                            profile?.let { studioViewModel.generateMascotAvatar(context, concept, it) }
                        },
                        onOpenCalibration = { showManualCalibration = true },
                        onExportData = { studioViewModel.exportData(profile, userReviews) },
                        onDismissExport = studioViewModel::clearExportedJson,
                        onDeleteAccountData = {
                            studioViewModel.deleteAccountData {
                                signOutGoogle(credentialManager, scope, onSignedOut)
                            }
                        },
                        onSignOut = { signOutGoogle(credentialManager, scope, onSignedOut) },
                        onRequestSignIn = {},
                        onBrowseCommunityProfiles = { showCommunityProfiles = true },
                        modifier = contentModifier
                    )
                }
            }
        }

        if (useNavRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(containerColor = SmokedSlate) {
                    AppDestination.entries.forEach { dest ->
                        val selected = currentDestination == dest
                        NavigationRailItem(
                            selected = selected,
                            onClick = { currentDestination = dest },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label
                                )
                            },
                            label = { Text(dest.label) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = ElectricYuzu,
                                selectedTextColor = ElectricYuzu,
                                indicatorColor = ElectricYuzuContainer,
                                unselectedIconColor = SesameMist,
                                unselectedTextColor = SesameMist
                            ),
                            modifier = Modifier.testTag("nav_${dest.route}")
                        )
                    }
                }
                Scaffold(
                    containerColor = CharredUbe,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets.safeDrawing
                ) { padding ->
                    mainContent(Modifier.padding(padding))
                }
            }
        } else {
            Scaffold(
                containerColor = CharredUbe,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(containerColor = SmokedSlate) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, maxLines = 1, softWrap = false) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricYuzu,
                                    selectedTextColor = ElectricYuzu,
                                    indicatorColor = ElectricYuzuContainer,
                                    unselectedIconColor = SesameMist,
                                    unselectedTextColor = SesameMist
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            ) { padding ->
                mainContent(Modifier.padding(padding))
            }
        }
    }

    activeVenueSheet?.let { venue ->
        VenueBottomSheet(
            venue = venue,
            onDismiss = { activeVenueSheet = null },
            onSelectDish = { selected -> activeDishId = selected.id },
            placesService = placesService
        )
    }
}

@Composable
private fun LocalGuestPreviewShell(
    onRequestSignIn: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val placesService = remember(context.applicationContext) { GooglePlacesService(context.applicationContext) }
    val previewDishes = remember { CrackOrWackRepository.localPreviewDishes() }
    val previewReviews = remember { CrackOrWackRepository.localPreviewReviews() }
    val previewProfiles = remember { CrackOrWackRepository.localPreviewProfiles() }
    val previewDna = remember { FlavorDna(umami = 8.5, heat = 7.0, acid = 6.5, sweet = 5.5, crunch = 8.5) }

    var currentDestination by remember { mutableStateOf(AppDestination.FEED) }
    var selectedTab by remember { mutableStateOf(FeedTab.TRENDING) }
    var selectedTag by remember { mutableStateOf<String?>(null) }
    var activeDish by remember { mutableStateOf<ViralDish?>(null) }
    var activeVenue by remember { mutableStateOf<VenueAggregate?>(null) }
    var showCommunityProfiles by remember { mutableStateOf(false) }
    var selectedPublicProfile by remember { mutableStateOf<PublicFoodieProfile?>(null) }
    var showGuestScanner by remember { mutableStateOf(false) }
    var guestScannerMode by remember { mutableStateOf(com.example.ui.screens.PlateCaptureMode.MOTION_360) }
    var localDraft by remember { mutableStateOf(ReviewDraftState()) }
    var guestUserLatLng by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var guestNearbyPlaces by remember { mutableStateOf<List<VenuePlace>>(emptyList()) }
    var guestLoadingMap by remember { mutableStateOf(false) }
    var guestMapStatus by remember { mutableStateOf<String?>(null) }

    if (showGuestScanner) {
        PlateScannerScreen(
            initialMode = guestScannerMode,
            onScanComplete = { frames, isMotion ->
                val existing = localDraft.photoRefs.filterNot { it.startsWith("drawable:") }
                localDraft = if (isMotion && frames.size > 1) {
                    val updatedStill = if (existing.isEmpty()) listOf(frames.first()) else existing
                    localDraft.copy(
                        scanFrameRefs = frames.take(12),
                        photoRefs = updatedStill.distinct().take(8)
                    )
                } else {
                    localDraft.copy(photoRefs = (frames + existing).distinct().take(8))
                }
                showGuestScanner = false
            },
            onClose = { showGuestScanner = false }
        )
        return
    }

    val venues = remember(previewDishes) {
        previewDishes.groupBy { it.placeId }.map { (key, list) ->
            val lead = list.first()
            VenueAggregate(
                venueKey = key,
                placeId = lead.placeId,
                restaurantName = lead.restaurantName,
                address = lead.address,
                neighborhood = lead.neighborhood,
                mapsUrl = lead.mapsUrl,
                cuisineTag = lead.cuisineTag,
                crackRatio = lead.crackRatio,
                averageCompositeScore = lead.averageCompositeScore,
                totalReviews = lead.reviewCount,
                averageFlavorDna = lead.flavorModel(),
                dishes = list,
                latitude = lead.latitude,
                longitude = lead.longitude
            )
        }
    }

    val viewedProfile = selectedPublicProfile
    if (viewedProfile != null) {
        PublicUserProfileScreen(
            profile = viewedProfile,
            authoredReviews = previewReviews.filter { it.userId == viewedProfile.userId },
            viewerUserId = null,
            viewerFlavorDna = previewDna,
            isFollowing = false,
            followsYou = false,
            onToggleFollow = onRequestSignIn,
            onOpenDishById = { id ->
                selectedPublicProfile = null
                showCommunityProfiles = false
                activeDish = previewDishes.firstOrNull { it.id == id }
            },
            onBack = { selectedPublicProfile = null }
        )
        return
    }

    if (showCommunityProfiles) {
        CommunityProfilesScreen(
            profiles = previewProfiles,
            viewerUserId = null,
            viewerFlavorDna = previewDna,
            followingIds = emptySet(),
            followerIds = emptySet(),
            onToggleFollow = { onRequestSignIn() },
            onSelectProfile = { selectedPublicProfile = it },
            onBack = { showCommunityProfiles = false }
        )
        return
    }

    val openDish = activeDish
    if (openDish != null) {
        ViralDishScreen(
            dish = openDish,
            reviews = previewReviews.filter { it.dishId == openDish.id },
            viewerFlavorDna = previewDna,
            reviewerLabel = "Preview Guest",
            consensusState = ConsensusUiState.Idle,
            isGuestPreview = true,
            onBack = { activeDish = null },
            onOpenVenueSheet = { activeVenue = venues.firstOrNull { it.placeId == openDish.placeId } },
            onRateThisDish = {
                localDraft = ReviewDraftState(
                    targetDish = openDish,
                    dishName = openDish.dishName,
                    cuisineTag = openDish.cuisineTag,
                    venue = VenuePlace(
                        placeId = openDish.placeId,
                        name = openDish.restaurantName,
                        address = openDish.address,
                        neighborhood = openDish.neighborhood,
                        cuisineTag = openDish.cuisineTag,
                        mapsUrl = openDish.mapsUrl,
                        latitude = openDish.latitude,
                        longitude = openDish.longitude
                    ),
                    photoRefs = listOf(openDish.coverPhotoRef)
                )
                activeDish = null
                currentDestination = AppDestination.RATE
            },
            onRefreshConsensus = onRequestSignIn,
            onReactToReview = { _, _ -> onRequestSignIn() },
            onOpenAuthorProfile = { rev ->
                selectedPublicProfile = findOrSynthesizeProfile(rev, previewProfiles)
            }
        )
        activeVenue?.let { v ->
            VenueBottomSheet(
                venue = v,
                onDismiss = { activeVenue = null },
                onSelectDish = { activeDish = it },
                placesService = placesService
            )
        }
        return
    }

    Scaffold(
        containerColor = CharredUbe,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            NavigationBar(containerColor = SmokedSlate) {
                AppDestination.entries.forEach { dest ->
                    val selected = currentDestination == dest
                    NavigationBarItem(
                        selected = selected,
                        onClick = { currentDestination = dest },
                        icon = {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = dest.label
                            )
                        },
                        label = { Text(dest.label, maxLines = 1, softWrap = false) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = ElectricYuzu,
                            selectedTextColor = ElectricYuzu,
                            indicatorColor = ElectricYuzuContainer,
                            unselectedIconColor = SesameMist,
                            unselectedTextColor = SesameMist
                        )
                    )
                }
            }
        }
    ) { padding ->
        val mod = Modifier.padding(padding)
        when (currentDestination) {
            AppDestination.FEED -> {
                val filtered = remember(previewDishes, selectedTag, selectedTab) {
                    val base = if (selectedTag != null) {
                        previewDishes.filter { d -> d.primaryTags.any { it.equals(selectedTag, ignoreCase = true) } }
                    } else previewDishes
                    when (selectedTab) {
                        FeedTab.TRENDING -> base.sortedByDescending { it.trendingVelocity }
                        FeedTab.FOLLOWING -> base.sortedByDescending { it.reviewCount }
                        FeedTab.TASTE_TWINS -> base.sortedByDescending { previewDna.tasteTwinMatchPercent(it.flavorModel()) }
                        FeedTab.NEAR_ME -> base.sortedByDescending { it.reviewCount }
                    }
                }
                HomeFeedScreen(
                    dishes = filtered,
                    followingReviews = previewReviews,
                    followerIds = setOf("preview_chef_1"),
                    selectedTab = selectedTab,
                    selectedTag = selectedTag,
                    viewerFlavorDna = previewDna,
                    isGuestPreview = true,
                    onSelectTab = { selectedTab = it },
                    onToggleTag = { tag -> selectedTag = if (selectedTag == tag) null else tag },
                    onOpenDish = { activeDish = it },
                    onOpenDishById = { id -> activeDish = previewDishes.firstOrNull { it.id == id } },
                    onOpenReviewAuthor = { rev -> selectedPublicProfile = findOrSynthesizeProfile(rev, previewProfiles) },
                    onOpenVenuePin = { d -> activeVenue = venues.firstOrNull { it.placeId == d.placeId } },
                    onOpenCommunityProfiles = { showCommunityProfiles = true },
                    onRequestSignIn = onRequestSignIn,
                    modifier = mod
                )
            }
            AppDestination.RATE -> {
                RateDishScreen(
                    draft = localDraft,
                    isGuestPreview = true,
                    onUpdateDishName = { localDraft = localDraft.copy(dishName = it) },
                    onUpdateGranularScores = { localDraft = localDraft.copy(granularScores = it) },
                    onUpdateFlavorDna = { localDraft = localDraft.copy(flavorDna = it) },
                    onSetManualVerdict = { localDraft = localDraft.copy(manualVerdictOverride = it) },
                    onUpdateNotes = { localDraft = localDraft.copy(notes = it) },
                    onUpdateVisibility = { localDraft = localDraft.copy(visibility = it) },
                    onUpdateLocationMode = { localDraft = localDraft.copy(locationMode = it) },
                    onSetAnonymous = { localDraft = localDraft.copy(anonymousCritique = it) },
                    onToggleTag = { tag ->
                        val next = localDraft.selectedTags.toMutableSet()
                        if (!next.add(tag)) next.remove(tag)
                        localDraft = localDraft.copy(selectedTags = next)
                    },
                    onAddPhotoPath = { p ->
                        val existing = localDraft.photoRefs.filterNot { it.startsWith("drawable:") }
                        localDraft = localDraft.copy(photoRefs = (listOf(p) + existing).distinct().take(8))
                    },
                    onRemovePhotoPath = { p ->
                        val next = localDraft.photoRefs.filterNot { it == p }
                        localDraft = localDraft.copy(photoRefs = next.ifEmpty { listOf("drawable:scallops") })
                    },
                    onClearMotionScan = {
                        localDraft = localDraft.copy(scanFrameRefs = emptyList())
                    },
                    onSelectPrimaryPhoto = { p ->
                        val rest = localDraft.photoRefs.filterNot { it == p || it.startsWith("drawable:") }
                        localDraft = localDraft.copy(photoRefs = (listOf(p) + rest).distinct().take(8))
                    },
                    onToggleRestaurantProfilePhoto = { url ->
                        val existing = localDraft.photoRefs.filterNot { it.startsWith("drawable:") }
                        val updated = if (url in existing) existing.filterNot { it == url } else (listOf(url) + existing).distinct().take(8)
                        localDraft = localDraft.copy(photoRefs = updated.ifEmpty { listOf("drawable:scallops") })
                    },
                    onFetchVenuePhotos = {
                        scope.launch {
                            localDraft = localDraft.copy(isLoadingVenuePhotos = true)
                            val fetched = placesService.fetchRestaurantProfilePhotos(
                                placeId = localDraft.venue.placeId,
                                restaurantName = localDraft.venue.name,
                                address = localDraft.venue.address,
                                latitude = localDraft.venue.latitude,
                                longitude = localDraft.venue.longitude,
                                maxPhotos = 2
                            )
                            localDraft = localDraft.copy(
                                restaurantProfilePhotos = fetched,
                                isLoadingVenuePhotos = false
                            )
                        }
                    },
                    onAddSpatialPin = { x, y, l, v ->
                        localDraft = localDraft.copy(
                            spatialPins = localDraft.spatialPins + com.example.data.model.SpatialPin(x, y, l, v)
                        )
                    },
                    onRemoveSpatialPin = { idx ->
                        localDraft = localDraft.copy(
                            spatialPins = localDraft.spatialPins.filterIndexed { i, _ -> i != idx }
                        )
                    },
                    onOpen3dScanner = {
                        guestScannerMode = com.example.ui.screens.PlateCaptureMode.MOTION_360
                        showGuestScanner = true
                    },
                    onOpenMultiPhotoCamera = {
                        guestScannerMode = com.example.ui.screens.PlateCaptureMode.MULTI_PHOTO
                        showGuestScanner = true
                    },
                    onDetectNearbyPlaces = onRequestSignIn,
                    onSearchPlaces = { q ->
                        scope.launch {
                            localDraft = localDraft.copy(isSearchingPlaces = true, placesNotice = null)
                            placesService.searchPlacesText(q, localDraft.venue.latitude, localDraft.venue.longitude)
                                .onSuccess { list ->
                                    localDraft = localDraft.copy(
                                        isSearchingPlaces = false,
                                        nearbyVenues = list,
                                        placesNotice = if (list.isEmpty()) "No matches found for \"$q\"." else null
                                    )
                                }
                                .onFailure { err ->
                                    localDraft = localDraft.copy(
                                        isSearchingPlaces = false,
                                        placesNotice = err.localizedMessage
                                    )
                                }
                        }
                    },
                    onSelectVenue = { selected ->
                        localDraft = localDraft.copy(
                            venue = selected,
                            restaurantProfilePhotos = selected.photoUrls.take(2)
                        )
                        if (selected.photoUrls.size < 2) {
                            scope.launch {
                                localDraft = localDraft.copy(isLoadingVenuePhotos = true)
                                val fetched = placesService.fetchRestaurantProfilePhotos(
                                    placeId = selected.placeId,
                                    restaurantName = selected.name,
                                    address = selected.address,
                                    latitude = selected.latitude,
                                    longitude = selected.longitude,
                                    maxPhotos = 2
                                )
                                localDraft = localDraft.copy(
                                    restaurantProfilePhotos = (selected.photoUrls + fetched).distinct().take(2),
                                    isLoadingVenuePhotos = false
                                )
                            }
                        }
                    },
                    onUpdateManualVenue = { n, a, nb ->
                        localDraft = localDraft.copy(venue = localDraft.venue.copy(name = n, address = a, neighborhood = nb))
                    },
                    onAnalyzePhotoWithGemini = { onRequestSignIn() },
                    onSubmit = onRequestSignIn,
                    onRequestSignIn = onRequestSignIn,
                    modifier = mod
                )
            }
            AppDestination.VENUES -> {
                VenuesDirectoryScreen(
                    venues = venues,
                    onSelectVenue = { activeVenue = it },
                    placesService = placesService,
                    modifier = mod
                )
            }
            AppDestination.FOOD_MAP -> {
                FoodMapScreen(
                    venues = venues,
                    nearbyPlaces = guestNearbyPlaces,
                    userLatLng = guestUserLatLng,
                    isLoadingNearby = guestLoadingMap,
                    mapStatusMessage = guestMapStatus,
                    isGuestPreview = true,
                    onLocateAndLoadNearby = {
                        scope.launch {
                            guestLoadingMap = true
                            guestMapStatus = null
                            val loc = placesService.fetchCurrentLocation()
                            val lat = loc?.latitude ?: guestUserLatLng?.first ?: 34.0522
                            val lng = loc?.longitude ?: guestUserLatLng?.second ?: -118.2437
                            guestUserLatLng = lat to lng
                            placesService.searchNearbyRestaurants(lat, lng).onSuccess { list ->
                                guestNearbyPlaces = list
                                guestMapStatus = if (list.isEmpty()) "No restaurants found nearby." else "Found ${list.size} restaurants around you"
                            }.onFailure { err ->
                                guestMapStatus = err.localizedMessage
                            }
                            guestLoadingMap = false
                        }
                    },
                    onSearchArea = { lat, lng ->
                        scope.launch {
                            guestLoadingMap = true
                            guestMapStatus = null
                            placesService.searchNearbyRestaurants(lat, lng).onSuccess { list ->
                                guestNearbyPlaces = list
                                guestMapStatus = if (list.isEmpty()) "No restaurants found here." else "Found ${list.size} restaurants in this area"
                            }.onFailure { err ->
                                guestMapStatus = err.localizedMessage
                            }
                            guestLoadingMap = false
                        }
                    },
                    onSearchQuery = { q ->
                        scope.launch {
                            guestLoadingMap = true
                            guestMapStatus = null
                            placesService.searchPlacesText(q, guestUserLatLng?.first, guestUserLatLng?.second).onSuccess { list ->
                                guestNearbyPlaces = list
                                guestMapStatus = if (list.isEmpty()) "No restaurants matched \"$q\"." else "Showing ${list.size} results for \"$q\""
                            }.onFailure { err ->
                                guestMapStatus = err.localizedMessage
                            }
                            guestLoadingMap = false
                        }
                    },
                    onInspectVenue = { activeVenue = it },
                    onRateAtPlace = { onRequestSignIn() },
                    modifier = mod
                )
            }
            AppDestination.STUDIO -> {
                ProfileStudioScreen(
                    profile = null,
                    userReviews = emptyList(),
                    mascotState = MascotGenUiState.Idle,
                    feedbackMessage = null,
                    exportedJson = null,
                    isGuestPreview = true,
                    onSaveProfile = { _, _, _, _, _, _ -> },
                    onGenerateMascot = {},
                    onOpenCalibration = onRequestSignIn,
                    onExportData = {},
                    onDismissExport = {},
                    onDeleteAccountData = {},
                    onSignOut = {},
                    onRequestSignIn = onRequestSignIn,
                    onBrowseCommunityProfiles = { showCommunityProfiles = true },
                    modifier = mod
                )
            }
        }
    }

    activeVenue?.let { v ->
        VenueBottomSheet(
            venue = v,
            onDismiss = { activeVenue = null },
            onSelectDish = { activeDish = it },
            placesService = placesService
        )
    }
}

private fun mergeCommunityProfiles(
    firestoreProfiles: List<PublicFoodieProfile>,
    communityReviews: List<DishReview>
): List<PublicFoodieProfile> {
    val byUid = linkedMapOf<String, PublicFoodieProfile>()
    firestoreProfiles.forEach { p ->
        val uid = p.userId.ifBlank { p.id }
        if (uid.isNotBlank()) byUid[uid] = p
    }
    communityReviews
        .filter { it.authorMode != "ANONYMOUS" && it.userId.isNotBlank() }
        .groupBy { it.userId }
        .forEach { (uid, revs) ->
            if (!byUid.containsKey(uid)) {
                val lead = revs.first()
                byUid[uid] = PublicFoodieProfile(
                    id = uid,
                    userId = uid,
                    publicScope = "PUBLIC",
                    displayName = lead.authorDisplayName.ifBlank { "Community Foodie" },
                    avatarHandle = if (lead.authorDisplayName.startsWith("@")) lead.authorDisplayName else "@${lead.authorDisplayName.lowercase().replace(" ", "_")}",
                    activeMode = if (lead.authorMode == "AVATAR") "AVATAR" else "REAL",
                    bio = "Active Crack or Wack community taster.",
                    homeCity = "Community Member",
                    realPhotoUrl = if (lead.authorMode == "REAL") lead.authorAvatarRef else "",
                    mascotAvatarPath = if (lead.authorMode == "AVATAR") lead.authorAvatarRef else "",
                    flavorDna = lead.flavorRadar,
                    reviewCount = revs.size.toLong()
                )
            }
        }
    return byUid.values.toList()
}

private fun findOrSynthesizeProfile(
    review: DishReview,
    profiles: List<PublicFoodieProfile>
): PublicFoodieProfile {
    return profiles.firstOrNull { it.userId == review.userId || it.id == review.userId }
        ?: PublicFoodieProfile(
            id = review.userId,
            userId = review.userId,
            publicScope = "PUBLIC",
            displayName = review.authorDisplayName.ifBlank { "Community Foodie" },
            avatarHandle = if (review.authorDisplayName.startsWith("@")) review.authorDisplayName else "@foodie",
            activeMode = if (review.authorMode == "AVATAR") "AVATAR" else "REAL",
            bio = "Active Crack or Wack reviewer.",
            homeCity = "Community Member",
            realPhotoUrl = if (review.authorMode == "REAL") review.authorAvatarRef else "",
            mascotAvatarPath = if (review.authorMode == "AVATAR") review.authorAvatarRef else "",
            flavorDna = review.flavorRadar,
            reviewCount = 1L
        )
}
