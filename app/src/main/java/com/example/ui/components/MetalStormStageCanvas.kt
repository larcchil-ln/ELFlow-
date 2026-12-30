package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.ui.theme.BloodRed
import com.example.ui.theme.ChromeDark
import com.example.ui.theme.ChromeLight
import com.example.ui.theme.ChromeMid
import com.example.ui.theme.Coral
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.ElevatedNavy
import com.example.ui.theme.FireOrange
import com.example.ui.theme.FireYellow
import com.example.ui.theme.InkNight
import com.example.ui.theme.LampYellow
import com.example.ui.theme.LightningBlue
import com.example.ui.theme.LightningViolet
import com.example.ui.theme.NightIndigo
import com.example.ui.theme.SkyHorizonGlow
import com.example.ui.theme.SkyMidIndigo
import com.example.ui.theme.SkyZenith
import com.example.ui.theme.Tosca
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Full-bleed Metal Storm concert stage background:
 * - Charcoal storm sky with subtle non-blinding lightning glow
 * - Moving concert spotlights
 * - Original rock band silhouette (guitarist, vocalist, drummer)
 * - Stadium / city skyline that lights up as player lands notes
 * - Jumping crowd silhouette synced to beat pulse
 * - Rising stage smoke
 * - Layered diagonal storm rain (far slow, near fast)
 * - Jagged blue-violet lightning bolts (left/right framing the stage)
 * - Orange stage fire along bottom when combo >= 20 or Thunder Mode active
 */
@Composable
fun MetalStormStageCanvas(
    cityLightProgress: Float,
    bassPulse: Float,
    combo: Int,
    overdriveActive: Boolean,
    lightningStrength: Float,
    lightningSeed: Int,
    reduceFlashes: Boolean,
    headParallaxX: Float,
    headParallaxY: Float,
    timeSec: Float,
    fretboardHorizonYFrac: Float = 0.365f,
    showFlamesAtBottom: Boolean = true,
    showBandAndCrowd: Boolean = true,
    rainIntensity: Float = 1f,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val px = headParallaxX.coerceIn(-1f, 1f) * w * 0.018f
        val py = headParallaxY.coerceIn(-1f, 1f) * h * 0.01f
        val horizonY = h * fretboardHorizonYFrac + py

        val effectiveFlash = if (reduceFlashes) lightningStrength * 0.28f else lightningStrength
        val effectiveRain = rainIntensity.coerceIn(0f, 1.5f)

        // 1. Storm charcoal sky gradient (never whites out the whole screen!)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    SkyZenith,
                    SkyMidIndigo,
                    if (overdriveActive) BloodRed.copy(alpha = 0.24f) else SkyHorizonGlow,
                    InkNight,
                ),
                startY = 0f,
                endY = h,
            ),
        )

        // Subtle localized storm flash behind clouds (max ~0.18 alpha)
        if (effectiveFlash > 0.02f) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        LightningViolet.copy(alpha = 0.16f * effectiveFlash),
                        LightningBlue.copy(alpha = 0.08f * effectiveFlash),
                        Color.Transparent,
                    ),
                    center = Offset(w * (0.28f + (lightningSeed % 3) * 0.22f), h * 0.16f),
                    radius = w * 0.85f,
                ),
            )
        }

        // 2. Sweeping concert spotlights
        drawSpotlights(w, h, horizonY, timeSec, bassPulse, overdriveActive)

        // 3. Storm cloud puffs near top
        drawStormClouds(w, h, timeSec, effectiveFlash, px * 0.4f)

        // 4. City / stadium silhouette lighting up with hits
        drawMetalCitySkyline(
            w = w,
            horizonY = horizonY,
            parallaxX = px * 0.65f,
            lightProgress = cityLightProgress.coerceIn(0f, 1f),
            bassPulse = bassPulse,
            overdriveActive = overdriveActive,
            timeSec = timeSec,
        )

        // 5. Original rock band silhouettes on horizon stage deck + jumping crowd
        if (showBandAndCrowd) {
            drawStageBandAndCrowd(
                w = w,
                horizonY = horizonY,
                timeSec = timeSec,
                bassPulse = bassPulse,
                combo = combo,
                overdriveActive = overdriveActive,
                parallaxX = px * 0.8f,
            )
        }

        // 6. Rising stage smoke along horizon
        drawStageSmoke(w, horizonY, timeSec, overdriveActive)

        // 7. Jagged blue-violet lightning bolts flanking left & right (like Metal Storm reference)
        if (effectiveFlash > 0.03f) {
            drawStormLightningBolt(
                start = Offset(w * 0.11f, -h * 0.02f),
                end = Offset(w * 0.26f, horizonY + h * 0.01f),
                outerColor = LightningBlue,
                seed = lightningSeed,
                alpha = effectiveFlash.coerceIn(0f, 1f),
                strokeBase = w * 0.016f,
            )
            if (!reduceFlashes || effectiveFlash > 0.15f) {
                drawStormLightningBolt(
                    start = Offset(w * 0.91f, h * 0.06f),
                    end = Offset(w * 0.74f, horizonY + h * 0.01f),
                    outerColor = LightningViolet,
                    seed = lightningSeed + 37,
                    alpha = (effectiveFlash * 0.92f).coerceIn(0f, 1f),
                    strokeBase = w * 0.015f,
                )
            }
        }

        // 8. Layered diagonal storm rain (far slow, near fast)
        if (effectiveRain > 0.05f) {
            drawLayeredStormRain(
                w = w,
                h = h,
                timeSec = timeSec,
                intensity = effectiveRain * (if (overdriveActive) 1.25f else 1f),
                flashBoost = effectiveFlash,
            )
        }

        // 9. Bottom stage fire flames when combo >= 20 or Thunder Mode active
        val flameFactor = when {
            overdriveActive -> 1f
            combo >= 20 -> (0.65f + ((combo - 20) / 30f).coerceIn(0f, 0.35f))
            else -> 0f
        }
        if (showFlamesAtBottom && flameFactor > 0.01f) {
            drawBottomStageFlames(
                w = w,
                h = h,
                timeSec = timeSec,
                intensity = flameFactor,
                bassPulse = bassPulse,
            )
        }
    }
}

