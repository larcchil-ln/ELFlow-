package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.ui.theme.LampShadowBrown
import com.example.ui.theme.LampYellowLight
import com.example.ui.theme.Tosca
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface

/**
 * Exact inline rendering of logo-elflow.svg (viewBox 520x180) using local Unbounded 900 font:
 * - Shadow text "ELFlow" at (260, 122) fill #8A3208
 * - Main text "ELFlow" at (260, 110) linear gradient #FFF3A6 -> #FF9A1F with white stroke width 3
 * - Wavy cyan underline M60 155 Q160 120 260 155 T460 155 stroke #35E0C8 width 12 round cap
 */
@Composable
fun ELFlowLogo(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val unboundedTypeface = remember(context) {
        val raw = runCatching { ResourcesCompat.getFont(context, R.font.unbounded) }.getOrNull()
        Typeface.create(raw ?: Typeface.DEFAULT, Typeface.BOLD)
    }

    Canvas(modifier = modifier.aspectRatio(520f / 180f)) {
        val sx = size.width / 520f
        val sy = size.height / 180f
        val unit = minOf(sx, sy)
        val cx = 260f * sx

        // Exact text geometry from logo-elflow.svg
        drawIntoCanvas { canvas ->
            val nc = canvas.nativeCanvas
            val fontSize = 92f * unit

            // Drop shadow text at y=122, fill #8A3208
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = unboundedTypeface
                textAlign = Paint.Align.CENTER
                textSize = fontSize
                isFakeBoldText = true
                color = 0xFF8A3208.toInt()
                style = Paint.Style.FILL
            }
            nc.drawText("ELFlow", cx, 122f * sy, shadowPaint)

            // Main gradient fill text at y=110 (#FFF3A6 -> #FF9A1F)
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = unboundedTypeface
                textAlign = Paint.Align.CENTER
                textSize = fontSize
                isFakeBoldText = true
                style = Paint.Style.FILL
                shader = LinearGradient(
                    0f, 38f * sy,
                    0f, 118f * sy,
                    0xFFFFF3A6.toInt(),
                    0xFFFF9A1F.toInt(),
                    Shader.TileMode.CLAMP,
                )
            }
            // White outline stroke width 3 (drawn cleanly behind/around text)
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = unboundedTypeface
                textAlign = Paint.Align.CENTER
                textSize = fontSize
                isFakeBoldText = true
                color = android.graphics.Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 3f * unit
                strokeJoin = Paint.Join.ROUND
            }
            nc.drawText("ELFlow", cx, 110f * sy, strokePaint)
            nc.drawText("ELFlow", cx, 110f * sy, fillPaint)
        }

        // Exact cyan wave: M60 155 Q160 120 260 155 T460 155
        // Smooth quadratic mirror control point for T460 155 = (2*260 - 160, 2*155 - 120) = (360, 190)
        val wave = Path().apply {
            moveTo(60f * sx, 155f * sy)
            quadraticTo(160f * sx, 120f * sy, 260f * sx, 155f * sy)
            quadraticTo(360f * sx, 190f * sy, 460f * sx, 155f * sy)
        }
        drawPath(
            path = wave,
            color = Tosca,
            style = Stroke(width = 12f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}
