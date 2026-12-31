package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.dp
import com.example.R
import kotlin.math.PI
import kotlin.math.sin

/** Tempo semua animasi beranda. */
private const val BPM = 128f

/** 1 tepat di ketukan, lalu meluruh ke 0. */
fun homeBeatKick(timeSec: Float): Float {
    val k = 1f - (timeSec * BPM / 60f) % 1f
    return k * k * k
}

/** Wallpaper beranda dengan denyut halus dan percikan cahaya. */
@Composable
fun HomeStageCanvas(
    timeSec: () -> Float,
    controlsTopPx: () -> Float,
    reduceFlashes: Boolean,
    modifier: Modifier = Modifier,
) {
    val bg = ImageBitmap.imageResource(R.drawable.home_bg)
    Canvas(modifier.fillMaxSize()) {
        val t = timeSec()
        val zoom = 1f + if (reduceFlashes) 0f else 0.006f * homeBeatKick(t)
        drawRect(Color(0xFF0B0B12))
        withTransform({ scale(zoom, zoom, Offset(size.width / 2f, size.height * 0.3f)) }) { drawCover(bg) }

        // Gelapkan area tombol supaya teks tetap jelas.
        val top = controlsTopPx().takeIf { it > 0f } ?: (size.height * 0.55f)
        drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, Color(0xB30B0B12)), top - 80.dp.toPx(), top + 40.dp.toPx()),
            Offset(0f, top - 80.dp.toPx()), Size(size.width, size.height - top + 80.dp.toPx()),
        )

        for (k in 0 until 24) {
            val life = (t * (0.07f + (k % 5) * 0.015f) + k * 0.618f) % 1f
            val x = size.width * ((k * 0.382f) % 1f) + sin(t + k) * 10.dp.toPx()
            drawCircle(
                Color(0xFFC084FC).copy(alpha = sin(life * PI.toFloat()) * 0.6f),
                (1f + k % 3 * 0.6f).dp.toPx(),
                Offset(x, size.height * (1f - life * 0.8f)),
                blendMode = BlendMode.Plus,
            )
        }
    }
}
