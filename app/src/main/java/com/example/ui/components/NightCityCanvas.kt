package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import com.example.ui.theme.CityFarFill
import com.example.ui.theme.CityMidFill
import com.example.ui.theme.CityNearFill
import com.example.ui.theme.CityWindowGold
import com.example.ui.theme.Coral
import com.example.ui.theme.InkNight
import com.example.ui.theme.LampYellow
import com.example.ui.theme.LampYellowLight
import com.example.ui.theme.SkyRadialCenter
import com.example.ui.theme.StarGlow
import com.example.ui.theme.Tosca
import com.example.ui.theme.ToscaLight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private data class CityRect(val x: Float, val y: Float, val w: Float, val h: Float)
private data class CityWindow(val x: Float, val y: Float, val order: Int)
private data class StarSpec(val x: Float, val y: Float, val r: Float, val phase: Float)

// Exact geometry from kota-jauh.svg (viewBox 720x300, fill #232866)
private val FarBuildings = listOf(
    CityRect(0f, 132f, 65f, 168f), CityRect(65f, 96f, 53f, 204f), CityRect(118f, 140f, 49f, 160f),
    CityRect(167f, 147f, 49f, 153f), CityRect(216f, 44f, 52f, 256f), CityRect(268f, 54f, 48f, 246f),
    CityRect(316f, 82f, 61f, 218f), CityRect(377f, 42f, 79f, 258f), CityRect(456f, 149f, 70f, 151f),
    CityRect(526f, 87f, 60f, 213f), CityRect(586f, 156f, 80f, 144f), CityRect(666f, 70f, 52f, 230f),
    CityRect(718f, 95f, 2f, 205f),
)

private val FarWindowCoords = listOf(
    8f to 164f, 8f to 208f, 24f to 142f, 24f to 230f, 40f to 186f, 40f to 230f, 73f to 216f, 73f to 282f,
    105f to 172f, 126f to 282f, 175f to 223f, 191f to 245f, 224f to 54f, 224f to 98f, 224f to 186f,
    256f to 98f, 276f to 196f, 276f to 240f, 276f to 262f, 292f to 108f, 292f to 130f, 292f to 174f,
    292f to 218f, 292f to 284f, 324f to 136f, 324f to 246f, 356f to 158f, 401f to 52f, 401f to 74f,
    417f to 272f, 464f to 203f, 480f to 159f, 496f to 159f, 496f to 181f, 534f to 141f, 550f to 185f,
    550f to 251f, 566f to 273f, 642f to 276f, 674f to 102f, 674f to 146f, 690f to 80f, 706f to 212f,
    706f to 278f,
)

// Exact geometry from kota-tengah.svg (viewBox 720x300, fill #181C4C)
private val MidBuildings = listOf(
    CityRect(0f, 182f, 77f, 118f), CityRect(77f, 136f, 56f, 164f), CityRect(133f, 151f, 85f, 149f),
    CityRect(218f, 181f, 45f, 119f), CityRect(263f, 132f, 47f, 168f), CityRect(310f, 165f, 86f, 135f),
    CityRect(396f, 84f, 81f, 216f), CityRect(477f, 92f, 63f, 208f), CityRect(540f, 156f, 73f, 144f),
    CityRect(613f, 190f, 66f, 110f), CityRect(679f, 177f, 41f, 123f),
)

private val MidWindowCoords = listOf(
    8f to 192f, 8f to 236f, 8f to 280f, 24f to 192f, 24f to 236f, 56f to 258f, 85f to 168f, 85f to 190f,
    85f to 212f, 85f to 234f, 85f to 278f, 101f to 146f, 101f to 168f, 101f to 190f, 117f to 146f,
    117f to 234f, 117f to 256f, 141f to 183f, 141f to 249f, 157f to 183f, 157f to 205f, 173f to 161f,
    189f to 227f, 189f to 249f, 189f to 271f, 205f to 205f, 226f to 257f, 271f to 142f, 271f to 164f,
    271f to 186f, 287f to 142f, 287f to 186f, 287f to 208f, 287f to 252f, 287f to 274f, 318f to 175f,
    318f to 219f, 318f to 263f, 334f to 197f, 334f to 241f, 350f to 175f, 366f to 197f, 366f to 241f,
    404f to 116f, 404f to 248f, 404f to 270f, 420f to 182f, 420f to 204f, 420f to 248f, 420f to 270f,
    436f to 116f, 436f to 182f, 452f to 116f, 452f to 160f, 452f to 248f, 485f to 102f, 485f to 146f,
    485f to 278f, 501f to 168f, 501f to 190f, 501f to 256f, 517f to 190f, 517f to 234f, 517f to 256f,
    548f to 232f, 548f to 254f, 564f to 166f, 564f to 254f, 564f to 276f, 580f to 254f, 596f to 276f,
    621f to 288f, 637f to 200f, 637f to 244f, 637f to 266f, 653f to 222f, 687f to 187f, 687f to 253f,
)

