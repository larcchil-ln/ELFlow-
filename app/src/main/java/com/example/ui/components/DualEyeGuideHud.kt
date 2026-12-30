package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.model.ChartNote
import com.example.model.NoteType
import com.example.ui.theme.BloodRed
import com.example.ui.theme.ChromeDark
import com.example.ui.theme.ChromeLight
import com.example.ui.theme.ChromeMid
import com.example.ui.theme.Coral
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.LampYellow
import com.example.ui.theme.LampYellowLight
import com.example.ui.theme.Tosca
import com.example.ui.theme.ToscaLight
import com.example.ui.theme.WarmWhite
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Compact dual-eye animated blink guide HUD (44dp tall, strictly <= 48dp).
 * Positioned in the top bar between Score and Pause so it NEVER overlaps lanes or the mascot.
 * Previews the upcoming note ~1.0s before arrival with zero instructional text:
 * - Left wink (Gold) for LEFT note
 * - Right wink (Tosca) for RIGHT note
 * - Both eyes closing (Blood Red/Coral) for BOTH note
 * - Filling ring around closing eye(s) for HOLD note
 * - Raised eyebrows & wide glowing eyes for FIREFLY note
 * - Flat dim warning line for DARK (don't blink) note
 */
@Composable
fun DualEyeGuideHud(
    nextNote: ChartNote?,
    countdownFrac: Float,
    matchedFlash: Float,
    modifier: Modifier = Modifier,
) {
    val accent = when (nextNote?.type) {
        NoteType.LEFT -> LampYellow
        NoteType.RIGHT -> Tosca
        NoteType.BOTH -> Coral
        NoteType.HOLD -> when (nextNote.lane) {
            0 -> LampYellow
            2 -> Tosca
            else -> Coral
        }
        NoteType.FIREFLY -> LampYellowLight
        NoteType.DARK -> BloodRed
        null -> ChromeMid
    }
    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = modifier
            .width(126.dp)
            .height(44.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF1A1E29), DeepAbyss),
                ),
            )
            .border(
                width = if (matchedFlash > 0.1f) 2.dp else 1.5.dp,
                brush = Brush.verticalGradient(
                    colors = if (matchedFlash > 0.1f) {
                        listOf(Color.White, accent)
                    } else {
                        listOf(ChromeLight.copy(alpha = 0.72f), ChromeDark)
                    },
                ),
                shape = shape,
            )
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .semantics {
                contentDescription = when (nextNote?.type) {
                    NoteType.LEFT -> "Panduan kedip kiri"
                    NoteType.RIGHT -> "Panduan kedip kanan"
                    NoteType.BOTH -> "Panduan kedip dua mata"
                    NoteType.HOLD -> "Panduan tahan kedip"
                    NoteType.FIREFLY -> "Panduan angkat alis"
                    NoteType.DARK -> "Panduan jangan berkedip"
                    null -> "Panduan kedip siap"
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.width(106.dp).height(34.dp)) {
            val w = size.width
            val h = size.height
            val cy = h * 0.56f
            val lx = w * 0.28f
            val rx = w * 0.72f
            val eyeW = w * 0.34f
            val eyeH = h * 0.50f

            // Subtle matched flash burst
            if (matchedFlash > 0.05f) {
                drawCircle(
                    color = accent.copy(alpha = 0.36f * matchedFlash),
                    radius = h * 0.9f,
                    center = Offset(w * 0.5f, h * 0.5f),
                )
                for (i in 0..5) {
                    val ang = (i * 60.0 + matchedFlash * 35.0) * PI / 180.0
                    val dist = h * (0.45f + (1f - matchedFlash) * 0.55f)
                    drawCircle(
                        color = Color.White.copy(alpha = matchedFlash),
                        radius = 2.4f,
                        center = Offset(
                            w * 0.5f + cos(ang).toFloat() * dist,
                            h * 0.5f + sin(ang).toFloat() * dist * 0.65f,
                        ),
                    )
                }
            }

            // Compute animated eye closure from countdownFrac (0 = arriving soon/closed, 1 = just appeared/open)
            val pulseClose = (1f - countdownFrac.coerceIn(0f, 1f))
            val winkAmt = ((pulseClose - 0.12f) / 0.78f).coerceIn(0f, 1f)

            var leftBlink = 0f
            var rightBlink = 0f
            var leftGlow = false
            var rightGlow = false
            var raisedBrows = false
            var holdRing = false
            var darkWarn = false

            when (nextNote?.type) {
                NoteType.LEFT -> {
                    leftBlink = winkAmt
                    leftGlow = true
                }
                NoteType.RIGHT -> {
                    rightBlink = winkAmt
                    rightGlow = true
                }
                NoteType.BOTH -> {
                    leftBlink = winkAmt
                    rightBlink = winkAmt
                    leftGlow = true
                    rightGlow = true
                }
                NoteType.HOLD -> {
                    holdRing = true
                    when (nextNote.lane) {
                        0 -> {
                            leftBlink = (0.35f + winkAmt * 0.65f).coerceIn(0f, 1f)
                            leftGlow = true
                        }
                        2 -> {
                            rightBlink = (0.35f + winkAmt * 0.65f).coerceIn(0f, 1f)
                            rightGlow = true
                        }
                        else -> {
                            leftBlink = (0.35f + winkAmt * 0.65f).coerceIn(0f, 1f)
                            rightBlink = (0.35f + winkAmt * 0.65f).coerceIn(0f, 1f)
                            leftGlow = true
                            rightGlow = true
                        }
                    }
                }
                NoteType.FIREFLY -> {
                    raisedBrows = true
                    leftGlow = true
                    rightGlow = true
                }
                NoteType.DARK -> {
                    darkWarn = true
                }
                null -> {}
            }

            // Draw subtle hold filling ring behind active eye(s)
            if (holdRing) {
                val sweep = 360f * pulseClose
                if (leftGlow) {
                    drawArc(
                        color = LampYellow,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(lx - eyeW * 0.56f, cy - eyeH * 0.85f),
                        size = Size(eyeW * 1.12f, eyeH * 1.7f),
                        style = Stroke(width = 2.6f, cap = StrokeCap.Round),
                    )
                }
                if (rightGlow) {
                    drawArc(
                        color = Tosca,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(rx - eyeW * 0.56f, cy - eyeH * 0.85f),
                        size = Size(eyeW * 1.12f, eyeH * 1.7f),
                        style = Stroke(width = 2.6f, cap = StrokeCap.Round),
                    )
                }
            }

            // Left guide eye (Gold)
            drawMiniGuideEye(
                cx = lx,
                cy = cy,
                ew = eyeW,
                eh = if (raisedBrows) eyeH * 1.25f else eyeH,
                blink = leftBlink,
                irisColor = if (darkWarn) BloodRed else LampYellow,
                highlight = leftGlow,
                browOffset = if (raisedBrows) -h * 0.36f * (0.6f + 0.4f * pulseClose) else null,
                darkLine = darkWarn,
            )

            // Right guide eye (Tosca)
            drawMiniGuideEye(
                cx = rx,
                cy = cy,
                ew = eyeW,
                eh = if (raisedBrows) eyeH * 1.25f else eyeH,
                blink = rightBlink,
                irisColor = if (darkWarn) BloodRed else Tosca,
                highlight = rightGlow,
                browOffset = if (raisedBrows) -h * 0.36f * (0.6f + 0.4f * pulseClose) else null,
                darkLine = darkWarn,
            )

            // Small timing bar along bottom showing approach
            if (nextNote != null) {
                val prog = (1f - countdownFrac).coerceIn(0f, 1f)
                drawLine(
                    color = ChromeDark.copy(alpha = 0.6f),
                    start = Offset(w * 0.12f, h - 1.5f),
                    end = Offset(w * 0.88f, h - 1.5f),
                    strokeWidth = 2.2f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = accent,
                    start = Offset(w * 0.12f, h - 1.5f),
                    end = Offset(w * (0.12f + 0.76f * prog), h - 1.5f),
                    strokeWidth = 2.6f,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

private fun DrawScope.drawMiniGuideEye(
    cx: Float,
    cy: Float,
    ew: Float,
    eh: Float,
    blink: Float,
    irisColor: Color,
    highlight: Boolean,
    browOffset: Float?,
    darkLine: Boolean,
) {
    val hw = ew * 0.5f
    val openness = (1f - blink * 0.92f).coerceIn(0.08f, 1.2f)
    val hh = eh * 0.5f * openness

    if (browOffset != null) {
        val browPath = Path().apply {
            moveTo(cx - hw * 0.85f, cy + browOffset + 3f)
            quadraticTo(cx, cy + browOffset - 4.5f, cx + hw * 0.85f, cy + browOffset + 3f)
        }
        drawPath(
            path = browPath,
            color = LampYellowLight,
            style = Stroke(width = 2.6f, cap = StrokeCap.Round),
        )
    }

    if (openness < 0.25f) {
        val winkPath = Path().apply {
            moveTo(cx - hw, cy)
            quadraticTo(cx, cy + eh * 0.38f, cx + hw, cy)
        }
        drawPath(
            path = winkPath,
            color = if (highlight) irisColor else ChromeMid,
            style = Stroke(width = 3.2f, cap = StrokeCap.Round),
        )
        return
    }

    val eyePath = Path().apply {
        moveTo(cx - hw, cy)
        quadraticTo(cx, cy - hh * 1.45f, cx + hw, cy)
        quadraticTo(cx, cy + hh * 1.45f, cx - hw, cy)
        close()
    }
    drawPath(
        path = eyePath,
        color = if (highlight) WarmWhite else WarmWhite.copy(alpha = 0.45f),
    )
    drawCircle(
        color = irisColor.copy(alpha = if (highlight) 1f else 0.55f),
        radius = (eh * 0.32f).coerceAtMost(ew * 0.24f),
        center = Offset(cx, cy),
    )
    drawCircle(
        color = DeepAbyss,
        radius = (eh * 0.16f).coerceAtMost(ew * 0.12f),
        center = Offset(cx, cy),
    )
    drawPath(
        path = eyePath,
        color = if (highlight) irisColor else ChromeMid.copy(alpha = 0.65f),
        style = Stroke(width = if (highlight) 2.5f else 1.6f),
    )

    if (darkLine) {
        // Diagonal slash across eye = don't blink!
        drawLine(
            color = BloodRed,
            start = Offset(cx - hw * 0.85f, cy - hh * 1.1f),
            end = Offset(cx + hw * 0.85f, cy + hh * 1.1f),
            strokeWidth = 2.6f,
            cap = StrokeCap.Round,
        )
    }
}
