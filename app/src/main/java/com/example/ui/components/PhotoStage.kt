package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.R
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

/** Latar panggung animatif untuk layar menu, analisis, kalibrasi, dan hasil. */
@Composable
fun PhotoStage(calm: Boolean, modifier: Modifier = Modifier) {
    val bg = ImageBitmap.imageResource(R.drawable.home_bg)
    val smoke = ImageBitmap.imageResource(R.drawable.home_smoke)
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = System.nanoTime()
        while (true) withFrameNanos { time.floatValue = (System.nanoTime() - start) / 1e9f }
    }
    Canvas(modifier.fillMaxSize()) {
        val t = time.floatValue
        val w = size.width
        val h = size.height
        val s = max(w / bg.width, h / bg.height)
        val dw = (bg.width * s).toInt()
        val dh = (bg.height * s).toInt()
        drawImage(bg, dstOffset = IntOffset((w - dw).toInt() / 2, (h - dh).toInt() / 2), dstSize = IntSize(dw, dh))
        drawRect(Color(0x800B0B12))

        val beam = androidx.compose.ui.graphics.Path()
        listOf(0.2f, 0.4f, 0.62f, 0.84f).forEachIndexed { i, x ->
            val color = if (i < 2) Color(0xFFD63DFF) else Color(0xFF3D8BFF)
            val ex = x * w + sin(t * (if (calm) 0.25f else 0.7f) + i * 1.8f) * w * 0.22f
            beam.reset()
            beam.moveTo(x * w, h * 0.07f)
            beam.lineTo(ex - w * 0.09f, h * 0.75f)
            beam.lineTo(ex + w * 0.09f, h * 0.75f)
            beam.close()
            drawPath(beam, Brush.verticalGradient(listOf(color.copy(alpha = 0.22f), Color.Transparent), h * 0.07f, h * 0.75f), blendMode = BlendMode.Plus)
        }
        for (k in 0 until 8) {
            val life = (t * 0.07f + k * 0.131f) % 1f
            val side = (k % 2).toFloat()
            val cx = w * (side + (0.05f + life * 0.3f) * (1f - 2f * side))
            val d = w * (0.45f + life * 0.3f)
            drawImage(
                smoke,
                dstOffset = IntOffset((cx - d / 2).toInt(), (h * 0.74f - d / 2 - life * h * 0.08f).toInt()),
                dstSize = IntSize(d.toInt(), d.toInt()),
                alpha = sin(life * PI.toFloat()) * 0.4f,
                colorFilter = ColorFilter.tint(if (side == 0f) Color(0xFFD63DFF) else Color(0xFF3D8BFF)),
                blendMode = BlendMode.Screen,
            )
        }
        // Digelapkan sedikit supaya teks dan tombol terbaca
        drawRect(Color(0xFF070318).copy(alpha = 0.35f))
    }
}
