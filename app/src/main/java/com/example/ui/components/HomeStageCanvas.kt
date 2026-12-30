package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint as LayerPaint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Tempo semua animasi beranda. */
private const val BPM = 128f

/** 1 tepat di ketukan, lalu meluruh ke 0. */
fun homeBeatKick(timeSec: Float): Float {
    val k = 1f - (timeSec * BPM / 60f) % 1f
    return k * k * k
}

// Ukuran poster asli: semua koordinat di bawah memakai piksel poster ini.
private const val ART_W = 1024f
private const val ART_H = 1536f
private const val COLS = 64
private const val ROWS = 96

private val NightBase = Color(0xFF0B0428)
private val Magenta = Color(0xFFFF3DF2)
private val Cyan = Color(0xFF47C8FF)
private val Violet = Color(0xFF9B5CFF)

private class Lamp(val x: Float, val y: Float, val color: Color, val radius: Float)

private val Lamps = listOf(
    Lamp(115f, 30f, Magenta, 95f), Lamp(403f, 8f, Cyan, 85f), Lamp(866f, 33f, Cyan, 105f),
    Lamp(990f, 108f, Magenta, 90f), Lamp(60f, 203f, Magenta, 80f), Lamp(350f, 97f, Cyan, 45f),
    Lamp(984f, 236f, Cyan, 75f), Lamp(908f, 260f, Color.White, 45f), Lamp(12f, 414f, Cyan, 85f),
    Lamp(765f, 589f, Magenta, 60f), Lamp(882f, 621f, Cyan, 85f), Lamp(965f, 645f, Magenta, 65f),
)

/** Stik cahaya penonton: x1, y1, x2, y2. */
private val Sticks = listOf(
    floatArrayOf(45f, 1280f, 8f, 1392f) to Magenta,
    floatArrayOf(108f, 1312f, 103f, 1348f) to Cyan,
    floatArrayOf(393f, 1414f, 348f, 1506f) to Magenta,
    floatArrayOf(664f, 1392f, 681f, 1466f) to Cyan,
    floatArrayOf(752f, 1400f, 789f, 1500f) to Magenta,
    floatArrayOf(912f, 1198f, 894f, 1246f) to Cyan,
)

private class Hand(
    val second: Boolean, val x: Float, val scale: Float, val mirror: Boolean, val phase: Float,
)

private val Hands = listOf(
    Hand(true, 70f, 1.15f, false, 0f),
    Hand(false, 215f, 0.80f, true, 0.5f),
    Hand(true, 830f, 0.85f, true, 0.5f),
    Hand(false, 955f, 1.10f, false, 0f),
)

private class HomeArt(
    val poster: Bitmap,
    val posterImage: ImageBitmap,
    val logoGlow: ImageBitmap,
    val logoMask: ImageBitmap,
    val crowdRow: ImageBitmap,
    val handA: ImageBitmap,
    val handB: ImageBitmap,
    val smoke: ImageBitmap,
    val hair: FloatArray,
    val crowd: FloatArray,
) {
    val verts = FloatArray((COLS + 1) * (ROWS + 1) * 2)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    val path = Path()
}

/**
 * Beranda animatif layar penuh: poster panggung dengan rambut berkibar (mesh warp), logo
 * bercahaya, lampu berkedip, asap, petir, barisan penonton, dan equalizer di dasar layar.
 *
 * [timeSec] sengaja berupa lambda agar hanya fase gambar yang diulang.
 */
