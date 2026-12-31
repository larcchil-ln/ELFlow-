package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import com.example.model.GameplayHudState
import com.example.model.HitState
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** Lama not meluncur dari ujung atas sampai tombol. */
private const val TRAVEL_MS = 1800f

private val LaneColors = listOf(Color(0xFF25F055), Color(0xFFFF2D3F), Color(0xFF1FA2FF), Color(0xFFFF8A1F))

/** Papan gitar 4 lajur bergaya arena: karbon, neon biru, not 3D, api dan percikan. */
@Composable
fun Fretboard4(hud: GameplayHudState, modifier: Modifier = Modifier, songClock: (() -> Long)? = null, rate: Float = 1f) {
    // Jam lagu dibaca tepat di tiap frame layar, dan tombol digerakkan dengan pegas
    val latest = rememberUpdatedState(hud)
    val clock = rememberUpdatedState(songClock)
    val songNow = remember { mutableFloatStateOf(hud.songTimeMs.toFloat()) }
    val playRate = rememberUpdatedState(rate)
    val ripple = remember { FloatArray(4) }
    val frame = remember { mutableLongStateOf(0L) }
    val press = remember { FloatArray(4) }
    LaunchedEffect(Unit) {
        val speed = FloatArray(4)
        var last = 0L
        var smooth = latest.value.songTimeMs.toDouble()
        var heldBefore = 0
        while (true) withFrameNanos { ns ->
            val dt = if (last == 0L) 0f else ((ns - last) / 1_000_000_000f).coerceAtMost(0.05f)
            last = ns
            val state = latest.value
            val audio = (clock.value?.invoke() ?: state.songTimeMs).toDouble()
            // Jam layar berjalan rata, lalu dikoreksi sedikit demi sedikit ke jam audio
            if (state.paused || kotlin.math.abs(audio - smooth) > 150.0) {
                smooth = audio
            } else {
                smooth += dt * 1000.0 * playRate.value
                smooth += (audio - smooth) * 0.04
            }
            songNow.floatValue = smooth.toFloat()
            val pressed = state.laneHeld and heldBefore.inv()
            heldBefore = state.laneHeld
            for (lane in 0 until 4) {
                if (pressed and (1 shl lane) != 0) ripple[lane] = 1f
                ripple[lane] = (ripple[lane] - dt / 0.28f).coerceAtLeast(0f)
                val down = state.laneHeld and (1 shl lane) != 0
                val target = if (down) 1f else 0f
                // Turun cepat, naik memantul
                val stiffness = if (down) 2200f else 700f
                val damping = if (down) 60f else 20f
                repeat(4) {
                    speed[lane] += ((target - press[lane]) * stiffness - speed[lane] * damping) * dt / 4f
                    press[lane] += speed[lane] * dt / 4f
                }
            }
            frame.longValue = ns
        }
    }
    val allFlames = rememberFlames()
    // Lajur: hijau, merah, biru, oranye
    val flames = listOf(allFlames[0], allFlames[1], allFlames[3], allFlames[2])
    val res = androidx.compose.ui.platform.LocalContext.current.resources
    val baseSkin = remember { android.graphics.BitmapFactory.decodeResource(res, com.example.R.drawable.skin_base).asImageBitmap() }
    val boardSkin = remember { android.graphics.BitmapFactory.decodeResource(res, com.example.R.drawable.skin_board).asImageBitmap() }
    val pads = rememberSkins(com.example.R.drawable.skin_pad_0, com.example.R.drawable.skin_pad_1, com.example.R.drawable.skin_pad_2, com.example.R.drawable.skin_pad_3)
    val skullGuitar = remember { android.graphics.BitmapFactory.decodeResource(res, com.example.R.drawable.guitar_skull).asImageBitmap() }
    val ghostGuitar = remember { android.graphics.BitmapFactory.decodeResource(res, com.example.R.drawable.guitar_ghost).asImageBitmap() }
    val metalFont = androidx.core.content.res.ResourcesCompat.getFont(
        androidx.compose.ui.platform.LocalContext.current, com.example.R.font.metal_mania,
    )
    val textPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = metalFont ?: Typeface.DEFAULT_BOLD
        }
    }

    // Lapisan tersendiri supaya ujung papan bisa dipudarkan
    Canvas(modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        frame.longValue // gambar ulang tiap frame
        val song = songNow.floatValue
        val now = System.currentTimeMillis()

        val w = size.width
        val h = size.height
        val cx = w / 2f
        val hitHalf = w * 0.48f
        val zoom = 0.48f / 0.42f // papan diperlebar, tombol lebih lega
        // Ukuran mengikuti gambar fretboard: lebar garis neon bawah 786, atas 212
        val topHalf = hitHalf * 212f / 786f
        // Gambar papan selebar layar (lebar asli 1080 px)
        val baseHeight = baseSkin.height * w * zoom / 1080f
        val topY = h * 0.31f
        val hitY = minOf(h * 0.82f, h - baseHeight)
        fun half(p: Float) = topHalf + (hitHalf - topHalf) * p
        // Titik tengah lubang ring sedikit di atas hitY: not mendarat tepat di situ
        val ringY = hitY - hitHalf * 0.035f
        fun y(p: Float) = topY + (ringY - topY) * p
        fun x(lane: Float, p: Float) = cx - half(p) + half(p) * 2f * (lane / 4f)
        fun laneX(lane: Int, p: Float) = x(lane + 0.5f, p)
        fun pos(timeMs: Long) = (1f - (timeMs - song) / TRAVEL_MS).coerceIn(0f, 1.15f).pow(1.35f)

        val beatMs = 60_000f / hud.bpm.coerceAtLeast(60)

        // Dua gitar hiasan di kiri dan kanan papan
        fun guitar(image: androidx.compose.ui.graphics.ImageBitmap, center: Offset, height: Float, degrees: Float) =
            rotate(degrees, center) { sprite(image, center, height * image.width / image.height) }
        guitar(skullGuitar, Offset(w * 0.16f, h * 0.355f), h * 0.27f, -12f)
        guitar(ghostGuitar, Offset(w * 0.81f, h * 0.29f), h * 0.25f, 10f)

        // Papan: 40 baris hiasan di atas ujung, 1200 baris sampai garis tombol, lalu bagian bawah
        fun board(image: androidx.compose.ui.graphics.ImageBitmap, top: Float, height: Float) = drawImage(
            image,
            dstOffset = androidx.compose.ui.unit.IntOffset((-(w * zoom - w) / 2f).toInt(), top.toInt()),
            dstSize = androidx.compose.ui.unit.IntSize((w * zoom).toInt(), height.toInt() + 1),
        )
        val perRow = (hitY - topY) / 1200f
        board(boardSkin, topY - 40f * perRow, 1240f * perRow)
        board(baseSkin, hitY, baseHeight)

        // Fret logam bergerak mengikuti ketukan
        val first = ((song - hud.beatOffsetMs) / beatMs).toInt()
        for (n in first - 1..first + (TRAVEL_MS / beatMs).toInt() + 1) {
            val p = pos(hud.beatOffsetMs + (n * beatMs).toLong())
            if (p <= 0f || p >= 1.15f) continue
            val strong = n % 4 == 0
            drawLine(Color.White.copy(alpha = if (strong) 0.45f else 0.18f), Offset(x(0.15f, p), y(p)), Offset(x(3.85f, p), y(p)), (if (strong) 3f else 1.5f).dp.toPx() * (0.4f + p))
        }
        // Saat star power rel menyala biru
        if (hud.overdriveActive) for (edge in listOf(0f, 4f)) {
            drawLine(Color(0x994FD8FF), Offset(x(edge, 0f), topY), Offset(x(edge, 1.3f), y(1.3f)), 14.dp.toPx())
        }

        val radius = hitHalf / 4f * 0.8f

        // Tombol: cincin dari aset, turun dan menyala saat ditekan
        for (lane in 0 until 4) {
            val p = press[lane]
            val lit = p.coerceIn(0f, 1f)
            val c = Offset(laneX(lane, 1f), hitY + 6.dp.toPx() * p)
            if (lit > 0.05f) halo(c, radius * 1.9f, LaneColors[lane], 0.8f * lit)
            val padWidth = hitHalf * 0.54f * (1f - 0.06f * p)
            sprite(pads[lane], c.copy(y = c.y - padWidth * 0.125f), padWidth, 0.85f + 0.15f * lit)
            if (lit > 0.05f) halo(c, radius * 0.9f, LaneColors[lane], lit)
        }

        // Riak cincin saat tombol disentuh
        for (lane in 0 until 4) {
            val a = ripple[lane]
            if (a <= 0f) continue
            val rr = radius * (1.25f + (1f - a) * 0.9f)
            drawOval(lerp(LaneColors[lane], Color.White, 0.4f).copy(alpha = a), Offset(laneX(lane, 1f) - rr, hitY - rr * 0.7f), Size(rr * 2f, rr * 1.4f), style = Stroke(5.dp.toPx() * a))
        }

        // Not: ekor tahan lalu kepala 3D (yang jauh digambar dulu)
        val visible = hud.notes.filter {
            (it.hitState == HitState.PENDING || it.hitState == HitState.HOLDING) && it.timeMs - song < TRAVEL_MS
        }.sortedByDescending { it.timeMs }
        for (n in visible) {
            val lane = n.lane.coerceIn(0, 3)
            val color = LaneColors[lane]
            val holding = n.hitState == HitState.HOLDING
            val head = if (holding) 1f else pos(n.timeMs)
            if (n.endTimeMs > n.timeMs) {
                val tail = pos(n.endTimeMs)
                val from = Offset(laneX(lane, head), y(head))
                val to = Offset(laneX(lane, tail), y(tail))
                drawLine(color.copy(alpha = 0.3f), from, to, radius * 0.9f, StrokeCap.Round, blendMode = BlendMode.Plus)
                drawLine(color, from, to, radius * 0.36f, StrokeCap.Round)
                drawLine(Color.White.copy(alpha = 0.8f), from, to, radius * 0.1f, StrokeCap.Round)
                if (holding) {
                    val base = Offset(laneX(lane, 1f), hitY)
                    sparks(base, radius, color, (song % 300f) / 300f, lane * 7)
                    holdEnergy(from, to, base, radius, color, song)
                    val flicker = radius * (3f + 0.4f * sin(song / 55f + lane))
                    sprite(flames[lane], Offset(base.x, base.y - flicker * 0.4f), flicker * flames[lane].width / flames[lane].height)
                }
            }
            // Not yang terlewat langsung hilang, tidak meluncur ke bawah tombol
            if (head <= 0.01f || (!holding && song - n.timeMs > 90f)) continue
            val r = radius * (0.45f + 0.55f * head.coerceAtMost(1f))
            val c = Offset(laneX(lane, head), y(head))
            val noteWidth = half(head.coerceAtMost(1f)) * 0.62f
            val star = n.starPhrase > 0
            if (star) halo(c, noteWidth * 0.55f, Color(0xFF7FE9FF), 0.75f + 0.25f * sin(song / 90f))
            disc3D(c, noteWidth * 0.30f, if (star) lerp(color, Color.White, 0.45f) else color)
            if (star) starMark(c.copy(y = c.y - noteWidth * 0.12f), noteWidth * 0.22f)
        }

        // Ledakan api, percikan, dan cincin saat kena
        for (j in hud.hitEffects) {
            val age = (now - j.createdAtMs) / 420f
            if (j.colorType == 3 || age !in 0f..1f) continue
            val lane = j.lane.coerceIn(0, 3)
            val color = LaneColors[lane]
            val c = Offset(laneX(lane, 1f), hitY)
            sparks(c, radius, color, age, j.id.toInt())
            val height = radius * (2.6f + age * 1.6f)
            sprite(flames[lane], Offset(c.x, c.y - height * 0.4f), height * flames[lane].width / flames[lane].height, 1f - age)
            if (!hud.reduceFlashes) {
                val grow = 1f + age * 1.4f
                drawOval(Color.White.copy(alpha = 1f - age), Offset(c.x - radius * grow, c.y - radius * 0.6f * grow), Size(radius * 2f * grow, radius * 1.2f * grow), style = Stroke(4.dp.toPx() * (1f - age)))
            }
        }

        // COMBO dan penilaian di atas papan
        val last = hud.latestJudgement
        drawIntoCanvas { canvas ->
            val c = canvas.nativeCanvas
            textPaint.setShadowLayer(10.dp.toPx(), 0f, 0f, android.graphics.Color.BLACK)
            run { // selalu tampil, mulai dari x0
                // Satu penghitung combo: membesar sesaat tiap kena, warnanya naik tiap tingkat
                val beatPop = if (last != null && last.colorType != 3) 1f - ((now - last.createdAtMs) / 160f).coerceIn(0f, 1f) else 0f
                textPaint.textSize = 24.dp.toPx() * (1f + 0.25f * beatPop)
                textPaint.color = when {
                    hud.combo >= 100 -> 0xFF5CA0FF.toInt()
                    hud.combo >= 50 -> 0xFFFF4FB0.toInt()
                    hud.combo >= 25 -> 0xFFFF8A1F.toInt()
                    else -> 0xFFFFD21F.toInt()
                }
                c.drawText("COMBO x${hud.combo}", cx, h * 0.32f, textPaint)
            }
            if (last != null && now - last.createdAtMs < 600L) {
                val pop = 1f + 0.35f * (1f - ((now - last.createdAtMs) / 120f).coerceIn(0f, 1f))
                val miss = last.colorType == 3
                val label = when {
                    miss -> "MISS"
                    last.label == "HEBAT!" -> "GREAT"
                    last.label == "BAGUS!" -> "GOOD"
                    else -> "PERFECT"
                }
                textPaint.textSize = 32.dp.toPx() * pop
                textPaint.color = if (miss) 0xFFFF5566.toInt() else 0xFFF0C8FF.toInt()
                textPaint.setShadowLayer(16.dp.toPx(), 0f, 0f, if (miss) 0xFF990011.toInt() else 0xFFB33DFF.toInt())
                c.drawText(label, cx, h * 0.32f + 36.dp.toPx(), textPaint)
                if (!miss && last.timing.isNotEmpty()) {
                    // Biru = kecepetan, oranye = telat
                    textPaint.textSize = 16.dp.toPx()
                    textPaint.color = if (last.timing == "Telat") 0xFFFFA03A.toInt() else 0xFF5FD4FF.toInt()
                    textPaint.setShadowLayer(8.dp.toPx(), 0f, 0f, android.graphics.Color.BLACK)
                    c.drawText(last.timing, cx, h * 0.32f + 60.dp.toPx(), textPaint)
                }
            }
            val starInfo = when {
                hud.overdriveActive -> "STAR POWER  SKOR x2"
                hud.overdriveMeter >= 1f -> "BINTANG PENUH! TEKAN TOMBOL PETIR"
                visible.any { it.starPhrase > 0 } -> "KENAI SEMUA NOT BINTANG  ${(hud.overdriveMeter * 3).toInt()}/3"
                else -> null
            }
            if (starInfo != null) {
                textPaint.textSize = 15.dp.toPx()
                textPaint.color = 0xFF7FE9FF.toInt()
                textPaint.setShadowLayer(10.dp.toPx(), 0f, 0f, android.graphics.Color.BLACK)
                c.drawText(starInfo, cx, h * 0.32f - 30.dp.toPx(), textPaint)
            }
            textPaint.clearShadowLayer()
        }
    }
}