// Exact geometry from kota-dekat.svg (viewBox 720x300, fill #0B0E2A)
private val NearBuildings = listOf(
    CityRect(0f, 174f, 46f, 126f), CityRect(46f, 155f, 48f, 145f), CityRect(94f, 216f, 55f, 84f),
    CityRect(149f, 203f, 50f, 97f), CityRect(199f, 158f, 71f, 142f), CityRect(270f, 175f, 49f, 125f),
    CityRect(319f, 167f, 91f, 133f), CityRect(410f, 223f, 48f, 77f), CityRect(458f, 196f, 68f, 104f),
    CityRect(526f, 162f, 51f, 138f), CityRect(577f, 183f, 55f, 117f), CityRect(632f, 199f, 88f, 101f),
)

private val NearWindowCoords = listOf(
    8f to 272f, 24f to 272f, 54f to 165f, 54f to 209f, 54f to 231f, 70f to 165f, 70f to 209f,
    70f to 253f, 70f to 275f, 102f to 226f, 118f to 226f, 134f to 226f, 134f to 248f, 134f to 270f,
    157f to 213f, 157f to 235f, 157f to 257f, 157f to 279f, 173f to 279f, 207f to 168f, 207f to 190f,
    207f to 278f, 223f to 256f, 239f to 168f, 239f to 212f, 239f to 234f, 255f to 168f, 255f to 190f,
    278f to 273f, 294f to 207f, 294f to 229f, 294f to 273f, 327f to 177f, 327f to 221f, 327f to 243f,
    327f to 287f, 343f to 265f, 359f to 177f, 359f to 199f, 359f to 243f, 359f to 265f, 375f to 177f,
    375f to 243f, 375f to 265f, 391f to 177f, 391f to 243f, 391f to 265f, 418f to 233f, 434f to 233f,
    434f to 255f, 434f to 277f, 466f to 272f, 482f to 206f, 482f to 228f, 482f to 250f, 498f to 206f,
    498f to 250f, 514f to 206f, 514f to 250f, 534f to 260f, 550f to 194f, 550f to 216f, 550f to 260f,
    566f to 172f, 566f to 194f, 566f to 238f, 566f to 260f, 566f to 282f, 585f to 193f, 585f to 281f,
    601f to 259f, 601f to 281f, 617f to 193f, 617f to 215f, 617f to 237f, 640f to 209f, 640f to 253f,
    656f to 209f, 656f to 253f, 672f to 209f, 672f to 231f, 688f to 231f, 688f to 275f, 704f to 209f,
    704f to 275f,
)

private const val TOTAL_WINDOWS = 44 + 78 + 85 // 207 exact .jendela rects

/**
 * Exact 3-layer parallax city skyline from kota-jauh.svg, kota-tengah.svg, and kota-dekat.svg,
 * backed by the radial-gradient night sky from tema.css.
 * `.jendela` windows light up sequentially one by one as notes are hit (`litWindows` / `lightProgress`).
 */
@Composable
fun NightCityCanvas(
    modifier: Modifier = Modifier,
    timeSec: Float,
    lightProgress: Float, // 0f = blackout, 1f = all 207 windows lit
    bassPulse: Float = 0f,
    headX: Float = 0f,
    headY: Float = 0f,
    weatherTier: Int = 0, // 0 calm, 1 neon rain, 2 fireworks, 3 fever/terang benderang
    buildProgress: Float = 1f, // <1f for analyzing rising-city animation
    waveRadiusFrac: Float = 0f, // >0f for opening golden sweep wave
    litWindowsOverride: Int? = null,
) {
    PhotoStage(false, modifier)
}

