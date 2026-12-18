package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.LocalDining
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.AdminBadgeCatalog
import com.example.data.model.AuthorMode
import com.example.data.model.DishReview
import com.example.data.model.FlavorDna
import com.example.data.model.PublicFoodieProfile
import com.example.data.model.VerdictType
import com.example.data.model.formatScore
import com.example.ui.components.FlavorRadarChart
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
import java.io.File
import kotlin.math.roundToInt

private enum class FoodieSortMode(val label: String) {
    TASTE_TWIN("Best Taste Twins"),
    MOST_REVIEWS("Most Verdicts")
}

private enum class FoodieRelationshipFilter(val label: String) {
    ALL("All"),
    FOLLOWING("Following"),
    FRIENDS("Mutual Friends")
}

@Composable
fun CommunityProfilesScreen(
    profiles: List<PublicFoodieProfile>,
    viewerUserId: String?,
    viewerFlavorDna: FlavorDna,
    isViewerAdmin: Boolean = false,
    followingIds: Set<String> = emptySet(),
    followerIds: Set<String> = emptySet(),
    onToggleFollow: (PublicFoodieProfile) -> Unit = {},
    onSelectProfile: (PublicFoodieProfile) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(FoodieSortMode.TASTE_TWIN) }
    var relationFilter by remember { mutableStateOf(FoodieRelationshipFilter.ALL) }

    val filteredProfiles = remember(profiles, searchQuery, sortMode, relationFilter, followingIds, followerIds, viewerFlavorDna) {
        val q = searchQuery.trim().lowercase()
        val scoped = when (relationFilter) {
            FoodieRelationshipFilter.ALL -> profiles
            FoodieRelationshipFilter.FOLLOWING -> profiles.filter { it.userId in followingIds }
            FoodieRelationshipFilter.FRIENDS -> profiles.filter { it.userId in followingIds && it.userId in followerIds }
        }
        val matched = if (q.isBlank()) {
            scoped
        } else {
            scoped.filter { p ->
                p.displayName.lowercase().contains(q) ||
                    p.avatarHandle.lowercase().contains(q) ||
                    p.homeCity.lowercase().contains(q) ||
                    p.favoriteCuisines.any { it.lowercase().contains(q) }
            }
        }
        when (sortMode) {
            FoodieSortMode.TASTE_TWIN -> matched.sortedByDescending {
                viewerFlavorDna.tasteTwinMatchPercent(it.flavorDnaModel())
            }
            FoodieSortMode.MOST_REVIEWS -> matched.sortedByDescending { it.reviewCount }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CharredUbe)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("community_profiles_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = RicePaper
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Community Foodies",
                        style = MaterialTheme.typography.titleLarge,
                        color = RicePaper
                    )
                    Text(
                        text = if (isViewerAdmin) "Admin · Tap any profile to award badges" else "Inspect Flavor DNA, badges & dish verdicts",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isViewerAdmin) ElectricYuzu else SesameMist
                    )
                }
                Surface(
                    color = SmokedSlate,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.border(1.dp, ElectricYuzu.copy(alpha = 0.4f), RoundedCornerShape(50))
                ) {
                    Text(
                        text = "${profiles.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = ElectricYuzu,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search foodies, @handles, cities, cuisines...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = ElectricYuzu) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search", tint = SesameMist)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("community_profiles_search_input")
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FoodieRelationshipFilter.entries.forEach { rel ->
                        val selected = relationFilter == rel
                        val badgeCount = when (rel) {
                            FoodieRelationshipFilter.ALL -> profiles.size
                            FoodieRelationshipFilter.FOLLOWING -> profiles.count { it.userId in followingIds }
                            FoodieRelationshipFilter.FRIENDS -> profiles.count { it.userId in followingIds && it.userId in followerIds }
                        }
                        FilterChip(
                            selected = selected,
                            onClick = { relationFilter = rel },
                            label = { Text("${rel.label} ($badgeCount)") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = SmokedSlate,
                                labelColor = SesameMist,
                                selectedContainerColor = CrackTealGlow,
                                selectedLabelColor = CharredUbeDeep
                            ),
                            modifier = Modifier.testTag("foodie_rel_${rel.name.lowercase()}")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FoodieSortMode.entries.forEach { mode ->
                        val selected = sortMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { sortMode = mode },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = SmokedSlate,
                                labelColor = SesameMist,
                                selectedContainerColor = ElectricYuzu,
                                selectedLabelColor = CharredUbeDeep
                            ),
                            modifier = Modifier.testTag("foodie_sort_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }

        if (filteredProfiles.isEmpty()) {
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
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = null,
                            tint = CrackTealGlow,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "No matching foodie profiles yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = RicePaper
                        )
                        Text(
                            text = "As community tasters sign in and calibrate their Flavor DNA, their profiles appear here automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SesameMist
                        )
                    }
                }
            }
        } else {
            items(filteredProfiles, key = { it.userId.ifBlank { it.id } }) { foodie ->
                val isSelf = viewerUserId != null && foodie.userId == viewerUserId
                val isFollowing = foodie.userId in followingIds
                val followsYou = foodie.userId in followerIds
                val isMutualFriend = isFollowing && followsYou
                val matchPct = viewerFlavorDna.tasteTwinMatchPercent(foodie.flavorDnaModel())

                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = SmokedSlate),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .clickable { onSelectProfile(foodie) }
                        .border(
                            width = 1.dp,
                            color = when {
                                isMutualFriend -> CrackTealGlow.copy(alpha = 0.65f)
                                isSelf -> ElectricYuzu.copy(alpha = 0.45f)
                                else -> SmokedSlateBorder
                            },
                            shape = RoundedCornerShape(22.dp)
                        )
                        .testTag("foodie_profile_card_${foodie.userId}")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PublicFoodieAvatar(
                                profile = foodie,
                                size = 56.dp
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = foodie.publicTitle(),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = RicePaper,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (foodie.isAdmin) {
                                        AdminRolePill()
                                    }
                                    if (isSelf) {
                                        Surface(color = ElectricYuzu.copy(alpha = 0.2f), shape = RoundedCornerShape(50)) {
                                            Text(
                                                text = "YOU",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ElectricYuzu,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    } else if (isMutualFriend) {
                                        Surface(color = CrackTealGlow.copy(alpha = 0.22f), shape = RoundedCornerShape(50)) {
                                            Text(
                                                text = "FRIEND",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CrackTealGlow,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = foodie.publicSubtitle(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SesameMist,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Surface(
                                color = if (matchPct >= 80) ElectricYuzu else CrackTealGlow.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "$matchPct% Twin",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = if (matchPct >= 80) CharredUbeDeep else CrackTealGlow,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        if (foodie.adminBadges.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                foodie.adminBadges.take(2).forEach { badge ->
                                    AdminHonorBadgePill(badge = badge, compact = true)
                                }
                                if (foodie.adminBadges.size > 2) {
                                    Surface(color = CharredUbeDeep, shape = RoundedCornerShape(50)) {
                                        Text(
                                            text = "+${foodie.adminBadges.size - 2}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SesameMist,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (foodie.bio.isNotBlank()) {
                            Text(
                                text = foodie.bio,
                                style = MaterialTheme.typography.bodySmall,
                                color = RicePaper,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${foodie.reviewCount} verdicts · ${foodie.unlockedBadges.size + foodie.adminBadges.size} badges",
                                style = MaterialTheme.typography.labelMedium,
                                color = ToastedMango
                            )
                            if (!isSelf) {
                                if (isFollowing) {
                                    OutlinedButton(
                                        onClick = { onToggleFollow(foodie) },
                                        shape = RoundedCornerShape(50),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("follow_toggle_${foodie.userId}")
                                    ) {
                                        Icon(Icons.Default.HowToReg, contentDescription = null, tint = CrackTealGlow, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text(if (isMutualFriend) "Friends" else "Following", color = CrackTealGlow)
                                    }
                                } else {
                                    Button(
                                        onClick = { onToggleFollow(foodie) },
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ElectricYuzu,
                                            contentColor = CharredUbeDeep
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("follow_toggle_${foodie.userId}")
                                    ) {
                                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text(if (followsYou) "Add Back" else "Follow")
                                    }
                                }
                            } else {
                                Text(
                                    text = "View Profile →",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricYuzu
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(36.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PublicUserProfileScreen(
    profile: PublicFoodieProfile,
    authoredReviews: List<DishReview>,
    viewerUserId: String?,
    viewerFlavorDna: FlavorDna,
    isViewerAdmin: Boolean = false,
    isFollowing: Boolean = false,
    followsYou: Boolean = false,
    onToggleFollow: () -> Unit = {},
    onToggleAdminBadge: (String) -> Unit = {},
    onOpenDishById: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val publicReviews = remember(authoredReviews) {
        authoredReviews.filter {
            it.visibility != "PRIVATE" && it.authorMode != "ANONYMOUS"
        }
    }
    val isSelf = viewerUserId != null && profile.userId == viewerUserId
    val isMutualFriend = isFollowing && followsYou
    val matchPct = viewerFlavorDna.tasteTwinMatchPercent(profile.flavorDnaModel())
    val crackCount = remember(publicReviews) { publicReviews.count { it.parsedVerdict() == VerdictType.CRACK } }
    val wackCount = remember(publicReviews) { publicReviews.count { it.parsedVerdict() == VerdictType.WACK } }
    val crackPct = remember(publicReviews, crackCount) {
        if (publicReviews.isEmpty()) 0 else ((crackCount.toDouble() / publicReviews.size.toDouble()) * 100.0).roundToInt()
    }
    val avgScore = remember(publicReviews) {
        if (publicReviews.isEmpty()) null else publicReviews.map { it.compositeScore }.average()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CharredUbe)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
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
                    modifier = Modifier.testTag("public_profile_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = RicePaper
                    )
                }
                Text(
                    text = if (isSelf) "Your Public Profile" else "Foodie Profile",
                    style = MaterialTheme.typography.titleMedium,
                    color = SesameMist
                )
                Surface(
                    color = ElectricYuzu,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "$matchPct% Twin",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = CharredUbeDeep,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Identity Hero Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = SmokedSlate),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PublicFoodieAvatar(profile = profile, size = 82.dp)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = profile.publicTitle(),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = RicePaper,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (profile.isAdmin) {
                                    AdminRolePill()
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (profile.resolvedAuthorMode() == AuthorMode.AVATAR) Icons.Default.Face else Icons.Default.Verified,
                                    contentDescription = null,
                                    tint = CrackTealGlow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (profile.resolvedAuthorMode() == AuthorMode.AVATAR) "Mascot Persona" else "Verified Foodie · ${profile.avatarHandle}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CrackTealGlow
                                )
                            }
                            if (profile.homeCity.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.LocationCity, contentDescription = null, tint = SesameMist, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = profile.homeCity,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SesameMist
                                    )
                                }
                            }
                        }
                    }

                    if (!isSelf) {
                        if (isFollowing) {
                            OutlinedButton(
                                onClick = onToggleFollow,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("profile_detail_follow_button")
                            ) {
                                Icon(Icons.Default.HowToReg, contentDescription = null, tint = CrackTealGlow, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = if (isMutualFriend) "Mutual Friends · Following Ratings" else "Following · Seeing Their Restaurant Ratings",
                                    color = CrackTealGlow
                                )
                            }
                        } else {
                            Button(
                                onClick = onToggleFollow,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricYuzu,
                                    contentColor = CharredUbeDeep
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("profile_detail_follow_button")
                            ) {
                                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = if (followsYou) "Follow Back & Become Friends" else "Follow / Add Friend"
                                )
                            }
                        }
                    }

                    if (profile.bio.isNotBlank()) {
                        Text(
                            text = profile.bio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = RicePaper
                        )
                    }

                    // Stats Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProfileStatTile(
                            label = "Verdicts",
                            value = "${maxOf(profile.reviewCount, publicReviews.size.toLong())}",
                            accent = ElectricYuzu,
                            modifier = Modifier.weight(1f)
                        )
                        ProfileStatTile(
                            label = "Crack Rate",
                            value = if (publicReviews.isEmpty()) "—" else "$crackPct%",
                            accent = CrackTealGlow,
                            modifier = Modifier.weight(1f)
                        )
                        ProfileStatTile(
                            label = "Avg Score",
                            value = avgScore?.let { formatScore(it) } ?: "—",
                            accent = avgScore?.let { scoreAccentColor(it) } ?: ToastedMango,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (profile.favoriteCuisines.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            profile.favoriteCuisines.forEach { cuisine ->
                                Surface(
                                    color = CharredUbeDeep,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.border(1.dp, SmokedSlateBorder, RoundedCornerShape(50))
                                ) {
                                    Text(
                                        text = cuisine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RicePaper,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Admin-Awarded Official Honors Showcase
        if (profile.adminBadges.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = SmokedSlate),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ElectricYuzu.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WorkspacePremium,
                                contentDescription = null,
                                tint = ElectricYuzu,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Admin-Awarded Honors",
                                style = MaterialTheme.typography.titleMedium,
                                color = RicePaper
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            profile.adminBadges.forEach { badge ->
                                AdminHonorBadgePill(badge = badge)
                            }
                        }
                    }
                }
            }
        }

        // Admin-Only Badge Control Studio (visible ONLY to verified Admin wadie914@gmail.com)
        if (isViewerAdmin) {
            item {
                var customBadgeText by remember { mutableStateOf("") }
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = CharredUbeDeep),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, ElectricYuzu.copy(alpha = 0.65f), RoundedCornerShape(22.dp))
                        .testTag("admin_badge_control_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Admin Badge Studio",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ElectricYuzu
                                )
                                Text(
                                    text = "Tap any badge to award or remove it from ${profile.publicTitle()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SesameMist
                                )
                            }
                            AdminRolePill()
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AdminBadgeCatalog.OFFICIAL_BADGES.forEach { preset ->
                                val isAwarded = profile.adminBadges.any { it.equals(preset.title, ignoreCase = true) }
                                val chipAccent = adminBadgeAccentColor(preset.title)
                                FilterChip(
                                    selected = isAwarded,
                                    onClick = { onToggleAdminBadge(preset.title) },
                                    label = { Text(preset.title) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (isAwarded) Icons.Default.Check else adminBadgeIcon(preset.title),
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = SmokedSlate,
                                        labelColor = RicePaper,
                                        iconColor = chipAccent,
                                        selectedContainerColor = chipAccent,
                                        selectedLabelColor = CharredUbeDeep,
                                        selectedLeadingIconColor = CharredUbeDeep
                                    ),
                                    modifier = Modifier.testTag("admin_grant_${preset.title.lowercase().replace(" ", "_")}")
                                )
                            }
                        }

                        // Custom Admin Badge Awarding
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = customBadgeText,
                                onValueChange = { customBadgeText = it },
                                placeholder = { Text("Custom badge title...") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_custom_badge_input")
                            )
                            Button(
                                onClick = {
                                    val clean = customBadgeText.trim()
                                    if (clean.isNotBlank()) {
                                        onToggleAdminBadge(clean)
                                        customBadgeText = ""
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricYuzu,
                                    contentColor = CharredUbeDeep
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("admin_custom_badge_award_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("Give")
                            }
                        }
                    }
                }
            }
        }

        // Unlocked Badges
        if (profile.unlockedBadges.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = SmokedSlate),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Unlocked Foodie Badges", style = MaterialTheme.typography.titleMedium, color = RicePaper)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            profile.unlockedBadges.forEach { badge ->
                                Surface(
                                    color = ToastedMango.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = badge,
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
        }

        // 5-Axis Flavor DNA Radar compared to viewer
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = SmokedSlate),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isSelf) "5-Axis Flavor DNA" else "Flavor DNA vs Your Palate ($matchPct% Match)",
                        style = MaterialTheme.typography.titleMedium,
                        color = RicePaper
                    )
                    FlavorRadarChart(
                        primaryDna = profile.flavorDnaModel(),
                        comparisonDna = if (isSelf) null else viewerFlavorDna
                    )
                }
            }
        }

        // Public Verdicts List
        item {
            Text(
                text = "Public Dish Verdicts (${publicReviews.size}) · $crackCount Crack / $wackCount Wack",
                style = MaterialTheme.typography.titleLarge,
                color = RicePaper
            )
        }

        if (publicReviews.isEmpty()) {
            item {
                Surface(
                    color = SmokedSlate,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No public dish verdicts shared yet (private food journal notes stay hidden).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SesameMist,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(publicReviews, key = { it.id }) { rev ->
                val accent = scoreAccentColor(rev.compositeScore)
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = SmokedSlate),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onOpenDishById(rev.dishId) }
                        .testTag("public_profile_review_${rev.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rev.dishName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = RicePaper,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = rev.restaurantName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SesameMist,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(color = accent, shape = RoundedCornerShape(50)) {
                                Text(
                                    text = "${rev.verdict} ${formatScore(rev.compositeScore)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = scoreOnAccentColor(rev.compositeScore),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        if (rev.notes.isNotBlank()) {
                            Text(
                                text = rev.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = RicePaper,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        GranularMicroBars(scores = rev.granularModel())
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(36.dp)) }
    }
}

@Composable
private fun ProfileStatTile(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CharredUbeDeep,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = SesameMist
            )
        }
    }
}