/** Cakram pipih, sesuai sudut pandang papan. */
/** Bintang putih bergaris gelap di atas not rangkaian star power. */
internal fun DrawScope.starMark(c: Offset, r: Float) {
    val star = Path()
    for (i in 0 until 10) {
        val angle = Math.PI * i / 5 - Math.PI / 2
        val radius = if (i % 2 == 0) r else r * 0.45f
        val x = c.x + (kotlin.math.cos(angle) * radius).toFloat()
        val y = c.y + (kotlin.math.sin(angle) * radius).toFloat()
        if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
    }
    star.close()
    drawPath(star, Color.White)
    drawPath(star, Color.Black, style = Stroke(r * 0.14f))
}

private fun DrawScope.disc(c: Offset, r: Float, color: Color) {
    drawOval(color, Offset(c.x - r, c.y - r * 0.6f), Size(r * 2f, r * 1.2f))
}

private fun DrawScope.oval(c: Offset, r: Float, brush: Brush) {
    drawOval(brush, Offset(c.x - r, c.y - r * 0.7f), Size(r * 2f, r * 1.4f))
}

private fun DrawScope.halo(c: Offset, r: Float, color: Color, alpha: Float) {
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = alpha.coerceIn(0f, 1f)), Color.Transparent), c, r), r, c, blendMode = BlendMode.Plus)
}

