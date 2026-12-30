package com.example.ui.components

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.res.imageResource
import com.example.R
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

private const val COLS = 54
private const val ROWS = 116

/**
 * Bagian tubuh yang digerakkan di stage_bg (piksel gambar). Gerakannya kecil dan lokal:
 * [dx]/[dy] jarak geser, [rate] siklus per ketukan, [phase] supaya tiap orang tidak seragam.
 */
private class Part(
    val x: Float, val y: Float, val r: Float,
    val dx: Float, val dy: Float, val rate: Float, val phase: Float,
)

private val Parts = listOf(
    // gitaris tengah: badan berayun, kepala mengangguk, tangan menggenjreng
    Part(625f, 400f, 230f, 6f, 0f, 0.25f, 0f),
    Part(618f, 250f, 80f, 2f, 7f, 0.5f, 0f),
    Part(570f, 490f, 55f, 2f, 7f, 1f, 0f),
    // gitaris kiri
    Part(160f, 470f, 160f, 5f, 0f, 0.25f, 0.35f),
    Part(133f, 362f, 62f, 2f, 6f, 0.5f, 0.2f),
    Part(113f, 482f, 45f, 2f, 6f, 1f, 0.3f),
    // gitaris kanan
    Part(970f, 470f, 140f, 5f, 0f, 0.25f, 0.6f),
    Part(950f, 362f, 62f, 2f, 6f, 0.5f, 0.55f),
    Part(943f, 460f, 45f, 2f, 6f, 1f, 0.6f),
    // drummer: kepala dan dua tangan bergantian
    Part(404f, 250f, 55f, 2f, 5f, 0.5f, 0f),
    Part(362f, 226f, 48f, 0f, 9f, 0.5f, 0f),
    Part(452f, 226f, 48f, 0f, 9f, 0.5f, 0.5f),
)

private val StageLamps = listOf(
    Offset(83f, 30f), Offset(260f, 23f), Offset(415f, 30f), Offset(555f, 18f), Offset(667f, 30f),
    Offset(834f, 30f), Offset(998f, 27f), Offset(23f, 113f), Offset(23f, 155f),
)

/** Panggung game: gerakan halus per pemain, penonton melambai pelan, sorot lampu lembut. */
@Composable
fun LiveBandStage(songTimeMs: Long, bpm: Int, beatOffsetMs: Long, reduceFlashes: Boolean) {
    val image = ImageBitmap.imageResource(R.drawable.stage_bg)
    val bitmap = remember(image) { image.asAndroidBitmap() }
    val verts = remember { FloatArray((COLS + 1) * (ROWS + 1) * 2) }
    val paint = remember { Paint(Paint.FILTER_BITMAP_FLAG) }

    Canvas(Modifier.fillMaxSize()) {
        val t = songTimeMs / 1000f
        val beat = (songTimeMs - beatOffsetMs) * bpm.coerceIn(60, 200) / 60_000f
        val tau = 2f * PI.toFloat()
        val s = max(size.width / bitmap.width, size.height / bitmap.height)
        val left = (size.width - bitmap.width * s) / 2f
        val moveX = FloatArray(Parts.size) { Parts[it].dx * sin((beat * Parts[it].rate + Parts[it].phase) * tau) }
        val moveY = FloatArray(Parts.size) { Parts[it].dy * sin((beat * Parts[it].rate + Parts[it].phase) * tau) }

        for (j in 0..ROWS) {
            val y = j * bitmap.height / ROWS.toFloat()
            for (i in 0..COLS) {
                val x = i * bitmap.width / COLS.toFloat()
                var dx = 0f
                var dy = 0f
                for (n in Parts.indices) {
                    val p = Parts[n]
                    val ex = (x - p.x) / p.r
                    val ey = (y - p.y) / p.r
                    val d = ex * ex + ey * ey
                    if (d < 1f) {
                        val wgt = (1f - d) * (1f - d) * (3f - 2f * (1f - d))
                        val soft = wgt.coerceAtMost(1f)
                        dx += moveX[n] * soft
                        dy += moveY[n] * soft
                    }
                }
                // Penonton: ayunan pelan yang tidak serempak, tanpa lompat-lompat
                val crowd = ((y - 700f) / 200f).coerceIn(0f, 1f)
                if (crowd > 0f) {
                    val group = sin(x * 0.011f + y * 0.007f) * 2f
                    dx += crowd * 7f * sin(t * 1.7f + group)
                    dy += crowd * 3f * sin(t * 2.3f + group * 1.6f)
                }
                if (i == 0 || i == COLS) dx = 0f
                if (j == 0 || j == ROWS) dy = 0f
                val v = (j * (COLS + 1) + i) * 2
                verts[v] = left + (x + dx) * s
                verts[v + 1] = (y + dy) * s
            }
        }
        drawIntoCanvas { it.nativeCanvas.drawBitmapMesh(bitmap, COLS, ROWS, verts, 0, null, 0, paint) }

        StageLamps.forEachIndexed { n, lamp ->
            val color = if (n % 2 == 0) Color(0xFFFF3D8B) else Color(0xFF47C8FF)
            // Lampu bernapas pelan, tidak berkedip
            val level = if (reduceFlashes) 0.2f else 0.28f + 0.18f * sin(t * 1.8f + n * 1.3f)
            val c = Offset(left + lamp.x * s, lamp.y * s)
            val r = 80f * s
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = level), Color.Transparent), c, r), r, c, blendMode = BlendMode.Plus)
        }

        // Sorot lampu menyapu area band
        val beam = androidx.compose.ui.graphics.Path()
        listOf(260f, 555f, 834f).forEachIndexed { n, x ->
            val from = Offset(left + x * s, 30f * s)
            val ex = from.x + sin(t * (if (reduceFlashes) 0.25f else 0.6f) + n * 2.1f) * 220f * s
            beam.reset()
            beam.moveTo(from.x, from.y)
            beam.lineTo(ex - 80f * s, 680f * s)
            beam.lineTo(ex + 80f * s, 680f * s)
            beam.close()
            val color = if (n == 1) Color(0xFFD63DFF) else Color(0xFF47C8FF)
            drawPath(beam, Brush.verticalGradient(listOf(color.copy(alpha = 0.16f), Color.Transparent), from.y, 680f * s), blendMode = BlendMode.Plus)
        }
    }
}
