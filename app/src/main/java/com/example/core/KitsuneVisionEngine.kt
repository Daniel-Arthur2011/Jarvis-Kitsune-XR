package com.example.core

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.data.HandGestureType
import com.example.data.HandLandmark
import com.example.data.VisionFrameState
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Lightweight pure-Kotlin CameraX CV pipeline optimized for entry-level 4 GB RAM devices (Moto G04).
 *
 * Shares ONE ImageAnalysis stream to compute:
 * 1. Real luminance (average Y plane) for darkness & auto-torch fallback.
 * 2. Experimental Fake Gyroscope via horizontal/vertical projection optical flow correlation.
 * 3. Experimental Hand Tracking (YCbCr chrominance + motion centroid) with articulated 21-point
 *    Meta Quest 3S–style neon mesh projection and pinch/open/fist/two-finger gesture classification.
 * 4. Experimental Wall/Obstacle Perception via 3x3 zone Laplacian edge energy + temporal expansion.
 *
 * Explicitly does NOT claim to be a hardware gyroscope, stereoscopic depth, or safety system.
 */
class KitsuneVisionAnalyzer(
    private val onState: (VisionFrameState) -> Unit
) : ImageAnalysis.Analyzer {

    @Volatile var targetFps: Int = 10
    @Volatile var isFrontCamera: Boolean = false
    @Volatile var handTrackingEnabled: Boolean = true
    @Volatile var fakeGyroEnabled: Boolean = true
    @Volatile var wallSensorEnabled: Boolean = false
    @Volatile var motionSensitivity: Float = 0.55f
    @Volatile var motionSmoothing: Float = 0.70f
    @Volatile var handSensitivity: Float = 0.65f
    @Volatile var handSmoothing: Float = 0.65f

    private var lastAnalyzedMs = 0L
    private var fpsFrameCount = 0
    private var fpsWindowStartMs = 0L
    private var currentFps = 0

    // Downsampled analysis grid (48x36 = 1728 px -> super fast on Moto G04)
    private val gw = 48
    private val gh = 36
    private var prevLuma: FloatArray? = null
    private var prevColProj: FloatArray? = null
    private var prevRowProj: FloatArray? = null
    private var prevZoneEnergy = FloatArray(9)

    // Smoothed Fake Gyro state
    private var yaw = 0f
    private var pitch = 0f
    private var smoothedYaw = 0f
    private var smoothedPitch = 0f

    // Smoothed Hand Tracking state
    private var smoothCursorX = 0.5f
    private var smoothCursorY = 0.5f
    private var smoothSpan = 0.14f
    private var pinchHoldFrames = 0
    private var controlsVisible = true
    private var lastGesture = HandGestureType.NONE

    fun recalibrateGyro() {
        yaw = 0f
        pitch = 0f
        smoothedYaw = 0f
        smoothedPitch = 0f
    }

    override fun analyze(image: ImageProxy) {
        try {
            val now = System.currentTimeMillis()
            val minIntervalMs = (1000L / targetFps.coerceIn(5, 30))
            if (now - lastAnalyzedMs < minIntervalMs) {
                return
            }
            lastAnalyzedMs = now

            fpsFrameCount++
            if (fpsWindowStartMs == 0L) fpsWindowStartMs = now
            if (now - fpsWindowStartMs >= 1000L) {
                currentFps = fpsFrameCount
                fpsFrameCount = 0
                fpsWindowStartMs = now
            }

            val yPlane = image.planes.getOrNull(0) ?: return
            val uPlane = image.planes.getOrNull(1)
            val vPlane = image.planes.getOrNull(2)

            val w = image.width
            val h = image.height
            val yBuf = yPlane.buffer
            val yRowStride = yPlane.rowStride
            val yPixStride = yPlane.pixelStride

            val lumaGrid = FloatArray(gw * gh)
            val colProj = FloatArray(gw)
            val rowProj = FloatArray(gh)
            var sumLuma = 0f

            // Hand skin/chroma accumulators
            var handSumX = 0f
            var handSumY = 0f
            var handWeight = 0f
            var minHx = gw
            var maxHx = 0
            var minHy = gh
            var maxHy = 0
            var activeSkinPixels = 0

            val hasChroma = uPlane != null && vPlane != null && handTrackingEnabled
            val uBuf = uPlane?.buffer
            val vBuf = vPlane?.buffer
            val uRowStride = uPlane?.rowStride ?: 0
            val vRowStride = vPlane?.rowStride ?: 0
            val uPixStride = uPlane?.pixelStride ?: 1
            val vPixStride = vPlane?.pixelStride ?: 1
            val prev = prevLuma

            for (gy in 0 until gh) {
                val srcY = (gy * h) / gh
                val cy = srcY / 2
                for (gx in 0 until gw) {
                    val srcX = (gx * w) / gw
                    val yIdx = srcY * yRowStride + srcX * yPixStride
                    val yVal = if (yIdx in 0 until yBuf.limit()) {
                        (yBuf.get(yIdx).toInt() and 0xFF) / 255f
                    } else 0f

                    val idx = gy * gw + gx
                    lumaGrid[idx] = yVal
                    colProj[gx] += yVal
                    rowProj[gy] += yVal
                    sumLuma += yVal

                    if (hasChroma && uBuf != null && vBuf != null) {
                        val cx = srcX / 2
                        val uIdx = cy * uRowStride + cx * uPixStride
                        val vIdx = cy * vRowStride + cx * vPixStride
                        val u = if (uIdx in 0 until uBuf.limit()) uBuf.get(uIdx).toInt() and 0xFF else 128
                        val v = if (vIdx in 0 until vBuf.limit()) vBuf.get(vIdx).toInt() and 0xFF else 128

                        // Broad YCbCr skin-tone detector combined with luminance floor
                        val isSkin = yVal > 0.18f && u in 77..128 && v in 131..175
                        if (isSkin) {
                            val motionBoost = if (prev != null) {
                                1f + (abs(yVal - prev[idx]) * 4f).coerceAtMost(2.5f)
                            } else 1f
                            val normX = if (isFrontCamera) (gw - 1 - gx) else gx
                            handSumX += normX * motionBoost
                            handSumY += gy * motionBoost
                            handWeight += motionBoost
                            activeSkinPixels++
                            if (normX < minHx) minHx = normX
                            if (normX > maxHx) maxHx = normX
                            if (gy < minHy) minHy = gy
                            if (gy > maxHy) maxHy = gy
                        }
                    }
                }
            }

            val avgLuma = (sumLuma / (gw * gh)).coerceIn(0f, 1f)
            val isDark = avgLuma < 0.16f

            // 2. Experimental Fake Gyroscope (1D correlation optical flow on projections)
            var gyroConfidence = 0f
            if (fakeGyroEnabled && prevColProj != null && prevRowProj != null) {
                val dx = estimateShift(prevColProj!!, colProj, maxShift = 6)
                val dy = estimateShift(prevRowProj!!, rowProj, maxShift = 5)
                val gain = (0.35f + motionSensitivity * 1.4f)
                val deadzone = 0.25f
                val effectiveDx = if (abs(dx) > deadzone) dx else 0f
                val effectiveDy = if (abs(dy) > deadzone) dy else 0f

                val dir = if (isFrontCamera) -1f else 1f
                yaw = (yaw + effectiveDx * gain * dir).coerceIn(-35f, 35f)
                pitch = (pitch - effectiveDy * gain).coerceIn(-25f, 25f)
                // Gentle centering drift dampener
                yaw *= 0.985f
                pitch *= 0.985f

                val alpha = (1f - motionSmoothing * 0.85f).coerceIn(0.08f, 0.9f)
                smoothedYaw += (yaw - smoothedYaw) * alpha
                smoothedPitch += (pitch - smoothedPitch) * alpha
                gyroConfidence = (avgLuma * 1.6f).coerceIn(0.15f, 0.88f)
            }

            // 3. Experimental Hand Tracking & Gesture Classification
            var handDetected = false
            var handSide = "—"
            var handConf = 0f
            var gesture = HandGestureType.NONE
            var landmarks: List<HandLandmark> = emptyList()

            val minPixels = ((1f - handSensitivity) * 70 + 28).toInt()
            if (handTrackingEnabled && activeSkinPixels >= minPixels && handWeight > 0f && maxHx > minHx && maxHy > minHy) {
                handDetected = true
                val rawCx = (handSumX / handWeight) / gw.toFloat()
                val rawCy = (handSumY / handWeight) / gh.toFloat()
                val spanX = (maxHx - minHx) / gw.toFloat()
                val spanY = (maxHy - minHy) / gh.toFloat()
                val rawSpan = max(spanX, spanY).coerceIn(0.08f, 0.65f)
                val fillRatio = activeSkinPixels.toFloat() / ((maxHx - minHx + 1) * (maxHy - minHy + 1)).coerceAtLeast(1)

                val hAlpha = (1f - handSmoothing * 0.82f).coerceIn(0.12f, 0.92f)
                smoothCursorX += (rawCx - smoothCursorX) * hAlpha
                smoothCursorY += (rawCy - smoothCursorY) * hAlpha
                smoothSpan += (rawSpan - smoothSpan) * hAlpha

                handSide = if (smoothCursorX < 0.5f) "Esquerda" else "Direita"
                handConf = (activeSkinPixels / 260f).coerceIn(0.28f, 0.92f)

                val onEdge = smoothCursorX < 0.14f || smoothCursorX > 0.86f || smoothCursorY < 0.16f || smoothCursorY > 0.84f

                gesture = when {
                    fillRatio > 0.72f && spanY < 0.28f -> {
                        pinchHoldFrames = 0
                        controlsVisible = false
                        HandGestureType.CLOSED_FIST
                    }
                    smoothSpan > 0.34f && fillRatio < 0.54f -> {
                        pinchHoldFrames = 0
                        controlsVisible = true
                        HandGestureType.OPEN_PALM
                    }
                    spanX < 0.16f && spanY > 0.24f -> {
                        pinchHoldFrames = 0
                        HandGestureType.TWO_FINGERS
                    }
                    fillRatio in 0.48f..0.72f && smoothSpan < 0.30f -> {
                        pinchHoldFrames++
                        when {
                            onEdge -> HandGestureType.EDGE_RESIZE
                            pinchHoldFrames >= 5 -> HandGestureType.PINCH_DRAG
                            else -> HandGestureType.PINCH_CLICK
                        }
                    }
                    else -> {
                        pinchHoldFrames = 0
                        HandGestureType.TRACKING
                    }
                }
                lastGesture = gesture

                landmarks = buildArticulated21Landmarks(
                    centerX = smoothCursorX,
                    centerY = smoothCursorY,
                    scale = smoothSpan.coerceIn(0.12f, 0.38f),
                    gesture = gesture,
                    isRight = smoothCursorX >= 0.5f
                )
            } else {
                pinchHoldFrames = 0
                lastGesture = HandGestureType.NONE
            }

            // 4. Experimental Wall / Obstacle Perception (3x3 edge energy + expansion)
            val zones = MutableList(9) { 0f }
            var maxRisk = 0f
            var obstacleConf = 0f
            if (wallSensorEnabled) {
                val zw = gw / 3
                val zh = gh / 3
                val currentEnergy = FloatArray(9)
                for (zy in 0 until 3) {
                    for (zx in 0 until 3) {
                        val zIdx = zy * 3 + zx
                        var gradSum = 0f
                        var count = 0
                        val x0 = max(1, zx * zw)
                        val x1 = min(gw - 2, (zx + 1) * zw - 1)
                        val y0 = max(1, zy * zh)
                        val y1 = min(gh - 2, (zy + 1) * zh - 1)
                        for (yy in y0..y1) {
                            for (xx in x0..x1) {
                                val c = lumaGrid[yy * gw + xx]
                                val gx = abs(lumaGrid[yy * gw + xx + 1] - lumaGrid[yy * gw + xx - 1])
                                val gy = abs(lumaGrid[(yy + 1) * gw + xx] - lumaGrid[(yy - 1) * gw + xx])
                                val lap = abs(
                                    4f * c -
                                        lumaGrid[yy * gw + xx - 1] -
                                        lumaGrid[yy * gw + xx + 1] -
                                        lumaGrid[(yy - 1) * gw + xx] -
                                        lumaGrid[(yy + 1) * gw + xx]
                                )
                                gradSum += gx + gy + lap * 0.5f
                                count++
                            }
                        }
                        val energy = if (count > 0) gradSum / count else 0f
                        currentEnergy[zIdx] = energy
                        val expansion = (energy - prevZoneEnergy[zIdx]).coerceAtLeast(0f)
                        val risk = (energy * 1.9f + expansion * 4.5f).coerceIn(0f, 1f)
                        zones[zIdx] = risk
                        if (risk > maxRisk) maxRisk = risk
                    }
                }
                prevZoneEnergy = currentEnergy
                obstacleConf = when {
                    avgLuma < 0.14f -> 0.15f
                    avgLuma < 0.25f -> 0.35f
                    else -> 0.55f
                }
            }

            prevLuma = lumaGrid
            prevColProj = colProj
            prevRowProj = rowProj

            val status = buildString {
                append("Ativo • ")
                append(currentFps)
                append(" FPS")
                if (isDark) append(" • Ambiente escuro")
            }

            onState(
                VisionFrameState(
                    isCameraActive = true,
                    isFrontCamera = isFrontCamera,
                    fps = currentFps,
                    luminance = avgLuma,
                    isDarkEnvironment = isDark,
                    fakeGyroYaw = smoothedYaw,
                    fakeGyroPitch = smoothedPitch,
                    fakeGyroConfidence = gyroConfidence,
                    handDetected = handDetected,
                    handSide = handSide,
                    handConfidence = handConf,
                    cursorX = smoothCursorX,
                    cursorY = smoothCursorY,
                    gesture = gesture,
                    landmarks = landmarks,
                    obstacleZones = zones,
                    obstacleMaxRisk = maxRisk,
                    obstacleConfidence = obstacleConf,
                    controlsVisibleByGesture = controlsVisible,
                    statusMessage = status
                )
            )
        } finally {
            image.close()
        }
    }

    private fun estimateShift(prev: FloatArray, curr: FloatArray, maxShift: Int): Float {
        var bestShift = 0
        var bestError = Float.MAX_VALUE
        val n = min(prev.size, curr.size)
        for (s in -maxShift..maxShift) {
            var err = 0f
            var count = 0
            val start = max(0, -s)
            val end = min(n, n - s)
            for (i in start until end) {
                err += abs(prev[i] - curr[i + s])
                count++
            }
            if (count > 0) {
                val avgErr = err / count
                if (avgErr < bestError) {
                    bestError = avgErr
                    bestShift = s
                }
            }
        }
        return bestShift.toFloat()
    }

    /**
     * Generates the 21 MediaPipe-compatible anatomical hand landmark indices (0 wrist, 1-4 thumb,
     * 5-8 index, 9-12 middle, 13-16 ring, 17-20 pinky) aligned around the detected hand centroid
     * and shaped by the live gesture state.
     */
    private fun buildArticulated21Landmarks(
        centerX: Float,
        centerY: Float,
        scale: Float,
        gesture: HandGestureType,
        isRight: Boolean
    ): List<HandLandmark> {
        val sign = if (isRight) 1f else -1f
        val wristX = centerX
        val wristY = (centerY + scale * 0.42f).coerceIn(0f, 1f)

        val curlThumb = when (gesture) {
            HandGestureType.CLOSED_FIST -> 0.52f
            HandGestureType.PINCH_CLICK, HandGestureType.PINCH_DRAG, HandGestureType.EDGE_RESIZE -> 0.4f
            else -> 0f
        }
        val curlIndex = when (gesture) {
            HandGestureType.CLOSED_FIST -> 0.65f
            HandGestureType.PINCH_CLICK, HandGestureType.PINCH_DRAG, HandGestureType.EDGE_RESIZE -> 0.25f
            else -> 0f
        }
        val curlOthers = when (gesture) {
            HandGestureType.CLOSED_FIST -> 0.72f
            HandGestureType.TWO_FINGERS -> 0.65f
            HandGestureType.PINCH_CLICK, HandGestureType.PINCH_DRAG -> 0.15f
            else -> 0f
        }
        val curlMiddle = when (gesture) {
            HandGestureType.CLOSED_FIST -> 0.72f
            else -> 0f
        }

        fun finger(baseX: Float, baseY: Float, angleDeg: Float, len: Float, curl: Float): List<HandLandmark> {
            val rad = Math.toRadians(angleDeg.toDouble())
            val dx = sin(rad).toFloat()
            val dy = -cos(rad).toFloat()
            val seg = len / 3f * (1f - curl * 0.62f)
            return listOf(
                HandLandmark((baseX).coerceIn(0f, 1f), (baseY).coerceIn(0f, 1f)),
                HandLandmark((baseX + dx * seg).coerceIn(0f, 1f), (baseY + dy * seg).coerceIn(0f, 1f)),
                HandLandmark((baseX + dx * seg * 1.8f).coerceIn(0f, 1f), (baseY + dy * seg * 1.8f).coerceIn(0f, 1f)),
                HandLandmark((baseX + dx * seg * 2.5f).coerceIn(0f, 1f), (baseY + dy * seg * 2.5f).coerceIn(0f, 1f))
            )
        }

        val list = ArrayList<HandLandmark>(21)
        list.add(HandLandmark(wristX, wristY)) // 0: wrist

        // 1..4: Thumb
        list.addAll(
            finger(
                baseX = wristX - sign * scale * 0.22f,
                baseY = wristY - scale * 0.16f,
                angleDeg = -sign * 42f,
                len = scale * 0.72f,
                curl = curlThumb
            )
        )
        // 5..8: Index
        val idxBaseX = wristX - sign * scale * 0.17f
        val idxBaseY = wristY - scale * 0.42f
        val index = finger(idxBaseX, idxBaseY, -sign * 10f, scale * 0.92f, curlIndex)
        list.addAll(index)

        // Pinch snaps thumb tip toward index tip visually
        if (gesture == HandGestureType.PINCH_CLICK || gesture == HandGestureType.PINCH_DRAG || gesture == HandGestureType.EDGE_RESIZE) {
            val tip = index.last()
            list[4] = HandLandmark(
                ((list[4].x + tip.x) * 0.5f).coerceIn(0f, 1f),
                ((list[4].y + tip.y) * 0.5f).coerceIn(0f, 1f)
            )
        }

        // 9..12: Middle
        list.addAll(finger(wristX, wristY - scale * 0.45f, 0f, scale * 1.0f, curlMiddle))
        // 13..16: Ring
        list.addAll(finger(wristX + sign * scale * 0.16f, wristY - scale * 0.41f, sign * 12f, scale * 0.90f, curlOthers))
        // 17..20: Pinky
        list.addAll(finger(wristX + sign * scale * 0.30f, wristY - scale * 0.34f, sign * 24f, scale * 0.72f, curlOthers))

        // Ensure index tip matches cursor smoothness neatly
        val dist = hypot((list[8].x - centerX).toDouble(), (list[8].y - centerY).toDouble())
        if (dist > 0.6) {
            list[8] = HandLandmark(centerX, centerY)
        }
        return list
    }
}
