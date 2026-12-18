package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AuthorMode
import com.example.data.model.DishReview
import com.example.data.model.FlavorDna
import com.example.data.model.UserProfile
import com.example.data.model.formatScore
import com.example.ui.components.FlavorRadarChart
import com.example.ui.theme.CharredUbe
import com.example.ui.theme.CharredUbeDeep
import com.example.ui.theme.CrackTealGlow
import com.example.ui.theme.ElectricYuzu
import com.example.ui.theme.HotDragonfruit
import com.example.ui.theme.RicePaper
import com.example.ui.theme.SesameMist
import com.example.ui.theme.SmokedSlate
import com.example.ui.theme.ToastedMango
import com.example.ui.theme.scoreAccentColor
import com.example.ui.theme.scoreOnAccentColor
import com.example.ui.viewmodel.MascotGenUiState
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileStudioScreen(
    profile: UserProfile?,
    userReviews: List<DishReview>,
    mascotState: MascotGenUiState,
    feedbackMessage: String?,
    exportedJson: String?,
    isGuestPreview: Boolean,
    isAdmin: Boolean = false,
    adminBadges: List<String> = emptyList(),
    onSaveProfile: (String, String, AuthorMode, String, String, String) -> Unit,
    onGenerateMascot: (String) -> Unit,
    onOpenCalibration: () -> Unit,
    onExportData: () -> Unit,
    onDismissExport: () -> Unit,
    onDeleteAccountData: () -> Unit,
    onSignOut: () -> Unit,
    onRequestSignIn: () -> Unit,
    onBrowseCommunityProfiles: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    if (isGuestPreview || profile == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(CharredUbe)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_crack_or_wack_logo),
                contentDescription = "Profile Studio logo",
                modifier = Modifier
                    .size(120.dp)
                    .clip(RoundedCornerShape(28.dp))
            )
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "Profile Studio & Flavor DNA",
                style = MaterialTheme.typography.headlineSmall,
                color = RicePaper
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Sign in with Google to switch between Verified Real Identity and a Gemini-generated Food Mascot Avatar, unlock Foodie Badges, and save your Private Food Journal.",
                style = MaterialTheme.typography.bodyMedium,
                color = SesameMist
            )
            Spacer(modifier = Modifier.height(22.dp))
            Button(
                onClick = onRequestSignIn,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricYuzu, contentColor = CharredUbeDeep),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("profile_sign_in_button")
            ) {
                Icon(Icons.Default.Login, contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text("Sign in with Google")
            }
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onBrowseCommunityProfiles,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("profile_guest_browse_foodies_button")
            ) {
                Icon(Icons.Default.Groups, contentDescription = null, tint = CrackTealGlow)
                Spacer(modifier = Modifier.size(8.dp))
                Text("Browse Other Foodie Profiles", color = RicePaper)
            }
        }
        return
    }

    var activeMode by remember(profile.activeMode) { mutableStateOf(profile.resolvedAuthorMode()) }
    var displayName by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var avatarHandle by remember(profile.avatarHandle) { mutableStateOf(profile.avatarHandle) }
    var bio by remember(profile.bio) { mutableStateOf(profile.bio) }
    var homeCity by remember(profile.homeCity) { mutableStateOf(profile.homeCity) }
    var cuisinesRaw by remember(profile.favoriteCuisines) { mutableStateOf(profile.favoriteCuisines.joinToString(", ")) }
    var mascotConcept by remember(profile.mascotPrompt) {
        mutableStateOf(profile.mascotPrompt.ifBlank { "cyber yuzu ramen bowl mascot with neon shades" })
    }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(CharredUbe),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header + Dual-Mode Identity Switcher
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Profile Studio",
                                style = MaterialTheme.typography.headlineSmall,
                                color = RicePaper
                            )
                            if (isAdmin) {
                                AdminRolePill(modifier = Modifier.testTag("studio_admin_pill"))
                            }
                        }
                        TextButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(Icons.Default.Logout, contentDescription = null, tint = SesameMist, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Sign Out", color = SesameMist)
                        }
                    }

                    OutlinedButton(
                        onClick = onBrowseCommunityProfiles,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("studio_browse_foodies_button")
                    ) {
                        Icon(Icons.Default.Groups, contentDescription = null, tint = if (isAdmin) ElectricYuzu else CrackTealGlow, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = if (isAdmin) "Admin: Browse Users & Award Badges" else "Explore Other Users' Profiles & Taste Twins",
                            color = RicePaper
                        )
                    }

                    // Dual Mode Switcher: Verified Real Identity vs Custom Avatar Persona
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            AuthorMode.REAL to "Real Identity",
                            AuthorMode.AVATAR to "Mascot Persona"
                        ).forEach { (mode, title) ->
                            val selected = activeMode == mode
                            Surface(
                                color = if (selected) ElectricYuzu else CharredUbeDeep,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { activeMode = mode }
                                    .testTag("profile_mode_${mode.name.lowercase()}")
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (mode == AuthorMode.REAL) Icons.Default.Verified else Icons.Default.Face,
                                        contentDescription = null,
                                        tint = if (selected) CharredUbeDeep else SesameMist,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) CharredUbeDeep else SesameMist
                                    )
                                }
                            }
                        }
                    }

                    // Avatar Visual Preview
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(86.dp)
                                .clip(CircleShape)
                                .background(CharredUbeDeep)
                                .border(2.dp, ElectricYuzu, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            val mascotBmp = (mascotState as? MascotGenUiState.Success)?.bitmap
                            val mascotFile = remember(profile.mascotAvatarPath) {
                                profile.mascotAvatarPath.takeIf { it.isNotBlank() }?.let { File(it) }
                            }
                            when {
                                activeMode == AuthorMode.AVATAR && mascotBmp != null -> {
                                    Image(
                                        bitmap = mascotBmp.asImageBitmap(),
                                        contentDescription = "AI Food Mascot Avatar",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                activeMode == AuthorMode.AVATAR && mascotFile?.exists() == true -> {
                                    AsyncImage(
                                        model = mascotFile,
                                        contentDescription = "AI Food Mascot Avatar",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                activeMode == AuthorMode.REAL && profile.realPhotoUrl.isNotBlank() -> {
                                    AsyncImage(
                                        model = profile.realPhotoUrl,
                                        contentDescription = "Verified profile photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                else -> {
                                    Icon(
                                        imageVector = if (activeMode == AuthorMode.REAL) Icons.Default.Person else Icons.Default.Face,
                                        contentDescription = "Profile avatar",
                                        tint = ElectricYuzu,
                                        modifier = Modifier.size(40.dp)
                                    )
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (activeMode == AuthorMode.REAL) displayName else avatarHandle,
                                style = MaterialTheme.typography.titleLarge,
                                color = RicePaper
                            )
                            Text(
                                text = "${homeCity.ifBlank { "Night-Market Explorer" }} · ${userReviews.size} Verdicts",
                                style = MaterialTheme.typography.bodySmall,
                                color = SesameMist
                            )
                            Text(
                                text = "${profile.unlockedBadges.size} Badges Unlocked",
                                style = MaterialTheme.typography.labelMedium,
                                color = CrackTealGlow
                            )
                        }
                    }

                    // Gemini Food Mascot Avatar Generator (shown in Avatar Persona mode)
                    if (activeMode == AuthorMode.AVATAR) {
                        Surface(
                            color = CharredUbeDeep,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Gemini Food Mascot Avatar Generator",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ElectricYuzu
                                )
                                OutlinedTextField(
                                    value = mascotConcept,
                                    onValueChange = { mascotConcept = it.take(180) },
                                    label = { Text("Mascot Concept") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("mascot_prompt_input")
                                )
                                when (mascotState) {
                                    is MascotGenUiState.Loading -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                color = ElectricYuzu,
                                                strokeWidth = 2.dp
                                            )
                                            Text(
                                                text = "Synthesizing custom mascot via Gemini (30-60s)...",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SesameMist
                                            )
                                        }
                                    }
                                    is MascotGenUiState.Error -> {
                                        Text(
                                            text = mascotState.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = HotDragonfruit
                                        )
                                    }
                                    else -> Unit
                                }
                                Button(
                                    onClick = { onGenerateMascot(mascotConcept) },
                                    enabled = mascotState !is MascotGenUiState.Loading,
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CrackTealGlow,
                                        contentColor = CharredUbeDeep
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("generate_mascot_button")
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Generate Mascot Avatar")
                                }
                            }
                        }
                    }

                    // Editable Profile Fields
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it.take(60) },
                        label = { Text("Verified Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = avatarHandle,
                        onValueChange = { avatarHandle = it.take(36) },
                        label = { Text("Avatar Persona Handle") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = homeCity,
                        onValueChange = { homeCity = it.take(80) },
                        label = { Text("Home City") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = cuisinesRaw,
                        onValueChange = { cuisinesRaw = it },
                        label = { Text("Favorite Cuisines (comma separated)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it.take(240) },
                        label = { Text("Foodie Bio") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    feedbackMessage?.let { msg ->
                        Text(text = msg, style = MaterialTheme.typography.bodySmall, color = ElectricYuzu)
                    }

                    Button(
                        onClick = { onSaveProfile(displayName, avatarHandle, activeMode, bio, homeCity, cuisinesRaw) },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricYuzu, contentColor = CharredUbeDeep),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_profile_button")
                    ) {
                        Text("Save Profile Studio")
                    }
                }
            }
        }

        // Admin-Awarded Official Honors (if any)
        if (adminBadges.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = SmokedSlate),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ElectricYuzu.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = ElectricYuzu, modifier = Modifier.size(20.dp))
                            Text("Admin-Awarded Honors", style = MaterialTheme.typography.titleMedium, color = RicePaper)
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            adminBadges.forEach { badge ->
                                AdminHonorBadgePill(badge = badge)
                            }
                        }
                    }
                }
            }
        }

        // Unlockable Foodie Badges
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

        // 5-Axis Flavor DNA Radar Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = SmokedSlate),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Your 5-Axis Flavor DNA", style = MaterialTheme.typography.titleMedium, color = RicePaper)
                        TextButton(onClick = onOpenCalibration) {
                            Text("Recalibrate", color = ElectricYuzu)
                        }
                    }
                    FlavorRadarChart(primaryDna = profile.flavorDnaModel())
                }
            }
        }

        // Review History & Private Food Journal
        item {
            Text(
                text = "Your Verdict History & Food Journal (${userReviews.size})",
                style = MaterialTheme.typography.titleLarge,
                color = RicePaper
            )
        }

        if (userReviews.isEmpty()) {
            item {
                Surface(
                    color = SmokedSlate,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No reviews logged yet. Tap the Rate tab to scan your first dish and start unlocking badges.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SesameMist,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(userReviews, key = { it.id }) { rev ->
                val accent = scoreAccentColor(rev.compositeScore)
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = SmokedSlate),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(rev.dishName, style = MaterialTheme.typography.titleMedium, color = RicePaper)
                            Text(
                                text = "${rev.restaurantName} · ${rev.parsedVisibility().label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SesameMist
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
                }
            }
        }

        // Privacy Controls: Data Export & Account Data Deletion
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
                    Text("Privacy & Data Ownership", style = MaterialTheme.typography.titleMedium, color = RicePaper)
                    Text(
                        text = "All dish uploads strip EXIF & GPS coordinates automatically. Export or delete your stored profile and reviews anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SesameMist
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onExportData,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_data_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = CrackTealGlow, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Export JSON", color = CrackTealGlow)
                        }
                        OutlinedButton(
                            onClick = { showDeleteConfirm = true },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("delete_data_button")
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = null, tint = HotDragonfruit, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Delete Data", color = HotDragonfruit)
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }

    if (exportedJson != null) {
        AlertDialog(
            onDismissRequest = onDismissExport,
            containerColor = SmokedSlate,
            title = { Text("Your Data Export (JSON)", color = RicePaper) },
            text = {
                Text(
                    text = exportedJson.take(1200),
                    style = MaterialTheme.typography.bodySmall,
                    color = SesameMist
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(Intent.EXTRA_SUBJECT, "Crack or Wack Data Export")
                            putExtra(Intent.EXTRA_TEXT, exportedJson)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Export Crack or Wack Data"))
                        onDismissExport()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricYuzu, contentColor = CharredUbeDeep)
                ) {
                    Text("Share Export")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissExport) {
                    Text("Close", color = SesameMist)
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = SmokedSlate,
            title = { Text("Delete Your Crack or Wack Data?", color = HotDragonfruit) },
            text = {
                Text(
                    text = "This permanently removes your Flavor DNA profile and all reviews authored by your account from Firestore.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = RicePaper
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccountData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HotDragonfruit, contentColor = RicePaper)
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = SesameMist)
                }
            }
        )
    }
}
