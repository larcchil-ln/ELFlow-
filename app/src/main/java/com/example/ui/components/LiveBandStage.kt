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

private const val COLS = 40
private const val ROWS = 80

/** Area satu pemain di stage_bg (piksel gambar): pusat, radius, fase goyang. */
private class Player(val x: Float, val y: Float, val rx: Float, val ry: Float, val phase: Float)

private val Band = listOf(
    Player(165f, 470f, 150f, 180f, 0.5f),
    Player(640f, 420f, 210f, 270f, 0f),
    Player(970f, 470f, 130f, 180f, 1.5f),
    Player(410f, 270f, 100f, 120f, 1f), // drummer
)

private val StageLamps = listOf(
    Offset(83f, 30f), Offset(260f, 23f), Offset(415f, 30f), Offset(555f, 18f), Offset(667f, 30f),
    Offset(834f, 30f), Offset(998f, 27f), Offset(23f, 113f), Offset(23f, 155f),
)

/** Panggung game: pemain band dan penonton bergoyang ikut tempo, lampu berkedip dan menyapu. */
@Composable
fun LiveBandStage(songTimeMs: Long, bpm: Int, beatOffsetMs: Long, bass: Float, reduceFlashes: Boolean) {
    val image = ImageBitmap.imageResource(R.drawable.stage_bg)
    val bitmap = remember(image) { image.asAndroidBitmap() }
    val verts = remember { FloatArray((COLS + 1) * (ROWS + 1) * 2) }
    val paint = remember { Paint(Paint.FILTER_BITMAP_FLAG) }

    Canvas(Modifier.fillMaxSize()) {
        val t = songTimeMs / 1000f
        val beat = (songTimeMs - beatOffsetMs).coerceAtLeast(0L) * bpm.coerceAtLeast(60) / 60_000f
        val k = 1f - beat % 1f
        val kick = k * k * k
        val s = max(size.width / bitmap.width, size.height / bitmap.height)
        val left = (size.width - bitmap.width * s) / 2f

        for (j in 0..ROWS) {
            val y = j * bitmap.height / ROWS.toFloat()
            for (i in 0..COLS) {
                val x = i * bitmap.width / COLS.toFloat()
                var dx = 0f
                var dy = 0f
                for (p in Band) {
                    val ex = (x - p.x) / p.rx
                    val ey = (y - p.y) / p.ry
                    val d = ex * ex + ey * ey
                    if (d < 1.6f) {
                        val wgt = ((1.6f - d) / 1.2f).coerceAtMost(1f)
                        // Badan atas berayun lebih jauh daripada kaki
                        val upper = ((p.y + p.ry - y) / (2f * p.ry)).coerceIn(0f, 1f)
                        dx += wgt * upper * 16f * sin((beat * 0.5f + p.phase) * PI.toFloat())
                        dy += wgt * upper * 18f * kick
                    }
                }
                val crowd = ((y - 690f) / 120f).coerceIn(0f, 1f)
                if (crowd > 0f) {
                    dy -= crowd * (kick * 22f + 9f * sin(t * 6f + x * 0.025f + y * 0.012f))
                    dx += crowd * 8f * sin(t * 3f + x * 0.014f + y * 0.02f)
                }
                if (i == 0 || i == COLS) dx = 0f
                if (j == 0 || j == ROWS) dy = 0f
                val v = (j * (COLS + 1) + i) * 2
                verts[v] = left + (x + dx) * s
                verts[v + 1] = (y + dy) * s
            }
        }
        drawIntoCanvas { it.nativeCanvas.drawBitmapMesh(bitmap, COLS, ROWS, verts, 0, null, 0, paint) }

        val step = beat.toInt()
        StageLamps.forEachIndexed { n, lamp ->
            val color = if (n % 2 == 0) Color(0xFFFF3D8B) else Color(0xFF47C8FF)
            val level = if (reduceFlashes) 0.3f else if ((step + n) % 3 == 0) 0.4f + 0.6f * kick else 0.12f
            val c = Offset(left + lamp.x * s, lamp.y * s)
            val r = (50f + 45f * level + 25f * bass) * s
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = level), Color.Transparent), c, r), r, c, blendMode = BlendMode.Plus)
        }

        // Sorot lampu menyapu area band
        val beam = androidx.compose.ui.graphics.Path()
        listOf(260f, 555f, 834f).forEachIndexed { n, x ->
            val from = Offset(left + x * s, 30f * s)
            val ex = from.x + sin(t * (if (reduceFlashes) 0.4f else 1.3f) + n * 2.1f) * 220f * s
            beam.reset()
            beam.moveTo(from.x, from.y)
            beam.lineTo(ex - 80f * s, 680f * s)
            beam.lineTo(ex + 80f * s, 680f * s)
            beam.close()
            val color = if (n == 1) Color(0xFFD63DFF) else Color(0xFF47C8FF)
            drawPath(beam, Brush.verticalGradient(listOf(color.copy(alpha = 0.22f + 0.15f * bass), Color.Transparent), from.y, 680f * s), blendMode = BlendMode.Plus)
        }
    }
}