private fun DrawScope.drawSpotlights(
    w: Float,
    h: Float,
    horizonY: Float,
    timeSec: Float,
    bassPulse: Float,
    overdriveActive: Boolean,
) {
    val swayA = sin(timeSec * 0.7f) * 20f
    val swayB = sin(timeSec * 0.55f + 1.8f) * 24f
    val beamAlpha = (0.09f + bassPulse * 0.07f + if (overdriveActive) 0.05f else 0f).coerceAtMost(0.22f)

    val beamColorLeft = if (overdriveActive) FireOrange else LightningBlue
    val beamColorRight = if (overdriveActive) LampYellow else BloodRed

    rotate(degrees = -18f + swayA, pivot = Offset(w * 0.14f, horizonY)) {
        val beam = Path().apply {
            moveTo(w * 0.12f, horizonY)
            lineTo(w * 0.16f, horizonY)
            lineTo(w * 0.34f, -h * 0.08f)
            lineTo(-w * 0.06f, -h * 0.08f)
            close()
        }
        drawPath(
            path = beam,
            brush = Brush.verticalGradient(
                colors = listOf(beamColorLeft.copy(alpha = beamAlpha), Color.Transparent),
                startY = horizonY,
                endY = -h * 0.05f,
            ),
        )
    }

    rotate(degrees = 18f + swayB, pivot = Offset(w * 0.86f, horizonY)) {
        val beam = Path().apply {
            moveTo(w * 0.84f, horizonY)
            lineTo(w * 0.88f, horizonY)
            lineTo(w * 1.06f, -h * 0.08f)
            lineTo(w * 0.66f, -h * 0.08f)
            close()
        }
        drawPath(
            path = beam,
            brush = Brush.verticalGradient(
                colors = listOf(beamColorRight.copy(alpha = beamAlpha), Color.Transparent),
                startY = horizonY,
                endY = -h * 0.05f,
            ),
        )
    }
}

