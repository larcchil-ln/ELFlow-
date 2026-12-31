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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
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

private val LaneColors = listOf(Color(0xFFFF2D3F), Color(0xFF25F055), Color(0xFF1FA2FF), Color(0xFFFFD21F))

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
    val textPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }

    // Lapisan tersendiri supaya ujung papan bisa dipudarkan
    Canvas(modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        frame.longValue // gambar ulang tiap frame
        val song = songNow.floatValue
        val now = System.currentTimeMillis()

        val w = size.width
        val h = size.height
        val topY = h * 0.29f // berhenti di depan sound, band tidak tertutup
        val hitY = h * 0.895f
        val cx = w / 2f
        val topHalf = w * 0.19f
        val hitHalf = w * 0.47f

        fun half(p: Float) = topHalf + (hitHalf - topHalf) * p
        fun y(p: Float) = topY + (hitY - topY) * p
        fun x(lane: Float, p: Float) = cx - half(p) + half(p) * 2f * (lane / 4f)
        fun laneX(lane: Int, p: Float) = x(lane + 0.5f, p)
        fun pos(timeMs: Long) = (1f - (timeMs - song) / TRAVEL_MS).coerceIn(0f, 1.15f).pow(1.35f)
        fun strip(a: Float, b: Float) = Path().apply {
            moveTo(x(a, 0f), topY)
            lineTo(x(b, 0f), topY)
            lineTo(x(b, 1.3f), y(1.3f))
            lineTo(x(a, 1.3f), y(1.3f))
            close()
        }

        // Lampu biru menyala di kiri dan kanan papan
        val beatMs = 60_000f / hud.bpm.coerceAtLeast(60)
        val pulse = 1f - (((song - hud.beatOffsetMs) / beatMs) % 1f + 1f) % 1f
        listOf(strip(-0.55f, 0f), strip(4f, 4.55f)).forEach {
            drawPath(it, Brush.verticalGradient(listOf(Color(0x222F9BFF), Color(0xFF1677FF).copy(alpha = 0.75f + 0.2f * pulse), Color(0x551677FF)), topY, h))
        }

        // Papan karbon
        val board = strip(0f, 4f)
        drawPath(board, Color(0xFF0D0D12))
        clipPath(board) {
            val gap = 9.dp.toPx()
            var d = -h
            while (d < w + h) {
                drawLine(Color.White.copy(alpha = 0.045f), Offset(d, topY), Offset(d + h, topY + h), 2.dp.toPx())
                drawLine(Color.White.copy(alpha = 0.03f), Offset(d, topY), Offset(d - h, topY + h), 2.dp.toPx())
                d += gap
            }
            drawRect(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent), topY, topY + h * 0.14f), Offset(0f, topY), Size(w, h * 0.14f))
        }

        // Fret logam bergerak mengikuti ketukan
        val first = ((song - hud.beatOffsetMs) / beatMs).toInt()
        for (n in first - 1..first + (TRAVEL_MS / beatMs).toInt() + 1) {
            val p = pos(hud.beatOffsetMs + (n * beatMs).toLong())
            if (p <= 0f || p >= 1.15f) continue
            val strong = n % 4 == 0
            drawLine(Color.White.copy(alpha = if (strong) 0.65f else 0.28f), Offset(x(0f, p), y(p)), Offset(x(4f, p), y(p)), (if (strong) 3f else 1.5f).dp.toPx() * (0.4f + p))
        }
        for (lane in 0 until 4) {
            val from = Offset(laneX(lane, 0f), topY)
            val to = Offset(laneX(lane, 1.25f), y(1.25f))
            drawLine(LaneColors[lane].copy(alpha = 0.18f), from, to, 6.dp.toPx())
            drawLine(Color(0xFFD9DDE8).copy(alpha = 0.75f), from, to, 1.6f.dp.toPx())
        }
        for (edge in listOf(0f, 4f)) {
            val a = Offset(x(edge, 0f), topY)
            val b = Offset(x(edge, 1.3f), y(1.3f))
            drawLine(Color(0x663D8BFF), a, b, 14.dp.toPx())
            drawLine(Color(0xFFE6F2FF), a, b, 3.dp.toPx())
        }
        drawLine(Color.White, Offset(x(0f, 1f), hitY), Offset(x(4f, 1f), hitY), 3.dp.toPx())

        val radius = hitHalf / 4f * 0.8f

        // Dek logam tempat tombol
        val deckTop = hitY - radius * 1.05f
        drawRect(Brush.verticalGradient(listOf(Color(0xFF2A2D36), Color(0xFF08080C)), deckTop, h), Offset(0f, deckTop), Size(w, h - deckTop))
        val cell = 9.dp.toPx()
        var gy = deckTop + cell
        var row = 0
        while (gy < h) {
            var gx = if (row % 2 == 0) 0f else cell / 2f
            while (gx < w) {
                drawCircle(Color.Black.copy(alpha = 0.55f), cell * 0.28f, Offset(gx, gy))
                gx += cell
            }
            gy += cell * 0.8f
            row++
        }
        drawLine(Color(0xFFE6F2FF), Offset(0f, deckTop), Offset(w, deckTop), 2.dp.toPx())

        // Tombol 3D: badan krom, lekukan gelap, kubah lampu berwarna
        for (lane in 0 until 4) {
            val p = press[lane]
            val lit = p.coerceIn(0f, 1f)
            val color = LaneColors[lane]
            val x0 = laneX(lane, 1f)
            val r = radius * 1.22f * (1f - 0.07f * p)
            val sink = 11.dp.toPx() * p
            oval(Offset(x0, hitY + r * 0.42f), r * 1.1f, Brush.radialGradient(listOf(Color.Black, Color.Transparent), Offset(x0, hitY + r * 0.42f), r * 1.1f))
            val metal = Brush.horizontalGradient(listOf(Color(0xFF4A4E58), Color(0xFFE9EDF5), Color(0xFF6B707C), Color(0xFF2B2E36)), x0 - r, x0 + r)
            oval(Offset(x0, hitY + r * 0.3f), r, metal)
            drawRect(metal, Offset(x0 - r, hitY + sink), Size(r * 2f, (r * 0.3f - sink).coerceAtLeast(0f)))
            val top = Offset(x0, hitY + sink)
            oval(top, r, Brush.verticalGradient(listOf(Color(0xFFF7F9FF), Color(0xFF747A88)), top.y - r * 0.7f, top.y + r * 0.7f))
            oval(top, r * 0.78f, Brush.verticalGradient(listOf(Color(0xFF07070A), Color(0xFF3A3E48)), top.y - r * 0.55f, top.y + r * 0.55f))
            val dome = top.copy(y = top.y - r * 0.08f)
            oval(dome, r * 0.52f, Brush.radialGradient(listOf(lerp(color, Color.White, 0.35f + 0.6f * lit), color, lerp(color, Color.Black, 0.55f - 0.4f * lit)), dome.copy(y = dome.y - r * 0.1f), r * 0.6f))
            oval(Offset(dome.x - r * 0.14f, dome.y - r * 0.14f), r * 0.13f, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.9f), Color.White.copy(alpha = 0.2f)), dome.y - r * 0.25f, dome.y))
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
                }
            }
            // Not yang terlewat langsung hilang, tidak meluncur ke bawah tombol
            if (head <= 0.01f || (!holding && song - n.timeMs > 90f)) continue
            val r = radius * (0.45f + 0.55f * head.coerceAtMost(1f))
            val c = Offset(laneX(lane, head), y(head))
            halo(c, r * 1.7f, color, 0.45f)
            disc(c.copy(y = c.y + r * 0.26f), r, lerp(color, Color.Black, 0.65f))
            disc(c, r, color)
            disc(c, r * 0.76f, Color.White)
            disc(c, r * 0.58f, lerp(color, Color.Black, 0.2f))
            disc(c.copy(y = c.y - r * 0.06f), r * 0.28f, lerp(color, Color.White, 0.8f))
            if (n.starPhrase > 0) starMark(c, r * 0.7f)
        }

        // Ledakan api, percikan, dan cincin saat kena
        for (j in hud.hitEffects) {
            val age = (now - j.createdAtMs) / 420f
            if (j.colorType == 3 || age !in 0f..1f) continue
            val lane = j.lane.coerceIn(0, 3)
            val color = LaneColors[lane]
            val c = Offset(laneX(lane, 1f), hitY)
            sparks(c, radius, color, age, j.id.toInt())
            if (!hud.reduceFlashes) {
                val grow = 1f + age * 1.4f
                drawOval(Color.White.copy(alpha = 1f - age), Offset(c.x - radius * grow, c.y - radius * 0.6f * grow), Size(radius * 2f * grow, radius * 1.2f * grow), style = Stroke(4.dp.toPx() * (1f - age)))
            }
        }

        // Ujung atas papan memudar ke panggung
        drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, Color.Black), topY, topY + h * 0.13f),
            blendMode = BlendMode.DstIn,
        )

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
                c.drawText("COMBO x${hud.combo}", cx, h * 0.17f, textPaint)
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
                c.drawText(label, cx, h * 0.17f + 36.dp.toPx(), textPaint)
                if (!miss && last.timing.isNotEmpty()) {
                    // Biru = kecepetan, oranye = telat
                    textPaint.textSize = 16.dp.toPx()
                    textPaint.color = if (last.timing == "Telat") 0xFFFFA03A.toInt() else 0xFF5FD4FF.toInt()
                    textPaint.setShadowLayer(8.dp.toPx(), 0f, 0f, android.graphics.Color.BLACK)
                    c.drawText(last.timing, cx, h * 0.17f + 60.dp.toPx(), textPaint)
                }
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
