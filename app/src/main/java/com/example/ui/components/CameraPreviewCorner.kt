package com.example.ui.components

import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.EyeFrame
import com.example.ui.theme.Coral
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.LampYellow
import com.example.ui.theme.Tosca
import com.example.vision.EyeTrackingEngine
import java.util.concurrent.Executors

/**
 * Live mirrored front-camera preview backed by CameraX + MediaPipe FaceLandmarker,
 * with glowing eye contour dots overlaid in real time. Automatically unbinds on dispose.
 */
@Composable
fun CameraTrackingView(
    eyeEngine: EyeTrackingEngine,
    eyeFrame: EyeFrame,
    modifier: Modifier = Modifier,
    cornerRadiusDp: Int = 18,
    showLandmarks: Boolean = true,
    showPreview: Boolean = true,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    DisposableEffect(lifecycleOwner, eyeEngine) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        var boundProvider: ProcessCameraProvider? = null

        val listener = Runnable {
            runCatching {
                val provider = cameraProviderFuture.get()
                boundProvider = provider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val resolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(320, 240),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                        ),
                    )
                    .build()

                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()
                    .also { img ->
                        img.setAnalyzer(executor) { proxy ->
                            eyeEngine.processImageProxy(proxy)
                        }
                    }

                provider.unbindAll()
                if (showPreview) {
                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analysis)
                } else {
                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, analysis)
                }
            }
        }
        cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))

        onDispose {
            runCatching { boundProvider?.unbindAll() }
            executor.shutdown()
        }
    }

    if (!showPreview) return

    val shape = RoundedCornerShape(cornerRadiusDp.dp)
    val borderColor = when {
        !eyeFrame.faceDetected -> Coral.copy(alpha = 0.85f)
        eyeFrame.bothClosed -> Coral
        eyeFrame.winkLeft -> LampYellow
        eyeFrame.winkRight -> Tosca
        else -> Tosca.copy(alpha = 0.55f)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(DeepAbyss)
            .border(2.dp, borderColor, shape),
    ) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize(),
        )
        if (showLandmarks && eyeFrame.faceDetected) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val leftColor = if (eyeFrame.leftClosed) Coral else LampYellow
                val rightColor = if (eyeFrame.rightClosed) Coral else Tosca

                eyeFrame.eyeLandmarksLeft.forEachIndexed { idx, pt ->
                    drawCircle(
                        color = leftColor,
                        radius = if (idx == 6) 4.5f else 2.8f,
                        center = Offset(pt.x * w, pt.y * h),
                    )
                }
                eyeFrame.eyeLandmarksRight.forEachIndexed { idx, pt ->
                    drawCircle(
                        color = rightColor,
                        radius = if (idx == 6) 4.5f else 2.8f,
                        center = Offset(pt.x * w, pt.y * h),
                    )
                }
            }
        }
    }
}