/** Aliran listrik di sepanjang bar yang sedang ditahan, plus api biru di tombolnya. */
private fun DrawScope.holdEnergy(from: Offset, to: Offset, base: Offset, radius: Float, color: Color, song: Float) {
    val blue = Color(0xFF3FB8FF)
    // Dua kilatan bergelombang yang terus bergerak
    for (strand in 0..1) {
        val path = Path().apply {
            moveTo(from.x, from.y)
            for (i in 1..18) {
                val q = i / 18f
                val wave = sin(q * 22f - song / 55f + strand * 3.14f) * radius * 0.3f * (1f - q * 0.6f)
                lineTo(from.x + (to.x - from.x) * q + wave, from.y + (to.y - from.y) * q)
            }
        }
        drawPath(path, lerp(blue, Color.White, strand * 0.6f).copy(alpha = 0.85f), style = Stroke(3.dp.toPx()), blendMode = BlendMode.Plus)
    }
    // Bola energi mengalir naik
    for (k in 0 until 4) {
        val q = (song / 520f + k / 4f) % 1f
        val c = Offset(from.x + (to.x - from.x) * q, from.y + (to.y - from.y) * q)
        halo(c, radius * 0.6f * (1f - q * 0.5f), Color.White, 0.9f * (1f - q))
    }
    // Lidah api biru
    for (k in -2..2) {
        val flicker = 0.75f + 0.25f * sin(song / 45f + k * 2.3f)
        val height = radius * (2.6f - 0.45f * k * k) * flicker
        val x = base.x + k * radius * 0.34f
        val tip = x + sin(song / 80f + k) * radius * 0.3f
        val flame = Path().apply {
            moveTo(x - radius * 0.3f, base.y)
            quadraticTo(x - radius * 0.4f, base.y - height * 0.45f, tip, base.y - height)
            quadraticTo(x + radius * 0.4f, base.y - height * 0.45f, x + radius * 0.3f, base.y)
            close()
        }
        drawPath(flame, Brush.verticalGradient(listOf(Color.Transparent, blue, lerp(color, Color.White, 0.7f)), base.y - height, base.y), blendMode = BlendMode.Plus)
    }
}