private fun DrawScope.drawStormClouds(
    w: Float,
    h: Float,
    timeSec: Float,
    flash: Float,
    parallaxX: Float,
) {
    val drift = ((timeSec * 8f) % (w * 0.6f))
    val baseColor = Color(0xFF141824)
    val rimColor = LightningViolet.copy(alpha = 0.14f + flash * 0.25f)
    for (i in 0..4) {
        val cx = ((i * w * 0.28f + drift * 0.25f + parallaxX) % (w * 1.35f)) - w * 0.18f
        val cy = h * (0.04f + (i % 2) * 0.035f)
        val rx = w * (0.24f + (i % 3) * 0.04f)
        val ry = h * 0.055f
        drawOval(
            color = baseColor.copy(alpha = 0.62f),
            topLeft = Offset(cx - rx, cy - ry),
            size = Size(rx * 2f, ry * 2f),
        )
        drawOval(
            color = rimColor,
            topLeft = Offset(cx - rx * 0.72f, cy + ry * 0.2f),
            size = Size(rx * 1.44f, ry * 0.6f),
        )
    }
}

private fun DrawScope.drawMetalCitySkyline(
    w: Float,
    horizonY: Float,
    parallaxX: Float,
    lightProgress: Float,
    bassPulse: Float,
    overdriveActive: Boolean,
    timeSec: Float,
) {
    // 9 architectural towers flanking behind the fretboard like contoh-metal.png
    val specs = listOf(
        Triple(-0.02f, 0.12f, 0.13f),
        Triple(0.11f, 0.11f, 0.18f),
        Triple(0.23f, 0.10f, 0.10f),
        Triple(0.35f, 0.12f, 0.15f),
        Triple(0.49f, 0.09f, 0.11f),
        Triple(0.60f, 0.11f, 0.19f),
        Triple(0.73f, 0.10f, 0.10f),
        Triple(0.84f, 0.12f, 0.16f),
        Triple(0.95f, 0.09f, 0.12f),
    )

    specs.forEachIndexed { idx, (xFrac, wFrac, hFrac) ->
        val bx = w * xFrac + parallaxX
        val bw = w * wFrac
        val bh = horizonY * (hFrac * 3.1f)
        val topY = horizonY - bh

        // Dark charcoal steel tower
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    NightIndigo.copy(alpha = 0.94f),
                    ElevatedNavy.copy(alpha = 0.85f),
                    DeepAbyss,
                ),
                startY = topY,
                endY = horizonY,
            ),
            topLeft = Offset(bx, topY),
            size = Size(bw, bh + 6f),
        )
        // Subtle chrome rooftop rim
        drawLine(
            color = ChromeDark.copy(alpha = 0.55f + bassPulse * 0.25f),
            start = Offset(bx, topY),
            end = Offset(bx + bw, topY),
            strokeWidth = 2f,
        )

        // Windows lighting up as song progresses
        val cols = 2
        val rows = (3 + (idx % 3)).coerceAtMost(5)
        val padX = bw * 0.22f
        val padY = bh * 0.12f
        val cellW = (bw - padX * 2f) / cols
        val cellH = (bh - padY * 1.6f) / rows
        val winW = (cellW * 0.44f).coerceAtLeast(5f)
        val winH = (cellH * 0.48f).coerceAtLeast(6f)

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val threshold = ((idx * 7 + r * 3 + c * 5) % 19) / 19f
                val isLit = lightProgress >= threshold
                val wx = bx + padX + c * cellW + (cellW - winW) * 0.5f
                val wy = topY + padY + r * cellH
                val winColor = if (isLit) {
                    when {
                        overdriveActive -> if ((r + c) % 2 == 0) FireYellow else FireOrange
                        idx % 3 == 0 -> LampYellow
                        idx % 3 == 1 -> Coral
                        else -> Tosca
                    }.copy(alpha = 0.72f + 0.25f * sin(timeSec * 3f + idx + r) * 0.5f)
                } else {
                    ChromeMid.copy(alpha = 0.26f)
                }
                drawRoundRect(
                    color = winColor,
                    topLeft = Offset(wx, wy),
                    size = Size(winW, winH),
                    cornerRadius = CornerRadius(1.5f, 1.5f),
                )
            }
        }
    }
}