@Composable
fun PublicFoodieAvatar(
    profile: PublicFoodieProfile,
    size: Dp
) {
    val isAvatarMode = profile.resolvedAuthorMode() == AuthorMode.AVATAR
    val mascotFile = remember(profile.mascotAvatarPath) {
        profile.mascotAvatarPath.takeIf { it.isNotBlank() }?.let { File(it) }
    }

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(CharredUbeDeep)
            .border(2.dp, if (isAvatarMode) CrackTealGlow else ElectricYuzu, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        when {
            isAvatarMode && mascotFile?.exists() == true -> {
                AsyncImage(
                    model = mascotFile,
                    contentDescription = "${profile.publicTitle()} mascot avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            !isAvatarMode && profile.realPhotoUrl.isNotBlank() -> {
                AsyncImage(
                    model = profile.realPhotoUrl,
                    contentDescription = "${profile.publicTitle()} profile photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                Icon(
                    imageVector = if (isAvatarMode) Icons.Default.Face else Icons.Default.Person,
                    contentDescription = "${profile.publicTitle()} avatar",
                    tint = if (isAvatarMode) CrackTealGlow else ElectricYuzu,
                    modifier = Modifier.size(size * 0.5f)
                )
            }
        }
    }
}

@Composable
fun AdminRolePill(modifier: Modifier = Modifier) {
    Surface(
        color = ElectricYuzu,
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AdminPanelSettings,
                contentDescription = "Admin",
                tint = CharredUbeDeep,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = "ADMIN",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = CharredUbeDeep
            )
        }
    }
}

