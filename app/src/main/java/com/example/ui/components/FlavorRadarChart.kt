package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.example.data.model.FlavorDna
import com.example.data.model.formatScore
import com.example.data.model.snapToHalfStep
import com.example.ui.theme.CrackTealGlow
import com.example.ui.theme.ElectricYuzu
import com.example.ui.theme.SmokedSlateBorder
import com.example.ui.theme.ToastedMango
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun FlavorRadarChart(
    primaryDna: FlavorDna,
    modifier: Modifier = Modifier,
    comparisonDna: FlavorDna? = null,
    primaryColor: Color = ElectricYuzu,
    comparisonColor: Color = ToastedMango
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(
            modifier = Modifier
                .size(210.dp)
                .padding(8.dp)
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = (minOf(size.width, size.height) / 2f) * 0.84f
            val axisCount = 5
            val angleStep = (2.0 * PI / axisCount).toFloat()
            val startAngle = (-PI / 2.0).toFloat()

            // Concentric pentagon grid rings
            for (ring in 1..4) {
                val r = radius * (ring / 4f)
                val ringPath = Path()
                for (i in 0 until axisCount) {
                    val angle = startAngle + i * angleStep
                    val x = center.x + r * cos(angle)
                    val y = center.y + r * sin(angle)
                    if (i == 0) ringPath.moveTo(x, y) else ringPath.lineTo(x, y)
                }
                ringPath.close()
                drawPath(
                    path = ringPath,
                    color = SmokedSlateBorder,
                    style = Stroke(width = 2f)
                )
            }

            // Spokes
            for (i in 0 until axisCount) {
                val angle = startAngle + i * angleStep
                val end = Offset(
                    center.x + radius * cos(angle),
                    center.y + radius * sin(angle)
                )
                drawLine(
                    color = SmokedSlateBorder,
                    start = center,
                    end = end,
                    strokeWidth = 2f
                )
            }

            // Optional comparison Taste Twin polygon
            if (comparisonDna != null) {
                val compVals = comparisonDna.asList()
                val compPath = Path()
                compVals.forEachIndexed { idx, score ->
                    val angle = startAngle + idx * angleStep
                    val r = radius * (score / 10.0).toFloat().coerceIn(0.1f, 1f)
                    val pt = Offset(center.x + r * cos(angle), center.y + r * sin(angle))
                    if (idx == 0) compPath.moveTo(pt.x, pt.y) else compPath.lineTo(pt.x, pt.y)
                }
                compPath.close()
                drawPath(compPath, color = comparisonColor.copy(alpha = 0.22f))
                drawPath(compPath, color = comparisonColor, style = Stroke(width = 4f))
            }

            // Primary Flavor DNA polygon
            val primaryVals = primaryDna.asList()
            val primaryPath = Path()
            val vertices = mutableListOf<Offset>()
            primaryVals.forEachIndexed { idx, score ->
                val angle = startAngle + idx * angleStep
                val r = radius * (score / 10.0).toFloat().coerceIn(0.1f, 1f)
                val pt = Offset(center.x + r * cos(angle), center.y + r * sin(angle))
                vertices.add(pt)
                if (idx == 0) primaryPath.moveTo(pt.x, pt.y) else primaryPath.lineTo(pt.x, pt.y)
            }
            primaryPath.close()
            drawPath(primaryPath, color = primaryColor.copy(alpha = 0.28f))
            drawPath(primaryPath, color = primaryColor, style = Stroke(width = 5f))

            vertices.forEach { pt ->
                drawCircle(color = primaryColor, radius = 7f, center = pt)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Compact numeric legend row for all 5 axes
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            val values = primaryDna.asList()
            FlavorDna.AXIS_LABELS.forEachIndexed { idx, axisLabel ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = axisLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatScore(values[idx]),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (values[idx] >= 7.5) ElectricYuzu else ToastedMango
                    )
                }
            }
        }

        if (comparisonDna != null) {
            Spacer(modifier = Modifier.height(8.dp))
            val matchPct = primaryDna.tasteTwinMatchPercent(comparisonDna)
            Surface(
                color = CrackTealGlow.copy(alpha = 0.14f),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = "Taste Twin Overlap: $matchPct% Match",
                    style = MaterialTheme.typography.labelMedium,
                    color = CrackTealGlow,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
fun FlavorDnaSliders(
    flavorDna: FlavorDna,
    onFlavorChanged: (FlavorDna) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val items = listOf(
        Triple("Umami", flavorDna.umami) { v: Double -> onFlavorChanged(flavorDna.copy(umami = v)) },
        Triple("Heat / Spice", flavorDna.heat) { v: Double -> onFlavorChanged(flavorDna.copy(heat = v)) },
        Triple("Acid / Bright", flavorDna.acid) { v: Double -> onFlavorChanged(flavorDna.copy(acid = v)) },
        Triple("Sweet", flavorDna.sweet) { v: Double -> onFlavorChanged(flavorDna.copy(sweet = v)) },
        Triple("Crunch / Texture", flavorDna.crunch) { v: Double -> onFlavorChanged(flavorDna.copy(crunch = v)) }
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { (label, value, updater) ->
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${formatScore(value)}/10",
                        style = MaterialTheme.typography.labelLarge,
                        color = ToastedMango
                    )
                }
                Slider(
                    value = value.toFloat(),
                    onValueChange = { raw ->
                        val snapped = snapToHalfStep(raw)
                        if (snapped != value) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            updater(snapped)
                        }
                    },
                    valueRange = 1f..10f,
                    steps = 17,
                    colors = SliderDefaults.colors(
                        thumbColor = ToastedMango,
                        activeTrackColor = ToastedMango,
                        inactiveTrackColor = SmokedSlateBorder
                    )
                )
            }
        }
    }
}
