package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.BuildConfig
import com.example.data.model.VenueAggregate
import com.example.data.model.VenuePlace
import com.example.data.model.formatScore
import com.example.data.places.GooglePlacesService
import com.example.ui.components.DishPhotoImage
import com.example.ui.theme.CharredUbe
import com.example.ui.theme.CharredUbeDeep
import com.example.ui.theme.CrackTealGlow
import com.example.ui.theme.ElectricYuzu
import com.example.ui.theme.HotDragonfruit
import com.example.ui.theme.RicePaper
import com.example.ui.theme.SesameMist
import com.example.ui.theme.SmokedSlate
import com.example.ui.theme.SmokedSlateBorder
import com.example.ui.theme.ToastedMango
import com.example.ui.theme.scoreAccentColor
import com.example.ui.theme.scoreOnAccentColor
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sinh
import kotlin.math.tan

private enum class FoodMapFilter(val label: String) {
    ALL("All Around Me"),
    CRACK_ONLY("Crack 7.5+"),
    LIVE_NEARBY("Nearby Spots")
}

private sealed interface MapSpotItem {
    val key: String
    val name: String
    val subtitle: String
    val latitude: Double
    val longitude: Double
    val mapsUrl: String

    data class CommunityVenue(val venue: VenueAggregate) : MapSpotItem {
        override val key: String = "venue_${venue.venueKey}"
        override val name: String = venue.restaurantName
        override val subtitle: String = "${venue.neighborhood.ifBlank { venue.address }} · ${venue.cuisineTag}"
        override val latitude: Double = venue.latitude
        override val longitude: Double = venue.longitude
        override val mapsUrl: String = venue.mapsUrl
    }

    data class LivePlace(val place: VenuePlace) : MapSpotItem {
        override val key: String = "place_${place.placeId.ifBlank { place.name }}"
        override val name: String = place.name
        override val subtitle: String = buildString {
            append(place.cuisineTag)
            if (place.neighborhood.isNotBlank()) append(" · ${place.neighborhood}")
            place.distanceMeters?.let { m ->
                val dist = if (m >= 1000) String.format("%.1f km", m / 1000.0) else "${m}m"
                append(" · $dist")
            }
        }
        override val latitude: Double = place.latitude
        override val longitude: Double = place.longitude
        override val mapsUrl: String = place.mapsUrl
    }
}