@Composable
fun HomeStageCanvas(
    timeSec: () -> Float,
    reduceFlashes: Boolean,
    modifier: Modifier = Modifier,
) {
    val res = LocalContext.current.resources
    val art = remember {
        val opts = BitmapFactory.Options().apply { inScaled = false }
        fun load(id: Int) = BitmapFactory.decodeResource(res, id, opts)
        val raw = res.openRawResource(R.raw.home_warp).use { it.readBytes() }
        val n = (COLS + 1) * (ROWS + 1)
        val poster = load(R.drawable.home_poster)
        HomeArt(
            poster = poster,
            posterImage = poster.asImageBitmap(),
            logoGlow = load(R.drawable.home_logo_glow).asImageBitmap(),
            logoMask = load(R.drawable.home_logo_mask).asImageBitmap(),
            crowdRow = load(R.drawable.home_crowd).asImageBitmap(),
            handA = load(R.drawable.home_hand_a).asImageBitmap(),
            handB = load(R.drawable.home_hand_b).asImageBitmap(),
            smoke = load(R.drawable.home_smoke).asImageBitmap(),
            hair = FloatArray(n) { (raw[it].toInt() and 0xFF) / 255f },
            crowd = FloatArray(n) { (raw[n + it].toInt() and 0xFF) / 255f },
        )
    }
    val density = LocalDensity.current
    val statusTop = WindowInsets.statusBars.getTop(density).toFloat()
    val navBottom = WindowInsets.navigationBars.getBottom(density).toFloat()

    Canvas(modifier.fillMaxSize()) {
        val t = timeSec()
        val kick = homeBeatKick(t)

        // Poster selebar layar (dibatasi pada layar lebar/tablet).
        val top = max(0f, statusTop - 12.dp.toPx())
        val pw = min(size.width, size.height / 1.5f)
        val ph = pw * ART_H / ART_W
        val left = (size.width - pw) / 2f
        val s = pw / ART_W
        val posterBottom = top + ph

        drawRect(NightBase)

        // Cermin tepi atas poster supaya wallpaper penuh sampai belakang status bar.
        if (top > 0f) {
            withTransform({ scale(1f, -1f, Offset(0f, top)) }) {
                drawImage(
                    art.posterImage,
                    // hanya baris paling atas, agar kepala gitar tidak ikut terpantul
                    srcSize = IntSize(ART_W.toInt(), 34),
                    dstOffset = IntOffset(left.toInt(), top.toInt()),
                    dstSize = IntSize(pw.toInt(), top.toInt() + 1),
                )
            }
        }

        // Denyut halus seluruh panggung mengikuti ketukan.
        val zoom = 1f + 0.006f * kick
        withTransform({ scale(zoom, zoom, Offset(size.width / 2f, top + ph * 0.45f)) }) {
            warpPoster(art, t, kick, left, top, s)
            withTransform({
                translate(left, top)
                scale(s, s, Offset.Zero)
            }) {
                drawBeams(art.path, t, reduceFlashes)
                drawLogo(art, t, kick, reduceFlashes)
                drawLamps(t, kick, reduceFlashes)
                drawGlows(t, kick)
                if (!reduceFlashes) drawBolt(art.path, t)
            }
        }

        // Pinggiran dilembutkan pada layar lebar.
        if (left > 1f) {
            val f = 28.dp.toPx()
            drawRect(
                Brush.horizontalGradient(listOf(NightBase, Color.Transparent), left, left + f),
                Offset(left - 1f, 0f), Size(f + 1f, size.height),
            )
            drawRect(
                Brush.horizontalGradient(listOf(Color.Transparent, NightBase), left + pw - f, left + pw),
                Offset(left + pw - f, 0f), Size(f + 1f, size.height),
            )
        }

        drawCrowdRows(art.crowdRow, t, kick, posterBottom, s)
        drawSmoke(art.smoke, t, posterBottom - 40.dp.toPx())
        drawSmoke(art.smoke, t + 7f, size.height)
        drawSparks(t, size.height)
        drawHands(art, t, kick, posterBottom, left, s)
        drawHands(art, t + 0.23f, kick, size.height - navBottom + 10.dp.toPx(), left, s)
        drawEqualizer(t, kick, size.height - navBottom)
    }
}

