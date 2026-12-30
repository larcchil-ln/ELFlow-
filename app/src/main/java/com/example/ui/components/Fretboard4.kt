package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.model.GameplayHudState
import com.example.model.HitState
import kotlin.math.pow
import kotlin.math.sin

/** Lama not meluncur dari ujung atas sampai tombol. */
private const val TRAVEL_MS = 1800f

private val LaneColors = listOf(Color(0xFFFF3B4A), Color(0xFF35E05A), Color(0xFF2F9BFF), Color(0xFFFFD02E))

/** Papan gitar 4 lajur yang bersih: not kecil, ekor warna untuk tahan, api saat kena. */
@Composable
fun Fretboard4(hud: GameplayHudState, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val topY = h * 0.29f
        val hitY = h * 0.855f
        val cx = w / 2f
        val topHalf = w * 0.23f
        val hitHalf = w * 0.46f
        val song = hud.songTimeMs.toFloat()
        val now = System.currentTimeMillis()

        fun half(p: Float) = topHalf + (hitHalf - topHalf) * p
        fun y(p: Float) = topY + (hitY - topY) * p
        fun x(lane: Float, p: Float) = cx - half(p) + half(p) * 2f * (lane / 4f)
        fun laneX(lane: Int, p: Float) = x(lane + 0.5f, p)
        // Perspektif ringan supaya kecepatan not mudah dibaca
        fun pos(timeMs: Long) = (1f - (timeMs - song) / TRAVEL_MS).coerceIn(0f, 1.15f).pow(1.3f)

        val board = Path().apply {
            moveTo(x(0f, 0f), topY)
            lineTo(x(4f, 0f), topY)
            lineTo(x(4f, 1.25f), y(1.25f))
            lineTo(x(0f, 1.25f), y(1.25f))
            close()
        }
        drawPath(board, Brush.verticalGradient(listOf(Color(0xE6101018), Color(0xFF17171F), Color(0xFF0C0C12)), topY, h))
        for (edge in listOf(0f, 4f)) {
            val a = Offset(x(edge, 0f), topY)
            val b = Offset(x(edge, 1.25f), y(1.25f))
            drawLine(Color(0x553D8BFF), a, b, 12.dp.toPx())
            drawLine(Color(0xFF9CCBFF), a, b, 2.dp.toPx())
        }

        // Garis fret bergerak mengikuti ketukan
        val beatMs = 60_000f / hud.bpm.coerceAtLeast(60)
        val first = ((song - hud.beatOffsetMs) / beatMs).toInt()
        for (n in first - 1..first + (TRAVEL_MS / beatMs).toInt() + 1) {
            val p = pos(hud.beatOffsetMs + (n * beatMs).toLong())
            if (p <= 0f || p >= 1.15f) continue
            drawLine(Color.White.copy(alpha = if (n % 4 == 0) 0.3f else 0.13f), Offset(x(0f, p), y(p)), Offset(x(4f, p), y(p)), 1.5f.dp.toPx())
        }
        for (lane in 0 until 4) {
            val held = hud.laneHeld and (1 shl lane) != 0
            drawLine(
                if (held) LaneColors[lane] else Color.White.copy(alpha = 0.28f),
                Offset(laneX(lane, 0f), topY), Offset(laneX(lane, 1f), hitY), (if (held) 3f else 1.2f).dp.toPx(),
            )
        }
        drawLine(Color.White.copy(alpha = 0.75f), Offset(x(0f, 1f), hitY), Offset(x(4f, 1f), hitY), 2.dp.toPx())

        val radius = hitHalf / 4f * 0.74f

        // Tombol
        for (lane in 0 until 4) {
            val held = hud.laneHeld and (1 shl lane) != 0
            val r = radius * if (held) 0.94f else 1.04f
            val c = Offset(laneX(lane, 1f), hitY)
            val box = Offset(c.x - r, c.y - r * 0.62f)
            val oval = Size(r * 2f, r * 1.24f)
            drawOval(Color(0xFF07070B), box, oval)
            if (held) drawOval(LaneColors[lane].copy(alpha = 0.55f), box, oval)
            drawOval(Color(0xFFB8BCCB), box, oval, style = Stroke(2.dp.toPx()))
            drawOval(LaneColors[lane], Offset(c.x - r * 0.62f, c.y - r * 0.38f), Size(r * 1.24f, r * 0.76f), style = Stroke(4.dp.toPx()))
        }

        // Ekor not tahan lalu kepala not (yang jauh digambar dulu)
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
                drawLine(color.copy(alpha = 0.35f), from, to, radius * 0.6f, StrokeCap.Round)
                drawLine(color, from, to, radius * 0.22f, StrokeCap.Round)
                if (holding) flame(Offset(laneX(lane, 1f), hitY), radius, color, song / 90f + lane, 0.9f)
            }
            if (head <= 0.01f) continue
            val r = radius * (0.55f + 0.45f * head.coerceAtMost(1f))
            val c = Offset(laneX(lane, head), y(head))
            drawOval(Color.Black.copy(alpha = 0.55f), Offset(c.x - r, c.y - r * 0.42f), Size(r * 2f, r * 1.2f))
            drawOval(color, Offset(c.x - r, c.y - r * 0.6f), Size(r * 2f, r * 1.2f))
            drawOval(Color.White, Offset(c.x - r * 0.68f, c.y - r * 0.42f), Size(r * 1.36f, r * 0.84f), style = Stroke(r * 0.16f))
            drawOval(Color.White.copy(alpha = 0.9f), Offset(c.x - r * 0.24f, c.y - r * 0.17f), Size(r * 0.48f, r * 0.3f))
        }

        // Semburan saat kena
        for (j in hud.hitEffects) {
            val age = (now - j.createdAtMs) / 300f
            if (j.colorType == 3 || age !in 0f..1f) continue
            val lane = j.lane.coerceIn(0, 3)
            val c = Offset(laneX(lane, 1f), hitY)
            flame(c, radius, LaneColors[lane], age * 5f, 1f - age)
            if (!hud.reduceFlashes) {
                val grow = 1f + age
                drawOval(
                    LaneColors[lane].copy(alpha = 1f - age),
                    Offset(c.x - radius * grow, c.y - radius * 0.6f * grow),
                    Size(radius * 2f * grow, radius * 1.2f * grow),
                    style = Stroke(3.dp.toPx()),
                )
            }
        }
    }
}

private fun DrawScope.flame(base: Offset, radius: Float, color: Color, phase: Float, strength: Float) {
    for (k in -1..1) {
        val height = radius * (2.2f - 0.6f * k * k) * (0.85f + 0.15f * sin(phase * 3.14f + k * 2f)) * (0.4f + 0.6f * strength)
        val left = base.x + k * radius * 0.45f
        val path = Path().apply {
            moveTo(left - radius * 0.35f, base.y)
            quadraticTo(left - radius * 0.3f, base.y - height * 0.5f, left + k * radius * 0.2f, base.y - height)
            quadraticTo(left + radius * 0.3f, base.y - height * 0.5f, left + radius * 0.35f, base.y)
            close()
        }
        drawPath(
            path,
            Brush.verticalGradient(listOf(Color.Transparent, color.copy(alpha = strength), Color.White.copy(alpha = strength)), base.y - height, base.y),
            blendMode = BlendMode.Plus,
        )
    }
}
