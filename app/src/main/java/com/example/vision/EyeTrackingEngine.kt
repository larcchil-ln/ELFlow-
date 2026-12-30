package com.example.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.util.Log
import androidx.camera.core.ImageProxy
import com.example.model.EyeCalibration
import com.example.model.EyeFrame
import com.example.model.NormPoint
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Real MediaPipe Tasks Vision FaceLandmarker running in LIVE_STREAM mode
 * with bundled `assets/face_landmarker.task`, `outputFaceBlendshapes = true`,
 * and `numFaces = 1`. Throttled to ~30 fps for smooth 60 fps UI gameplay.
 */
class EyeTrackingEngine {
    private var landmarker: FaceLandmarker? = null
    private var lastFrameProcessMs: Long = 0L
    private var lastTimestampMs: Long = 0L
    @Volatile private var calibration: EyeCalibration = EyeCalibration()

    // Hysteresis state per eye
    private var leftClosedState = false
    private var rightClosedState = false

    // Reused rotation matrix for low GC pressure
    private val transformMatrix = Matrix()

    private val _eyeFrame = MutableStateFlow(EyeFrame())
    val eyeFrame: StateFlow<EyeFrame> = _eyeFrame.asStateFlow()

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun updateCalibration(newCalibration: EyeCalibration) {
        calibration = newCalibration
    }

    /**
     * Initializes FaceLandmarker directly from bundled `app/src/main/assets/face_landmarker.task`
     * in LIVE_STREAM mode. 100% offline, no download required.
     */
    fun initialize(context: Context): Boolean {
        if (landmarker != null) {
            _isReady.value = true
            return true
        }
        return runCatching {
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath(ASSET_MODEL_NAME)
                .build()

            val options = FaceLandmarker.FaceLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setOutputFaceBlendshapes(true)
                .setNumFaces(1)
                .setMinFaceDetectionConfidence(0.45f)
                .setMinFacePresenceConfidence(0.45f)
                .setMinTrackingConfidence(0.45f)
                .setResultListener { result: FaceLandmarkerResult, _: MPImage ->
                    onLiveResult(result)
                }
                .setErrorListener { error: RuntimeException ->
                    Log.e(TAG, "FaceLandmarker LIVE_STREAM error", error)
                    _errorMessage.value = "Error pelacak wajah: ${error.localizedMessage ?: "unknown"}"
                }
                .build()

            landmarker = FaceLandmarker.createFromOptions(context, options)
            _errorMessage.value = null
            _isReady.value = true
            true
        }.getOrElse { err ->
            Log.e(TAG, "Failed to initialize FaceLandmarker", err)
            _errorMessage.value = "Gagal memuat model face_landmarker.task dari assets: ${err.localizedMessage ?: "error"}"
            _isReady.value = false
            false
        }
    }

