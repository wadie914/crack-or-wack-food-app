package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DishReview
import com.example.data.model.FlavorDna
import com.example.data.model.VenueAggregate
import com.example.data.model.ViralDish
import com.example.data.model.formatScore
import com.example.data.places.GooglePlacesService
import com.example.ui.components.DishPhotoImage
import com.example.ui.components.FlavorRadarChart
import com.example.ui.components.GranularMicroBars
import com.example.ui.components.InteractivePlateCanvas
import com.example.ui.share.VerdictCardPayload
import com.example.ui.share.VerdictShareCardRenderer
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
import com.example.ui.viewmodel.ConsensusUiState
import kotlinx.coroutines.launch

@Composable
fun ViralDishScreen(
    dish: ViralDish,
    reviews: List<DishReview>,
    viewerFlavorDna: FlavorDna,
    reviewerLabel: String,
    consensusState: ConsensusUiState,
    isGuestPreview: Boolean,
    onBack: () -> Unit,
    onOpenVenueSheet: () -> Unit,
    onRateThisDish: () -> Unit,
    onRefreshConsensus: () -> Unit,
    onReactToReview: (DishReview, Boolean) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isExportingCard by remember { mutableStateOf(false) }

    val allPhotoRefs = remember(dish, reviews) {
        val scanFrames = reviews.flatMap { it.scanFrameUrls }
        val reviewPhotos = reviews.flatMap { it.photoUrls }
        (scanFrames + listOf(dish.coverPhotoRef) + reviewPhotos).distinct().filter { it.isNotBlank() }
    }
    val communityPins = remember(reviews) {
        reviews.flatMap { it.parsedPins() }.take(8)
    }
    val has3dFrames = remember(reviews) { reviews.any { it.scanFrameUrls.size > 1 } }
    val accent = scoreAccentColor(dish.averageCompositeScore)
    val onAccent = scoreOnAccentColor(dish.averageCompositeScore)
    val verdict = dish.verdict()

    fun exportCard(toInstagramStory: Boolean) {
        if (isExportingCard) return
        isExportingCard = true
        scope.launch {
            try {
                val file = VerdictShareCardRenderer.renderToCacheFile(
                    context = context,
                    payload = VerdictCardPayload(
                        dishId = dish.id,
                        dishName = dish.dishName,
                        restaurantName = dish.restaurantName,
                        neighborhood = dish.neighborhood,
                        coverPhotoRef = dish.coverPhotoRef,
                        verdict = verdict,
                        compositeScore = dish.averageCompositeScore,
                        granularScores = dish.granularModel(),
                        tags = dish.primaryTags,
                        reviewerLabel = reviewerLabel
                    )
                )
                if (toInstagramStory) {
                    VerdictShareCardRenderer.shareToInstagramStory(context, file)
                } else {
                    VerdictShareCardRenderer.shareToChooser(context, file, dish.dishName, verdict)
                }
            } finally {
                isExportingCard = false
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CharredUbe)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top App Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("dish_detail_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to feed",
                        tint = RicePaper
                    )
                }
                Text(
                    text = dish.cuisineTag.ifBlank { "Viral Plate" },
                    style = MaterialTheme.typography.titleMedium,
                    color = SesameMist
                )
                IconButton(
                    onClick = { exportCard(toInstagramStory = false) },
                    modifier = Modifier.testTag("dish_detail_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share verdict card",
                        tint = ElectricYuzu
                    )
                }
            }
        }

        // Interactive Photo Carousel / 3D Turntable + Spatial Pins
        item {
            InteractivePlateCanvas(
                photoRefs = allPhotoRefs,
                pins = communityPins,
                is3dTurntable = has3dFrames,
                overlayBottomStart = {
                    Surface(color = accent, shape = RoundedCornerShape(50)) {
                        Text(
                            text = "${verdict.name} ${formatScore(dish.averageCompositeScore)}/10",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = onAccent,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            )
        }

        // Title + Tappable Google Places Pin + Maps Deep Link
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = dish.dishName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = RicePaper
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = SmokedSlate,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onOpenVenueSheet)
                            .border(1.dp, ElectricYuzu.copy(alpha = 0.4f), RoundedCornerShape(50))
                            .testTag("detail_venue_pin")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Place, contentDescription = "Venue details", tint = ElectricYuzu, modifier = Modifier.size(18.dp))
                            Text(
                                text = "${dish.restaurantName} · ${dish.neighborhood}",
                                style = MaterialTheme.typography.labelLarge,
                                color = RicePaper,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            val url = dish.mapsUrl.ifBlank {
                                GooglePlacesService.buildMapsDeepLink(dish.restaurantName, dish.address, dish.placeId)
                            }
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        },
                        modifier = Modifier
                            .background(SmokedSlate, CircleShape)
                            .testTag("open_google_maps_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Map,
                            contentDescription = "Open in Google Maps",
                            tint = CrackTealGlow
                        )
                    }
                }

                // Viral tags
                if (dish.primaryTags.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(dish.primaryTags) { tag ->
                            Surface(
                                color = ToastedMango.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ToastedMango,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Tug-of-war + 4-axis breakdown card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = SmokedSlate),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CrackWackTugOfWarMeter(
                        crackRatio = dish.crackRatio,
                        crackCount = dish.crackCount,
                        wackCount = dish.wackCount
                    )
                    GranularMicroBars(scores = dish.granularModel())
                }
            }
        }

        // Gemini AI Consensus Banner
        item {
            val activeSummary = if (consensusState is ConsensusUiState.Success && consensusState.dishId == dish.id) {
                consensusState.summary
            } else {
                dish.aiConsensusSummary
            }
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = SmokedSlate),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, CrackTealGlow.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = ElectricYuzu, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Gemini Consensus",
                                style = MaterialTheme.typography.titleMedium,
                                color = ElectricYuzu
                            )
                        }
                        if (!isGuestPreview) {
                            IconButton(
                                onClick = onRefreshConsensus,
                                enabled = consensusState !is ConsensusUiState.Loading,
                                modifier = Modifier.testTag("refresh_consensus_button")
                            ) {
                                if (consensusState is ConsensusUiState.Loading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = ElectricYuzu,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Default.Refresh, contentDescription = "Refresh Gemini consensus", tint = CrackTealGlow)
                                }
                            }
                        }
                    }

                    if (consensusState is ConsensusUiState.Error) {
                        Text(
                            text = consensusState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = HotDragonfruit
                        )
                    } else {
                        Text(
                            text = activeSummary.ifBlank { "Tap refresh to synthesize Gemini community consensus tailored to your Flavor DNA." },
                            style = MaterialTheme.typography.bodyMedium,
                            color = RicePaper
                        )
                    }
                }
            }
        }

        // 5-Axis Flavor DNA Radar vs Viewer DNA
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = SmokedSlate),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "5-Axis Flavor DNA vs Your Palate",
                        style = MaterialTheme.typography.titleMedium,
                        color = RicePaper
                    )
                    FlavorRadarChart(
                        primaryDna = dish.flavorModel(),
                        comparisonDna = viewerFlavorDna
                    )
                }
            }
        }

        // Primary Actions: Drop Your Verdict + Story Export
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onRateThisDish,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricYuzu,
                        contentColor = CharredUbeDeep
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("rate_this_dish_button")
                ) {
                    Icon(Icons.Default.RateReview, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = if (isGuestPreview) "Sign In to Rate This Dish" else "Rate This Dish (Crack or Wack)",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { exportCard(toInstagramStory = false) },
                        enabled = !isExportingCard,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_verdict_card_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = RicePaper, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Share Card", color = RicePaper)
                    }
                    OutlinedButton(
                        onClick = { exportCard(toInstagramStory = true) },
                        enabled = !isExportingCard,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_instagram_story_button")
                    ) {
                        Text("IG Story Sticker", color = ToastedMango)
                    }
                }
            }
        }

        // Structured Community Review Cards
        item {
            Text(
                text = "Community Verdicts (${reviews.size})",
                style = MaterialTheme.typography.titleLarge,
                color = RicePaper
            )
        }

        if (reviews.isEmpty()) {
            item {
                Surface(
                    color = SmokedSlate,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No individual tasting notes yet — be the first to drop spatial pins and a granular verdict!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SesameMist,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(reviews, key = { it.id }) { rev ->
                StructuredReviewCard(
                    review = rev,
                    viewerFlavorDna = viewerFlavorDna,
                    isGuestPreview = isGuestPreview,
                    onCosign = { onReactToReview(rev, true) },
                    onCallWack = { onReactToReview(rev, false) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(32.dp)) }
    }
}

@Composable
fun StructuredReviewCard(
    review: DishReview,
    viewerFlavorDna: FlavorDna,
    isGuestPreview: Boolean,
    onCosign: () -> Unit,
    onCallWack: () -> Unit
) {
    val accent = scoreAccentColor(review.compositeScore)
    val onAccent = scoreOnAccentColor(review.compositeScore)
    val matchPct = viewerFlavorDna.tasteTwinMatchPercent(review.flavorModel())
    val pins = review.parsedPins()

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = SmokedSlate),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("review_card_${review.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = review.authorDisplayName.ifBlank { "Night-Market Taster" },
                        style = MaterialTheme.typography.titleMedium,
                        color = RicePaper
                    )
                    Text(
                        text = "${review.parsedAuthorMode().name} · $matchPct% Taste Twin · ${review.parsedVisibility().label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SesameMist
                    )
                }
                Surface(color = accent, shape = RoundedCornerShape(50)) {
                    Text(
                        text = "${review.verdict} ${formatScore(review.compositeScore)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = onAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (review.notes.isNotBlank()) {
                Text(
                    text = review.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = RicePaper
                )
            }

            GranularMicroBars(scores = review.granularModel())

            if (pins.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(pins) { pin ->
                        val isCrack = pin.verdict != "WACK"
                        Surface(
                            color = if (isCrack) ElectricYuzu.copy(alpha = 0.16f) else HotDragonfruit.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "PIN: ${pin.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isCrack) ElectricYuzu else HotDragonfruit,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCosign,
                    enabled = !isGuestPreview,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("cosign_button_${review.id}")
                ) {
                    Icon(Icons.Default.ThumbUp, contentDescription = null, tint = ElectricYuzu, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Co-Sign (${review.cosignCount})", color = ElectricYuzu, style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onCallWack,
                    enabled = !isGuestPreview,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("call_wack_button_${review.id}")
                ) {
                    Icon(Icons.Default.ThumbDown, contentDescription = null, tint = HotDragonfruit, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Call Wack (${review.callWackCount})", color = HotDragonfruit, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VenueBottomSheet(
    venue: VenueAggregate,
    onDismiss: () -> Unit,
    onSelectDish: (ViralDish) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = scoreAccentColor(venue.averageCompositeScore)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SmokedSlate
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = venue.restaurantName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = RicePaper
                    )
                    Text(
                        text = venue.address.ifBlank { venue.neighborhood },
                        style = MaterialTheme.typography.bodySmall,
                        color = SesameMist
                    )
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

            FlavorRadarChart(primaryDna = venue.averageFlavorDna)

            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(venue.mapsUrl)))
                    }
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.Map, contentDescription = null, tint = CrackTealGlow)
                Spacer(modifier = Modifier.size(8.dp))
                Text("Open Venue in Google Maps", color = RicePaper)
            }

            Text(
                text = "Ranked Dishes at ${venue.restaurantName}",
                style = MaterialTheme.typography.titleMedium,
                color = RicePaper
            )

            venue.dishes.take(5).forEachIndexed { idx, dish ->
                Surface(
                    color = CharredUbeDeep,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            onDismiss()
                            onSelectDish(dish)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DishPhotoImage(
                            photoRef = dish.coverPhotoRef,
                            contentDescription = dish.dishName,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "#${idx + 1} ${dish.dishName}",
                                style = MaterialTheme.typography.titleSmall,
                                color = RicePaper,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${(dish.crackRatio * 100).toInt()}% Crack · ${dish.reviewCount} ratings",
                                style = MaterialTheme.typography.bodySmall,
                                color = SesameMist
                            )
                        }
                        Text(
                            text = formatScore(dish.averageCompositeScore),
                            style = MaterialTheme.typography.titleMedium,
                            color = scoreAccentColor(dish.averageCompositeScore)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
