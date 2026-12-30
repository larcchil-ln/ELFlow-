package com.example.ui.components

import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.res.ResourcesCompat
import com.example.R
import kotlin.math.PI
import kotlin.math.sin

private const val MAIN = "ELFLOW"
private const val SUB = "METAL STORM"

/** Judul beranda dari teks: jatuh menghantam, lalu berkilau berkala. */
@Composable
fun HomeTitle(timeSec: () -> Float, reduceFlashes: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val main = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = ResourcesCompat.getFont(context, R.font.metal_mania)
            textAlign = Paint.Align.CENTER
            textSkewX = -0.18f
            strokeJoin = Paint.Join.ROUND
        }
    }
    val sub = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = ResourcesCompat.getFont(context, R.font.unbounded)
            if (Build.VERSION.SDK_INT >= 26) fontVariationSettings = "'wght' 800"
            textAlign = Paint.Align.CENTER
            textSkewX = -0.18f
            letterSpacing = 0.22f
            strokeJoin = Paint.Join.ROUND
        }
    }

    Canvas(modifier) {
        val t = timeSec()
        main.textSize = 100f
        main.textSize = 100f * size.width * 0.82f / main.measureText(MAIN)
        main.textSize = minOf(main.textSize, size.height * 0.80f)
        sub.textSize = 100f
        sub.textSize = 100f * size.width * 0.66f / sub.measureText(SUB)
        sub.textSize = minOf(sub.textSize, size.height * 0.19f)

        val cx = size.width / 2f
        val mainY = size.height * 0.64f
        val subY = mainY + sub.textSize * 1.55f

        // Animasi datang
        val a = ((t - 0.15f) / 0.6f).coerceIn(0f, 1f)
        val back = 1f + 2.7f * (a - 1f) * (a - 1f) * (a - 1f) + 1.7f * (a - 1f) * (a - 1f)
        val scale = 2.4f - 1.4f * back
        val b = ((t - 0.65f) / 0.45f).coerceIn(0f, 1f)
        val slide = (1f - b) * (1f - b) * size.width

        // Kilau menyapu tiap 3 detik
        val sweep = ((t - 1.2f) % 3f) / 0.9f
        val shine = !reduceFlashes && t > 1.2f && sweep < 1f

        drawIntoCanvas { canvas ->
            val c = canvas.nativeCanvas
            if (a > 0f) {
                c.save()
                c.scale(scale, scale, cx, mainY - main.textSize * 0.35f)
                c.layeredText(MAIN, cx, mainY, main, a, 0xFFFF2BD6.toInt(), 0xFFFF7BE8.toInt())
                if (shine) c.shineText(MAIN, cx, mainY, main, sweep, size.width)
                c.restore()
            }
            if (b > 0f) {
                c.save()
                c.translate(slide, 0f)
                c.layeredText(SUB, cx, subY, sub, b, 0xFF27B8FF.toInt(), 0xFF8FE3FF.toInt())
                if (shine) c.shineText(SUB, cx, subY, sub, sweep, size.width)
                c.restore()
            }
            // Bintang kecil berkedip di sekitar judul
            if (!reduceFlashes && t > 1f) {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.WHITE
                    strokeWidth = size.height * 0.014f
                    strokeCap = Paint.Cap.ROUND
                }
                listOf(0.12f to 0.24f, 0.86f to 0.18f, 0.78f to 0.70f).forEachIndexed { i, (x, y) ->
                    val k = sin((t * 0.7f + i * 0.33f) % 1f * PI.toFloat())
                    val r = size.height * 0.09f * k * k * k
                    val px = x * size.width
                    val py = y * size.height
                    c.drawLine(px - r, py, px + r, py, p)
                    c.drawLine(px, py - r, px, py + r, p)
                }
            }
        }
    }
}

/** Glow, garis tepi gelap tebal, lalu isi gradasi putih ke warna. */
private fun android.graphics.Canvas.layeredText(
    text: String, x: Float, y: Float, paint: Paint, alpha: Float, glow: Int, bottom: Int,
) {
    val h = paint.textSize
    val al = (alpha * 255).toInt()

    paint.shader = null
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = h * 0.20f
    paint.color = glow
    paint.alpha = al
    paint.setShadowLayer(h * 0.28f, 0f, 0f, glow)
    drawText(text, x, y, paint)
    paint.clearShadowLayer()

    paint.strokeWidth = h * 0.13f
    paint.color = 0xFF0B0428.toInt()
    paint.alpha = al
    drawText(text, x, y + h * 0.045f, paint)
    drawText(text, x, y, paint)

    paint.style = Paint.Style.FILL
    paint.color = android.graphics.Color.WHITE
    paint.alpha = al
    paint.shader = LinearGradient(
        0f, y - h * 0.75f, 0f, y,
        intArrayOf(android.graphics.Color.WHITE, android.graphics.Color.WHITE, bottom),
        floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP,
    )
    drawText(text, x, y, paint)
    paint.shader = null
}

/** Pita cahaya miring yang hanya mengenai huruf. */
private fun android.graphics.Canvas.shineText(
    text: String, x: Float, y: Float, paint: Paint, progress: Float, width: Float,
) {
    val band = width * 0.14f
    val shader = LinearGradient(
        -band, 0f, band, band * 0.6f,
        intArrayOf(0x00FFFFFF, 0xFFFFF27A.toInt(), 0x00FFFFFF), null, Shader.TileMode.CLAMP,
    )
    shader.setLocalMatrix(Matrix().apply { setTranslate(-band + (width + 2 * band) * progress, y) })
    paint.style = Paint.Style.FILL
    paint.color = android.graphics.Color.WHITE
    paint.shader = shader
    drawText(text, x, y, paint)
    paint.shader = null
}
