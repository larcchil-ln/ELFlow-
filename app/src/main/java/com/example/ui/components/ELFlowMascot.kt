package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.ui.theme.Cream
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.LampIrisAmber
import com.example.ui.theme.LampYellow
import com.example.ui.theme.ToscaIris
import kotlin.math.sin

/**
 * Exact inline rendering of maskot-mata.svg (viewBox 400x240):
 * - #mata-kiri:  path M20 100Q100 20 180 100Q100 175 20 100Z, amber iris #FFB000, scaled via scaleY around (100,100)
 * - #mata-kanan: path M220 100Q300 20 380 100Q300 175 220 100Z, tosca iris #22DCC4, scaled via scaleY around (300,100)
 * - smile:       path M160 195Q200 225 240 195 stroke #FFF6E0 width 9 round cap
 */
@Composable
fun ELFlowMascot(
    modifier: Modifier = Modifier,
    timeSec: Float = 0f,
    openness: Float = 1f,
    leftOpenness: Float = openness,
    rightOpenness: Float = openness,
    gazeX: Float = 0f,
    gazeY: Float = 0f,
    smile: Float = 0f,
    bassPulse: Float = 0f,
    overdriveGlow: Boolean = false,
) {
    Canvas(modifier = modifier.aspectRatio(400f / 240f)) {
        val sx = size.width / 400f
        val sy = size.height / 240f
        val unit = minOf(sx, sy)
        val bobY = sin(timeSec * 2.1f) * 4f * unit
        val pulseScale = 1f + bassPulse * 0.045f

        withTransform({
            translate(left = size.width / 2f, top = size.height / 2f + bobY)
            scale(scaleX = pulseScale, scaleY = pulseScale)
            translate(left = -200f * sx, top = -120f * sy)
        }) {
            if (overdriveGlow) {
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to LampYellow.copy(alpha = 0.28f),
                        0.6f to ToscaIris.copy(alpha = 0.14f),
                        1f to Color.Transparent,
                        center = Offset(200f * sx, 110f * sy),
                        radius = 210f * unit,
                    ),
                    radius = 210f * unit,
                    center = Offset(200f * sx, 110f * sy),
                )
            }

            // #mata-kiri scaled via scaleY according to left blink
            val leftScaleY = leftOpenness.coerceIn(0.08f, 1.24f)
            withTransform({
                scale(scaleX = 1f, scaleY = leftScaleY, pivot = Offset(100f * sx, 100f * sy))
            }) {
                drawMascotEye(
                    leftX = 20f * sx,
                    centerX = 100f * sx,
                    rightX = 180f * sx,
                    centerY = 100f * sy,
                    topCtrlY = 20f * sy,
                    botCtrlY = 175f * sy,
                    sx = sx,
                    sy = sy,
                    unit = unit,
                    irisColor = LampIrisAmber,
                    gazeX = gazeX,
                    gazeY = gazeY,
                    strokeColor = if (overdriveGlow) Color.White else LampYellow,
                )
            }

            // #mata-kanan scaled via scaleY according to right blink
            val rightScaleY = rightOpenness.coerceIn(0.08f, 1.24f)
            withTransform({
                scale(scaleX = 1f, scaleY = rightScaleY, pivot = Offset(300f * sx, 100f * sy))
            }) {
                drawMascotEye(
                    leftX = 220f * sx,
                    centerX = 300f * sx,
                    rightX = 380f * sx,
                    centerY = 100f * sy,
                    topCtrlY = 20f * sy,
                    botCtrlY = 175f * sy,
                    sx = sx,
                    sy = sy,
                    unit = unit,
                    irisColor = ToscaIris,
                    gazeX = gazeX,
                    gazeY = gazeY,
                    strokeColor = if (overdriveGlow) Color.White else LampYellow,
                )
            }

            // Exact smile curve: M160 195 Q200 225 240 195
            val smileBoost = smile.coerceIn(0f, 1f) * 14f * sy
            val smilePath = Path().apply {
                moveTo(160f * sx, 195f * sy)
                quadraticTo(200f * sx, 225f * sy + smileBoost, 240f * sx, 195f * sy)
            }
            drawPath(
                path = smilePath,
                color = Cream,
                style = Stroke(width = 9f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

private fun DrawScope.drawMascotEye(
    leftX: Float,
    centerX: Float,
    rightX: Float,
    centerY: Float,
    topCtrlY: Float,
    botCtrlY: Float,
    sx: Float,
    sy: Float,
    unit: Float,
    irisColor: Color,
    gazeX: Float,
    gazeY: Float,
    strokeColor: Color,
) {
    val eyePath = Path().apply {
        moveTo(leftX, centerY)
        quadraticTo(centerX, topCtrlY, rightX, centerY)
        quadraticTo(centerX, botCtrlY, leftX, centerY)
        close()
    }
    drawPath(path = eyePath, color = Color.White)
    clipPath(eyePath) {
        val ix = centerX + gazeX.coerceIn(-1f, 1f) * 16f * sx
        val iy = centerY + gazeY.coerceIn(-1f, 1f) * 9f * sy
        drawCircle(color = irisColor, radius = 35f * unit, center = Offset(ix, iy))
        drawCircle(color = DeepAbyss, radius = 17f * unit, center = Offset(ix, iy))
        drawCircle(color = Color.White, radius = 9f * unit, center = Offset(ix + 14f * sx, iy - 14f * sy))
    }
    drawPath(
        path = eyePath,
        color = strokeColor,
        style = Stroke(width = 12f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}
