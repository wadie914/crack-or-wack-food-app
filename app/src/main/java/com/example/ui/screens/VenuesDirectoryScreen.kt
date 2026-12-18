package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.VenueAggregate
import com.example.data.model.formatScore
import com.example.data.places.GooglePlacesService
import com.example.ui.components.DishPhotoImage
import com.example.ui.theme.CharredUbe
import com.example.ui.theme.CharredUbeDeep
import com.example.ui.theme.CrackTealGlow
import com.example.ui.theme.ElectricYuzu
import com.example.ui.theme.RicePaper
import com.example.ui.theme.SesameMist
import com.example.ui.theme.SmokedSlate
import com.example.ui.theme.SmokedSlateBorder
import com.example.ui.theme.scoreAccentColor
import com.example.ui.theme.scoreOnAccentColor

@Composable
fun VenuesDirectoryScreen(
    venues: List<VenueAggregate>,
    onSelectVenue: (VenueAggregate) -> Unit,
    placesService: GooglePlacesService? = null,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(CharredUbe),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Venues & Plate Pins",
                    style = MaterialTheme.typography.headlineMedium,
                    color = RicePaper
                )
                Text(
                    text = "Tap any restaurant to inspect its Google profile photos, Crack vs. Wack ratio, and top dishes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SesameMist
                )
            }
        }

        items(venues, key = { it.venueKey }) { venue ->
            VenueDirectoryCard(
                venue = venue,
                placesService = placesService,
                onClick = { onSelectVenue(venue) }
            )
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun VenueDirectoryCard(
    venue: VenueAggregate,
    placesService: GooglePlacesService?,
    onClick: () -> Unit
) {
    val accent = scoreAccentColor(venue.averageCompositeScore)
    var profilePhotos by remember(venue.venueKey) { mutableStateOf(venue.profilePhotoUrls) }

    LaunchedEffect(venue.venueKey, placesService) {
        if (placesService != null && profilePhotos.size < 2) {
            val fetched = placesService.fetchRestaurantProfilePhotos(
                placeId = venue.placeId,
                restaurantName = venue.restaurantName,
                address = venue.address,
                latitude = venue.latitude,
                longitude = venue.longitude,
                maxPhotos = 2
            )
            if (fetched.isNotEmpty()) {
                profilePhotos = (profilePhotos + fetched).distinct().take(2)
            }
        }
    }

    val cardPhotos = remember(profilePhotos, venue.dishes) {
        (profilePhotos + venue.dishes.map { it.coverPhotoRef })
            .filter { it.isNotBlank() }
            .distinct()
            .take(2)
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = SmokedSlate),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("venue_card_${venue.venueKey}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (cardPhotos.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    cardPhotos.forEachIndexed { idx, photoRef ->
                        val isGoogleProfile = photoRef in profilePhotos
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(104.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, SmokedSlateBorder, RoundedCornerShape(14.dp))
                        ) {
                            DishPhotoImage(
                                photoRef = photoRef,
                                contentDescription = "${venue.restaurantName} photo ${idx + 1}",
                                modifier = Modifier.fillMaxSize()
                            )
                            if (isGoogleProfile) {
                                Surface(
                                    color = CharredUbeDeep.copy(alpha = 0.80f),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(6.dp)
                                ) {
                                    Text(
                                        text = "Profile",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CrackTealGlow,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Place,
                        contentDescription = null,
                        tint = ElectricYuzu,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = venue.restaurantName,
                            style = MaterialTheme.typography.titleLarge,
                            color = RicePaper
                        )
                        Text(
                            text = "${venue.neighborhood} · ${venue.cuisineTag} · ${venue.dishes.size} rated dishes",
                            style = MaterialTheme.typography.bodySmall,
                            color = SesameMist
                        )
                    }
                }

                Surface(color = accent, shape = RoundedCornerShape(50)) {
                    Text(
                        text = "${formatScore(venue.averageCompositeScore)}/10",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = scoreOnAccentColor(venue.averageCompositeScore),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            CrackWackTugOfWarMeter(
                crackRatio = venue.crackRatio,
                crackCount = venue.dishes.sumOf { it.crackCount },
                wackCount = venue.dishes.sumOf { it.wackCount }
            )

            val topDish = venue.dishes.firstOrNull()
            if (topDish != null) {
                Text(
                    text = "Top Plate: ${topDish.dishName} (${formatScore(topDish.averageCompositeScore)}/10)",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricYuzu
                )
            }
        }
    }
}
