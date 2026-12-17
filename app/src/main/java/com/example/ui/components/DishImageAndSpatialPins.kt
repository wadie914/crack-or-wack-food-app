package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.DishMediaResolver
import com.example.data.model.SpatialPin
import com.example.ui.theme.CharredUbeDeep
import com.example.ui.theme.CrackTealGlow
import com.example.ui.theme.ElectricYuzu
import com.example.ui.theme.HotDragonfruit
import com.example.ui.theme.RicePaper
import com.example.ui.theme.SmokedSlate
import com.example.ui.theme.SmokedSlateBorder
import java.io.File
import kotlin.math.roundToInt

@Composable
fun DishPhotoImage(
    photoRef: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val drawableRes = DishMediaResolver.drawableForKey(photoRef)
    when {
        drawableRes != null -> {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = modifier
            )
        }
        photoRef.startsWith("http") || photoRef.startsWith("content://") -> {
            AsyncImage(
                model = photoRef,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = modifier
            )
        }
        photoRef.isNotBlank() -> {
            val file = remember(photoRef) { File(photoRef.removePrefix("file://")) }
            if (file.exists()) {
                AsyncImage(
                    model = file,
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                    modifier = modifier
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_dish_scallops_1797517155330),
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                    modifier = modifier
                )
            }
        }
        else -> {
            Image(
                painter = painterResource(id = R.drawable.img_dish_scallops_1797517155330),
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = modifier
            )
        }
    }
}

@Composable
fun InteractivePlateCanvas(
    photoRefs: List<String>,
    pins: List<SpatialPin>,
    modifier: Modifier = Modifier,
    is3dTurntable: Boolean = false,
    onTapAddPin: ((Double, Double) -> Unit)? = null,
    overlayBottomStart: @Composable () -> Unit = {}
) {
    val safeRefs = photoRefs.ifEmpty { listOf("drawable:scallops") }
    var activeFrameIdx by remember(safeRefs) { mutableIntStateOf(0) }
    val activeRef = safeRefs[activeFrameIdx.coerceIn(0, safeRefs.lastIndex)]
    val angleDeg = if (safeRefs.size > 1) ((activeFrameIdx.toFloat() / safeRefs.size.toFloat()) * 360f).roundToInt() else 0

    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(SmokedSlate)
                .then(
                    if (onTapAddPin != null) {
                        Modifier.pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val nx = (offset.x / size.width.toFloat()).toDouble().coerceIn(0.08, 0.92)
                                val ny = (offset.y / size.height.toFloat()).toDouble().coerceIn(0.08, 0.92)
                                onTapAddPin(nx, ny)
                            }
                        }
                    } else Modifier
                )
        ) {
            val boxW = constraints.maxWidth
            val boxH = constraints.maxHeight

            DishPhotoImage(
                photoRef = activeRef,
                contentDescription = "Dish photo",
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (is3dTurntable && safeRefs.size == 1) {
                            rotationY = (angleDeg - 180f) * 0.05f
                        }
                    }
            )

            // Subtle bottom gradient scrim for badges
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, CharredUbeDeep.copy(alpha = 0.82f))
                        )
                    )
            )

            // Spatial Tasting Pins
            pins.forEach { pin ->
                val isCrack = pin.verdict != "WACK"
                val pinBg = if (isCrack) ElectricYuzu else HotDragonfruit
                val pinFg = if (isCrack) CharredUbeDeep else RicePaper
                val px = (pin.x * boxW).roundToInt().coerceIn(24, (boxW - 180).coerceAtLeast(24))
                val py = (pin.y * boxH).roundToInt().coerceIn(16, (boxH - 56).coerceAtLeast(16))

                Surface(
                    color = pinBg,
                    shape = RoundedCornerShape(50),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .offset { IntOffset(px, py) }
                        .border(1.5.dp, CharredUbeDeep, RoundedCornerShape(50))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isCrack) Icons.Default.ThumbUp else Icons.Default.ThumbDown,
                            contentDescription = pin.verdict,
                            tint = pinFg,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = pin.label.take(24),
                            style = MaterialTheme.typography.labelSmall,
                            color = pinFg
                        )
                    }
                }
            }

            if (is3dTurntable || safeRefs.size > 1) {
                Surface(
                    color = CharredUbeDeep.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.RotateRight,
                            contentDescription = "3D Plate Orbit",
                            tint = CrackTealGlow,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "360° · ${angleDeg}° (${activeFrameIdx + 1}/${safeRefs.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = RicePaper
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
            ) {
                overlayBottomStart()
            }
        }

        if (safeRefs.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Orbit",
                    style = MaterialTheme.typography.labelSmall,
                    color = CrackTealGlow
                )
                Slider(
                    value = activeFrameIdx.toFloat(),
                    onValueChange = { activeFrameIdx = it.roundToInt().coerceIn(0, safeRefs.lastIndex) },
                    valueRange = 0f..safeRefs.lastIndex.toFloat(),
                    steps = (safeRefs.size - 2).coerceAtLeast(0),
                    colors = SliderDefaults.colors(
                        thumbColor = CrackTealGlow,
                        activeTrackColor = CrackTealGlow,
                        inactiveTrackColor = SmokedSlateBorder
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
