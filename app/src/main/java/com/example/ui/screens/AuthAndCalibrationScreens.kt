package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.onGoogleSignInClicked
import com.example.data.model.FlavorDna
import com.example.data.model.VerdictType
import com.example.data.model.formatScore
import com.example.data.model.snapToHalfStep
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
import com.example.ui.theme.scoreAccentColor
import com.example.ui.theme.scoreOnAccentColor

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    onContinueGuestPreview: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(CharredUbeDeep, CharredUbe, SmokedSlate)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // The Flavor Split Brand Mark
            Image(
                painter = painterResource(id = R.drawable.ic_crack_or_wack_logo),
                contentDescription = "Crack or Wack logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(184.dp)
                    .clip(RoundedCornerShape(36.dp))
                    .border(2.dp, ElectricYuzu.copy(alpha = 0.55f), RoundedCornerShape(36.dp))
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displayMedium,
                color = RicePaper,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                color = SmokedSlate,
                shape = RoundedCornerShape(50),
                modifier = Modifier.border(1.dp, SmokedSlateBorder, RoundedCornerShape(50))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ThumbUp,
                        contentDescription = null,
                        tint = ElectricYuzu,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "PURE CRACK",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricYuzu
                    )
                    Text(
                        text = "vs",
                        style = MaterialTheme.typography.labelSmall,
                        color = SesameMist
                    )
                    Text(
                        text = "WACK",
                        style = MaterialTheme.typography.labelMedium,
                        color = HotDragonfruit
                    )
                    Icon(
                        imageVector = Icons.Default.ThumbDown,
                        contentDescription = null,
                        tint = HotDragonfruit,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.auth_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = SesameMist,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            authError?.let { msg ->
                Surface(
                    color = HotDragonfruit.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = HotDragonfruit,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            Button(
                onClick = {
                    authError = null
                    isLoading = true
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isLoading = false
                            onAuthSuccess()
                        },
                        onAuthError = { err ->
                            isLoading = false
                            authError = err
                        },
                        scope = scope,
                        onAuthCancelled = {
                            isLoading = false
                        }
                    )
                },
                enabled = !isLoading,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricYuzu,
                    contentColor = CharredUbeDeep
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("google_sign_in_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = CharredUbeDeep,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Login,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.sign_in_google),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = onContinueGuestPreview,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("guest_preview_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Explore,
                    contentDescription = null,
                    tint = CrackTealGlow,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = stringResource(R.string.browse_guest_preview),
                    style = MaterialTheme.typography.labelLarge,
                    color = RicePaper
                )
            }
        }
    }
}

private data class CalibrationDish(
    val title: String,
    val subtitle: String,
    val photoRef: String,
    val flavorProfile: FlavorDna
)

private val CALIBRATION_DISHES = listOf(
    CalibrationDish(
        title = "Brown-Butter Hokkaido Scallops",
        subtitle = "Deep savory umami sear · mild heat · silky richness",
        photoRef = "drawable:scallops",
        flavorProfile = FlavorDna(umami = 9.5, heat = 2.5, acid = 6.5, sweet = 6.0, crunch = 6.0)
    ),
    CalibrationDish(
        title = "Chili-Oil Birria Tonkotsu Ramen",
        subtitle = "High-heat smoky broth · bright lime acid · rich pork",
        photoRef = "drawable:ramen",
        flavorProfile = FlavorDna(umami = 9.0, heat = 9.0, acid = 7.5, sweet = 3.0, crunch = 5.0)
    ),
    CalibrationDish(
        title = "Double-Fried Gochujang Honey Wings",
        subtitle = "Glass-shatter crunch · sticky sweet-spicy glaze",
        photoRef = "drawable:chicken",
        flavorProfile = FlavorDna(umami = 7.5, heat = 7.0, acid = 5.5, sweet = 8.5, crunch = 10.0)
    )
)

