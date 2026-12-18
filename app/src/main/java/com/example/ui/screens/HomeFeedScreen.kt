package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DishMediaResolver
import com.example.data.model.DishReview
import com.example.data.model.FlavorDna
import com.example.data.model.ViralDish
import com.example.data.model.formatScore
import com.example.ui.components.DishPhotoImage
import com.example.ui.components.GranularMicroBars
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
import com.example.ui.viewmodel.FeedTab
import kotlin.math.roundToInt

@Composable
fun HomeFeedScreen(
    dishes: List<ViralDish>,
    followingReviews: List<DishReview> = emptyList(),
    followerIds: Set<String> = emptySet(),
    selectedTab: FeedTab,
    selectedTag: String?,
    viewerFlavorDna: FlavorDna,
    isGuestPreview: Boolean,
    onSelectTab: (FeedTab) -> Unit,
    onToggleTag: (String) -> Unit,
    onOpenDish: (ViralDish) -> Unit,
    onOpenDishById: (String) -> Unit = {},
    onOpenReviewAuthor: (DishReview) -> Unit = {},
    onOpenVenuePin: (ViralDish) -> Unit,
    onOpenCommunityProfiles: () -> Unit,
    onRequestSignIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(CharredUbe),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            FeedBrandHeader(
                onOpenCommunityProfiles = onOpenCommunityProfiles
            )
        }

        if (isGuestPreview) {
            item {
                Surface(
                    color = SmokedSlate,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ElectricYuzu.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Local Preview · Sign in with Google to rate & sync",
                            style = MaterialTheme.typography.bodySmall,
                            color = RicePaper,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onRequestSignIn,
                            modifier = Modifier.testTag("banner_sign_in_button")
                        ) {
                            Icon(Icons.Default.Login, contentDescription = null, tint = ElectricYuzu, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Sign In", color = ElectricYuzu)
                        }
                    }
                }
            }
        }

        // Feed Mode Tabs (Trending | Near Me | Taste Twins)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FeedTab.entries.forEach { tab ->
                    val active = tab == selectedTab
                    Surface(
                        color = if (active) ElectricYuzu else SmokedSlate,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { onSelectTab(tab) }
                            .testTag("feed_tab_${tab.name.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) CharredUbeDeep else SesameMist,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Filterable Viral Tag Chips
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(DishMediaResolver.TRENDING_TAGS) { tag ->
                    val isSelected = selectedTag == tag
                    FilterChip(
                        selected = isSelected,
                        onClick = { onToggleTag(tag) },
                        label = {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = SmokedSlate,
                            labelColor = SesameMist,
                            selectedContainerColor = ToastedMango,
                            selectedLabelColor = CharredUbeDeep
                        ),
                        modifier = Modifier.testTag("tag_chip_${tag.removePrefix("#").lowercase()}")
                    )
                }
            }
        }

        if (selectedTab == FeedTab.FOLLOWING) {
            if (followingReviews.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = SmokedSlate),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Groups,
                                contentDescription = null,
                                tint = CrackTealGlow,
                                modifier = Modifier.size(42.dp)
                            )
                            Text(
                                text = "Follow Friends to See Their Restaurant Verdicts",
                                style = MaterialTheme.typography.titleMedium,
                                color = RicePaper
                            )
                            Text(
                                text = "Whenever friends or foodies you follow rate a restaurant or dish, their Crack or Wack verdict pops up right here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SesameMist
                            )
                            Button(
                                onClick = onOpenCommunityProfiles,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricYuzu,
                                    contentColor = CharredUbeDeep
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("following_find_friends_button")
                            ) {
                                Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("Browse Foodies & Add Friends")
                            }
                        }
                    }
                }
            } else {
                items(followingReviews, key = { it.id }) { rev ->
                    FollowingActivityCard(
                        review = rev,
                        isMutualFriend = rev.userId in followerIds,
                        tasteTwinMatchPct = viewerFlavorDna.tasteTwinMatchPercent(rev.flavorModel()),
                        onOpenAuthor = { onOpenReviewAuthor(rev) },
                        onOpenDish = { onOpenDishById(rev.dishId) }
                    )
                }
            }
        } else if (dishes.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = SmokedSlate),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalFireDepartment,
                            contentDescription = null,
                            tint = ToastedMango,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "No plates match $selectedTag yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = RicePaper
                        )
                        Text(
                            text = "Clear the filter or tap Rate to drop the first Crack or Wack verdict.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SesameMist
                        )
                    }
                }
            }
        } else {
            items(dishes, key = { it.id }) { dish ->
                ViralDishFeedCard(
                    dish = dish,
                    tasteTwinMatchPct = viewerFlavorDna.tasteTwinMatchPercent(dish.flavorModel()),
                    onClick = { onOpenDish(dish) },
                    onVenuePinClick = { onOpenVenuePin(dish) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun FollowingActivityCard(
    review: DishReview,
    isMutualFriend: Boolean,
    tasteTwinMatchPct: Int,
    onOpenAuthor: () -> Unit,
    onOpenDish: () -> Unit
) {
    val accent = scoreAccentColor(review.compositeScore)
    val onAccent = scoreOnAccentColor(review.compositeScore)

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = SmokedSlate),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onOpenDish)
            .border(1.dp, CrackTealGlow.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
            .testTag("following_activity_card_${review.id}")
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
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenAuthor)
                        .padding(vertical = 2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = review.authorDisplayName.ifBlank { "Friend" },
                            style = MaterialTheme.typography.titleSmall,
                            color = ElectricYuzu
                        )
                        if (isMutualFriend) {
                            Surface(color = CrackTealGlow.copy(alpha = 0.2f), shape = RoundedCornerShape(50)) {
                                Text(
                                    text = "FRIEND",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CrackTealGlow,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "Rated at ${review.restaurantName} · $tasteTwinMatchPct% Twin",
                        style = MaterialTheme.typography.bodySmall,
                        color = SesameMist,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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

            Text(
                text = review.dishName,
                style = MaterialTheme.typography.titleLarge,
                color = RicePaper
            )

            if (review.notes.isNotBlank()) {
                Text(
                    text = review.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = RicePaper,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            GranularMicroBars(scores = review.granularModel())
        }
    }
}

@Composable
private fun FeedBrandHeader(
    onOpenCommunityProfiles: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_crack_or_wack_logo),
                contentDescription = "Crack or Wack emblem",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.5.dp, ElectricYuzu.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            )
            Column {
                Text(
                    text = "CRACK OR WACK",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = RicePaper,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Dish-level verdicts · Taste Twins",
                    style = MaterialTheme.typography.bodySmall,
                    color = SesameMist,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Surface(
            color = SmokedSlate,
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .height(48.dp)
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onOpenCommunityProfiles)
                .border(1.dp, CrackTealGlow.copy(alpha = 0.55f), RoundedCornerShape(50))
                .testTag("open_community_profiles_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Groups,
                    contentDescription = "Browse community foodies",
                    tint = ElectricYuzu,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Foodies",
                    style = MaterialTheme.typography.labelMedium,
                    color = RicePaper
                )
            }
        }
    }
}

@Composable
fun ViralDishFeedCard(
    dish: ViralDish,
    tasteTwinMatchPct: Int,
    onClick: () -> Unit,
    onVenuePinClick: () -> Unit
) {
    val accent = scoreAccentColor(dish.averageCompositeScore)
    val onAccent = scoreOnAccentColor(dish.averageCompositeScore)
    val verdict = dish.verdict()

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = SmokedSlate),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag("dish_card_${dish.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Dish Hero Image + Overlaid Verdict Stamp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(206.dp)
            ) {
                DishPhotoImage(
                    photoRef = dish.coverPhotoRef,
                    contentDescription = dish.dishName,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(90.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, CharredUbeDeep.copy(alpha = 0.85f))
                            )
                        )
                )

                // Top-right Taste Twin Match Badge
                Surface(
                    color = CharredUbeDeep.copy(alpha = 0.82f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .border(1.dp, CrackTealGlow.copy(alpha = 0.55f), RoundedCornerShape(50))
                ) {
                    Text(
                        text = "$tasteTwinMatchPct% Twin Match",
                        style = MaterialTheme.typography.labelSmall,
                        color = CrackTealGlow,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                // Bottom-left Verdict + Composite Pill (matching reference visual)
                Surface(
                    color = accent,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                ) {
                    Text(
                        text = "${verdict.name} ${formatScore(dish.averageCompositeScore)}/10",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = onAccent,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = dish.dishName,
                        style = MaterialTheme.typography.titleLarge,
                        color = RicePaper,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Tappable Google Places Location Pin
                    Surface(
                        color = CharredUbeDeep,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onVenuePinClick)
                            .testTag("venue_pin_${dish.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Place,
                                contentDescription = "Open venue sheet",
                                tint = ElectricYuzu,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = buildString {
                                    append(dish.restaurantName)
                                    if (dish.neighborhood.isNotBlank()) append(" · ${dish.neighborhood}")
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = RicePaper,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Live Animated Crack vs Wack Tug-of-War Meter
                CrackWackTugOfWarMeter(
                    crackRatio = dish.crackRatio,
                    crackCount = dish.crackCount,
                    wackCount = dish.wackCount
                )

                // Compact 4-Axis Micro Bars
                GranularMicroBars(scores = dish.granularModel())

                // Gemini Consensus Teaser
                if (dish.aiConsensusSummary.isNotBlank()) {
                    Surface(
                        color = CharredUbeDeep.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Gemini consensus",
                                tint = ElectricYuzu,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = dish.aiConsensusSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = SesameMist,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CrackWackTugOfWarMeter(
    crackRatio: Double,
    crackCount: Long,
    wackCount: Long,
    modifier: Modifier = Modifier
) {
    val animatedCrack by animateFloatAsState(
        targetValue = crackRatio.toFloat().coerceIn(0.06f, 0.94f),
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 240f),
        label = "tug_of_war"
    )
    val crackPct = (crackRatio * 100.0).roundToInt().coerceIn(0, 100)
    val wackPct = (100 - crackPct).coerceIn(0, 100)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Default.ThumbUp, contentDescription = null, tint = ElectricYuzu, modifier = Modifier.size(14.dp))
                Text(
                    text = "$crackPct% CRACK ($crackCount)",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricYuzu
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "($wackCount) $wackPct% WACK",
                    style = MaterialTheme.typography.labelMedium,
                    color = HotDragonfruit
                )
                Icon(Icons.Default.ThumbDown, contentDescription = null, tint = HotDragonfruit, modifier = Modifier.size(14.dp))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape)
                .background(SmokedSlateBorder)
        ) {
            Box(
                modifier = Modifier
                    .weight(animatedCrack)
                    .height(10.dp)
                    .background(
                        Brush.horizontalGradient(listOf(CrackTealGlow, ElectricYuzu))
                    )
            )
            Box(
                modifier = Modifier
                    .weight((1f - animatedCrack).coerceAtLeast(0.04f))
                    .height(10.dp)
                    .background(HotDragonfruit)
            )
        }
    }
}