private fun DrawScope.drawStageBandAndCrowd(
    w: Float,
    horizonY: Float,
    timeSec: Float,
    bassPulse: Float,
    combo: Int,
    overdriveActive: Boolean,
    parallaxX: Float,
) {
    val silhouette = Color(0xFF06070B)
    val rimGlow = when {
        overdriveActive -> FireOrange.copy(alpha = 0.55f)
        combo >= 20 -> BloodRed.copy(alpha = 0.48f)
        else -> ChromeMid.copy(alpha = 0.30f)
    }
    val bounce = bassPulse * 6f

    // 3 original rock band silhouettes standing on the upper stage rail behind the fretboard
    val bandXs = listOf(0.29f, 0.50f, 0.71f)
    bandXs.forEachIndexed { idx, xFrac ->
        val cx = w * xFrac + parallaxX * 0.5f
        val baseY = horizonY - 2f
        val scale = if (idx == 1) 1.05f else 0.94f
        val headBob = abs(sin(timeSec * (if (overdriveActive) 9f else 6f) + idx)) * (2.5f + bounce * 0.5f)

        // Torso
        val bodyW = 20f * scale
        val bodyH = 26f * scale
        drawRoundRect(
            color = silhouette,
            topLeft = Offset(cx - bodyW / 2f, baseY - bodyH - headBob),
            size = Size(bodyW, bodyH + 4f),
            cornerRadius = CornerRadius(6f, 6f),
        )
        // Head
        drawCircle(
            color = silhouette,
            radius = 7.5f * scale,
            center = Offset(cx, baseY - bodyH - 7f * scale - headBob),
        )
        // Subtle stage rim highlight on shoulders
        drawArc(
            color = rimGlow,
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(cx - bodyW * 0.52f, baseY - bodyH - headBob),
            size = Size(bodyW * 1.04f, bodyH * 0.6f),
            style = Stroke(width = 1.8f),
        )
        // Guitar neck for left/right band members, mic stand for vocalist
        if (idx == 0) {
            drawLine(
                color = silhouette,
                start = Offset(cx - 12f, baseY - 12f - headBob),
                end = Offset(cx + 22f, baseY - 28f - headBob),
                strokeWidth = 4.2f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = LampYellow.copy(alpha = 0.55f),
                start = Offset(cx + 18f, baseY - 26f - headBob),
                end = Offset(cx + 25f, baseY - 29f - headBob),
                strokeWidth = 2.6f,
                cap = StrokeCap.Round,
            )
        } else if (idx == 2) {
            drawLine(
                color = silhouette,
                start = Offset(cx + 12f, baseY - 12f - headBob),
                end = Offset(cx - 22f, baseY - 28f - headBob),
                strokeWidth = 4.2f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Tosca.copy(alpha = 0.55f),
                start = Offset(cx - 18f, baseY - 26f - headBob),
                end = Offset(cx - 25f, baseY - 29f - headBob),
                strokeWidth = 2.6f,
                cap = StrokeCap.Round,
            )
        } else {
            // Mic stand raised
            drawLine(
                color = ChromeDark,
                start = Offset(cx + 8f, baseY),
                end = Offset(cx + 8f, baseY - 36f - headBob),
                strokeWidth = 2.2f,
            )
            drawCircle(
                color = ChromeLight.copy(alpha = 0.7f),
                radius = 3f,
                center = Offset(cx + 8f, baseY - 38f - headBob),
            )
        }
    }

    // Jumping crowd silhouette along left & right edges of horizon
    val crowdCount = 16
    for (i in 0 until crowdCount) {
        val xf = i.toFloat() / (crowdCount - 1)
        if (xf in 0.25f..0.75f) continue // keep fretboard vanishing edge clean
        val cx = xf * w
        val jump = abs(sin(timeSec * 6.5f + i * 0.9f)) * (4f + bassPulse * 10f)
        val r = 6.5f + (i % 3) * 1.4f
        drawCircle(
            color = silhouette,
            radius = r,
            center = Offset(cx, horizonY - 2f - jump),
        )
        // Raised rock horns / arm
        if (i % 2 == 0) {
            drawLine(
                color = silhouette,
                start = Offset(cx + 3f, horizonY - jump),
                end = Offset(cx + 6f, horizonY - 14f - jump * 1.2f),
                strokeWidth = 3f,
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun DrawScope.drawStageSmoke(
    w: Float,
    horizonY: Float,
    timeSec: Float,
    overdriveActive: Boolean,
) {
    val smokeColor = if (overdriveActive) {
        FireOrange.copy(alpha = 0.14f)
    } else {
        ChromeMid.copy(alpha = 0.10f)
    }
    for (i in 0..5) {
        val drift = sin(timeSec * 0.6f + i * 1.4f) * w * 0.06f
        val cx = w * (i / 5f) + drift
        val rx = w * (0.20f + (i % 2) * 0.07f)
        val ry = 26f + sin(timeSec * 1.2f + i) * 6f
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(smokeColor, Color.Transparent),
                center = Offset(cx, horizonY),
                radius = rx,
            ),
            topLeft = Offset(cx - rx, horizonY - ry),
            size = Size(rx * 2f, ry * 2.2f),
        )
    }
}

private fun DrawScope.drawStormLightningBolt(
    start: Offset,
    end: Offset,
    outerColor: Color,
    seed: Int,
    alpha: Float,
    strokeBase: Float,
) {
    val segments = 7
    val path = Path().apply {
        moveTo(start.x, start.y)
        for (i in 1 until segments) {
            val t = i.toFloat() / segments
            val bx = start.x + (end.x - start.x) * t
            val by = start.y + (end.y - start.y) * t
            val jitterDir = if ((i + seed) % 2 == 0) 1f else -1f
            val mag = (22f + ((i * 19 + seed * 7) % 34)) * jitterDir
            lineTo(bx + mag, by)
        }
        lineTo(end.x, end.y)
    }

    // Outer electric aura
    drawPath(
        path = path,
        color = outerColor.copy(alpha = 0.35f * alpha),
        style = Stroke(width = strokeBase * 2.8f, cap = StrokeCap.Round, join = StrokeJoin.Miter),
    )
    // Mid bright bolt
    drawPath(
        path = path,
        color = outerColor.copy(alpha = 0.88f * alpha),
        style = Stroke(width = strokeBase * 1.25f, cap = StrokeCap.Round, join = StrokeJoin.Miter),
    )
    // Crisp white-hot core
    drawPath(
        path = path,
        color = Color.White.copy(alpha = 0.92f * alpha),
        style = Stroke(width = strokeBase * 0.45f, cap = StrokeCap.Round, join = StrokeJoin.Miter),
    )
}

private fun DrawScope.drawLayeredStormRain(
    w: Float,
    h: Float,
    timeSec: Float,
    intensity: Float,
    flashBoost: Float,
) {
    // Far slow layer (26 thin streaks)
    val farCount = (26 * intensity).toInt().coerceIn(8, 38)
    val farAlpha = (0.16f + flashBoost * 0.14f).coerceAtMost(0.38f)
    for (i in 0 until farCount) {
        val sx = ((i * 97.3f + timeSec * -52f) % (w + 160f) + (w + 160f)) % (w + 160f) - 80f
        val sy = ((i * 141.7f + timeSec * 520f) % (h + 120f)) - 60f
        val len = 24f + (i % 4) * 7f
        drawLine(
            color = ChromeMid.copy(alpha = farAlpha),
            start = Offset(sx, sy),
            end = Offset(sx - len * 0.28f, sy + len),
            strokeWidth = 1.4f,
            cap = StrokeCap.Round,
        )
    }

    // Near fast layer (20 sharper diagonal streaks)
    val nearCount = (20 * intensity).toInt().coerceIn(6, 30)
    val nearAlpha = (0.28f + flashBoost * 0.22f).coerceAtMost(0.56f)
    for (i in 0 until nearCount) {
        val sx = ((i * 133.1f + timeSec * -98f) % (w + 220f) + (w + 220f)) % (w + 220f) - 110f
        val sy = ((i * 197.3f + timeSec * 980f) % (h + 180f)) - 90f
        val len = 42f + (i % 3) * 14f
        drawLine(
            color = ChromeLight.copy(alpha = nearAlpha),
            start = Offset(sx, sy),
            end = Offset(sx - len * 0.30f, sy + len),
            strokeWidth = 2.1f,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawBottomStageFlames(
    w: Float,
    h: Float,
    timeSec: Float,
    intensity: Float,
    bassPulse: Float,
) {
    // Soft fire glow behind flames
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                FireOrange.copy(alpha = 0.28f * intensity),
                BloodRed.copy(alpha = 0.38f * intensity),
            ),
            startY = h * 0.85f,
            endY = h,
        ),
        topLeft = Offset(0f, h * 0.85f),
        size = Size(w, h * 0.15f),
    )

    val flameCount = 15
    val segW = w / flameCount
    val baseH = h * (0.048f + bassPulse * 0.018f) * intensity

    // Outer orange tongues
    val outerPath = Path().apply {
        moveTo(0f, h + 4f)
        for (i in 0 until flameCount) {
            val x0 = i * segW
            val flicker = 0.72f + 0.52f * abs(sin(timeSec * 8.5f + i * 1.7f))
            val tipX = x0 + segW * (0.35f + 0.3f * sin(timeSec * 6f + i))
            val tipY = h - baseH * flicker
            quadraticTo(x0 + segW * 0.15f, h - baseH * flicker * 0.45f, tipX, tipY)
            quadraticTo(x0 + segW * 0.8f, h - baseH * flicker * 0.35f, x0 + segW, h - baseH * 0.15f)
        }
        lineTo(w, h + 4f)
        close()
    }
    drawPath(
        path = outerPath,
        brush = Brush.verticalGradient(
            colors = listOf(FireOrange.copy(alpha = 0.92f), BloodRed.copy(alpha = 0.95f)),
            startY = h - baseH * 1.3f,
            endY = h,
        ),
    )

    // Inner bright yellow tips
    val innerPath = Path().apply {
        moveTo(0f, h + 4f)
        for (i in 0 until flameCount) {
            val x0 = i * segW
            val flicker = 0.48f + 0.40f * abs(sin(timeSec * 10.2f + i * 2.1f + 0.7f))
            val tipX = x0 + segW * 0.5f
            val tipY = h - baseH * flicker * 0.65f
            quadraticTo(x0 + segW * 0.25f, h - baseH * flicker * 0.2f, tipX, tipY)
            quadraticTo(x0 + segW * 0.75f, h - baseH * flicker * 0.2f, x0 + segW, h)
        }
        lineTo(w, h + 4f)
        close()
    }
    drawPath(
        path = innerPath,
        color = FireYellow.copy(alpha = 0.78f * intensity),
    )
}