@Composable
fun FlavorCalibrationScreen(
    onComplete: (FlavorDna) -> Unit,
    onSkip: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var stepIndex by remember { mutableIntStateOf(0) }
    var currentRating by remember { mutableDoubleStateOf(8.0) }
    val ratings = remember { mutableStateListOf<Double>() }

    val dish = CALIBRATION_DISHES[stepIndex]
    val accent = scoreAccentColor(currentRating)
    val onAccent = scoreOnAccentColor(currentRating)
    val verdict = VerdictType.fromCompositeScore(currentRating)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CharredUbe)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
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
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = ElectricYuzu)
                Text(
                    text = "Flavor Calibration (${stepIndex + 1}/3)",
                    style = MaterialTheme.typography.titleLarge,
                    color = RicePaper
                )
            }
            OutlinedButton(
                onClick = onSkip,
                shape = RoundedCornerShape(50),
                modifier = Modifier.testTag("skip_calibration_button")
            ) {
                Text("Skip", style = MaterialTheme.typography.labelMedium, color = SesameMist)
            }
        }

        LinearProgressIndicator(
            progress = { (stepIndex + 1f) / CALIBRATION_DISHES.size.toFloat() },
            color = ElectricYuzu,
            trackColor = SmokedSlateBorder,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
        )

        Text(
            text = "Rate 3 signature plates so we can seed your 5-axis Flavor DNA and match you with Taste Twins.",
            style = MaterialTheme.typography.bodyMedium,
            color = SesameMist
        )

        AnimatedContent(targetState = stepIndex, label = "calibration_card") { idx ->
            val activeDish = CALIBRATION_DISHES[idx]
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = SmokedSlate),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp)
                    ) {
                        DishPhotoImage(
                            photoRef = activeDish.photoRef,
                            contentDescription = activeDish.title,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            color = accent,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(14.dp)
                        ) {
                            Text(
                                text = "${verdict.name} ${formatScore(currentRating)}/10",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = onAccent,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = activeDish.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = RicePaper
                        )
                        Text(
                            text = activeDish.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SesameMist
                        )
                    }
                }
            }
        }

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = SmokedSlate),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Wack (1.0)", style = MaterialTheme.typography.labelMedium, color = HotDragonfruit)
                    Text(
                        "${verdict.name} · ${formatScore(currentRating)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent
                    )
                    Text("Pure Crack (10.0)", style = MaterialTheme.typography.labelMedium, color = ElectricYuzu)
                }

                Slider(
                    value = currentRating.toFloat(),
                    onValueChange = { raw ->
                        val snapped = snapToHalfStep(raw)
                        if (snapped != currentRating) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentRating = snapped
                        }
                    },
                    valueRange = 1f..10f,
                    steps = 17,
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent,
                        inactiveTrackColor = SmokedSlateBorder
                    ),
                    modifier = Modifier.testTag("calibration_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { currentRating = 3.5 },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("calibration_wack_button")
                    ) {
                        Icon(Icons.Default.ThumbDown, contentDescription = null, tint = HotDragonfruit, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Call Wack", color = HotDragonfruit)
                    }
                    Button(
                        onClick = { currentRating = 9.0 },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricYuzu,
                            contentColor = CharredUbeDeep
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("calibration_crack_button")
                    ) {
                        Icon(Icons.Default.ThumbUp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Pure Crack")
                    }
                }
            }
        }

        Button(
            onClick = {
                ratings.add(currentRating)
                if (stepIndex < CALIBRATION_DISHES.lastIndex) {
                    stepIndex += 1
                    currentRating = 7.5
                } else {
                    val seeded = computeSeededFlavorDna(ratings)
                    onComplete(seeded)
                }
            },
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = ElectricYuzu,
                contentColor = CharredUbeDeep
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("calibration_next_button")
        ) {
            Text(
                text = if (stepIndex < CALIBRATION_DISHES.lastIndex) "Next Dish" else "Lock In My Flavor DNA",
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

private fun computeSeededFlavorDna(ratings: List<Double>): FlavorDna {
    val totalWeight = ratings.sum().coerceAtLeast(1.0)
    var umami = 0.0
    var heat = 0.0
    var acid = 0.0
    var sweet = 0.0
    var crunch = 0.0
    ratings.forEachIndexed { idx, r ->
        val profile = CALIBRATION_DISHES.getOrNull(idx)?.flavorProfile ?: FlavorDna()
        val weight = r / totalWeight
        umami += profile.umami * weight
        heat += profile.heat * weight
        acid += profile.acid * weight
        sweet += profile.sweet * weight
        crunch += profile.crunch * weight
    }
    return FlavorDna(
        umami = umami.coerceIn(1.0, 10.0),
        heat = heat.coerceIn(1.0, 10.0),
        acid = acid.coerceIn(1.0, 10.0),
        sweet = sweet.coerceIn(1.0, 10.0),
        crunch = crunch.coerceIn(1.0, 10.0)
    )
}
