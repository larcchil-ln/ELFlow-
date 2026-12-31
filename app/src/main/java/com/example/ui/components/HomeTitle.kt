package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.R
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/** Logo ELFlow yang diam, dengan kilau menyapu dan bintang kecil berkelip. */
@Composable
fun HomeTitle(timeSec: () -> Float, reduceFlashes: Boolean, modifier: Modifier = Modifier) {
    val logo = ImageBitmap.imageResource(R.drawable.logo_title)
    // Lapisan terpisah supaya kilau hanya mengenai gambar logo
    Canvas(modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        val t = timeSec()
        val a = ((t - 0.15f) / 0.6f).coerceIn(0f, 1f)
        if (a <= 0f) return@Canvas
        val s = min(size.width / logo.width, size.height / logo.height)
        val w = (logo.width * s).toInt()
        val h = (logo.height * s).toInt()
        val left = (size.width.toInt() - w) / 2
        val top = (size.height.toInt() - h) / 2
        drawImage(logo, dstOffset = IntOffset(left, top), dstSize = IntSize(w, h), alpha = a)
        if (reduceFlashes) return@Canvas

        // Pita cahaya miring tiap 2,5 detik
        val sweep = (t % 2.5f) / 1.1f
        if (sweep < 1f) {
            val band = w * 0.18f
            val x = left - band * 2f + (w + band * 4f) * sweep
            drawRect(
                Brush.linearGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = 0.9f), Color.Transparent),
                    start = Offset(x - band, 0f), end = Offset(x + band, band * 0.6f),
                ),
                blendMode = BlendMode.SrcAtop,
            )
        }

        // Bintang berkelip di ujung-ujung logo
        listOf(0.14f to 0.22f, 0.83f to 0.18f, 0.66f to 0.72f, 0.5f to 0.06f).forEachIndexed { i, (fx, fy) ->
            val k = sin((t * 0.6f + i * 0.27f) % 1f * PI.toFloat())
            val r = h * 0.09f * k * k * k * k
            val c = Offset(left + w * fx, top + h * fy)
            drawLine(Color.White, Offset(c.x - r, c.y), Offset(c.x + r, c.y), h * 0.012f)
            drawLine(Color.White, Offset(c.x, c.y - r), Offset(c.x, c.y + r), h * 0.012f)
        }
    }
}
