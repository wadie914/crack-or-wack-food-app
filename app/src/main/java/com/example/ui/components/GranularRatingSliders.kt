package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GranularScores
import com.example.data.model.formatScore
import com.example.data.model.snapToHalfStep
import com.example.ui.theme.SmokedSlate
import com.example.ui.theme.SmokedSlateBorder
import com.example.ui.theme.TabularNumeralStyle
import com.example.ui.theme.scoreAccentColor
import com.example.ui.theme.scoreOnAccentColor
import kotlin.math.roundToInt

data class AxisSliderSpec(
    val number: Int,
    val label: String,
    val weightLabel: String,
    val lowAnchor: String,
    val highAnchor: String,
    val testTag: String
)

private val GRANULAR_SLIDER_SPECS = listOf(
    AxisSliderSpec(1, "Presentation", "15% weight", "Sloppy Plate", "Michelin Art", "slider_presentation"),
    AxisSliderSpec(2, "Taste", "40% weight", "Unseasoned / Wack", "Pure Crack", "slider_taste"),
    AxisSliderSpec(3, "Freshness", "25% weight", "Stale / Wilted", "Peak Fresh", "slider_freshness"),
    AxisSliderSpec(4, "Doneness", "20% weight", "Raw / Charred", "Dialed-In", "slider_doneness")
)

@Composable
fun GranularRatingSliders(
    scores: GranularScores,
    onScoresChanged: (GranularScores) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = SmokedSlate)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Granular Review",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "0.5 steps",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SingleGranularSliderRow(
                spec = GRANULAR_SLIDER_SPECS[0],
                value = scores.presentation,
                onValueChange = { onScoresChanged(scores.copy(presentation = it)) }
            )
            SingleGranularSliderRow(
                spec = GRANULAR_SLIDER_SPECS[1],
                value = scores.taste,
                onValueChange = { onScoresChanged(scores.copy(taste = it)) }
            )
            SingleGranularSliderRow(
                spec = GRANULAR_SLIDER_SPECS[2],
                value = scores.freshness,
                onValueChange = { onScoresChanged(scores.copy(freshness = it)) }
            )
            SingleGranularSliderRow(
                spec = GRANULAR_SLIDER_SPECS[3],
                value = scores.doneness,
                onValueChange = { onScoresChanged(scores.copy(doneness = it)) }
            )
        }
    }
}

@Composable
private fun SingleGranularSliderRow(
    spec: AxisSliderSpec,
    value: Double,
    onValueChange: (Double) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val accent = scoreAccentColor(value)
    val onAccent = scoreOnAccentColor(value)
    val fraction = ((value - 1.0) / 9.0).toFloat().coerceIn(0f, 1f)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${spec.number}) ${spec.label}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = spec.weightLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Floating pill aligned over the active thumb position (inspired by reference Granular Review UI)
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val pillWidth = 54.dp
            val maxOffsetPx = (constraints.maxWidth - pillWidth.value * 3f).coerceAtLeast(0f)
            val thumbBiasPx = ((constraints.maxWidth - 150) * fraction).roundToInt().coerceAtLeast(0)
            Surface(
                color = accent,
                shape = RoundedCornerShape(50),
                modifier = Modifier.offset {
                    IntOffset(
                        x = thumbBiasPx.coerceIn(0, (constraints.maxWidth - 150).coerceAtLeast(0)),
                        y = 0
                    )
                }
            ) {
                Text(
                    text = formatScore(value),
                    style = TabularNumeralStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold),
                    color = onAccent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }

        Slider(
            value = value.toFloat(),
            onValueChange = { raw ->
                val snapped = snapToHalfStep(raw)
                if (snapped != value) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onValueChange(snapped)
                }
            },
            valueRange = 1f..10f,
            steps = 17, // 18 discrete intervals for 0.5 increments from 1.0 to 10.0
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = SmokedSlateBorder,
                activeTickColor = accent.copy(alpha = 0.25f),
                inactiveTickColor = SmokedSlateBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(spec.testTag)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = spec.lowAnchor,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = spec.highAnchor,
                style = MaterialTheme.typography.bodySmall,
                color = accent
            )
        }
    }
}

@Composable
fun GranularMicroBars(
    scores: GranularScores,
    modifier: Modifier = Modifier
) {
    val rows = remember(scores) {
        listOf(
            "Taste" to scores.taste,
            "Fresh" to scores.freshness,
            "Cook" to scores.doneness,
            "Plate" to scores.presentation
        )
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        rows.forEach { (label, score) ->
            val accent = scoreAccentColor(score)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(44.dp)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(7.dp)
                        .clip(CircleShape)
                        .background(SmokedSlateBorder)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(((score / 10.0).toFloat()).coerceIn(0.08f, 1f))
                            .height(7.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                }
                Text(
                    text = formatScore(score),
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    modifier = Modifier.width(28.dp)
                )
            }
        }
    }
}