private fun DrawScope.drawCitySvgLayer(
    buildings: List<CityRect>,
    windows: List<CityWindow>,
    buildingColor: Color,
    scaleX: Float,
    scaleY: Float,
    offsetX: Float,
    offsetY: Float,
    buildProgress: Float,
    litCount: Int,
    overdrive: Boolean,
) {
    val bp = buildProgress.coerceIn(0f, 1f)
    val riseShift = (1f - bp) * 260f * scaleY

    // Draw exact SVG building silhouettes (extending bottom slightly for vertical parallax safety)
    for (b in buildings) {
        drawRect(
            color = buildingColor,
            topLeft = Offset(offsetX + b.x * scaleX, offsetY + b.y * scaleY + riseShift),
            size = Size(b.w * scaleX + 1f, b.h * scaleY + 40f),
        )
    }

    // Draw exact .jendela rects (8x11 rx=2, fill #FFC83D when lit)
    val winW = 8f * scaleX
    val winH = 11f * scaleY
    val winR = CornerRadius(2f * minOf(scaleX, scaleY), 2f * minOf(scaleX, scaleY))
    for (win in windows) {
        val lit = win.order < litCount
        val color = when {
            !lit -> Color(0xFF283068).copy(alpha = 0.24f)
            overdrive -> if (win.order % 4 == 0) ToscaLight else LampYellowLight
            else -> CityWindowGold
        }
        drawRoundRect(
            color = color,
            topLeft = Offset(offsetX + win.x * scaleX, offsetY + win.y * scaleY + riseShift),
            size = Size(winW, winH),
            cornerRadius = winR,
        )
    }
}

/**
 * Assigns a deterministic sequential index (0..206) across all .jendela rects
 * so windows turn on one by one smoothly across far, mid, and near layers as notes are hit.
 */
private fun assignSequentialWindowOrder(): Triple<List<CityWindow>, List<CityWindow>, List<CityWindow>> {
    val total = FarWindowCoords.size + MidWindowCoords.size + NearWindowCoords.size
    val rng = Random(2026)
    val orderPool = (0 until total).toMutableList().apply { shuffle(rng) }
    var cursor = 0
    val far = FarWindowCoords.map { (x, y) -> CityWindow(x, y, orderPool[cursor++]) }
    val mid = MidWindowCoords.map { (x, y) -> CityWindow(x, y, orderPool[cursor++]) }
    val near = NearWindowCoords.map { (x, y) -> CityWindow(x, y, orderPool[cursor++]) }
    return Triple(far, mid, near)
}

private fun DrawScope.drawFireworks(
    w: Float,
    h: Float,
    timeSec: Float,
    overdrive: Boolean,
) {
    val bursts = if (overdrive) 4 else 2
    for (b in 0 until bursts) {
        val cycle = ((timeSec * 0.72f + b * 0.37f) % 1f)
        val cx = w * (0.20f + ((b * 0.27f + ((timeSec * 0.72f + b * 0.37f).toInt() * 0.19f)) % 0.62f))
        val cy = h * (0.14f + (b % 2) * 0.11f)
        val r = cycle * w * 0.24f
        val alpha = (1f - cycle).coerceIn(0f, 1f) * 0.88f
        val color = when (b % 3) {
            0 -> LampYellow
            1 -> Tosca
            else -> Coral
        }
        val sparks = 14
        for (s in 0 until sparks) {
            val angle = (s * (2.0 * PI / sparks)) + b * 0.4
            val x1 = cx + cos(angle).toFloat() * (r * 0.55f)
            val y1 = cy + sin(angle).toFloat() * (r * 0.55f)
            val x2 = cx + cos(angle).toFloat() * r
            val y2 = cy + sin(angle).toFloat() * r + cycle * cycle * 24f
            drawLine(
                color = color.copy(alpha = alpha),
                start = Offset(x1, y1),
                end = Offset(x2, y2),
                strokeWidth = 3.2f,
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun generateSkyStars(): List<StarSpec> {
    val rng = Random(8801)
    return List(48) {
        StarSpec(
            x = rng.nextFloat(),
            y = rng.nextFloat(),
            r = 1.2f + rng.nextFloat() * 2.4f,
            phase = rng.nextFloat() * 6.28f,
        )
    }
}
