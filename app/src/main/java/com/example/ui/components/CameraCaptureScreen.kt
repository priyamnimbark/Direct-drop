package com.example.ui.components

import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FlashAuto
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.UploadProvider
import com.example.ui.theme.DirectDropTheme
import java.io.File
import java.util.concurrent.Executors

@Composable
fun CameraCaptureScreen(
    selectedProvider: UploadProvider,
    onPhotoCaptured: (Uri) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = DirectDropTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    BackHandler(onBack = onClose)

    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var flashMode by remember { mutableIntStateOf(ImageCapture.FLASH_MODE_OFF) }
    var hasMultipleCameras by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val previewView = remember(context) {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    var boundProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            boundProvider?.unbindAll()
            cameraExecutor.shutdown()
        }
    }

    LaunchedEffect(flashMode) {
        imageCapture.flashMode = flashMode
    }

    LaunchedEffect(lensFacing, lifecycleOwner) {
        cameraError = null
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener(
            {
                try {
                    val cameraProvider = providerFuture.get()
                    boundProvider = cameraProvider

                    val hasBack = cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                    val hasFront = cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                    hasMultipleCameras = hasBack && hasFront

                    val resolvedFacing = when {
                        lensFacing == CameraSelector.LENS_FACING_BACK && hasBack -> CameraSelector.LENS_FACING_BACK
                        lensFacing == CameraSelector.LENS_FACING_FRONT && hasFront -> CameraSelector.LENS_FACING_FRONT
                        hasBack -> CameraSelector.LENS_FACING_BACK
                        hasFront -> CameraSelector.LENS_FACING_FRONT
                        else -> {
                            cameraError = "No camera hardware is available on this device."
                            return@addListener
                        }
                    }

                    val selector = CameraSelector.Builder()
                        .requireLensFacing(resolvedFacing)
                        .build()

                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }

                    val targetRotation = previewView.display?.rotation
                    if (targetRotation != null) {
                        imageCapture.targetRotation = targetRotation
                    }

                    cameraProvider.unbindAll()
                    val camera = cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        selector,
                        preview,
                        imageCapture
                    )
                    hasFlashUnit = camera.cameraInfo.hasFlashUnit()
                    if (!hasFlashUnit) {
                        flashMode = ImageCapture.FLASH_MODE_OFF
                    }
                } catch (e: Exception) {
                    cameraError = "Unable to start camera preview. Please close and try again."
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0E0F12))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("camera_capture_screen")
    ) {
        // Top Utility Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                enabled = !isCapturing,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("camera_close_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.cd_camera_close),
                    tint = Color(0xFFF4F4F5)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.camera_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFF4F4F5),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Target: ${selectedProvider.displayName} · ${selectedProvider.durationLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFB4B8C2)
                )
            }

            IconButton(
                onClick = {
                    flashMode = when (flashMode) {
                        ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_AUTO
                        ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
                        else -> ImageCapture.FLASH_MODE_OFF
                    }
                },
                enabled = hasFlashUnit && !isCapturing,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("camera_flash_button")
            ) {
                val flashIcon = when (flashMode) {
                    ImageCapture.FLASH_MODE_AUTO -> Icons.Outlined.FlashAuto
                    ImageCapture.FLASH_MODE_ON -> Icons.Outlined.FlashOn
                    else -> Icons.Outlined.FlashOff
                }
                Icon(
                    imageVector = flashIcon,
                    contentDescription = stringResource(R.string.cd_camera_flash),
                    tint = if (hasFlashUnit) Color(0xFFF4F4F5) else Color(0xFF525661)
                )
            }
        }

        HorizontalDivider(thickness = 1.dp, color = Color(0xFF262A33))

        // Live Viewfinder Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            if (cameraError != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF16181D),
                    border = BorderStroke(1.dp, Color(0xFF2A2E38)),
                    modifier = Modifier
                        .padding(24.dp)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = cameraError ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFF4F4F5),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onClose,
                            shape = RoundedCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.onAccent
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Back to Uploader", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        HorizontalDivider(thickness = 1.dp, color = Color(0xFF262A33))

        // Bottom Capture Deck
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0E0F12))
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left spacer or lens switch button
            if (hasMultipleCameras) {
                IconButton(
                    onClick = {
                        lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                            CameraSelector.LENS_FACING_FRONT
                        } else {
                            CameraSelector.LENS_FACING_BACK
                        }
                    },
                    enabled = !isCapturing,
                    modifier = Modifier
                        .size(48.dp)
                        .border(1.dp, Color(0xFF2A2E38), RoundedCornerShape(6.dp))
                        .testTag("camera_switch_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Cameraswitch,
                        contentDescription = stringResource(R.string.cd_camera_switch),
                        tint = Color(0xFFF4F4F5)
                    )
                }
            } else {
                Spacer(modifier = Modifier.size(48.dp))
            }

            // Shutter Button
            val shutterLabel = stringResource(R.string.cd_camera_shutter)
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .border(2.dp, Color(0xFFF4F4F5), CircleShape)
                    .padding(5.dp)
                    .clip(CircleShape)
                    .background(if (isCapturing) Color(0xFF525661) else colors.accent)
                    .clickable(
                        enabled = !isCapturing && cameraError == null,
                        role = Role.Button
                    ) {
                        isCapturing = true
                        val captureDir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
                        val photoFile = File(captureDir, "camera_${System.currentTimeMillis()}.jpg")
                        val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
                        val mainExecutor = ContextCompat.getMainExecutor(context)

                        imageCapture.takePicture(
                            outputOptions,
                            cameraExecutor,
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                    mainExecutor.execute {
                                        isCapturing = false
                                        onPhotoCaptured(Uri.fromFile(photoFile))
                                    }
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    mainExecutor.execute {
                                        isCapturing = false
                                        photoFile.delete()
                                        cameraError = "Photo capture failed. Please try again."
                                    }
                                }
                            }
                        )
                    }
                    .semantics { contentDescription = shutterLabel }
                    .testTag("camera_shutter_button"),
                contentAlignment = Alignment.Center
            ) {
                if (isCapturing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = Color.White,
                        strokeWidth = 2.5.dp
                    )
                }
            }

            // Balance right slot
            Spacer(modifier = Modifier.width(48.dp))
        }
    }
}