private fun DrawScope.warpPoster(art: HomeArt, t: Float, kick: Float, left: Float, top: Float, s: Float) {
    val verts = art.verts
    for (j in 0..ROWS) {
        val y = j * ART_H / ROWS
        for (i in 0..COLS) {
            val idx = j * (COLS + 1) + i
            val x = i * ART_W / COLS
            var dx = 0f
            var dy = 0f
            val hair = art.hair[idx]
            if (hair > 0f) {
                // Gelombang berjalan dari akar rambut ke ujung.
                val d = hypot(x - 520f, y - 450f)
                val a = sin(t * 4.2f - d * 0.022f)
                val b = sin(t * 2.7f - d * 0.013f + y * 0.006f)
                dx += hair * (a * 11f + b * 9f)
                dy += hair * (cos(t * 3.6f - d * 0.019f) * 14f + b * 6f)
            }
            val crowd = art.crowd[idx]
            if (crowd > 0f) {
                dy -= crowd * (kick * 16f + 6f * sin(t * 5f + x * 0.03f))
                dx += crowd * 7f * sin(t * 2.4f + x * 0.017f)
            }
            if (i == 0 || i == COLS) dx = 0f
            if (j == ROWS) dy = 0f
            verts[idx * 2] = left + (x + dx) * s
            verts[idx * 2 + 1] = top + (y + dy) * s
        }
    }
    drawIntoCanvas { it.nativeCanvas.drawBitmapMesh(art.poster, COLS, ROWS, verts, 0, null, 0, art.paint) }
}

private fun DrawScope.glow(x: Float, y: Float, radius: Float, color: Color, alpha: Float) {
    val c = Offset(x, y)
    drawCircle(
        Brush.radialGradient(
            listOf(color.copy(alpha = alpha.coerceIn(0f, 1f)), Color.Transparent), c, radius,
        ),
        radius, c, blendMode = BlendMode.Plus,
    )
}

/** Sorot lampu yang menyapu panggung. */
private fun DrawScope.drawBeams(path: Path, t: Float, calm: Boolean) {
    val speed = if (calm) 0.35f else 1f
    val sources = listOf(115f to 30f, 866f to 33f, 990f to 108f, 12f to 414f)
    sources.forEachIndexed { k, (x, y) ->
        val color = if (k % 2 == 0) Magenta else Cyan
        val base = if (x < ART_W / 2) 0.55f else -0.55f
        val angle = base + 0.32f * sin(t * speed * (0.9f + k * 0.17f) + k * 2f)
        val len = 820f
        val ex = x + sin(angle) * len
        val ey = y + cos(angle) * len
        path.reset()
        path.moveTo(x, y)
        path.lineTo(ex - 85f, ey)
        path.lineTo(ex + 85f, ey)
        path.close()
        drawPath(
            path,
            Brush.linearGradient(
                listOf(color.copy(alpha = 0.24f), Color.Transparent), Offset(x, y), Offset(ex, ey),
            ),
            blendMode = BlendMode.Plus,
        )
    }
}

/** Lampu panggung menyala bergantian di tiap ketukan. */
private fun DrawScope.drawLamps(t: Float, kick: Float, calm: Boolean) {
    val beat = (t * BPM / 60f).toInt()
    Lamps.forEachIndexed { k, lamp ->
        val level = if (calm) {
            0.30f + 0.10f * sin(t * 1.4f + k)
        } else if ((beat + k) % 3 == 0) {
            0.45f + 0.55f * kick
        } else {
            0.10f + 0.08f * sin(t * 9f + k * 4f)
        }
        glow(lamp.x, lamp.y, lamp.radius * (0.8f + level * 0.6f), lamp.color, level)
        glow(lamp.x, lamp.y, lamp.radius * 0.3f, Color.White, level)
    }
}

