package com.example.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.ui.theme.CoralBtnBot
import com.example.ui.theme.CoralBtnShadow
import com.example.ui.theme.CoralBtnTop
import com.example.ui.theme.LampShadowBrown
import com.example.ui.theme.LampYellowBtnBot
import com.example.ui.theme.LampYellowBtnTop
import com.example.ui.theme.NightIndigo
import com.example.ui.theme.ToscaBtnBot
import com.example.ui.theme.ToscaBtnShadow
import com.example.ui.theme.ToscaBtnTop

enum class ELFlowNoteSkin { KUNING, TOSKA, KORAL }

/**
 * Draws the exact supplied note pill SVG artwork (not-kuning.svg, not-toska.svg, not-koral.svg):
 * viewBox 120x44:
 * - Shadow rect (4, 9, 112, 32, rx=16)
 * - Gradient face rect (4, 3, 112, 32, rx=16) stroke #fff width 3
 * - Eye path M36 19 Q60 5 84 19 Q60 33 36 19 Z fill #141843
 * - Pupil circle (60, 19, r=5) fill #fff
 */
fun DrawScope.drawELFlowNoteSvg(
    center: Offset,
    width: Float,
    skin: ELFlowNoteSkin,
    alpha: Float = 1f,
) {
    val scale = width / 120f
    val (gradTop, gradBot, shadowCol) = when (skin) {
        ELFlowNoteSkin.KUNING -> Triple(LampYellowBtnTop, LampYellowBtnBot, LampShadowBrown)
        ELFlowNoteSkin.TOSKA -> Triple(ToscaBtnTop, ToscaBtnBot, ToscaBtnShadow)
        ELFlowNoteSkin.KORAL -> Triple(CoralBtnTop, CoralBtnBot, CoralBtnShadow)
    }

    withTransform({
        translate(left = center.x - 60f * scale, top = center.y - 22f * scale)
    }) {
        // Shadow pill (x=4, y=9, w=112, h=32, rx=16)
        drawRoundRect(
            color = shadowCol.copy(alpha = alpha),
            topLeft = Offset(4f * scale, 9f * scale),
            size = Size(112f * scale, 32f * scale),
            cornerRadius = CornerRadius(16f * scale, 16f * scale),
        )
        // Main gradient pill (x=4, y=3, w=112, h=32, rx=16)
        drawRoundRect(
            brush = Brush.verticalGradient(
                0f to gradTop.copy(alpha = alpha),
                1f to gradBot.copy(alpha = alpha),
                startY = 3f * scale,
                endY = 35f * scale,
            ),
            topLeft = Offset(4f * scale, 3f * scale),
            size = Size(112f * scale, 32f * scale),
            cornerRadius = CornerRadius(16f * scale, 16f * scale),
        )
        // White border stroke width 3
        drawRoundRect(
            color = Color.White.copy(alpha = alpha),
            topLeft = Offset(4f * scale, 3f * scale),
            size = Size(112f * scale, 32f * scale),
            cornerRadius = CornerRadius(16f * scale, 16f * scale),
            style = Stroke(width = 3f * scale),
        )
        // Eye silhouette: M36 19 Q60 5 84 19 Q60 33 36 19 Z fill #141843
        val eye = Path().apply {
            moveTo(36f * scale, 19f * scale)
            quadraticTo(60f * scale, 5f * scale, 84f * scale, 19f * scale)
            quadraticTo(60f * scale, 33f * scale, 36f * scale, 19f * scale)
            close()
        }
        drawPath(path = eye, color = NightIndigo.copy(alpha = alpha))
        // White pupil: cx=60 cy=19 r=5
        drawCircle(
            color = Color.White.copy(alpha = alpha),
            radius = 5f * scale,
            center = Offset(60f * scale, 19f * scale),
        )
    }
}
