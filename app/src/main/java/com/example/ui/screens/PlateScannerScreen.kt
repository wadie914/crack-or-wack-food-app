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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.media.ExifScrubber
import com.example.ui.theme.CharredUbe
import com.example.ui.theme.CharredUbeDeep
import com.example.ui.theme.CrackTealGlow
import com.example.ui.theme.ElectricYuzu
import com.example.ui.theme.HotDragonfruit
import com.example.ui.theme.RicePaper
import com.example.ui.theme.SmokedSlate
import com.example.ui.theme.SmokedSlateBorder
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

private const val SCAN_TAG = "PlateScannerScreen"
private val ORBIT_ANGLES = listOf(0, 60, 120, 180, 240, 300)

@Composable
fun PlateScannerScreen(
    onScanComplete: (List<String>) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDenied by remember { mutableStateOf(false) }
    var captureError by remember { mutableStateOf<String?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    val capturedFrames = remember { mutableStateListOf<String>() }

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
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            provider.unbindAll()
                            provider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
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
                    text = "Camera Access for Guided 3D Plate Scan",
                    style = MaterialTheme.typography.headlineSmall,
                    color = RicePaper
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (permissionDenied) {
                        "Camera permission was denied. Grant access or return to pick dish photos from the Photo Picker."
                    } else {
                        "Orbit 360° around your plate to capture interactive turntable angles. GPS EXIF is scrubbed automatically."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    modifier = Modifier.testTag("grant_camera_button")
                ) {
                    Text("Enable Camera")
                }
            }
        }

        // On-screen 360-degree orbit ring guide
        if (hasCameraPermission) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(280.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 10.dp.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    drawArc(
                        color = SmokedSlateBorder.copy(alpha = 0.7f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx)
                    )
                    val progressSweep = (capturedFrames.size.toFloat() / ORBIT_ANGLES.size.toFloat()) * 360f
                    if (progressSweep > 0f) {
                        drawArc(
                            color = ElectricYuzu,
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
                    color = CharredUbeDeep.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(50)
                ) {
                    val nextAngle = ORBIT_ANGLES.getOrElse(capturedFrames.size) { 360 }
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.RotateRight,
                            contentDescription = "Orbit guide",
                            tint = CrackTealGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (capturedFrames.size < ORBIT_ANGLES.size) {
                                "Move to ${nextAngle}° · Frame ${capturedFrames.size + 1}/${ORBIT_ANGLES.size}"
                            } else {
                                "360° Orbit Complete!"
                            },
                            style = MaterialTheme.typography.labelLarge,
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
                onClick = onClose,
                modifier = Modifier
                    .background(CharredUbeDeep.copy(alpha = 0.72f), CircleShape)
                    .testTag("scanner_close_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Close scanner",
                    tint = RicePaper
                )
            }
            Surface(
                color = CharredUbeDeep.copy(alpha = 0.78f),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = "GUIDED 3D PLATE SCAN · EXIF SCRUBBED",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricYuzu,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        // Bottom Capture Controls
        Surface(
            color = SmokedSlate.copy(alpha = 0.94f),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                captureError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = HotDragonfruit
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Captured: ${capturedFrames.size}/${ORBIT_ANGLES.size} angles",
                        style = MaterialTheme.typography.labelLarge,
                        color = RicePaper
                    )
                    if (capturedFrames.isNotEmpty()) {
                        Button(
                            onClick = { onScanComplete(capturedFrames.toList()) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricYuzu,
                                contentColor = CharredUbeDeep
                            ),
                            modifier = Modifier.testTag("finish_3d_scan_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Use frames",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Use ${capturedFrames.size} Frames")
                        }
                    }
                }

                if (hasCameraPermission) {
                    Button(
                        onClick = {
                            if (isCapturing) return@Button
                            isCapturing = true
                            captureError = null
                            val dir = File(context.filesDir, "dish_media").apply { mkdirs() }
                            val file = File(dir, "orbit_${UUID.randomUUID().toString().take(8)}.jpg")
                            val outputOptions = ImageCapture.OutputFileOptions.Builder(file).build()
                            imageCapture.takePicture(
                                outputOptions,
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                        scope.launch {
                                            ExifScrubber.scrubFileInPlace(file)
                                            capturedFrames.add(file.absolutePath)
                                            isCapturing = false
                                            if (capturedFrames.size >= ORBIT_ANGLES.size) {
                                                onScanComplete(capturedFrames.toList())
                                            }
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        isCapturing = false
                                        captureError = exception.localizedMessage ?: "Capture failed."
                                    }
                                }
                            )
                        },
                        enabled = !isCapturing,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CrackTealGlow,
                            contentColor = CharredUbeDeep
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("capture_orbit_frame_button")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = "Capture angle")
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(if (isCapturing) "Scrubbing EXIF & Saving..." else "Capture Orbit Angle")
                    }
                }
            }
        }
    }
}
