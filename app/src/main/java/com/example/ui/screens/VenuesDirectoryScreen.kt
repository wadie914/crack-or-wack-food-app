package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.VenueAggregate
import com.example.data.model.formatScore
import com.example.ui.theme.CharredUbe
import com.example.ui.theme.ElectricYuzu
import com.example.ui.theme.RicePaper
import com.example.ui.theme.SesameMist
import com.example.ui.theme.SmokedSlate
import com.example.ui.theme.scoreAccentColor
import com.example.ui.theme.scoreOnAccentColor

@Composable
fun VenuesDirectoryScreen(
    venues: List<VenueAggregate>,
    onSelectVenue: (VenueAggregate) -> Unit,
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
                    text = "Tap any restaurant to inspect its Crack vs. Wack ratio, 5-axis radar, and top/bottom dishes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SesameMist
                )
            }
        }

        items(venues, key = { it.venueKey }) { venue ->
            val accent = scoreAccentColor(venue.averageCompositeScore)
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = SmokedSlate),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { onSelectVenue(venue) }
                    .testTag("venue_card_${venue.venueKey}")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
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

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}
