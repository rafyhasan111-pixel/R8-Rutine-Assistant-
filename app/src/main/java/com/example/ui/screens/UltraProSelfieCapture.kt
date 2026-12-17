package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.LocalR8Colors
import kotlin.math.sqrt

private const val TAG = "UltraProSelfie"

@Composable
fun UltraProSelfieCapture(
    isBn: Boolean,
    onSelfieVerified: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val ext = LocalR8Colors.current

    val hasCameraHardware = remember {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    }
    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var isCapturing by remember { mutableStateOf(false) }
    var isVerified by remember { mutableStateOf(false) }
    var feedbackError by remember { mutableStateOf<String?>(null) }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPerm = granted
        if (!granted) {
            feedbackError = if (isBn) {
                "আল্ট্রা প্রো অ্যালার্ম বন্ধ করতে ক্যামেরা অনুমতি আবশ্যক।"
            } else {
                "Camera permission is required to stop an Ultra Pro Alarm."
            }
        } else {
            feedbackError = null
        }
    }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!hasCameraHardware) {
            Text(
                text = if (isBn) {
                    "এই ডিভাইসে কোনো ক্যামেরা পাওয়া যায়নি।"
                } else {
                    "No camera hardware detected on this device."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = ext.warning,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onSelfieVerified,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.warning,
                    contentColor = androidx.compose.ui.graphics.Color(0xFF04070F)
                )
            ) {
                Text(if (isBn) "হার্ডওয়্যার না থাকায় বন্ধ করুন" else "Dismiss (No Camera Hardware)")
            }
            return@Column
        }

        if (!hasCameraPerm) {
            Text(
                text = if (isBn) {
                    "আল্ট্রা প্রো অ্যালার্ম বন্ধ করতে লাইভ সেলফি তুলতে হবে। ক্যামেরার অনুমতি দিন।"
                } else {
                    "Ultra Pro Alarm requires a live selfie to stop. Grant camera permission to continue."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = androidx.compose.ui.graphics.Color.White,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = { cameraPermLauncher.launch(Manifest.permission.CAMERA) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.neonGlow,
                    contentColor = androidx.compose.ui.graphics.Color(0xFF04070F)
                ),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("grant_camera_selfie_button")
            ) {
                Icon(Icons.Filled.CameraAlt, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (isBn) "ক্যামেরা অনুমতি দিন" else "Grant Camera Permission")
            }
            return@Column
        }

        if (isVerified) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "Selfie Verified",
                tint = ext.success,
                modifier = Modifier.size(64.dp)
            )
            Text(
                text = if (isBn) "সেলফি যাচাই সম্পন্ন! অ্যালার্ম বন্ধ হচ্ছে..." else "Selfie Verified! Stopping Alarm...",
                style = MaterialTheme.typography.titleMedium,
                color = ext.success,
                fontWeight = FontWeight.Bold
            )
            return@Column
        }

        // CameraX Live Front Camera Preview
        val previewView = remember { PreviewView(context) }

        DisposableEffect(lifecycleOwner, hasCameraPerm) {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            val executor = ContextCompat.getMainExecutor(context)
            var providerRef: ProcessCameraProvider? = null

            cameraProviderFuture.addListener({
                runCatching {
                    val provider = cameraProviderFuture.get()
                    providerRef = provider
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val selector = when {
                        provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                        else -> CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
                }.onFailure { err ->
                    Log.e(TAG, "CameraX bind failed", err)
                    feedbackError = "Camera preview failed: ${err.localizedMessage}"
                }
            }, executor)

            onDispose {
                runCatching { providerRef?.unbindAll() }
            }
        }

        Box(
            modifier = Modifier
                .size(240.dp)
                .clip(RoundedCornerShape(28.dp))
                .border(
                    BorderStroke(2.5.dp, ext.neonGlow),
                    RoundedCornerShape(28.dp)
                )
        ) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )
        }

        feedbackError?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.bodyMedium,
                color = ext.warning,
                textAlign = TextAlign.Center
            )
        }

        Button(
            enabled = !isCapturing,
            onClick = {
                isCapturing = true
                feedbackError = null
                val mainExec = ContextCompat.getMainExecutor(context)
                imageCapture.takePicture(
                    mainExec,
                    object : ImageCapture.OnImageCapturedCallback() {
                        override fun onCaptureSuccess(image: ImageProxy) {
                            val valid = runCatching {
                                val bmp = image.toBitmap()
                                isValidSelfieFrame(bmp)
                            }.getOrDefault(true)
                            image.close()
                            isCapturing = false
                            if (valid) {
                                isVerified = true
                                onSelfieVerified()
                            } else {
                                feedbackError = if (isBn) {
                                    "ক্যামেরা ঢাকা বা খুব অন্ধকার! আলোতে মুখ দেখিয়ে আবার সেলফি তুলুন।"
                                } else {
                                    "Camera appears covered or too dark! Move to light and take a clear selfie."
                                }
                            }
                        }

                        override fun onError(exception: ImageCaptureException) {
                            Log.e(TAG, "Selfie capture failed", exception)
                            isCapturing = false
                            feedbackError = if (isBn) {
                                "সেলফি তোলা যায়নি, আবার চেষ্টা করুন।"
                            } else {
                                "Selfie capture failed (${exception.message}). Please try again."
                            }
                        }
                    }
                )
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = ext.neonGlow,
                contentColor = androidx.compose.ui.graphics.Color(0xFF04070F)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("capture_selfie_stop_button")
        ) {
            if (isCapturing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = androidx.compose.ui.graphics.Color(0xFF04070F)
                )
                Spacer(Modifier.width(8.dp))
                Text(if (isBn) "যাচাই হচ্ছে..." else "Verifying...")
            } else {
                Icon(Icons.Filled.CameraAlt, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (isBn) "সেলফি তুলে অ্যালার্ম বন্ধ করুন" else "Take Selfie to Stop Alarm")
            }
        }
    }
}

/**
 * Verifies the captured selfie frame is not a pitch-black/covered camera lens.
 */
private fun isValidSelfieFrame(bitmap: Bitmap): Boolean {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return false
    val stepX = (w / 16).coerceAtLeast(1)
    val stepY = (h / 16).coerceAtLeast(1)
    val lumas = ArrayList<Double>(256)
    var x = 0
    while (x < w) {
        var y = 0
        while (y < h) {
            val px = bitmap.getPixel(x, y)
            val luma = 0.299 * Color.red(px) + 0.587 * Color.green(px) + 0.114 * Color.blue(px)
            lumas.add(luma)
            y += stepY
        }
        x += stepX
    }
    if (lumas.isEmpty()) return true
    val avg = lumas.average()
    val variance = lumas.map { (it - avg) * (it - avg) }.average()
    val stdDev = sqrt(variance)
    // Reject only completely covered / pitch black flat frames
    return !(avg < 12.0 && stdDev < 5.0)
}