private fun DrawScope.sparks(base: Offset, radius: Float, color: Color, age: Float, seed: Int) {
    for (k in 0 until 14) {
        val angle = -3.14f * (0.08f + 0.84f * (((k * 37 + seed * 11) % 100) / 100f))
        val speed = radius * (2.5f + ((k * 53 + seed) % 7) * 0.45f)
        val end = Offset(base.x + cos(angle) * speed * age, base.y + sin(angle) * speed * age + radius * 2.2f * age * age)
        val start = Offset(end.x - cos(angle) * radius * 0.35f * (1f - age), end.y - sin(angle) * radius * 0.35f * (1f - age))
        drawLine(lerp(color, Color.White, 0.5f).copy(alpha = 1f - age), start, end, 2.5f.dp.toPx(), StrokeCap.Round, blendMode = BlendMode.Plus)
    }
}

/** Not cakram: pinggiran krom, badan berwarna, pusat putih menyala. */
private fun DrawScope.disc3D(c: Offset, r: Float, color: Color) {
    fun part(dy: Float, k: Float, brush: Brush) =
        drawOval(brush, Offset(c.x - r * k, c.y + dy - r * k * 0.55f), Size(r * k * 2f, r * k * 1.1f))
    fun solid(value: Color) = androidx.compose.ui.graphics.SolidColor(value)
    part(r * 0.22f, 1.08f, solid(Color.Black.copy(alpha = 0.5f)))
    part(r * 0.12f, 1f, solid(Color(0xFF6D6D78)))
    part(0f, 1f, Brush.verticalGradient(listOf(Color.White, Color(0xFFB9BAC6)), c.y - r * 0.55f, c.y + r * 0.55f))
    part(-r * 0.02f, 0.84f, Brush.verticalGradient(listOf(lerp(color, Color.Black, 0.35f), color), c.y - r * 0.5f, c.y + r * 0.45f))
    part(-r * 0.06f, 0.46f, solid(lerp(color, Color.Black, 0.45f)))
    part(-r * 0.1f, 0.34f, Brush.radialGradient(listOf(Color.White, Color.White, lerp(color, Color.White, 0.6f)), Offset(c.x, c.y - r * 0.1f), r * 0.36f))
}

/** Lajur tombol yang tersentuh, atau -1. Ukurannya sama dengan tata letak di Fretboard4. */
fun padAt(x: Float, y: Float, width: Float, height: Float): Int {
    val hitHalf = width * 0.48f
    val hitY = minOf(height * 0.82f, height - BASE_H * width * (0.48f / 0.42f) / 1080f)
    val cy = hitY - hitHalf * 0.035f
    for (lane in 0 until 4) {
        val dx = (x - (width / 2f - hitHalf + hitHalf * (lane + 0.5f) / 2f)) / (width * 0.105f)
        val dy = (y - cy) / (width * 0.09f)
        if (dx * dx + dy * dy <= 1f) return lane
    }
    return -1
}

private const val BASE_H = 323f
