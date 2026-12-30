package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import com.example.ui.theme.BloodRed
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.LampAmberDeep
import com.example.ui.theme.LampYellow
import com.example.ui.theme.LampYellowLight
import com.example.ui.theme.ScleraTint
import com.example.ui.theme.Tosca
import com.example.ui.theme.ToscaDeep
import com.example.ui.theme.ToscaLight
import com.example.ui.theme.WarmWhite
import kotlin.math.abs

/**
 * Dual-eye ELFlow mascot matching contoh-final_9d77436d.png & contoh-metal_bf670fa0.png:
 * - LEFT eye: Gold/Yellow iris with bright specular glint
 * - RIGHT eye: Electric Tosca iris with bright specular glint
 * - Both eyes framed in bold golden rims and independently mirror player blinks
 * - Curved mouth underneath smiles when hitting / overdrive, frowns briefly on miss
 */
@Composable
fun DualEyeMascot(
    blinkLeft: Float,
    blinkRight: Float,
    gazeX: Float = 0f,
    gazeY: Float = 0f,
    smile: Float = 0.6f,
    wideOpen: Boolean = false,
    overdriveActive: Boolean = false,
    isMissFrown: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val eyeCenterY = h * 0.36f
        val eyeSpacing = w * 0.25f
        val eyeWidth = w * 0.41f
        val eyeBaseH = h * 0.48f

        // Subtle background aura behind both eyes
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    (if (overdriveActive) LampYellow else BloodRed).copy(alpha = if (overdriveActive) 0.28f else 0.14f),
                    Color.Transparent,
                ),
                center = Offset(w * 0.5f, eyeCenterY),
                radius = w * 0.48f,
            ),
            radius = w * 0.48f,
            center = Offset(w * 0.5f, eyeCenterY),
        )

        val wideBoost = if (wideOpen) 1.18f else 1.0f
        // Left Eye — GOLD iris
        drawSingleMascotEye(
            cx = w * 0.5f - eyeSpacing,
            cy = eyeCenterY,
            eyeW = eyeWidth,
            eyeH = eyeBaseH * wideBoost,
            blink = blinkLeft.coerceIn(0f, 1f),
            gazeX = gazeX,
            gazeY = gazeY,
            irisColor = LampYellow,
            irisDeep = LampAmberDeep,
            irisLight = LampYellowLight,
            rimColor = LampYellow,
            overdriveActive = overdriveActive,
        )

        // Right Eye — TOSCA iris
        drawSingleMascotEye(
            cx = w * 0.5f + eyeSpacing,
            cy = eyeCenterY,
            eyeW = eyeWidth,
            eyeH = eyeBaseH * wideBoost,
            blink = blinkRight.coerceIn(0f, 1f),
            gazeX = gazeX,
            gazeY = gazeY,
            irisColor = Tosca,
            irisDeep = ToscaDeep,
            irisLight = ToscaLight,
            rimColor = LampYellow,
            overdriveActive = overdriveActive,
        )

        // Expressive curved mouth beneath eyes
        val mouthY = h * 0.77f
        val mouthHalfW = w * 0.135f
        val curveDelta = when {
            isMissFrown -> -h * 0.12f
            overdriveActive -> h * 0.19f
            else -> h * (0.10f + smile.coerceIn(0f, 1f) * 0.08f)
        }
        val mouthPath = Path().apply {
            moveTo(w * 0.5f - mouthHalfW, mouthY)
            quadraticTo(w * 0.5f, mouthY + curveDelta, w * 0.5f + mouthHalfW, mouthY)
        }
        drawPath(
            path = mouthPath,
            color = if (isMissFrown) BloodRed else WarmWhite,
            style = Stroke(width = (h * 0.068f).coerceAtLeast(5f), cap = StrokeCap.Round),
        )
    }
}

private fun DrawScope.drawSingleMascotEye(
    cx: Float,
    cy: Float,
    eyeW: Float,
    eyeH: Float,
    blink: Float,
    gazeX: Float,
    gazeY: Float,
    irisColor: Color,
    irisDeep: Color,
    irisLight: Color,
    rimColor: Color,
    overdriveActive: Boolean,
) {
    val openness = (1f - blink * 0.94f).coerceIn(0.06f, 1.2f)
    val hw = eyeW * 0.5f
    val hh = eyeH * 0.5f * openness

    val eyePath = Path().apply {
        moveTo(cx - hw, cy)
        quadraticTo(cx, cy - hh * 1.48f, cx + hw, cy)
        quadraticTo(cx, cy + hh * 1.48f, cx - hw, cy)
        close()
    }

    if (openness < 0.22f) {
        // Closed eye curve with bright golden lash
        val closed = Path().apply {
            moveTo(cx - hw * 0.95f, cy)
            quadraticTo(cx, cy + eyeH * 0.18f, cx + hw * 0.95f, cy)
        }
        drawPath(
            path = closed,
            color = if (overdriveActive) LampYellowLight else rimColor,
            style = Stroke(width = (eyeW * 0.09f).coerceAtLeast(6f), cap = StrokeCap.Round),
        )
        return
    }

    // Bright sclera
    drawPath(
        path = eyePath,
        brush = Brush.verticalGradient(
            colors = listOf(Color.White, WarmWhite, ScleraTint),
            startY = cy - hh,
            endY = cy + hh,
        ),
    )

    // Clipped iris + pupil + glint
    clipPath(eyePath) {
        val irisR = (eyeH * 0.42f).coerceAtMost(eyeW * 0.28f)
        val gx = gazeX.coerceIn(-1f, 1f) * irisR * 0.42f
        val gy = gazeY.coerceIn(-1f, 1f) * irisR * 0.28f
        val ic = Offset(cx + gx, cy + gy)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(irisLight, irisColor, irisDeep),
                center = Offset(ic.x - irisR * 0.2f, ic.y - irisR * 0.25f),
                radius = irisR * 1.25f,
            ),
            radius = irisR,
            center = ic,
        )
        drawCircle(
            color = DeepAbyss,
            radius = irisR * 0.47f,
            center = ic,
        )
        // Glossy specular dot
        drawCircle(
            color = Color.White,
            radius = irisR * 0.23f,
            center = Offset(ic.x + irisR * 0.28f, ic.y - irisR * 0.28f),
        )
    }

    // Bold golden outer rim
    val rimWidth = (eyeW * 0.078f).coerceIn(5f, 14f)
    drawPath(
        path = eyePath,
        color = rimColor,
        style = Stroke(width = rimWidth, cap = StrokeCap.Round),
    )
    if (abs(blink) > 0.05f && blink < 0.7f) {
        drawPath(
            path = eyePath,
            color = WarmWhite.copy(alpha = 0.22f),
            style = Stroke(width = rimWidth * 0.4f),
        )
    }
}