@Composable
fun FoodMapScreen(
    venues: List<VenueAggregate>,
    nearbyPlaces: List<VenuePlace>,
    userLatLng: Pair<Double, Double>?,
    isLoadingNearby: Boolean,
    mapStatusMessage: String?,
    isGuestPreview: Boolean,
    onLocateAndLoadNearby: () -> Unit,
    onSearchArea: (Double, Double) -> Unit,
    onSearchQuery: (String) -> Unit,
    onInspectVenue: (VenueAggregate) -> Unit,
    onRateAtPlace: (VenuePlace) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        if (granted) {
            onLocateAndLoadNearby()
        }
    }

    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(FoodMapFilter.ALL) }
    var selectedSpotKey by remember { mutableStateOf<String?>(null) }

    val initialLat = remember(userLatLng, venues) {
        userLatLng?.first ?: venues.firstOrNull()?.latitude ?: 34.0522
    }
    val initialLng = remember(userLatLng, venues) {
        userLatLng?.second ?: venues.firstOrNull()?.longitude ?: -118.2437
    }

    // Shared map center state for interactive tile map fallback
    var tileCenterLat by remember { mutableDoubleStateOf(initialLat) }
    var tileCenterLng by remember { mutableDoubleStateOf(initialLng) }
    var tileZoom by remember { mutableIntStateOf(15) }

    val hasMapsKey = remember {
        BuildConfig.MAPS_API_KEY.isNotBlank() && BuildConfig.MAPS_API_KEY != "MY_MAPS_API_KEY"
    }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(LatLng(initialLat, initialLng), 14.0f)
    }

    // Auto-fetch nearby restaurants once permission is already granted
    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission && nearbyPlaces.isEmpty()) {
            onLocateAndLoadNearby()
        }
    }

    // Smoothly pan map when user GPS resolves
    LaunchedEffect(userLatLng) {
        userLatLng?.let { (lat, lng) ->
            tileCenterLat = lat
            tileCenterLng = lng
            tileZoom = 15
            if (hasMapsKey) {
                cameraPositionState.animate(
                    update = CameraUpdateFactory.newLatLngZoom(LatLng(lat, lng), 14.5f),
                    durationMs = 600
                )
            }
        }
    }

    // Merge community venues & live nearby restaurants (deduplicated by placeId/name)
    val allSpots = remember(venues, nearbyPlaces, activeFilter) {
        val communityIds = venues.map { it.placeId }.filter { it.isNotBlank() }.toSet()
        val communityNames = venues.map { it.restaurantName.lowercase() }.toSet()

        val communityItems = venues.map { MapSpotItem.CommunityVenue(it) }
        val liveItems = nearbyPlaces
            .filter { p ->
                (p.placeId.isBlank() || p.placeId !in communityIds) &&
                    p.name.lowercase() !in communityNames
            }
            .map { MapSpotItem.LivePlace(it) }

        when (activeFilter) {
            FoodMapFilter.ALL -> liveItems + communityItems
            FoodMapFilter.CRACK_ONLY -> communityItems.filter { it.venue.averageCompositeScore >= 7.5 }
            FoodMapFilter.LIVE_NEARBY -> liveItems.ifEmpty { communityItems }
        }
    }

    val selectedSpot = remember(selectedSpotKey, allSpots) {
        allSpots.firstOrNull { it.key == selectedSpotKey } ?: allSpots.firstOrNull()
    }

    val mapStyleOptions = remember {
        runCatching { MapStyleOptions(NIGHT_MARKET_MAP_STYLE_JSON) }.getOrNull()
    }

    fun focusOnSpot(spot: MapSpotItem) {
        selectedSpotKey = spot.key
        tileCenterLat = spot.latitude
        tileCenterLng = spot.longitude
        if (tileZoom < 15) tileZoom = 15
        if (hasMapsKey) {
            scope.launch {
                cameraPositionState.animate(
                    update = CameraUpdateFactory.newLatLngZoom(LatLng(spot.latitude, spot.longitude), 15.2f),
                    durationMs = 450
                )
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CharredUbe)
    ) {
        if (hasMapsKey) {
            // Native Google Maps SDK when MAPS_API_KEY is configured in Secrets
            GoogleMap(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("food_map_google_map"),
                cameraPositionState = cameraPositionState,
                properties = MapProperties(
                    isMyLocationEnabled = hasLocationPermission,
                    mapStyleOptions = mapStyleOptions
                ),
                uiSettings = MapUiSettings(
                    zoomControlsEnabled = false,
                    myLocationButtonEnabled = false,
                    mapToolbarEnabled = false,
                    compassEnabled = true
                )
            ) {
                allSpots.forEach { spot ->
                    val hue = when (spot) {
                        is MapSpotItem.CommunityVenue -> when {
                            spot.venue.averageCompositeScore >= 7.5 -> BitmapDescriptorFactory.HUE_GREEN
                            spot.venue.averageCompositeScore >= 5.0 -> BitmapDescriptorFactory.HUE_ORANGE
                            else -> BitmapDescriptorFactory.HUE_ROSE
                        }
                        is MapSpotItem.LivePlace -> BitmapDescriptorFactory.HUE_AZURE
                    }
                    val snippet = when (spot) {
                        is MapSpotItem.CommunityVenue ->
                            "${formatScore(spot.venue.averageCompositeScore)}/10 · ${(spot.venue.crackRatio * 100).toInt()}% Crack"
                        is MapSpotItem.LivePlace ->
                            "${spot.place.cuisineTag} · Tap to rate first dish"
                    }

                    Marker(
                        state = MarkerState(position = LatLng(spot.latitude, spot.longitude)),
                        title = spot.name,
                        snippet = snippet,
                        icon = BitmapDescriptorFactory.defaultMarker(hue),
                        onClick = {
                            selectedSpotKey = spot.key
                            false
                        }
                    )
                }
            }
        } else {
            // Instant zero-key interactive Night-Market Dark Street Map (CARTO Dark Matter + OpenStreetMap)
            InteractiveStreetTileMap(
                centerLat = tileCenterLat,
                centerLng = tileCenterLng,
                zoom = tileZoom,
                userLatLng = userLatLng,
                spots = allSpots,
                selectedSpotKey = selectedSpot?.key,
                onPan = { newLat, newLng ->
                    tileCenterLat = newLat
                    tileCenterLng = newLng
                },
                onSelectSpot = { spot -> focusOnSpot(spot) },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("food_map_interactive_tile_map")
            )
        }

        // Top Floating Search Bar + Filter Chips
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = SmokedSlate.copy(alpha = 0.94f),
                shape = RoundedCornerShape(22.dp),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SmokedSlateBorder, RoundedCornerShape(22.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = "Search restaurants around me...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SesameMist,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null, tint = ElectricYuzu)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search", tint = SesameMist)
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = { onSearchQuery(searchQuery) }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = RicePaper,
                            unfocusedTextColor = RicePaper,
                            cursorColor = ElectricYuzu
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("food_map_search_input")
                    )

                    IconButton(
                        onClick = {
                            if (searchQuery.isNotBlank()) {
                                onSearchQuery(searchQuery)
                            } else {
                                val targetLat = if (hasMapsKey) cameraPositionState.position.target.latitude else tileCenterLat
                                val targetLng = if (hasMapsKey) cameraPositionState.position.target.longitude else tileCenterLng
                                onSearchArea(targetLat, targetLng)
                            }
                        },
                        modifier = Modifier.testTag("food_map_search_area_button")
                    ) {
                        if (isLoadingNearby) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = ElectricYuzu,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Search this map area",
                                tint = CrackTealGlow
                            )
                        }
                    }
                }
            }

            // Filter Pills + Location Permission CTA + Open in Google Maps shortcut
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (!hasLocationPermission) {
                    item {
                        FilterChip(
                            selected = true,
                            onClick = {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            label = { Text("Enable GPS Around Me") },
                            leadingIcon = {
                                Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricYuzu,
                                selectedLabelColor = CharredUbeDeep,
                                selectedLeadingIconColor = CharredUbeDeep
                            ),
                            modifier = Modifier.testTag("food_map_enable_gps_chip")
                        )
                    }
                }

                items(FoodMapFilter.entries) { filter ->
                    val selected = activeFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { activeFilter = filter },
                        label = { Text(filter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = SmokedSlate.copy(alpha = 0.92f),
                            labelColor = RicePaper,
                            selectedContainerColor = ToastedMango,
                            selectedLabelColor = CharredUbeDeep
                        ),
                        modifier = Modifier.testTag("food_map_filter_${filter.name.lowercase()}")
                    )
                }

                item {
                    FilterChip(
                        selected = false,
                        onClick = {
                            val lat = if (hasMapsKey) cameraPositionState.position.target.latitude else tileCenterLat
                            val lng = if (hasMapsKey) cameraPositionState.position.target.longitude else tileCenterLng
                            val url = GooglePlacesService.buildNearbyRestaurantsMapsLink(lat, lng)
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        },
                        label = { Text("Google Maps") },
                        leadingIcon = {
                            Icon(Icons.Default.Map, contentDescription = null, tint = CrackTealGlow, modifier = Modifier.size(16.dp))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = SmokedSlate.copy(alpha = 0.92f),
                            labelColor = RicePaper
                        ),
                        modifier = Modifier.testTag("food_map_open_gmaps_chip")
                    )
                }
            }

            if (!mapStatusMessage.isNullOrBlank()) {
                Surface(
                    color = CharredUbeDeep.copy(alpha = 0.86f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.border(1.dp, CrackTealGlow.copy(alpha = 0.35f), RoundedCornerShape(50))
                ) {
                    Text(
                        text = mapStatusMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = CrackTealGlow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Bottom Controls: Spot Counter, Zoom Controls (tile mode), My Location FAB & Restaurant Carousel
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!hasMapsKey) {
                        Surface(
                            color = CharredUbeDeep.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "© OpenStreetMap contributors",
                                style = MaterialTheme.typography.labelSmall,
                                color = SesameMist,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Surface(
                        color = SmokedSlate.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.border(1.dp, SmokedSlateBorder, RoundedCornerShape(50))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Restaurant, contentDescription = null, tint = ElectricYuzu, modifier = Modifier.size(16.dp))
                            Text(
                                text = "${allSpots.size} Spots on Map",
                                style = MaterialTheme.typography.labelMedium,
                                color = RicePaper
                            )
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!hasMapsKey) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SmallFloatingActionButton(
                                onClick = { tileZoom = (tileZoom - 1).coerceAtLeast(11) },
                                containerColor = SmokedSlate.copy(alpha = 0.94f),
                                contentColor = RicePaper,
                                shape = CircleShape,
                                modifier = Modifier.testTag("food_map_zoom_out_button")
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "Zoom out")
                            }
                            SmallFloatingActionButton(
                                onClick = { tileZoom = (tileZoom + 1).coerceAtMost(18) },
                                containerColor = SmokedSlate.copy(alpha = 0.94f),
                                contentColor = RicePaper,
                                shape = CircleShape,
                                modifier = Modifier.testTag("food_map_zoom_in_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Zoom in")
                            }
                        }
                    }

                    FloatingActionButton(
                        onClick = {
                            if (hasLocationPermission) {
                                onLocateAndLoadNearby()
                                userLatLng?.let { (lat, lng) ->
                                    tileCenterLat = lat
                                    tileCenterLng = lng
                                    tileZoom = 15
                                    if (hasMapsKey) {
                                        scope.launch {
                                            cameraPositionState.animate(
                                                CameraUpdateFactory.newLatLngZoom(LatLng(lat, lng), 14.8f),
                                                500
                                            )
                                        }
                                    }
                                }
                            } else {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        },
                        containerColor = ElectricYuzu,
                        contentColor = CharredUbeDeep,
                        shape = CircleShape,
                        modifier = Modifier.testTag("food_map_my_location_fab")
                    ) {
                        Icon(Icons.Default.MyLocation, contentDescription = "Center on my location")
                    }
                }
            }

            if (allSpots.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(allSpots, key = { it.key }) { spot ->
                        val isSelected = selectedSpot?.key == spot.key
                        FoodMapSpotCard(
                            spot = spot,
                            isSelected = isSelected,
                            isGuestPreview = isGuestPreview,
                            onSelect = { focusOnSpot(spot) },
                            onInspectVenue = { venue -> onInspectVenue(venue) },
                            onRateAtPlace = { place -> onRateAtPlace(place) },
                            onDirections = { url ->
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full-bleed dark interactive Web Mercator street map using CARTO Dark Matter tiles.
 * Renders real streets, neighborhoods, live user GPS dot, and tappable restaurant pins with zero API key needed.
 */
@Composable
private fun InteractiveStreetTileMap(
    centerLat: Double,
    centerLng: Double,
    zoom: Int,
    userLatLng: Pair<Double, Double>?,
    spots: List<MapSpotItem>,
    selectedSpotKey: String?,
    onPan: (Double, Double) -> Unit,
    onSelectSpot: (MapSpotItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val tileSizeDp = 256.dp
    val tileSizePx = with(density) { tileSizeDp.toPx() }

    BoxWithConstraints(
        modifier = modifier
            .background(Color(0xFF0E0D15))
            .clipToBounds()
            .pointerInput(centerLat, centerLng, zoom, tileSizePx) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val (cx, cy) = latLngToWorldTile(centerLat, centerLng, zoom)
                    val newWorldX = cx - (dragAmount.x / tileSizePx)
                    val newWorldY = cy - (dragAmount.y / tileSizePx)
                    val (nLat, nLng) = worldTileToLatLng(newWorldX, newWorldY, zoom)
                    onPan(nLat.coerceIn(-82.0, 82.0), nLng)
                }
            }
    ) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        val halfW = widthPx / 2f
        val halfH = heightPx / 2f

        val (centerTileX, centerTileY) = latLngToWorldTile(centerLat, centerLng, zoom)
        val baseTileX = floor(centerTileX).toInt()
        val baseTileY = floor(centerTileY).toInt()
        val maxTileIdx = (1 shl zoom) - 1

        val tilesRadiusX = (halfW / tileSizePx).toInt() + 2
        val tilesRadiusY = (halfH / tileSizePx).toInt() + 2

        // Layer 1: Official OpenStreetMap Street Tiles (with Esri World_Street_Map automatic fallback)
        val darkTileFilter = remember { ColorFilter.colorMatrix(NIGHT_MARKET_TILE_COLOR_MATRIX) }
        for (dx in -tilesRadiusX..tilesRadiusX) {
            for (dy in -tilesRadiusY..tilesRadiusY) {
                val tx = floorMod(baseTileX + dx, maxTileIdx + 1)
                val ty = baseTileY + dy
                if (ty !in 0..maxTileIdx) continue

                val offsetX = ((baseTileX + dx - centerTileX) * tileSizePx + halfW).roundToInt()
                val offsetY = ((ty - centerTileY) * tileSizePx + halfH).roundToInt()

                key("$zoom/$tx/$ty") {
                    var useFallbackServer by remember { mutableStateOf(false) }
                    val tileUrl = if (useFallbackServer) {
                        "https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/$zoom/$ty/$tx"
                    } else {
                        "https://tile.openstreetmap.org/$zoom/$tx/$ty.png"
                    }
                    val request = remember(tileUrl) {
                        ImageRequest.Builder(context)
                            .data(tileUrl)
                            .addHeader("User-Agent", "CrackOrWackAndroid/5.0 (com.aistudio.crackorwack.xkpqmv)")
                            .crossfade(false)
                            .build()
                    }

                    AsyncImage(
                        model = request,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        colorFilter = darkTileFilter,
                        onError = {
                            if (!useFallbackServer) {
                                useFallbackServer = true
                            }
                        },
                        modifier = Modifier
                            .offset { IntOffset(offsetX, offsetY) }
                            .size(tileSizeDp)
                    )
                }
            }
        }

        // Layer 2: Live User GPS Location Pulse Dot
        userLatLng?.let { (uLat, uLng) ->
            val (ux, uy) = latLngToWorldTile(uLat, uLng, zoom)
            val screenX = ((ux - centerTileX) * tileSizePx + halfW).toFloat()
            val screenY = ((uy - centerTileY) * tileSizePx + halfH).toFloat()
            if (screenX in -40f..(widthPx + 40f) && screenY in -40f..(heightPx + 40f)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = CrackTealGlow.copy(alpha = 0.24f),
                        radius = 32f,
                        center = Offset(screenX, screenY)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 13f,
                        center = Offset(screenX, screenY)
                    )
                    drawCircle(
                        color = CrackTealGlow,
                        radius = 9f,
                        center = Offset(screenX, screenY)
                    )
                }
            }
        }

        // Layer 3: Tappable Color-Coded Restaurant Markers
        spots.forEach { spot ->
            val (sx, sy) = latLngToWorldTile(spot.latitude, spot.longitude, zoom)
            val screenX = ((sx - centerTileX) * tileSizePx + halfW).roundToInt()
            val screenY = ((sy - centerTileY) * tileSizePx + halfH).roundToInt()

            if (screenX in -60..(widthPx.toInt() + 60) && screenY in -60..(heightPx.toInt() + 60)) {
                val isSelected = spot.key == selectedSpotKey
                val pinColor = when (spot) {
                    is MapSpotItem.CommunityVenue -> scoreAccentColor(spot.venue.averageCompositeScore)
                    is MapSpotItem.LivePlace -> CrackTealGlow
                }
                val pinLabel = when (spot) {
                    is MapSpotItem.CommunityVenue -> formatScore(spot.venue.averageCompositeScore)
                    is MapSpotItem.LivePlace -> spot.name.take(12)
                }

                Box(
                    modifier = Modifier
                        .offset { IntOffset(screenX - 44, screenY - 38) }
                        .clip(RoundedCornerShape(50))
                        .background(if (isSelected) pinColor else CharredUbeDeep.copy(alpha = 0.94f))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.5.dp,
                            color = if (isSelected) RicePaper else pinColor,
                            shape = RoundedCornerShape(50)
                        )
                        .clickable { onSelectSpot(spot) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (spot is MapSpotItem.CommunityVenue) Icons.Default.Place else Icons.Default.Restaurant,
                            contentDescription = spot.name,
                            tint = if (isSelected) CharredUbeDeep else pinColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = pinLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (isSelected) CharredUbeDeep else RicePaper,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

private fun latLngToWorldTile(lat: Double, lng: Double, zoom: Int): Pair<Double, Double> {
    val n = 2.0.pow(zoom.toDouble())
    val clampedLat = lat.coerceIn(-85.0511, 85.0511)
    val latRad = Math.toRadians(clampedLat)
    val x = ((lng + 180.0) / 360.0) * n
    val y = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
    return x to y
}

private fun worldTileToLatLng(worldX: Double, worldY: Double, zoom: Int): Pair<Double, Double> {
    val n = 2.0.pow(zoom.toDouble())
    val lng = (worldX / n) * 360.0 - 180.0
    val latRad = atan(sinh(PI * (1.0 - 2.0 * worldY / n)))
    val lat = Math.toDegrees(latRad)
    return lat to (((lng + 180.0) % 360.0 + 360.0) % 360.0 - 180.0)
}

private fun floorMod(value: Int, mod: Int): Int {
    val r = value % mod
    return if (r < 0) r + mod else r
}

@Composable
private fun FoodMapSpotCard(
    spot: MapSpotItem,
    isSelected: Boolean,
    isGuestPreview: Boolean,
    onSelect: () -> Unit,
    onInspectVenue: (VenueAggregate) -> Unit,
    onRateAtPlace: (VenuePlace) -> Unit,
    onDirections: (String) -> Unit
) {
    val borderColor = if (isSelected) ElectricYuzu else SmokedSlateBorder

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = SmokedSlate.copy(alpha = 0.96f)),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 8.dp else 3.dp),
        modifier = Modifier
            .width(304.dp)
            .border(if (isSelected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onSelect)
            .testTag("food_map_card_${spot.key}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val spotThumb = when (spot) {
                is MapSpotItem.CommunityVenue -> spot.venue.previewPhotos(1).firstOrNull()
                is MapSpotItem.LivePlace -> spot.place.photoUrls.firstOrNull()
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                if (!spotThumb.isNullOrBlank()) {
                    DishPhotoImage(
                        photoRef = spotThumb,
                        contentDescription = spot.name,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, SmokedSlateBorder, RoundedCornerShape(12.dp))
                    )
                    Spacer(modifier = Modifier.size(10.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = spot.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = RicePaper,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = spot.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = SesameMist,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.size(8.dp))

                when (spot) {
                    is MapSpotItem.CommunityVenue -> {
                        val accent = scoreAccentColor(spot.venue.averageCompositeScore)
                        Surface(color = accent, shape = RoundedCornerShape(50)) {
                            Text(
                                text = "${formatScore(spot.venue.averageCompositeScore)}/10",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = scoreOnAccentColor(spot.venue.averageCompositeScore),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    is MapSpotItem.LivePlace -> {
                        Surface(color = CrackTealGlow.copy(alpha = 0.18f), shape = RoundedCornerShape(50)) {
                            Text(
                                text = "NEARBY",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = CrackTealGlow,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            when (spot) {
                is MapSpotItem.CommunityVenue -> {
                    val topDish = spot.venue.dishes.firstOrNull()
                    Text(
                        text = if (topDish != null) {
                            "${(spot.venue.crackRatio * 100).toInt()}% Crack · Top dish: ${topDish.dishName}"
                        } else {
                            "${spot.venue.totalReviews} community ratings"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricYuzu,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                is MapSpotItem.LivePlace -> {
                    Text(
                        text = spot.place.address.ifBlank { "Nearby restaurant" },
                        style = MaterialTheme.typography.bodySmall,
                        color = SesameMist,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (spot) {
                    is MapSpotItem.CommunityVenue -> {
                        Button(
                            onClick = { onInspectVenue(spot.venue) },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricYuzu,
                                contentColor = CharredUbeDeep
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.Place, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Venue Plates", maxLines = 1)
                        }
                    }
                    is MapSpotItem.LivePlace -> {
                        Button(
                            onClick = { onRateAtPlace(spot.place) },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CrackTealGlow,
                                contentColor = CharredUbeDeep
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.RateReview, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(if (isGuestPreview) "Sign In" else "Rate Here", maxLines = 1)
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        val url = spot.mapsUrl.ifBlank {
                            GooglePlacesService.buildMapsDeepLink(spot.name, "")
                        }
                        onDirections(url)
                    },
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Default.Directions, contentDescription = "Open directions", tint = RicePaper, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Go", color = RicePaper)
                }
            }
        }
    }
}

private val NIGHT_MARKET_TILE_COLOR_MATRIX = ColorMatrix(
    floatArrayOf(
        -0.88f, 0.00f, 0.00f, 0f, 232f,
        0.00f, -0.88f, 0.00f, 0f, 228f,
        0.00f, 0.00f, -0.82f, 0f, 240f,
        0.00f, 0.00f, 0.00f, 1f, 0f
    )
)

private const val NIGHT_MARKET_MAP_STYLE_JSON = """
[
  {"elementType": "geometry", "stylers": [{"color": "#161322"}]},
  {"elementType": "labels.text.stroke", "stylers": [{"color": "#14111D"}]},
  {"elementType": "labels.text.fill", "stylers": [{"color": "#9B96B2"}]},
  {"featureType": "poi.business", "elementType": "labels.text.fill", "stylers": [{"color": "#B8FF3B"}]},
  {"featureType": "road", "elementType": "geometry", "stylers": [{"color": "#27223A"}]},
  {"featureType": "road.highway", "elementType": "geometry", "stylers": [{"color": "#373052"}]},
  {"featureType": "water", "elementType": "geometry", "stylers": [{"color": "#0D1526"}]}
]
"""