/** Stik cahaya, petir di kaos, dan kilau yang meluncur di leher gitar. */
private fun DrawScope.drawGlows(t: Float, kick: Float) {
    Sticks.forEachIndexed { k, (p, color) ->
        val a = 0.25f + 0.45f * (0.5f + 0.5f * sin(t * 6f + k * 1.9f))
        val from = Offset(p[0], p[1])
        val to = Offset(p[2], p[3])
        drawLine(color.copy(alpha = a * 0.45f), from, to, 34f, StrokeCap.Round, blendMode = BlendMode.Plus)
        drawLine(color.copy(alpha = a), from, to, 14f, StrokeCap.Round, blendMode = BlendMode.Plus)
    }
    glow(595f, 855f, 90f + 40f * kick, Magenta, 0.15f + 0.45f * kick)

    val phase = (t % 2.6f) / 0.7f
    if (phase < 1f) {
        val x = 390f + (950f - 390f) * phase
        val y = 1250f + (815f - 1250f) * phase
        val a = sin(phase * PI.toFloat())
        glow(x, y, 46f, Color.White, a * 0.85f)
        drawLine(Color.White.copy(alpha = a), Offset(x - 40f, y), Offset(x + 40f, y), 3f, StrokeCap.Round, blendMode = BlendMode.Plus)
        drawLine(Color.White.copy(alpha = a), Offset(x, y - 40f), Offset(x, y + 40f), 3f, StrokeCap.Round, blendMode = BlendMode.Plus)
    }
}

private fun DrawScope.drawBolt(path: Path, t: Float) {
    val cycle = t % 5.6f
    if (cycle > 0.26f) return
    val a = 1f - cycle / 0.26f
    val right = (t / 5.6f).toInt() % 2 == 0
    val x = if (right) 930f else 45f
    path.reset()
    path.moveTo(x, 250f)
    path.lineTo(x - 45f, 390f)
    path.lineTo(x + 5f, 410f)
    path.lineTo(x - 30f, 540f)
    path.lineTo(x + 25f, 560f)
    path.lineTo(x - 5f, 700f)
    drawPath(path, Violet.copy(alpha = a * 0.6f), style = Stroke(14f), blendMode = BlendMode.Plus)
    drawPath(path, Color.White.copy(alpha = a), style = Stroke(3.5f), blendMode = BlendMode.Plus)
    drawRect(Violet.copy(alpha = a * 0.10f), size = Size(ART_W, ART_H), blendMode = BlendMode.Plus)
}

/** Asap panggung yang bergulung pelan dari kedua sisi. */
private fun DrawScope.drawSmoke(smoke: ImageBitmap, t: Float, limit: Float) {
    val w = size.width
    for (k in 0 until 14) {
        val life = (t * (0.07f + (k % 4) * 0.012f) + k * 0.137f) % 1f
        val side = if (k % 2 == 0) 0f else 1f
        val inward = (0.05f + life * 0.30f + (k % 3) * 0.08f) * (1f - 2f * side)
        val cx = w * (side + inward) + sin(t * 0.6f + k) * w * 0.04f
        val cy = limit - life * w * 0.42f - (k % 3) * w * 0.03f
        val d = w * (0.34f + life * 0.38f)
        drawImage(
            smoke,
            dstOffset = IntOffset((cx - d / 2f).toInt(), (cy - d / 2f).toInt()),
            dstSize = IntSize(d.toInt(), d.toInt()),
            alpha = sin(life * PI.toFloat()) * 0.55f,
            colorFilter = ColorFilter.tint(if (k % 3 == 0) Cyan else Color(0xFFD478FF)),
            blendMode = BlendMode.Screen,
        )
    }
}

private fun DrawScope.drawSparks(t: Float, limit: Float) {
    for (k in 0 until 36) {
        val life = (t * (0.10f + (k % 5) * 0.022f) + k * 0.6180339f) % 1f
        val x = size.width * ((k * 0.381966f) % 1f) + sin(t * 1.3f + k) * 14.dp.toPx()
        val y = limit - life * limit * 0.62f
        val a = sin(life * PI.toFloat()) * (0.5f + 0.5f * sin(t * 8f + k))
        val color = when (k % 3) { 0 -> Magenta; 1 -> Cyan; else -> Color.White }
        drawCircle(color.copy(alpha = a.coerceIn(0f, 1f) * 0.9f), (1f + k % 3 * 0.6f).dp.toPx(), Offset(x, y), blendMode = BlendMode.Plus)
    }
}

