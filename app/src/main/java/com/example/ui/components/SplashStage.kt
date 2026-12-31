package com.example.ui.components

import android.graphics.Paint
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import kotlin.math.min
import kotlin.math.sin

private val Night = Color(0xFF0B0B12)
private val Pink = Color(0xFFA855F7)
private val Blue = Color(0xFFE9E6F2)

/** Splash panggung: poster, lampu, percikan, slogan, tombol TAP TO START, equalizer. */
@Composable
fun SplashStage(timeSec: () -> Float, reduceFlashes: Boolean) {
    val context = LocalContext.current
    val poster = androidx.compose.ui.graphics.ImageBitmap.imageResource(R.drawable.splash_bg)
    val guitar = androidx.compose.ui.graphics.ImageBitmap.imageResource(R.drawable.splash_guitar)
    val startFace = androidx.compose.ui.graphics.ImageBitmap.imageResource(R.drawable.btn_play)
    val slogan = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = ResourcesCompat.getFont(context, R.font.metal_mania)
            textAlign = Paint.Align.CENTER
            textSkewX = -0.18f
            strokeJoin = Paint.Join.ROUND
        }
    }
    val button = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = ResourcesCompat.getFont(context, R.font.unbounded)
            if (Build.VERSION.SDK_INT >= 26) fontVariationSettings = "'wght' 800"
            textAlign = Paint.Align.CENTER
            textSkewX = -0.18f
        }
    }

    Canvas(Modifier.fillMaxSize()) {
        val t = timeSec()
        val kick = 0f // tanpa denyut
        val w = size.width
        val h = size.height
        val s = w / 1024f
        drawRect(Night)

        drawCover(poster)

        // Sorot lampu menyapu
        val beamPath = androidx.compose.ui.graphics.Path()
        listOf(0.1f to Pink, 0.4f to Blue, 0.65f to Pink, 0.9f to Blue).forEachIndexed { i, (x, color) ->
            val from = Offset(x * w, 0f)
            val ex = from.x + sin(t * (0.8f + i * 0.2f) + i * 2f) * w * 0.35f
            beamPath.reset()
            beamPath.moveTo(from.x, 0f)
            beamPath.lineTo(ex - w * 0.09f, h * 0.6f)
            beamPath.lineTo(ex + w * 0.09f, h * 0.6f)
            beamPath.close()
            drawPath(
                beamPath,
                Brush.verticalGradient(listOf(color.copy(alpha = 0.22f), Color.Transparent), 0f, h * 0.6f),
                blendMode = BlendMode.Plus,
            )
        }

        // Percikan naik
        for (k in 0 until 40) {
            val life = (t * (0.10f + (k % 5) * 0.022f) + k * 0.618f) % 1f
            val x = w * ((k * 0.382f) % 1f) + sin(t * 1.3f + k) * 14.dp.toPx()
            val color = when (k % 3) { 0 -> Pink; 1 -> Blue; else -> Color.White }
            drawCircle(
                color.copy(alpha = sin(life * PI.toFloat()) * 0.85f),
                (1f + k % 3 * 0.7f).dp.toPx(),
                Offset(x, h - life * h * 0.75f),
                blendMode = BlendMode.Plus,
            )
        }

        val buttonY = min(1262f * s, h - 150.dp.toPx())
        drawStartButton(startFace, button, t, kick, buttonY)

        drawShinyGuitar(guitar, t, 150.dp.toPx(), buttonY - 46.dp.toPx(), reduceFlashes)

        // Slogan meluncur dari kiri
        val a = ((t - 1.0f) / 0.5f).coerceIn(0f, 1f)
        if (a > 0f) {
            drawIntoCanvas { canvas ->
                val c = canvas.nativeCanvas
                val text = "FEEL THE BEAT, ROCK THE STAGE!"
                slogan.textSize = 100f
                slogan.textSize = 100f * w * 0.86f / slogan.measureText(text)
                val x = w / 2f - (1f - a) * (1f - a) * w
                val y = buttonY + 74.dp.toPx()
                slogan.style = Paint.Style.STROKE
                slogan.strokeWidth = slogan.textSize * 0.22f
                slogan.color = 0xFF0B0B12.toInt()
                slogan.setShadowLayer(slogan.textSize * 0.5f, 0f, 0f, 0xFF8B5CF6.toInt())
                c.drawText(text, x, y, slogan)
                slogan.clearShadowLayer()
                slogan.style = Paint.Style.FILL
                slogan.color = android.graphics.Color.WHITE
                c.drawText(text, x, y, slogan)
            }
        }

        // Equalizer di dasar layar
        val step = w / 36
        for (i in 0 until 36) {
            val wave = 0.5f + 0.5f * sin(t * (5f + i % 7) + i * 1.7f)
            val bh = 2.dp.toPx() + 44.dp.toPx() * wave * (0.35f + 0.65f * kick)
            drawRect(
                if (i % 2 == 0) Pink else Blue,
                Offset(i * step + step * 0.2f, h - bh),
                Size(step * 0.6f, bh),
                alpha = 0.85f,
            )
        }

        // Kilat pembuka
        if (!reduceFlashes && t < 0.45f) drawRect(Color.White, alpha = (1f - t / 0.45f) * 0.8f)
    }
}

