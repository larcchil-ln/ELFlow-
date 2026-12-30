package com.example.ui.components

import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

private val Pink = Color(0xFFD63DFF)
private val Blue = Color(0xFF3D8BFF)

@Composable
fun CountdownStage(countValue: Int, songTitle: String, reduceFlashes: Boolean) {
    val context = LocalContext.current
    val bg = ImageBitmap.imageResource(R.drawable.countdown_stage)
    val smoke = ImageBitmap.imageResource(R.drawable.home_smoke)
    val numberFont = remember { ResourcesCompat.getFont(context, R.font.metal_mania) }
    val titleFont = remember { ResourcesCompat.getFont(context, R.font.unbounded) }
    val time = remember { mutableFloatStateOf(0f) }
    val punch = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        val start = System.nanoTime()
        while (true) withFrameNanos { time.floatValue = (System.nanoTime() - start) / 1e9f }
    }
    LaunchedEffect(countValue) {
        punch.snapTo(0f)
        punch.animateTo(1f, tween(600, easing = LinearEasing))
    }

    Canvas(Modifier.fillMaxSize()) {
        val t = time.floatValue
        val p = punch.value
        val w = size.width
        val h = size.height
        val hit = (1f - p) * (1f - p)

        // Panggung: memenuhi layar, kamera maju pelan dan menghentak tiap angka.
        val s = max(w / bg.width, h / bg.height)
        val bw = bg.width * s
        val bh = bg.height * s
        val zoom = 1f + t * 0.015f + 0.035f * hit
        withTransform({ scale(zoom, zoom, Offset(w / 2f, h * 0.6f)) }) {
            drawImage(
                bg,
                dstOffset = IntOffset(((w - bw) / 2f).toInt(), ((h - bh) / 2f).toInt()),
                dstSize = IntSize(bw.toInt(), bh.toInt()),
            )
        }

        // Sorot lampu menyapu
        val beam = androidx.compose.ui.graphics.Path()
        listOf(0.14f to Pink, 0.34f to Pink, 0.66f to Blue, 0.86f to Blue).forEachIndexed { i, (x, color) ->
            val fx = x * w
            val fy = h * 0.08f
            val ex = fx + sin(t * (1.6f + i * 0.3f) + i * 2f) * w * 0.3f
            beam.reset()
            beam.moveTo(fx, fy)
            beam.lineTo(ex - w * 0.1f, h * 0.72f)
            beam.lineTo(ex + w * 0.1f, h * 0.72f)
            beam.close()
            drawPath(beam, Brush.verticalGradient(listOf(color.copy(alpha = 0.3f), Color.Transparent), fy, h * 0.72f), blendMode = BlendMode.Plus)
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.5f + 0.4f * hit), Color.Transparent), Offset(fx, fy), 28.dp.toPx()), 28.dp.toPx(), Offset(fx, fy), blendMode = BlendMode.Plus)
        }

        // Asap bergulung dari kiri dan kanan
        for (k in 0 until 10) {
            val life = (t * (0.12f + (k % 3) * 0.02f) + k * 0.173f) % 1f
            val side = (k % 2).toFloat()
            val cx = w * (side + (0.05f + life * 0.3f) * (1f - 2f * side))
            val d = w * (0.45f + life * 0.35f)
            val cy = h * 0.74f - life * h * 0.1f
            drawImage(
                smoke,
                dstOffset = IntOffset((cx - d / 2).toInt(), (cy - d / 2).toInt()),
                dstSize = IntSize(d.toInt(), d.toInt()),
                alpha = sin(life * PI.toFloat()) * 0.55f,
                colorFilter = ColorFilter.tint(if (side == 0f) Pink else Blue),
                blendMode = BlendMode.Screen,
            )
        }

        // Percikan api
        for (k in 0 until 30) {
            val life = (t * (0.15f + (k % 5) * 0.03f) + k * 0.618f) % 1f
            drawCircle(
                (if (k % 2 == 0) Pink else Color(0xFFFF7A45)).copy(alpha = sin(life * PI.toFloat())),
                (1f + k % 3).dp.toPx(),
                Offset(w * ((k * 0.382f) % 1f), h * (0.85f - life * 0.65f)),
                blendMode = BlendMode.Plus,
            )
        }

        // Cincin neon berputar di belakang angka
        val c = Offset(w / 2f, h * 0.45f)
        val r = w * 0.31f * (1f + 0.18f * hit)
        drawCircle(Color(0xFF0B0428).copy(alpha = 0.55f), r, c)
        listOf(Triple(1f, 120f, 5.dp), Triple(1.1f, -80f, 2.dp), Triple(0.86f, 200f, 1.5.dp)).forEach { (k, speed, width) ->
            val rr = r * k
            val box = Offset(c.x - rr, c.y - rr)
            val d = Size(rr * 2, rr * 2)
            drawArc(Pink, t * speed + 100f, 130f, false, box, d, style = Stroke(width.toPx()))
            drawArc(Blue, t * speed - 80f, 130f, false, box, d, style = Stroke(width.toPx()))
            drawArc(Pink.copy(alpha = 0.3f), t * speed + 100f, 130f, false, box, d, style = Stroke(width.toPx() * 3.5f), blendMode = BlendMode.Plus)
        }

        // Equalizer di atas papan judul
        val bannerY = h * 0.27f
        for (i in -6..6) {
            val bar = 6.dp.toPx() + (30 - kotlin.math.abs(i) * 3.5f).dp.toPx() * (0.5f + 0.5f * sin(t * 9f + i * 1.3f))
            drawRect(if (i < 2) Pink else Blue, Offset(c.x + i * 9.dp.toPx() - 2.dp.toPx(), bannerY - 26.dp.toPx() - bar), Size(4.dp.toPx(), bar))
        }

        drawIntoCanvas { canvas ->
            val n = canvas.nativeCanvas
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)

            // Papan judul lagu
            val hw = w * 0.36f
            val hh = 24.dp.toPx()
            val shape = Path().apply {
                moveTo(c.x - hw - hh, bannerY)
                lineTo(c.x - hw, bannerY - hh)
                lineTo(c.x + hw, bannerY - hh)
                lineTo(c.x + hw + hh, bannerY)
                lineTo(c.x + hw, bannerY + hh)
                lineTo(c.x - hw, bannerY + hh)
                close()
            }
            paint.color = 0xE60D0830.toInt()
            n.drawPath(shape, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.5f.dp.toPx()
            paint.shader = LinearGradient(c.x - hw, 0f, c.x + hw, 0f, 0xFFD63DFF.toInt(), 0xFF3D8BFF.toInt(), Shader.TileMode.CLAMP)
            paint.setShadowLayer(12.dp.toPx(), 0f, 0f, 0xFF9B3DFF.toInt())
            n.drawPath(shape, paint)
            n.drawLine(0f, bannerY, c.x - hw - hh - 6.dp.toPx(), bannerY, paint)
            n.drawLine(c.x + hw + hh + 6.dp.toPx(), bannerY, w, bannerY, paint)
            paint.shader = null
            paint.clearShadowLayer()

            paint.style = Paint.Style.FILL
            paint.color = android.graphics.Color.WHITE
            paint.typeface = titleFont
            paint.textAlign = Paint.Align.CENTER
            paint.textSkewX = -0.18f
            paint.textSize = 22.dp.toPx()
            val room = hw * 2f
            if (paint.measureText(songTitle) > room) paint.textSize = max(12.dp.toPx(), paint.textSize * room / paint.measureText(songTitle))
            val title = songTitle.take(paint.breakText(songTitle, true, room, null))
            n.drawText(title, c.x, bannerY + paint.textSize * 0.36f, paint)

            // Angka besar: menghantam masuk tiap hitungan
            val label = if (countValue > 0) countValue.toString() else "GAS!"
            paint.typeface = numberFont
            paint.textSize = if (countValue > 0) w * 0.52f else w * 0.3f
            val y = c.y + paint.textSize * 0.35f
            n.save()
            val k = 1f + 1.6f * hit * hit
            n.scale(k, k, c.x, c.y)
            paint.style = Paint.Style.STROKE
            paint.strokeJoin = Paint.Join.ROUND
            paint.strokeWidth = 14.dp.toPx()
            paint.color = 0xFF7A2CFF.toInt()
            paint.setShadowLayer(28.dp.toPx(), 0f, 0f, 0xFFD63DFF.toInt())
            n.drawText(label, c.x, y, paint)
            paint.clearShadowLayer()
            paint.strokeWidth = 7.dp.toPx()
            paint.color = 0xFF170950.toInt()
            n.drawText(label, c.x, y, paint)
            paint.style = Paint.Style.FILL
            paint.color = android.graphics.Color.WHITE
            paint.shader = LinearGradient(0f, y - paint.textSize * 0.7f, 0f, y,
                intArrayOf(-1, 0xFFE9D9FF.toInt(), 0xFF47C8FF.toInt()), null, Shader.TileMode.CLAMP)
            n.drawText(label, c.x, y, paint)
            n.restore()
        }

        // Garis petir dan kilat singkat
        if (p < 0.5f) {
            val a = 1f - p * 2f
            listOf(-1f, 1f).forEach { d ->
                val from = Offset(c.x + d * r * 0.7f, c.y - d * r * 0.55f)
                drawLine(if (d < 0) Pink else Blue, from, Offset(from.x + d * r * 0.8f, from.y - d * r * 0.45f), 6.dp.toPx() * a, blendMode = BlendMode.Plus)
            }
            if (!reduceFlashes) drawRect(Color(0xFF9B5CFF), alpha = a * a * 0.3f, blendMode = BlendMode.Plus)
        }
    }
}
