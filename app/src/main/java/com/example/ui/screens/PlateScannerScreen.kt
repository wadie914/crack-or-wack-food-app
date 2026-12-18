package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.media.ExifScrubber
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.UUID
import kotlin.coroutines.resume

private const val SCAN_TAG = "PlateScannerScreen"
private const val MOTION_TARGET_FRAMES = 12
private const val MULTI_PHOTO_MAX = 8

enum class PlateCaptureMode(val label: String) {
    MOTION_360("360° Motion Sweep"),
    MULTI_PHOTO("Multi-Photo")
}

@Composable
fun PlateScannerScreen(
    initialMode: PlateCaptureMode = PlateCaptureMode.MOTION_360,
    onScanComplete: (frames: List<String>, isMotionLoop: Boolean) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var captureMode by remember(initialMode) { mutableStateOf(initialMode) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDenied by remember { mutableStateOf(false) }
    var captureError by remember { mutableStateOf<String?>(null) }
    var isCapturingFrame by remember { mutableStateOf(false) }
    var isRecordingMotion by remember { mutableStateOf(false) }
    var motionJob by remember { mutableStateOf<Job?>(null) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    val capturedFrames = remember { mutableStateListOf<String>() }

    BackHandler {
        motionJob?.cancel()
        isRecordingMotion = false
        onClose()
    }

    DisposableEffect(lifecycleOwner) {
        onDispose {
            motionJob?.cancel()
            runCatching { cameraProviderRef?.unbindAll() }
        }
    }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        permissionDenied = !granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    suspend fun captureSingleCleanFrame(isMotion: Boolean): String? {
        val dir = File(context.filesDir, "dish_media").apply { mkdirs() }
        val rawFile = File(dir, "raw_orbit_${UUID.randomUUID().toString().take(8)}.jpg")
        val outputOptions = ImageCapture.OutputFileOptions.Builder(rawFile).build()

        val saved = suspendCancellableCoroutine<Boolean> { cont ->
            imageCapture.takePicture(
                outputOptions,
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        if (cont.isActive) cont.resume(true)
                    }

                    override fun onError(exception: ImageCaptureException) {
                        Log.e(SCAN_TAG, "Frame capture failed", exception)
                        captureError = exception.localizedMessage ?: "Capture failed."
                        if (cont.isActive) cont.resume(false)
                    }
                }
            )
        }

        if (!saved) {
            runCatching { rawFile.delete() }
            return null
        }

        val cleanFile = ExifScrubber.scrubCameraFile(
            context = context,
            tempFile = rawFile,
            prefix = if (isMotion) "motion" else "dish",
            maxSide = if (isMotion) 960 else 1280
        )
        return cleanFile?.absolutePath
    }

    fun startMotionSweep() {
        if (isRecordingMotion) return
        captureError = null
        isRecordingMotion = true
        motionJob?.cancel()
        motionJob = scope.launch {
            try {
                while (isRecordingMotion && capturedFrames.size < MOTION_TARGET_FRAMES) {
                    isCapturingFrame = true
                    val path = captureSingleCleanFrame(isMotion = true)
                    isCapturingFrame = false
                    if (path != null) {
                        capturedFrames.add(path)
                    } else {
                        break
                    }
                    if (capturedFrames.size < MOTION_TARGET_FRAMES && isRecordingMotion) {
                        delay(160L)
                    }
                }
                isRecordingMotion = false
                if (capturedFrames.size >= MOTION_TARGET_FRAMES) {
                    onScanComplete(capturedFrames.toList(), true)
                }
            } finally {
                isCapturingFrame = false
                isRecordingMotion = false
            }
        }
    }

    fun stopMotionSweep() {
        isRecordingMotion = false
        motionJob?.cancel()
        motionJob = null
    }

    fun captureManualPhoto() {
        if (isCapturingFrame || capturedFrames.size >= MULTI_PHOTO_MAX) return
        captureError = null
        scope.launch {
            isCapturingFrame = true
            val path = captureSingleCleanFrame(isMotion = false)
            if (path != null) {
                capturedFrames.add(path)
            }
            isCapturingFrame = false
        }
    }

    val maxFrames = if (captureMode == PlateCaptureMode.MOTION_360) MOTION_TARGET_FRAMES else MULTI_PHOTO_MAX

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CharredUbe)
    ) {
        if (hasCameraPermission) {
            AndroidView(
                factory = { ctx ->
                    val previewView = PreviewView(ctx)
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        try {
                            val provider = cameraProviderFuture.get()
                            cameraProviderRef = provider
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            val selector = if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                                CameraSelector.DEFAULT_BACK_CAMERA
                            } else {
                                CameraSelector.DEFAULT_FRONT_CAMERA
                            }
                            provider.unbindAll()
                            provider.bindToLifecycle(
                                lifecycleOwner,
                                selector,
                                preview,
                                imageCapture
                            )
                        } catch (e: Exception) {
                            Log.e(SCAN_TAG, "CameraX bind failed", e)
                            captureError = "Camera unavailable on this device: ${e.localizedMessage}"
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = "Camera permission needed",
                    tint = ElectricYuzu,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Camera Access for Plate Motion & Photos",
                    style = MaterialTheme.typography.headlineSmall,
                    color = RicePaper
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (permissionDenied) {
                        "Camera permission was denied. Grant access or return to pick dish photos from your gallery."
                    } else {
                        "Move your camera smoothly around the plate for a 360° motion view, or snap multiple food photos. GPS EXIF is stripped automatically."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = SesameMist
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricYuzu, contentColor = CharredUbeDeep),
                    modifier = Modifier.testTag("grant_camera_button")
                ) {
                    Text("Enable Camera")
                }
            }
        }

        // On-screen 360-degree orbit ring guide (shown in 360 Motion Sweep mode)
        if (hasCameraPermission && captureMode == PlateCaptureMode.MOTION_360) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 110.dp)
                    .size(250.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 10.dp.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    drawArc(
                        color = SmokedSlateBorder.copy(alpha = 0.72f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx)
                    )
                    val progressSweep = (capturedFrames.size.toFloat() / MOTION_TARGET_FRAMES.toFloat()) * 360f
                    if (progressSweep > 0f) {
                        drawArc(
                            color = if (isRecordingMotion) ElectricYuzu else CrackTealGlow,
                            startAngle = -90f,
                            sweepAngle = progressSweep.coerceAtMost(360f),
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                }
                Surface(
                    color = CharredUbeDeep.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(50)
                ) {
                    val currentDeg = ((capturedFrames.size.toFloat() / MOTION_TARGET_FRAMES.toFloat()) * 360f).toInt()
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isRecordingMotion) Icons.Default.FiberManualRecord else Icons.Default.RotateRight,
                            contentDescription = "Orbit guide",
                            tint = if (isRecordingMotion) HotDragonfruit else CrackTealGlow,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when {
                                capturedFrames.size >= MOTION_TARGET_FRAMES -> "360° Motion Complete!"
                                isRecordingMotion -> "Walk slowly around plate · ${currentDeg}° (${capturedFrames.size}/$MOTION_TARGET_FRAMES)"
                                capturedFrames.isEmpty() -> "Center plate & tap Record to orbit"
                                else -> "Paused at ${currentDeg}° · Resume or Use"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = RicePaper
                        )
                    }
                }
            }
        }

        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    stopMotionSweep()
                    onClose()
                },
                modifier = Modifier
                    .background(CharredUbeDeep.copy(alpha = 0.75f), CircleShape)
                    .testTag("scanner_close_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Close camera",
                    tint = RicePaper
                )
            }
            Surface(
                color = CharredUbeDeep.copy(alpha = 0.80f),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = if (captureMode == PlateCaptureMode.MOTION_360) {
                        "360° PLATE MOTION · EXIF SCRUBBED"
                    } else {
                        "MULTI-PHOTO FOOD CAM · EXIF SCRUBBED"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricYuzu,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        // Bottom Capture Sheet
        Surface(
            color = SmokedSlate.copy(alpha = 0.96f),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Mode Switcher Pills: 360° Motion Sweep vs Multi-Photo
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlateCaptureMode.entries.forEach { mode ->
                        val selected = captureMode == mode
                        Surface(
                            color = if (selected) ElectricYuzu else CharredUbeDeep,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable(enabled = !isRecordingMotion) {
                                    if (captureMode != mode) {
                                        captureMode = mode
                                        capturedFrames.clear()
                                        captureError = null
                                    }
                                }
                                .testTag("scanner_mode_${mode.name.lowercase()}")
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Icon(
                                    imageVector = if (mode == PlateCaptureMode.MOTION_360) Icons.Default.RotateRight else Icons.Default.PhotoLibrary,
                                    contentDescription = null,
                                    tint = if (selected) CharredUbeDeep else RicePaper,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) CharredUbeDeep else RicePaper,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                captureError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = HotDragonfruit
                    )
                }

                // Live thumbnail strip of captured shots / motion frames
                if (capturedFrames.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("scanner_captured_strip")
                    ) {
                        itemsIndexed(capturedFrames, key = { i, p -> "${i}_$p" }) { idx, path ->
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, CrackTealGlow.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                            ) {
                                DishPhotoImage(
                                    photoRef = path,
                                    contentDescription = "Captured frame ${idx + 1}",
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (!isRecordingMotion) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .minimumInteractiveComponentSize()
                                            .padding(2.dp)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(CharredUbeDeep.copy(alpha = 0.85f))
                                            .clickable { capturedFrames.removeAt(idx) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove frame",
                                            tint = RicePaper,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (captureMode == PlateCaptureMode.MOTION_360) {
                            "Motion frames: ${capturedFrames.size}/$maxFrames"
                        } else {
                            "Photos snapped: ${capturedFrames.size}/$maxFrames"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = RicePaper
                    )
                    if (capturedFrames.isNotEmpty()) {
                        Button(
                            onClick = {
                                stopMotionSweep()
                                onScanComplete(
                                    capturedFrames.toList(),
                                    captureMode == PlateCaptureMode.MOTION_360 && capturedFrames.size > 1
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricYuzu,
                                contentColor = CharredUbeDeep
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("finish_3d_scan_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Use frames",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = if (captureMode == PlateCaptureMode.MOTION_360) {
                                    "Use Motion (${capturedFrames.size})"
                                } else {
                                    "Add ${capturedFrames.size} Photos"
                                }
                            )
                        }
                    }
                }

                if (hasCameraPermission) {
                    if (captureMode == PlateCaptureMode.MOTION_360) {
                        Button(
                            onClick = {
                                if (isRecordingMotion) {
                                    stopMotionSweep()
                                } else {
                                    startMotionSweep()
                                }
                            },
                            enabled = capturedFrames.size < MOTION_TARGET_FRAMES || isRecordingMotion,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRecordingMotion) HotDragonfruit else CrackTealGlow,
                                contentColor = if (isRecordingMotion) RicePaper else CharredUbeDeep
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("capture_orbit_frame_button")
                        ) {
                            Icon(
                                imageVector = if (isRecordingMotion) Icons.Default.Stop else Icons.Default.FiberManualRecord,
                                contentDescription = if (isRecordingMotion) "Stop motion sweep" else "Start 360 motion sweep"
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = when {
                                    isRecordingMotion -> "Stop Sweep (${capturedFrames.size}/$MOTION_TARGET_FRAMES captured)"
                                    capturedFrames.isEmpty() -> "Start 360° Motion Around Plate"
                                    else -> "Resume 360° Motion Sweep"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                            )
                        }
                    } else {
                        Button(
                            onClick = { captureManualPhoto() },
                            enabled = !isCapturingFrame && capturedFrames.size < MULTI_PHOTO_MAX,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CrackTealGlow,
                                contentColor = CharredUbeDeep
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("capture_orbit_frame_button")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = "Snap food photo")
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = when {
                                    isCapturingFrame -> "Saving Photo..."
                                    capturedFrames.size >= MULTI_PHOTO_MAX -> "Max $MULTI_PHOTO_MAX Photos Reached"
                                    else -> "Snap Food Photo (${capturedFrames.size}/$MULTI_PHOTO_MAX)"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                            )
                        }
                    }
                }
            }
        }
    }
}