@Composable
fun AdminHonorBadgePill(
    badge: String,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val accent = adminBadgeAccentColor(badge)
    val icon = adminBadgeIcon(badge)
    Surface(
        color = accent.copy(alpha = 0.18f),
        shape = RoundedCornerShape(50),
        modifier = modifier.border(1.dp, accent.copy(alpha = 0.75f), RoundedCornerShape(50))
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 12.dp,
                vertical = if (compact) 4.dp else 6.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(if (compact) 13.dp else 16.dp)
            )
            Text(
                text = badge,
                style = if (compact) {
                    MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                } else {
                    MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                },
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun adminBadgeAccentColor(badge: String): androidx.compose.ui.graphics.Color {
    val lower = badge.lowercase()
    return when {
        lower.contains("dangerous") || lower.contains("wack") -> HotDragonfruit
        lower.contains("fat") || lower.contains("vip") -> ToastedMango
        lower.contains("honor") || lower.contains("legend") -> ElectricYuzu
        else -> CrackTealGlow
    }
}

private fun adminBadgeIcon(badge: String) = when {
    badge.lowercase().contains("dangerous") || badge.lowercase().contains("wack") -> Icons.Default.WarningAmber
    badge.lowercase().contains("fat") -> Icons.Default.LocalDining
    badge.lowercase().contains("honor") || badge.lowercase().contains("legend") -> Icons.Default.MilitaryTech
    else -> Icons.Default.WorkspacePremium
}

