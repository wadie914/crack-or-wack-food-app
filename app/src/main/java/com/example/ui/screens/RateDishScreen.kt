package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.media.ExifScrubber
import com.example.data.model.DishMediaResolver
import com.example.data.model.LocationPrivacyMode
import com.example.data.model.ReviewVisibility
import com.example.data.model.VerdictType
import com.example.data.model.formatScore
import com.example.ui.components.DishPhotoImage
import com.example.ui.components.FlavorDnaSliders
import com.example.ui.components.GranularRatingSliders
import com.example.ui.components.InteractivePlateCanvas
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
import com.example.ui.viewmodel.ReviewDraftState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RateDishScreen(
    draft: ReviewDraftState,
    isGuestPreview: Boolean,
    onUpdateDishName: (String) -> Unit,
    onUpdateGranularScores: (com.example.data.model.GranularScores) -> Unit,
    onUpdateFlavorDna: (com.example.data.model.FlavorDna) -> Unit,
    onSetManualVerdict: (VerdictType?) -> Unit,
    onUpdateNotes: (String) -> Unit,
    onUpdateVisibility: (ReviewVisibility) -> Unit,
    onUpdateLocationMode: (LocationPrivacyMode) -> Unit,
    onSetAnonymous: (Boolean) -> Unit,
    onToggleTag: (String) -> Unit,
    onAddPhotoPath: (String) -> Unit,
    onRemovePhotoPath: (String) -> Unit = {},
    onClearMotionScan: () -> Unit = {},
    onSelectPrimaryPhoto: (String) -> Unit = {},
    onToggleRestaurantProfilePhoto: (String) -> Unit = {},
    onFetchVenuePhotos: () -> Unit = {},
    onAddSpatialPin: (Double, Double, String, String) -> Unit,
    onRemoveSpatialPin: (Int) -> Unit,
    onOpen3dScanner: () -> Unit,
    onOpenMultiPhotoCamera: () -> Unit = onOpen3dScanner,
    onDetectNearbyPlaces: () -> Unit,
    onSearchPlaces: (String) -> Unit,
    onSelectVenue: (com.example.data.model.VenuePlace) -> Unit,
    onUpdateManualVenue: (String, String, String) -> Unit,
    onAnalyzePhotoWithGemini: (android.graphics.Bitmap) -> Unit,
    onSubmit: () -> Unit,
    onRequestSignIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingPinCoords by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var pinLabelDraft by remember { mutableStateOf("") }
    var pinVerdictDraft by remember { mutableStateOf("CRACK") }
    var placeSearchQuery by remember { mutableStateOf("") }
    var showFlavorSliders by remember { mutableStateOf(false) }

    var isProcessingPhotos by remember { mutableStateOf(false) }
    var photoStatusMessage by remember { mutableStateOf<String?>(null) }
    var photoErrorMessage by remember { mutableStateOf<String?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    // 1-tap Camera capture via FileProvider + automatic EXIF/GPS scrubbing
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val rawFile = pendingCameraFile
        pendingCameraFile = null
        if (success && rawFile != null) {
            scope.launch {
                isProcessingPhotos = true
                photoErrorMessage = null
                val scrubbed = ExifScrubber.scrubCameraFile(context, rawFile, prefix = "dish")
                isProcessingPhotos = false
                if (scrubbed != null) {
                    onAddPhotoPath(scrubbed.absolutePath)
                    photoStatusMessage = "Photo captured & added to your rating"
                } else {
                    photoErrorMessage = "Could not process the captured photo. Please try again."
                }
            }
        } else {
            runCatching { rawFile?.delete() }
        }
    }

    fun launchCameraCapture() {
        photoErrorMessage = null
        runCatching {
            val (tempFile, uri) = ExifScrubber.createTempCameraCaptureTarget(context)
            pendingCameraFile = tempFile
            takePictureLauncher.launch(uri)
        }.onFailure { err ->
            pendingCameraFile = null
            photoErrorMessage = err.localizedMessage ?: "Unable to open camera on this device."
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            photoErrorMessage = "Camera permission is needed to take a dish or restaurant photo."
        }
    }

    // Zero-permission Android Photo Picker (up to 8 images) with ImageDecoder + EXIF/GPS scrubbing
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                isProcessingPhotos = true
                photoErrorMessage = null
                photoStatusMessage = null
                var addedCount = 0
                uris.forEach { uri ->
                    val scrubbed = ExifScrubber.scrubAndCopyUri(context, uri, prefix = "dish")
                    if (scrubbed != null) {
                        onAddPhotoPath(scrubbed.absolutePath)
                        addedCount++
                    }
                }
                isProcessingPhotos = false
                if (addedCount > 0) {
                    photoStatusMessage = if (addedCount == 1) {
                        "1 photo added (GPS/EXIF stripped)"
                    } else {
                        "$addedCount photos added (GPS/EXIF stripped)"
                    }
                } else {
                    photoErrorMessage = "Could not import the selected image. Try another photo format."
                }
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            onDetectNearbyPlaces()
        }
    }

    val composite = draft.compositeScore
    val effectiveVerdict = draft.effectiveVerdict
    val accent = when (effectiveVerdict) {
        VerdictType.CRACK -> ElectricYuzu
        VerdictType.MID -> ToastedMango
        VerdictType.WACK -> HotDragonfruit
    }
    val onAccent = if (effectiveVerdict == VerdictType.WACK) RicePaper else CharredUbeDeep
    val attachedPhotos = draft.attachedPhotos
    val previewRefs = draft.activePreviewRefs

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(CharredUbe),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Top Dish / Restaurant Photo Preview + Tap-to-Drop Spatial Tasting Pins + Live Verdict Stamp
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InteractivePlateCanvas(
                    photoRefs = previewRefs,
                    pins = draft.spatialPins,
                    is3dTurntable = draft.scanFrameRefs.size > 1,
                    onTapAddPin = { x, y ->
                        pendingPinCoords = x to y
                        pinLabelDraft = ""
                        pinVerdictDraft = "CRACK"
                    },
                    overlayBottomStart = {
                        Surface(
                            color = accent,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("live_verdict_badge")
                        ) {
                            Text(
                                text = "${effectiveVerdict.name} ${formatScore(composite)}/10",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = onAccent,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                )
                Text(
                    text = when {
                        draft.hasMotionLoop -> "360° Plate Motion active · Drag across the photo to spin or tap anywhere to drop Spatial Tasting Pins"
                        attachedPhotos.isEmpty() && draft.restaurantProfilePhotos.isNotEmpty() ->
                            "Showing restaurant profile photo · Add your own food photos or 360° plate motion below"
                        else -> "Tap anywhere on the photo to drop a Crack/Wack Spatial Tasting Pin · EXIF & GPS scrubbed automatically"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = SesameMist
                )
            }
        }

        // 2. Dish & Restaurant Photo + 360° Motion Capture Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SmokedSlate),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SmokedSlateBorder, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Food Photos & 360° Plate Motion",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = RicePaper
                        )
                        Text(
                            text = buildString {
                                append("${attachedPhotos.size}/8 photos")
                                if (draft.hasMotionLoop) append(" · 360° (${draft.scanFrameRefs.size})")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (attachedPhotos.isNotEmpty() || draft.hasMotionLoop) CrackTealGlow else SesameMist
                        )
                    }

                    // Featured 360° Around-the-Plate Motion Capture CTA
                    Button(
                        onClick = onOpen3dScanner,
                        enabled = !isProcessingPhotos,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CrackTealGlow,
                            contentColor = CharredUbeDeep
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("launch_3d_scan_button")
                    ) {
                        Icon(Icons.Default.RotateRight, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = if (draft.hasMotionLoop) {
                                "Re-Record 360° Motion Around Plate"
                            } else {
                                "360° Motion Camera (Go Around Plate)"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                        )
                    }

                    // Primary 1-tap Camera & Multi-Photo Gallery Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    launchCameraCapture()
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            enabled = !isProcessingPhotos,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricYuzu,
                                contentColor = CharredUbeDeep
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("take_dish_photo_button")
                        ) {
                            Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Take Photo", style = MaterialTheme.typography.labelLarge)
                        }

                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isProcessingPhotos,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("pick_dish_photos_button")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = RicePaper, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Multiple Photos", color = RicePaper, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    // Secondary Row: Multi-Shot Burst Camera & Gemini AI Dish Scan
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenMultiPhotoCamera,
                            enabled = !isProcessingPhotos,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("launch_multi_photo_cam_button")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = CrackTealGlow, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Multi-Shot Cam", color = CrackTealGlow, style = MaterialTheme.typography.labelMedium)
                        }

                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val activeRef = previewRefs.firstOrNull().orEmpty()
                                    val bitmap = withContext(Dispatchers.IO) {
                                        decodeRefToBitmap(context, activeRef)
                                    }
                                    if (bitmap != null) {
                                        onAnalyzePhotoWithGemini(bitmap)
                                    } else {
                                        photoErrorMessage = "Add a photo first to run AI Dish Scan."
                                    }
                                }
                            },
                            enabled = !draft.aiAnalyzing && !isProcessingPhotos,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("gemini_analyze_plate_button")
                        ) {
                            if (draft.aiAnalyzing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = ElectricYuzu,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = ElectricYuzu, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("AI Scan", color = ElectricYuzu, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    // Active 360° Plate Motion indicator pill with quick remove
                    if (draft.hasMotionLoop) {
                        Surface(
                            color = CrackTealGlow.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, CrackTealGlow.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                .testTag("active_motion_loop_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.RotateRight,
                                        contentDescription = null,
                                        tint = CrackTealGlow,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "360° Plate Motion attached (${draft.scanFrameRefs.size} frames)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = RicePaper
                                    )
                                }
                                TextButton(onClick = onClearMotionScan) {
                                    Text("Remove", color = HotDragonfruit, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    // Processing / Status / Error Feedback
                    if (isProcessingPhotos) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = ElectricYuzu,
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "Processing photo & stripping GPS/EXIF...",
                                style = MaterialTheme.typography.bodySmall,
                                color = ElectricYuzu
                            )
                        }
                    } else if (!photoErrorMessage.isNullOrBlank()) {
                        Text(
                            text = photoErrorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = HotDragonfruit
                        )
                    } else if (!photoStatusMessage.isNullOrBlank()) {
                        Text(
                            text = photoStatusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = CrackTealGlow
                        )
                    }

                    // Attached Photos Thumbnail Strip with Cover selector & Remove button
                    if (attachedPhotos.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("attached_photos_strip")
                        ) {
                            itemsIndexed(attachedPhotos, key = { idx, ref -> "${idx}_$ref" }) { index, ref ->
                                val isCover = index == 0
                                Box(
                                    modifier = Modifier
                                        .size(76.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .border(
                                            width = if (isCover) 2.dp else 1.dp,
                                            color = if (isCover) ElectricYuzu else SmokedSlateBorder,
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable { onSelectPrimaryPhoto(ref) }
                                ) {
                                    DishPhotoImage(
                                        photoRef = ref,
                                        contentDescription = "Attached photo ${index + 1}",
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (isCover) {
                                        Surface(
                                            color = ElectricYuzu,
                                            shape = RoundedCornerShape(bottomEnd = 8.dp),
                                            modifier = Modifier.align(Alignment.TopStart)
                                        ) {
                                            Text(
                                                text = "COVER",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                color = CharredUbeDeep,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .minimumInteractiveComponentSize()
                                            .padding(3.dp)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(CharredUbeDeep.copy(alpha = 0.85f))
                                            .clickable { onRemovePhotoPath(ref) }
                                            .testTag("remove_photo_button_$index")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove photo",
                                            tint = RicePaper,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }

                            if (attachedPhotos.size < 8) {
                                item {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(76.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(CharredUbeDeep)
                                            .border(1.dp, CrackTealGlow.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                            .clickable {
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            }
                                            .testTag("add_more_photos_tile")
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(
                                                imageVector = Icons.Default.AddPhotoAlternate,
                                                contentDescription = "Add more photos",
                                                tint = CrackTealGlow,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Text(
                                                text = "Add",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CrackTealGlow
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Gemini Recognition Result or Error Banner
        if (draft.aiRecognition != null || draft.aiError != null) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = SmokedSlate),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (draft.aiError != null) HotDragonfruit else CrackTealGlow.copy(alpha = 0.6f),
                            RoundedCornerShape(18.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (draft.aiError != null) {
                            Text(
                                text = "Gemini Scan Error: ${draft.aiError}",
                                style = MaterialTheme.typography.bodySmall,
                                color = HotDragonfruit
                            )
                        } else if (draft.aiRecognition != null) {
                            Text(
                                text = "Gemini Identified: ${draft.aiRecognition.dishName} (${draft.aiRecognition.cuisineTag})",
                                style = MaterialTheme.typography.labelLarge,
                                color = ElectricYuzu
                            )
                            Text(
                                text = draft.aiRecognition.tastingHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = RicePaper
                            )
                            if (draft.aiRecognition.ingredients.isNotEmpty()) {
                                Text(
                                    text = "Detected: ${draft.aiRecognition.ingredients.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SesameMist
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Granular Rating Sliders
        item {
            GranularRatingSliders(
                scores = draft.granularScores,
                onScoresChanged = onUpdateGranularScores
            )
        }

        // Optional Manual Verdict Override Pill Row
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SmokedSlate),
                modifier = Modifier.fillMaxWidth()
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
                        Text(
                            text = "Verdict Stamp (Auto: ${VerdictType.fromCompositeScore(composite).name})",
                            style = MaterialTheme.typography.titleSmall,
                            color = RicePaper
                        )
                        if (draft.manualVerdictOverride != null) {
                            TextButton(onClick = { onSetManualVerdict(null) }) {
                                Text("Reset Auto", color = SesameMist, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VerdictType.entries.forEach { v ->
                            val selected = effectiveVerdict == v
                            val vColor = when (v) {
                                VerdictType.CRACK -> ElectricYuzu
                                VerdictType.MID -> ToastedMango
                                VerdictType.WACK -> HotDragonfruit
                            }
                            Surface(
                                color = if (selected) vColor else CharredUbeDeep,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onSetManualVerdict(v) }
                                    .testTag("verdict_override_${v.name.lowercase()}")
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = v.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected && v != VerdictType.WACK) CharredUbeDeep else if (selected) RicePaper else vColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Dish / Restaurant Name & Tasting Notes + Spatial Pins Summary
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SmokedSlate),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = draft.dishName,
                        onValueChange = onUpdateDishName,
                        label = { Text("Dish Name (or blank to rate restaurant)") },
                        placeholder = { Text("e.g. Brown-Butter Scallops or Overall Vibe") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dish_name_input")
                    )

                    OutlinedTextField(
                        value = draft.notes,
                        onValueChange = onUpdateNotes,
                        label = { Text("Tasting Verdict Notes") },
                        placeholder = { Text("What made this dish or restaurant pure Crack or straight Wack?") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dish_notes_input")
                    )

                    if (draft.spatialPins.isNotEmpty()) {
                        Text(
                            text = "Spatial Bite Pins (${draft.spatialPins.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = RicePaper
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            draft.spatialPins.forEachIndexed { idx, pin ->
                                val isCrack = pin.verdict != "WACK"
                                Surface(
                                    color = if (isCrack) ElectricYuzu.copy(alpha = 0.16f) else HotDragonfruit.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${pin.label} (${pin.verdict})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isCrack) ElectricYuzu else HotDragonfruit
                                        )
                                        IconButton(onClick = { onRemoveSpatialPin(idx) }) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remove pin",
                                                tint = SesameMist,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Google Places Venue Pin + Existing Restaurant Profile Photos (1-2 Google Profile Photos)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SmokedSlate),
                modifier = Modifier.fillMaxWidth()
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Place, contentDescription = null, tint = ElectricYuzu)
                            Text("Restaurant & Google Profile", style = MaterialTheme.typography.titleMedium, color = RicePaper)
                        }
                        OutlinedButton(
                            onClick = {
                                val fineGranted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.ACCESS_FINE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED
                                val coarseGranted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED
                                if (fineGranted || coarseGranted) {
                                    onDetectNearbyPlaces()
                                } else {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                            },
                            enabled = !draft.isSearchingPlaces,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("detect_venue_gps_button")
                        ) {
                            Icon(Icons.Default.MyLocation, contentDescription = null, tint = CrackTealGlow, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(if (draft.isSearchingPlaces) "Locating..." else "Auto-Detect", color = CrackTealGlow, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    // Places Autocomplete / Search row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = placeSearchQuery,
                            onValueChange = { placeSearchQuery = it },
                            label = { Text("Search existing restaurant") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onSearchPlaces(placeSearchQuery) },
                            enabled = !draft.isSearchingPlaces && placeSearchQuery.isNotBlank(),
                            modifier = Modifier
                                .background(CharredUbeDeep, RoundedCornerShape(14.dp))
                                .testTag("places_search_button")
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Search venue", tint = ElectricYuzu)
                        }
                    }

                    draft.placesNotice?.let { notice ->
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.bodySmall,
                            color = ToastedMango
                        )
                    }

                    if (draft.nearbyVenues.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            draft.nearbyVenues.take(4).forEach { place ->
                                val isChosen = draft.venue.placeId == place.placeId && place.placeId.isNotBlank()
                                Surface(
                                    color = if (isChosen) ElectricYuzu.copy(alpha = 0.16f) else CharredUbeDeep,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSelectVenue(place) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        val thumb = place.photoUrls.firstOrNull()
                                        if (!thumb.isNullOrBlank()) {
                                            DishPhotoImage(
                                                photoRef = thumb,
                                                contentDescription = place.name,
                                                modifier = Modifier
                                                    .size(46.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = place.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (isChosen) ElectricYuzu else RicePaper,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = place.address.ifBlank { place.neighborhood },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SesameMist,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Existing Restaurant Google Profile Photos (up to 2)
                    if (draft.venue.name.isNotBlank() || draft.restaurantProfilePhotos.isNotEmpty()) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(CharredUbeDeep)
                                .border(1.dp, SmokedSlateBorder, RoundedCornerShape(14.dp))
                                .padding(12.dp)
                                .testTag("restaurant_profile_photos_section")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Google Profile Photos",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = ElectricYuzu
                                    )
                                    Text(
                                        text = if (draft.venue.name.isNotBlank()) {
                                            "Official photos for ${draft.venue.name}"
                                        } else {
                                            "Photos from restaurant profile"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SesameMist,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (draft.isLoadingVenuePhotos) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = CrackTealGlow,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    TextButton(
                                        onClick = onFetchVenuePhotos,
                                        modifier = Modifier.testTag("fetch_restaurant_profile_photos_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Load restaurant photos",
                                            tint = CrackTealGlow,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.size(4.dp))
                                        Text(
                                            text = if (draft.restaurantProfilePhotos.isEmpty()) "Load" else "Refresh",
                                            color = CrackTealGlow,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }

                            if (draft.restaurantProfilePhotos.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    draft.restaurantProfilePhotos.take(2).forEachIndexed { idx, photoUrl ->
                                        val isAttached = photoUrl in attachedPhotos
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(106.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .border(
                                                    width = if (isAttached) 2.dp else 1.dp,
                                                    color = if (isAttached) ElectricYuzu else SmokedSlateBorder,
                                                    shape = RoundedCornerShape(14.dp)
                                                )
                                                .clickable { onToggleRestaurantProfilePhoto(photoUrl) }
                                                .testTag("google_profile_photo_$idx")
                                        ) {
                                            DishPhotoImage(
                                                photoRef = photoUrl,
                                                contentDescription = "${draft.venue.name} Google Profile photo ${idx + 1}",
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(44.dp)
                                                    .align(Alignment.BottomCenter)
                                                    .background(
                                                        Brush.verticalGradient(
                                                            listOf(Color.Transparent, CharredUbeDeep.copy(alpha = 0.88f))
                                                        )
                                                    )
                                            )
                                            Surface(
                                                color = if (isAttached) ElectricYuzu else CharredUbeDeep.copy(alpha = 0.85f),
                                                shape = RoundedCornerShape(50),
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(6.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    if (isAttached) {
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = null,
                                                            tint = CharredUbeDeep,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = if (isAttached) "Added" else "Use Photo",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = if (isAttached) CharredUbeDeep else RicePaper
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            } else if (!draft.isLoadingVenuePhotos) {
                                Text(
                                    text = "Tap Load to pull 1–2 profile photos for this restaurant, or attach your own above.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SesameMist
                                )
                            }
                        }
                    }

                    // Location Privacy Mode selector
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LocationPrivacyMode.entries.forEach { mode ->
                            FilterChip(
                                selected = draft.locationMode == mode,
                                onClick = { onUpdateLocationMode(mode) },
                                label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CrackTealGlow,
                                    selectedLabelColor = CharredUbeDeep
                                )
                            )
                        }
                    }

                    if (draft.locationMode != LocationPrivacyMode.HIDDEN) {
                        OutlinedTextField(
                            value = draft.venue.name,
                            onValueChange = { onUpdateManualVenue(it, draft.venue.address, draft.venue.neighborhood) },
                            label = { Text("Restaurant / Venue Name") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("venue_name_input")
                        )
                        OutlinedTextField(
                            value = draft.venue.neighborhood,
                            onValueChange = { onUpdateManualVenue(draft.venue.name, draft.venue.address, it) },
                            label = { Text("Neighborhood / City") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // 6. 5-Axis Flavor DNA Fine-Tuning (expandable) + Viral Tags + Privacy Controls
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SmokedSlate),
                modifier = Modifier.fillMaxWidth()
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
                        Text("5-Axis Flavor DNA Profile", style = MaterialTheme.typography.titleMedium, color = RicePaper)
                        TextButton(onClick = { showFlavorSliders = !showFlavorSliders }) {
                            Text(if (showFlavorSliders) "Hide" else "Customize", color = ToastedMango)
                        }
                    }
                    if (showFlavorSliders) {
                        FlavorDnaSliders(
                            flavorDna = draft.flavorDna,
                            onFlavorChanged = onUpdateFlavorDna
                        )
                    }

                    Text("Viral Flavor Tags", style = MaterialTheme.typography.titleSmall, color = RicePaper)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DishMediaResolver.TRENDING_TAGS.forEach { tag ->
                            val selected = tag in draft.selectedTags
                            FilterChip(
                                selected = selected,
                                onClick = { onToggleTag(tag) },
                                label = { Text(tag, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ToastedMango,
                                    selectedLabelColor = CharredUbeDeep
                                )
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = CrackTealGlow, modifier = Modifier.size(18.dp))
                        Text("Post Privacy & Identity", style = MaterialTheme.typography.titleSmall, color = RicePaper)
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ReviewVisibility.entries.forEach { vis ->
                            FilterChip(
                                selected = draft.visibility == vis,
                                onClick = { onUpdateVisibility(vis) },
                                label = { Text(vis.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricYuzu,
                                    selectedLabelColor = CharredUbeDeep
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Anonymous Critique", style = MaterialTheme.typography.titleSmall, color = RicePaper)
                            Text("Hide your real name & avatar on this dish review", style = MaterialTheme.typography.bodySmall, color = SesameMist)
                        }
                        Switch(
                            checked = draft.anonymousCritique,
                            onCheckedChange = onSetAnonymous,
                            colors = SwitchDefaults.colors(checkedThumbColor = CharredUbeDeep, checkedTrackColor = ElectricYuzu)
                        )
                    }
                }
            }
        }

        // Submit Error & Publish Verdict CTA
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                draft.submitError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = HotDragonfruit
                    )
                }

                Button(
                    onClick = if (isGuestPreview) onRequestSignIn else onSubmit,
                    enabled = !draft.isSubmitting,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = onAccent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("publish_verdict_button")
                ) {
                    if (draft.isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = onAccent,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Text(
                            text = if (isGuestPreview) {
                                "Sign In with Google to Publish"
                            } else {
                                "Drop ${effectiveVerdict.name} Verdict (${formatScore(composite)}/10)"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(72.dp))
            }
        }
    }

    // Spatial Tasting Pin Dialog
    val pinCoords = pendingPinCoords
    if (pinCoords != null) {
        AlertDialog(
            onDismissRequest = { pendingPinCoords = null },
            containerColor = SmokedSlate,
            title = { Text("Drop Spatial Tasting Pin", color = RicePaper) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = pinLabelDraft,
                        onValueChange = { pinLabelDraft = it.take(80) },
                        label = { Text("Bite callout") },
                        placeholder = { Text("e.g. Crispy skin = Crack") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = pinVerdictDraft == "CRACK",
                            onClick = { pinVerdictDraft = "CRACK" },
                            label = { Text("CRACK Bite") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricYuzu,
                                selectedLabelColor = CharredUbeDeep
                            )
                        )
                        FilterChip(
                            selected = pinVerdictDraft == "WACK",
                            onClick = { pinVerdictDraft = "WACK" },
                            label = { Text("WACK Bite") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = HotDragonfruit,
                                selectedLabelColor = RicePaper
                            )
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pinLabelDraft.isNotBlank()) {
                            onAddSpatialPin(pinCoords.first, pinCoords.second, pinLabelDraft, pinVerdictDraft)
                        }
                        pendingPinCoords = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricYuzu, contentColor = CharredUbeDeep)
                ) {
                    Text("Drop Pin")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPinCoords = null }) {
                    Text("Cancel", color = SesameMist)
                }
            }
        )
    }
}

private fun decodeRefToBitmap(context: android.content.Context, activeRef: String): android.graphics.Bitmap? {
    val drawableId = DishMediaResolver.drawableForKey(activeRef)
    return when {
        drawableId != null -> BitmapFactory.decodeResource(context.resources, drawableId)
        activeRef.startsWith("http://") || activeRef.startsWith("https://") -> runCatching {
            val conn = (URL(activeRef).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("User-Agent", "CrackOrWackAndroid/5.0 (food-discovery-map)")
            }
            conn.inputStream.use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
        activeRef.isNotBlank() -> {
            val file = File(activeRef.removePrefix("file://"))
            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
        }
        else -> null
    }
}
