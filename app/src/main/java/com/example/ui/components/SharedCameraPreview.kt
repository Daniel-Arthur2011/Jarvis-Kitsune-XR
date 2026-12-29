package com.example.ui.components

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.util.Log
import android.util.Size
import android.view.View
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.KitsuneVisionAnalyzer
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import java.util.concurrent.Executors

private const val TAG = "SharedCameraPreview"

/**
 * Single shared CameraX preview + ImageAnalysis pipeline.
 * Ensures only one camera instance binds at a time, optimized at 320x240 analysis resolution
 * for entry-level 4 GB RAM devices (Moto G04), and cleanly unbinds on exit.
 */
@Composable
fun SharedCameraPreview(
    analyzer: KitsuneVisionAnalyzer,
    useFrontCamera: Boolean,
    brightness: Float,
    contrast: Float,
    hasCameraPermission: Boolean,
    modifier: Modifier = Modifier,
    showPreview: Boolean = true
) {
    if (LocalInspectionMode.current || !hasCameraPermission) {
        Box(
            modifier = modifier.background(VoidBlack),
            contentAlignment = Alignment.Center
        ) {
            if (!hasCameraPermission) {
                Text(
                    text = "Permissão de câmera necessária para Passthrough e Visão Computacional.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    // Apply brightness/contrast hardware layer matrix cleanly
    DisposableEffect(brightness, contrast) {
        val c = contrast.coerceIn(0.6f, 1.8f)
        val b = (brightness.coerceIn(-0.5f, 0.5f) * 255f)
        val matrix = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, b,
                0f, c, 0f, 0f, b,
                0f, 0f, c, 0f, b,
                0f, 0f, 0f, 1f, 0f
            )
        )
        val paint = Paint().apply {
            colorFilter = ColorMatrixColorFilter(matrix)
        }
        previewView.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
        onDispose {}
    }

    DisposableEffect(useFrontCamera, showPreview, lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            try {
                val provider = providerFuture.get()
                provider.unbindAll()

                val selector = when {
                    useFrontCamera && provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) ->
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) ->
                        CameraSelector.DEFAULT_BACK_CAMERA
                    provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) ->
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    else -> {
                        Log.w(TAG, "No camera available on device.")
                        return@Runnable
                    }
                }

                val resolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(320, 240),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                        )
                    )
                    .build()

                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { it.setAnalyzer(analysisExecutor, analyzer) }

                if (showPreview) {
                    val preview = Preview.Builder()
                        .build()
                        .also { it.surfaceProvider = previewView.surfaceProvider }
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                } else {
                    provider.bindToLifecycle(lifecycleOwner, selector, analysis)
                }
            } catch (e: Exception) {
                Log.e(TAG, "CameraX bind failed", e)
            }
        }
        providerFuture.addListener(listener, ContextCompat.getMainExecutor(context))

        onDispose {
            runCatching {
                val provider = providerFuture.get()
                provider.unbindAll()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            analysisExecutor.shutdown()
        }
    }

    if (showPreview) {
        AndroidView(
            factory = { previewView },
            modifier = modifier.fillMaxSize()
        )
    } else {
        Box(modifier = modifier.background(VoidBlack))
    }
}
