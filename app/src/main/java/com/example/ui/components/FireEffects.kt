package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/* Efek api prosedural: dihitung dari waktu, tanpa daftar partikel, jadi ringan. */

private val FlameRed = Color(0xFFFF2A00)
private val FlameOrange = Color(0xFFFF7A00)
private val FlameYellow = Color(0xFFFFD43B)

private fun frac(v: Float) = v - kotlin.math.floor(v)

private fun DrawScope.tongue(x: Float, y: Float, halfW: Float, height: Float, sway: Float, color: Color) {
    val path = Path().apply {
        moveTo(x - halfW, y)
        cubicTo(x - halfW * 1.2f, y - height * 0.35f, x + sway - halfW * 0.2f, y - height * 0.6f, x + sway, y - height)
        cubicTo(x + sway * 0.4f + halfW * 0.4f, y - height * 0.55f, x + halfW * 1.2f, y - height * 0.3f, x + halfW, y)
        quadraticTo(x, y + halfW * 0.7f, x - halfW, y)
        close()
    }
    drawPath(path, color, blendMode = BlendMode.Plus)
}

private fun DrawScope.sparkle(c: Offset, r: Float, color: Color) {
    drawLine(color, Offset(c.x - r, c.y), Offset(c.x + r, c.y), r * 0.22f, StrokeCap.Round, blendMode = BlendMode.Plus)
    drawLine(color, Offset(c.x, c.y - r), Offset(c.x, c.y + r), r * 0.22f, StrokeCap.Round, blendMode = BlendMode.Plus)
    drawCircle(Color.White.copy(alpha = color.alpha), r * 0.22f, c)
}

/** Api menyala di atas tombol. intensity 0..1 membesar selama not ditahan. */
fun DrawScope.drawHoldFire(center: Offset, radius: Float, time: Float, intensity: Float, tint: Color) {
    val power = 0.55f + 0.65f * intensity.coerceIn(0f, 1f)
    drawCircle(
        color = FlameOrange.copy(alpha = 0.22f * power),
        radius = radius * (1.15f + 0.08f * sin(time * 17f)),
        center = center,
        blendMode = BlendMode.Plus,
    )
    val layers = listOf(
        Triple(FlameRed.copy(alpha = 0.55f), 1.0f, 7),
        Triple(FlameOrange.copy(alpha = 0.6f), 0.72f, 5),
        Triple(FlameYellow.copy(alpha = 0.7f), 0.45f, 3),
    )
    layers.forEachIndexed { layer, (color, scale, count) ->
        for (i in 0 until count) {
            val t = i / (count - 1f) - 0.5f
            val flicker = 0.75f + 0.25f * sin(time * (13f + i * 1.7f) + i * 2.3f + layer)
            val height = radius * 2.3f * power * scale * flicker * (1f - t * t * 1.4f)
            val sway = sin(time * 9f + i * 1.9f + layer) * radius * 0.22f
            tongue(center.x + t * radius * 1.5f * scale, center.y, radius * 0.3f * scale + radius * 0.06f, height, sway, color)
        }
    }
    // Bara dan kilau yang naik
    for (i in 0 until 14) {
        val life = frac(time * (0.9f + (i % 4) * 0.2f) + i * 0.137f)
        val x = center.x + sin(i * 12.9f) * radius * 0.9f + sin(time * 5f + i) * radius * 0.18f
        val y = center.y - life * radius * 3.4f * power
        val a = 1f - life
        if (i % 3 == 0) {
            sparkle(Offset(x, y), radius * 0.16f * a + 2f, tint.copy(alpha = a))
        } else {
            drawCircle(FlameYellow.copy(alpha = a), radius * 0.045f * a + 1.5f, Offset(x, y), blendMode = BlendMode.Plus)
        }
    }
}

/** Api yang menjilat sepanjang ekor not panjang. */
fun DrawScope.drawTailFire(start: Offset, end: Offset, halfW: Float, time: Float) {
    for (i in 0 until 9) {
        val f = frac(i / 9f + time * 0.8f)
        val x = start.x + (end.x - start.x) * f
        val y = start.y + (end.y - start.y) * f
        val w = halfW * (1f - f * 0.4f)
        for (side in intArrayOf(-1, 1)) {
            val h = w * (1.6f + sin(time * 15f + i * 2f + side) * 0.5f)
            tongue(x + side * w * 0.85f, y, w * 0.4f, h, side * w * 0.45f, FlameOrange.copy(alpha = 0.6f * (1f - f * 0.6f)))
        }
        if (i % 3 == 0) sparkle(Offset(x + sin(i * 7f + time * 6f) * w * 1.8f, y), w * 0.35f, Color.White.copy(alpha = 1f - f))
    }
}

/** Ledakan saat not panjang ditahan sampai habis. age 0..1 */
fun DrawScope.drawHoldBurst(center: Offset, radius: Float, age: Float, tint: Color, calm: Boolean) {
    val a = (1f - age).coerceIn(0f, 1f)
    val out = 1f - a * a * a
    for (k in 0..1) {
        val r = radius * (0.8f + out * (2.2f - k * 0.7f))
        drawOval(
            color = (if (k == 0) tint else Color.White).copy(alpha = a),
            topLeft = Offset(center.x - r, center.y - r * 0.5f),
            size = Size(r * 2f, r),
            style = Stroke(width = radius * 0.2f * a + 2f),
        )
    }
    if (!calm) {
        tongue(center.x, center.y, radius * 0.8f * a, radius * 6f * out, 0f, FlameOrange.copy(alpha = 0.7f * a))
        tongue(center.x, center.y, radius * 0.4f * a, radius * 4.5f * out, 0f, FlameYellow.copy(alpha = 0.85f * a))
    }
    val rays = if (calm) 8 else 18
    for (i in 0 until rays) {
        val angle = (i * 2f * PI.toFloat() / rays) + sin(i * 5f) * 0.2f
        val dist = radius * out * (2.2f + (i % 3) * 0.7f)
        val p = Offset(center.x + cos(angle) * dist, center.y + sin(angle) * dist * 0.75f + age * age * radius * 2f)
        sparkle(p, radius * 0.24f * a + 2f, (if (i % 2 == 0) FlameYellow else tint).copy(alpha = a))
    }
}