/** Tangan metal di barisan depan, memompa mengikuti beat. */
private fun DrawScope.drawHands(art: HomeArt, t: Float, kick: Float, floor: Float, left: Float, s: Float) {
    Hands.forEach { hand ->
        val img = if (hand.second) art.handB else art.handA
        // Sprite disimpan 2x ukuran asli di poster.
        val w = img.width * 0.5f * 1.55f * hand.scale * s
        val h = img.height * 0.5f * 1.55f * hand.scale * s
        val beat = t * BPM / 60f + hand.phase
        val k = 1f - beat % 1f
        val pump = k * k * 22f * s + kick * 4f * s
        val cx = left + hand.x * s
        val bottom = floor - 18.dp.toPx() - pump
        val angle = 7f * sin((beat * PI).toFloat() + hand.x)
        withTransform({
            rotate(angle, Offset(cx, bottom))
            if (hand.mirror) scale(-1f, 1f, Offset(cx, bottom))
        }) {
            drawImage(
                img,
                dstOffset = IntOffset((cx - w / 2f).toInt(), (bottom - h).toInt()),
                dstSize = IntSize(w.toInt(), h.toInt()),
            )
        }
    }
}

/** Logo ELFlow Metal Storm: pendar neon berdenyut, kilau menyapu, dan kerlip bintang. */
private fun DrawScope.drawLogo(art: HomeArt, t: Float, kick: Float, calm: Boolean) {
    val origin = IntOffset(50, 80)
    val area = IntSize(art.logoMask.width, art.logoMask.height)
    val pulse = if (calm) 0.75f + 0.15f * sin(t * 1.6f) else 0.55f + 0.45f * kick + 0.10f * sin(t * 11f)
    drawImage(art.logoGlow, dstOffset = origin, dstSize = area, alpha = pulse.coerceIn(0f, 1f), blendMode = BlendMode.Plus)
    drawImage(art.logoGlow, dstOffset = origin, dstSize = area, alpha = 0.45f, blendMode = BlendMode.Screen)
    drawImage(art.logoMask, dstOffset = origin, dstSize = area, alpha = 0.20f + 0.35f * kick, blendMode = BlendMode.Plus)

    // Kilau miring yang hanya mengenai huruf.
    val phase = (t % 2.8f) / 1.1f
    if (phase < 1f) {
        val bounds = Rect(50f, 80f, 50f + area.width, 80f + area.height)
        val x = bounds.left - 160f + (bounds.width + 320f) * phase
        val canvas = drawContext.canvas
        canvas.saveLayer(bounds, LayerPaint())
        drawImage(art.logoMask, dstOffset = origin, dstSize = area)
        drawRect(
            Brush.linearGradient(
                listOf(Color.Transparent, Color(0xFFFFF27A), Color.Transparent),
                Offset(x - 70f, 80f), Offset(x + 70f, 140f),
            ),
            bounds.topLeft, bounds.size, blendMode = BlendMode.SrcIn,
        )
        canvas.restore()
    }

    val stars = listOf(Offset(190f, 190f), Offset(520f, 130f), Offset(722f, 186f), Offset(330f, 370f), Offset(690f, 300f))
    stars.forEachIndexed { k, c ->
        val a = sin(t * 3.1f + k * 2.3f).coerceAtLeast(0f)
        val r = 34f * a * a
        if (r > 2f) {
            glow(c.x, c.y, r, Color.White, a)
            drawLine(Color.White.copy(alpha = a), Offset(c.x - r, c.y), Offset(c.x + r, c.y), 3f, StrokeCap.Round, blendMode = BlendMode.Plus)
            drawLine(Color.White.copy(alpha = a), Offset(c.x, c.y - r), Offset(c.x, c.y + r), 3f, StrokeCap.Round, blendMode = BlendMode.Plus)
        }
    }
}

