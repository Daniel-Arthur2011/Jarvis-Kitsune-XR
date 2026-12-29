package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.data.HandGestureType
import com.example.data.VisionFrameState
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonRed
import com.example.ui.theme.TechOrange
import com.example.ui.theme.TextPrimary

private val HAND_CONNECTIONS = listOf(
    0 to 1, 1 to 2, 2 to 3, 3 to 4,       // Thumb
    0 to 5, 5 to 6, 6 to 7, 7 to 8,       // Index
    0 to 9, 9 to 10, 10 to 11, 11 to 12,  // Middle
    0 to 13, 13 to 14, 14 to 15, 15 to 16,// Ring
    0 to 17, 17 to 18, 18 to 19, 19 to 20,// Pinky
    5 to 9, 9 to 13, 13 to 17             // Palm arch
)

/**
 * Meta Quest 3S–inspired translucent neon red articulated 21-point hand mesh overlay.
 * Always rendered ABOVE virtual UI panels, never behind them.
 * Never opens the home menu automatically on hand detection.
 */
@Composable
fun HandOverlayCanvas(
    visionState: VisionFrameState,
    opacity: Float,
    glowIntensity: Float,
    modifier: Modifier = Modifier
) {
    if (!visionState.handDetected || visionState.landmarks.size < 21) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val alpha = opacity.coerceIn(0.18f, 0.95f)
        val glow = glowIntensity.coerceIn(0.1f, 1f)
        val points = visionState.landmarks.map { Offset(it.x * size.width, it.y * size.height) }

        val meshColor = when (visionState.gesture) {
            HandGestureType.PINCH_CLICK,
            HandGestureType.PINCH_DRAG,
            HandGestureType.EDGE_RESIZE -> TechOrange
            HandGestureType.TWO_FINGERS -> ElectricBlue
            else -> NeonRed
        }

        // Translucent volumetric palm/bone aura
        for ((a, b) in HAND_CONNECTIONS) {
            drawLine(
                color = meshColor.copy(alpha = alpha * 0.36f * glow),
                start = points[a],
                end = points[b],
                strokeWidth = 24f * (0.6f + glow * 0.5f),
                cap = StrokeCap.Round
            )
            // Thin futuristic neon bone core
            drawLine(
                color = meshColor.copy(alpha = (alpha + 0.25f).coerceAtMost(1f)),
                start = points[a],
                end = points[b],
                strokeWidth = 3.2f,
                cap = StrokeCap.Round
            )
        }

        // 21 articulated joint nodes
        points.forEachIndexed { index, pt ->
            val isTip = index == 4 || index == 8 || index == 12 || index == 16 || index == 20
            drawCircle(
                color = meshColor.copy(alpha = alpha * 0.45f * glow),
                radius = if (isTip) 16f else 10f,
                center = pt
            )
            drawCircle(
                color = if (isTip) TextPrimary else meshColor,
                radius = if (isTip) 5.5f else 3.5f,
                center = pt
            )
        }

        // Crisp white index-finger pointer cursor (pinch ring animated by state)
        val cursor = Offset(visionState.cursorX * size.width, visionState.cursorY * size.height)
        val isPinch = visionState.gesture == HandGestureType.PINCH_CLICK ||
            visionState.gesture == HandGestureType.PINCH_DRAG ||
            visionState.gesture == HandGestureType.EDGE_RESIZE

        drawCircle(
            color = (if (isPinch) TechOrange else TextPrimary).copy(alpha = 0.85f),
            radius = if (isPinch) 20f else 14f,
            center = cursor,
            style = Stroke(width = if (isPinch) 3.5f else 2f)
        )
        drawCircle(
            color = Color.White,
            radius = if (isPinch) 6f else 4.5f,
            center = cursor
        )
    }
}