    /**
     * Submits a CameraX frame asynchronously via `detectAsync` for LIVE_STREAM inference.
     * Always closes [imageProxy].
     */
    fun processImageProxy(imageProxy: ImageProxy) {
        try {
            val detector = landmarker ?: return
            val now = SystemClock.uptimeMillis()
            // Cap MediaPipe detection at ~30 fps
            if (now - lastFrameProcessMs < MIN_FRAME_INTERVAL_MS) return
            lastFrameProcessMs = now

            val bitmap = imageProxy.toBitmap()
            val rotation = imageProxy.imageInfo.rotationDegrees

            // Mirror horizontally so the processed image matches the mirrored front-camera preview.
            transformMatrix.reset()
            transformMatrix.postRotate(rotation.toFloat())
            transformMatrix.postScale(-1f, 1f)

            val mirroredBitmap = Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.width, bitmap.height, transformMatrix, false,
            )
            if (mirroredBitmap !== bitmap) {
                bitmap.recycle()
            }

            // Guarantee strictly increasing monotonic timestamps for LIVE_STREAM mode
            val ts = if (now <= lastTimestampMs) lastTimestampMs + 1L else now
            lastTimestampMs = ts

            val mpImage = BitmapImageBuilder(mirroredBitmap).build()
            detector.detectAsync(mpImage, ts)
        } catch (err: Throwable) {
            Log.e(TAG, "Frame submission error", err)
        } finally {
            imageProxy.close()
        }
    }

    private fun onLiveResult(result: FaceLandmarkerResult) {
        val ts = result.timestampMs()
        val faceLandmarks = result.faceLandmarks()
        if (faceLandmarks.isEmpty()) {
            leftClosedState = false
            rightClosedState = false
            _eyeFrame.value = EyeFrame(faceDetected = false, timestampMs = ts)
            return
        }

        val landmarks = faceLandmarks[0]
        val blendMap = HashMap<String, Float>(56)
        if (result.faceBlendshapes().isPresent && result.faceBlendshapes().get().isNotEmpty()) {
            for (category in result.faceBlendshapes().get()[0]) {
                blendMap[category.categoryName()] = category.score()
            }
        }

        val cal = calibration
        // Because the bitmap is horizontally mirrored before inference:
        // Screen-LEFT eye (player's left eye in mirror) corresponds to MediaPipe "eyeBlinkRight",
        // and Screen-RIGHT eye corresponds to "eyeBlinkLeft". Player can swap if sensor differs.
        val rawScreenLeft = blendMap["eyeBlinkRight"] ?: 0f
        val rawScreenRight = blendMap["eyeBlinkLeft"] ?: 0f
        val blinkLeft = if (cal.swapLeftRight) rawScreenRight else rawScreenLeft
        val blinkRight = if (cal.swapLeftRight) rawScreenLeft else rawScreenRight

        val eyeWideLeft = blendMap["eyeWideLeft"] ?: 0f
        val eyeWideRight = blendMap["eyeWideRight"] ?: 0f
        val browUp = blendMap["browInnerUp"] ?: 0f
        val wideScore = maxOf((eyeWideLeft + eyeWideRight) * 0.5f, browUp * 0.92f)

        val smileLeft = blendMap["mouthSmileLeft"] ?: 0f
        val smileRight = blendMap["mouthSmileRight"] ?: 0f
        val smile = ((smileLeft + smileRight) * 0.5f).coerceIn(0f, 1f)

        val lookLeft = (blendMap["eyeLookOutRight"] ?: 0f) + (blendMap["eyeLookInLeft"] ?: 0f)
        val lookRight = (blendMap["eyeLookOutLeft"] ?: 0f) + (blendMap["eyeLookInRight"] ?: 0f)
        val lookUp = ((blendMap["eyeLookUpLeft"] ?: 0f) + (blendMap["eyeLookUpRight"] ?: 0f)) * 0.5f
        val lookDown = ((blendMap["eyeLookDownLeft"] ?: 0f) + (blendMap["eyeLookDownRight"] ?: 0f)) * 0.5f
        val gazeX = ((lookRight - lookLeft) * 0.6f).coerceIn(-1f, 1f)
        val gazeY = ((lookDown - lookUp) * 0.8f).coerceIn(-1f, 1f)

        val nose = landmarks.getOrNull(1)
        val headX = if (nose != null) ((nose.x() - 0.5f) * 2.2f).coerceIn(-1f, 1f) else 0f
        val headY = if (nose != null) ((nose.y() - 0.5f) * 2.2f).coerceIn(-1f, 1f) else 0f

        val rawContourA = LEFT_EYE_INDICES.mapNotNull { idx ->
            landmarks.getOrNull(idx)?.let { NormPoint(it.x(), it.y()) }
        }
        val rawContourB = RIGHT_EYE_INDICES.mapNotNull { idx ->
            landmarks.getOrNull(idx)?.let { NormPoint(it.x(), it.y()) }
        }
        val meanAx = if (rawContourA.isNotEmpty()) rawContourA.map { it.x }.average().toFloat() else 0f
        val meanBx = if (rawContourB.isNotEmpty()) rawContourB.map { it.x }.average().toFloat() else 1f
        val eyeLandmarksLeft = if (meanAx <= meanBx) rawContourA else rawContourB
        val eyeLandmarksRight = if (meanAx <= meanBx) rawContourB else rawContourA

        // Per-eye hysteresis thresholding
        leftClosedState = if (leftClosedState) {
            blinkLeft > cal.leftOpenThresh
        } else {
            blinkLeft >= cal.leftCloseThresh
        }
        rightClosedState = if (rightClosedState) {
            blinkRight > cal.rightOpenThresh
        } else {
            blinkRight >= cal.rightCloseThresh
        }

        val diff = blinkLeft - blinkRight
        val winkLeft = leftClosedState && !rightClosedState && diff >= WINK_DIFF_MIN
        val winkRight = rightClosedState && !leftClosedState && -diff >= WINK_DIFF_MIN
        val bothClosed = leftClosedState && rightClosedState
        val wideOpen = !leftClosedState && !rightClosedState && wideScore >= cal.wideThresh

        _eyeFrame.value = EyeFrame(
            faceDetected = true,
            blinkLeft = blinkLeft,
            blinkRight = blinkRight,
            wideScore = wideScore,
            browUp = browUp,
            smile = smile,
            gazeX = gazeX,
            gazeY = gazeY,
            headX = headX,
            headY = headY,
            eyeLandmarksLeft = eyeLandmarksLeft,
            eyeLandmarksRight = eyeLandmarksRight,
            leftClosed = leftClosedState,
            rightClosed = rightClosedState,
            winkLeft = winkLeft,
            winkRight = winkRight,
            bothClosed = bothClosed,
            wideOpen = wideOpen,
            timestampMs = ts,
        )
    }

    fun release() {
        runCatching { landmarker?.close() }
        landmarker = null
        _isReady.value = false
        leftClosedState = false
        rightClosedState = false
        _eyeFrame.value = EyeFrame()
    }

    companion object {
        private const val TAG = "EyeTrackingEngine"
        const val ASSET_MODEL_NAME = "face_landmarker.task"
        private const val MIN_FRAME_INTERVAL_MS = 33L // ~30 fps
        private const val WINK_DIFF_MIN = 0.14f

        private val LEFT_EYE_INDICES = listOf(33, 160, 158, 133, 153, 144, 468)
        private val RIGHT_EYE_INDICES = listOf(362, 385, 387, 263, 373, 380, 473)

        fun computeCalibration(
            leftOpenSamples: List<Float>,
            leftCloseSamples: List<Float>,
            rightOpenSamples: List<Float>,
            rightCloseSamples: List<Float>,
            wideSamples: List<Float>,
            swapLeftRight: Boolean,
        ): EyeCalibration {
            val lOpen = percentile(leftOpenSamples, 0.50f, 0.08f)
            val lClosed = percentile(leftCloseSamples, 0.85f, 0.68f).coerceAtLeast(lOpen + 0.22f)
            val rOpen = percentile(rightOpenSamples, 0.50f, 0.08f)
            val rClosed = percentile(rightCloseSamples, 0.85f, 0.68f).coerceAtLeast(rOpen + 0.22f)

            val lRange = (lClosed - lOpen).coerceAtLeast(0.20f)
            val rRange = (rClosed - rOpen).coerceAtLeast(0.20f)

            val lCloseT = (lOpen + lRange * 0.56f).coerceIn(0.22f, 0.82f)
            val lOpenT = (lOpen + lRange * 0.30f).coerceIn(0.14f, lCloseT - 0.08f)
            val rCloseT = (rOpen + rRange * 0.56f).coerceIn(0.22f, 0.82f)
            val rOpenT = (rOpen + rRange * 0.30f).coerceIn(0.14f, rCloseT - 0.08f)

            val baseWide = percentile(wideSamples, 0.75f, 0.14f)
            val wideThresh = (baseWide + 0.20f).coerceIn(0.28f, 0.62f)

            return EyeCalibration(
                leftOpen = lOpen,
                leftClosed = lClosed,
                rightOpen = rOpen,
                rightClosed = rClosed,
                leftCloseThresh = lCloseT,
                leftOpenThresh = lOpenT,
                rightCloseThresh = rCloseT,
                rightOpenThresh = rOpenT,
                wideThresh = wideThresh,
                swapLeftRight = swapLeftRight,
                isCalibrated = true,
            )
        }

        private fun percentile(values: List<Float>, p: Float, fallback: Float): Float {
            if (values.isEmpty()) return fallback
            val sorted = values.sorted()
            val idx = ((sorted.size - 1) * p).toInt().coerceIn(0, sorted.lastIndex)
            return sorted[idx]
        }
    }
}