/** Barisan penonton tambahan yang menyambung poster sampai dasar layar. */
private fun DrawScope.drawCrowdRows(row: ImageBitmap, t: Float, kick: Float, posterBottom: Float, s: Float) {
    if (posterBottom >= size.height) return
    drawRect(
        Color(0xFF07012A), Offset(0f, posterBottom - 1f), Size(size.width, size.height - posterBottom + 1f),
    )
    var k = 0
    var base = posterBottom + 84f * s
    while (base < size.height + 190f * s && k < 10) {
        val grow = 1.08f + (k % 3) * 0.08f
        val w = size.width * grow
        val h = row.height * w / row.width
        val bounce = (kick * 12f + 6f * sin(t * 4f + k * 1.9f)) * s
        val x = -(w - size.width) * ((k * 0.618f) % 1f) + sin(t * 1.2f + k) * 6f * s
        val y = base - h - bounce

        // Cahaya berwarna di sela barisan supaya terasa berlapis.
        val glowColor = if (k % 2 == 0) Magenta else Cyan
        val cx = size.width * (0.5f + 0.42f * sin(t * 0.8f + k * 2.1f))
        glow(cx, y + h * 0.35f, size.width * 0.34f, glowColor, 0.20f + 0.14f * kick)

        withTransform({ if (k % 2 == 0) scale(-1f, 1f, Offset(size.width / 2f, y)) }) {
            drawImage(row, dstOffset = IntOffset(x.toInt(), y.toInt()), dstSize = IntSize(w.toInt(), h.toInt()))
        }

        // Stik cahaya yang diayun.
        for (n in 0..1) {
            val sx = size.width * ((k * 0.37f + n * 0.53f + 0.11f) % 1f)
            val sy = y + h * 0.42f
            val sway = 0.5f * sin(t * BPM / 60f * PI.toFloat() + k + n * 1.6f)
            val len = 62f * s
            val to = Offset(sx + sin(sway) * len, sy - cos(sway) * len)
            val color = if ((k + n) % 2 == 0) Magenta else Cyan
            drawLine(color.copy(alpha = 0.30f), Offset(sx, sy), to, 24f * s, StrokeCap.Round, blendMode = BlendMode.Plus)
            drawLine(color.copy(alpha = 0.95f), Offset(sx, sy), to, 9f * s, StrokeCap.Round, blendMode = BlendMode.Plus)
        }

        base += 96f * s
        k++
    }
}

/** Equalizer (diagram batang) neon di dasar layar. */
private fun DrawScope.drawEqualizer(t: Float, kick: Float, floor: Float) {
    val count = 32
    val step = size.width / count
    val maxH = 66.dp.toPx()
    val shadeTop = floor - maxH - 26.dp.toPx()
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, NightBase.copy(alpha = 0.92f)), shadeTop, floor),
        Offset(0f, shadeTop), Size(size.width, size.height - shadeTop),
    )
    val bars = Brush.verticalGradient(listOf(Magenta, Violet, Cyan), floor - maxH, floor)

    fun level(i: Int, at: Float): Float {
        val wave = 0.5f + 0.3f * sin(at * (5f + i % 7) + i * 1.7f) + 0.2f * sin(at * 9.3f - i * 0.55f)
        return 4.dp.toPx() + maxH * 0.92f * wave.coerceIn(0f, 1f) * (0.45f + 0.55f * homeBeatKick(at))
    }

    for (i in 0 until count) {
        val x = i * step + step * 0.16f
        val bw = step * 0.68f
        val h = level(i, t)
        drawRect(bars, Offset(x - bw * 0.25f, floor - h - 3.dp.toPx()), Size(bw * 1.5f, h + 3.dp.toPx()), alpha = 0.22f + 0.12f * kick)
        drawRect(bars, Offset(x, floor - h), Size(bw, h))
        // Penanda puncak yang turun perlahan.
        var peak = h
        for (j in 1..5) peak = max(peak, level(i, max(0f, t - j * 0.07f)) - j * 4.dp.toPx())
        drawRect(Color.White, Offset(x, floor - peak - 5.dp.toPx()), Size(bw, 2.dp.toPx()), alpha = 0.85f)
    }
}