private fun DrawScope.drawStartButton(face: androidx.compose.ui.graphics.ImageBitmap, paint: Paint, t: Float, kick: Float, cy: Float) {
    val a = ((t - 0.8f) / 0.4f).coerceIn(0f, 1f)
    if (a <= 0f) return
    val cx = size.width / 2f
    val scale = (0.6f + 0.4f * a) * (1f + 0.035f * kick)
    val hw = size.width * 0.31f * scale
    val hh = 28.dp.toPx() * scale
    val alpha = (a * 255).toInt()
    withTransform({ translate(cx - hw, cy - hh) }) {
        drawImage(face, dstSize = IntSize((hw * 2).toInt(), (hh * 2).toInt()), alpha = a)
    }
    drawIntoCanvas { canvas ->
        val c = canvas.nativeCanvas
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE

        paint.color = android.graphics.Color.WHITE
        paint.alpha = alpha
        paint.textSize = 100f
        paint.textSize = 100f * hw * 1.45f / paint.measureText("TAP TO START")
        c.drawText("TAP TO START", cx, cy + paint.textSize * 0.36f, paint)

        // Panah bergerak menuju tombol
        val move = (t * 1.6f) % 1f * 7.dp.toPx()
        val ch = 9.dp.toPx()
        p.shader = null
        p.clearShadowLayer()
        p.strokeWidth = 4.dp.toPx()
        for (dir in listOf(-1f, 1f)) {
            for (i in 0..1) {
                val x = cx + dir * (hw + 26.dp.toPx() + i * 11.dp.toPx() - move)
                p.color = if (dir < 0) 0xFFE9E6F2.toInt() else 0xFFA855F7.toInt()
                p.alpha = alpha
                c.drawLine(x, cy - ch, x - dir * ch * 0.8f, cy, p)
                c.drawLine(x - dir * ch * 0.8f, cy, x, cy + ch, p)
            }
        }
    }
}

/** Gitar splash: melayang, beraura, disapu kilau, dan berkelip. */
private fun DrawScope.drawShinyGuitar(img: androidx.compose.ui.graphics.ImageBitmap, t: Float, top: Float, bottom: Float, calm: Boolean) {
    val a = ((t - 0.4f) / 0.6f).coerceIn(0f, 1f)
    val gh = min(bottom - top, size.width * 0.9f * img.height / img.width)
    if (a <= 0f || gh <= 0f) return
    val gw = gh * img.width / img.height
    val left = (size.width - gw) / 2f
    val y = (top + bottom - gh) / 2f + sin(t * 1.6f) * 5.dp.toPx()
    val pulse = 0.5f + 0.5f * sin(t * 2.4f)
    val mid = Offset(size.width / 2f, y + gh * 0.68f)
    val r = gw * 0.85f
    drawCircle(Brush.radialGradient(listOf(Color(0xFFE11D48).copy(alpha = (0.35f + 0.25f * pulse) * a), Color(0x338B5CF6), Color.Transparent), mid, r), r, mid, blendMode = BlendMode.Plus)
    val dst = IntOffset(left.toInt(), y.toInt())
    val dstSize = IntSize(gw.toInt(), gh.toInt())
    drawIntoCanvas { c ->
        c.saveLayer(androidx.compose.ui.geometry.Rect(left, y, left + gw, y + gh), androidx.compose.ui.graphics.Paint())
        drawImage(img, dstOffset = dst, dstSize = dstSize, alpha = a)
        val q = (t % 2.6f) / 1.1f
        if (!calm && q < 1f) {
            val x = left - gw + q * gw * 3f
            drawRect(
                Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.85f), Color.Transparent), Offset(x - gw * 0.22f, y), Offset(x + gw * 0.22f, y + gw * 0.3f)),
                Offset(left, y), Size(gw, gh), blendMode = BlendMode.SrcAtop,
            )
        }
        c.restore()
    }
    // Bintang kelip di ujung kepala, pickup, mata tengkorak, dan sayap bodi
    listOf(0.5f to 0.03f, 0.78f to 0.55f, 0.3f to 0.68f, 0.52f to 0.84f, 0.12f to 0.9f, 0.88f to 0.82f).forEachIndexed { i, (px, py) ->
        val k = sin(t * 2.2f + i * 1.9f).coerceAtLeast(0f)
        val s = k * k * 11.dp.toPx() * a
        if (s > 0.5f) {
            val p = Offset(left + px * gw, y + py * gh)
            drawLine(Color.White, Offset(p.x - s, p.y), Offset(p.x + s, p.y), 1.5f.dp.toPx(), blendMode = BlendMode.Plus)
            drawLine(Color.White, Offset(p.x, p.y - s), Offset(p.x, p.y + s), 1.5f.dp.toPx(), blendMode = BlendMode.Plus)
            drawCircle(Color.White.copy(alpha = k), s * 0.22f, p)
        }
    }
}
