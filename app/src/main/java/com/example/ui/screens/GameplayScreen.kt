package com.example.ui.screens

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.starMark
import com.example.model.ChartNote
import com.example.model.EyeFrame
import com.example.model.GameplayHudState
import com.example.model.HitState
import com.example.model.NoteType
import com.example.ui.components.CameraTrackingView
import com.example.ui.components.DualEyeGuideHud
import com.example.ui.components.ELFlowIconType
import com.example.ui.components.GlossyButton
import com.example.ui.components.GlossyVariant
import com.example.ui.components.drawHoldBurst
import com.example.ui.components.drawHoldFire
import com.example.ui.components.drawTailFire
import com.example.ui.theme.BloodRed
import com.example.ui.theme.ChromeDark
import com.example.ui.theme.ChromeLight
import com.example.ui.theme.ChromeMid
import com.example.ui.theme.Coral
import com.example.ui.theme.CoralDeep
import com.example.ui.theme.CoralLight
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.ElevatedNavy
import com.example.ui.theme.FireOrange
import com.example.ui.theme.FireYellow
import com.example.ui.theme.InkNight
import com.example.ui.theme.LampAmberDeep
import com.example.ui.theme.LampShadowBrown
import com.example.ui.theme.LampYellow
import com.example.ui.theme.LampYellowLight
import com.example.ui.theme.LightningBlue
import com.example.ui.theme.MetalManiaFontFamily
import com.example.ui.theme.NightIndigo
import com.example.ui.theme.SoftBlueGrey
import com.example.ui.theme.Tosca
import com.example.ui.theme.ToscaDeep
import com.example.ui.theme.ToscaLight
import com.example.ui.theme.UnboundedFontFamily
import com.example.ui.theme.WarmWhite
import com.example.vision.EyeTrackingEngine
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private const val MAX_PARTICLES = 36
private const val LOOKAHEAD_MS = 1650f

private data class SparkParticle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val color: Color,
    val life: Float,
    val maxLife: Float,
    val radius: Float,
)

/**
 * Guitar Hero–style Metal Storm gameplay screen:
 * - Full-bleed steel fretboard with chrome outer rails and scrolling beat frets
 * - 3D cylindrical puck notes + thick glowing HOLD tails
 * - 3 large chrome-rimmed 3D discs at the bottom (multi-touch 1/3 width zones)
 * - Swipe-up anywhere on the fretboard catches Firefly notes
 * - Thunder Mode (x2) star icon button on left when overdrive meter is full
 * - Dual-eye mascot (Gold left, Tosca right) + compact DualEyeGuideHud in top bar
 * - Zero blink instruction text banners during gameplay
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun GameplayScreen(
    hud: GameplayHudState,
    eyeEngine: EyeTrackingEngine,
    eyeFrame: EyeFrame,
    blinkActive: Boolean,
    onLanePress: (Int, Boolean) -> Unit,
    onLaneRelease: (Int) -> Unit,
    onSwipeUpFirefly: () -> Unit,
    onTriggerOverdrive: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onExitHome: () -> Unit,
    volume: Float = 1f,
    onVolume: (Float) -> Unit = {},
    onChooseSong: () -> Unit = {},
    songTitle: String = "",
    offsetMs: Int = 0,
    onOffset: (Int) -> Unit = {},
    fireEnabled: Boolean = true,
    onFire: (Boolean) -> Unit = {},
    vibrateEnabled: Boolean = true,
    onVibrate: (Boolean) -> Unit = {},
    onReduceFlashes: (Boolean) -> Unit = {},
    failMode: Boolean = false,
    onFailMode: (Boolean) -> Unit = {},
    sfxVolume: Float = 1f,
    onSfxVolume: (Float) -> Unit = {},
    speed: Float = 1f,
    onSpeed: (Float) -> Unit = {},
    songClock: (() -> Long)? = null,
) {
    var showPauseSettings by remember(hud.paused) { androidx.compose.runtime.mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    fun buzz(type: HapticFeedbackType) {
        if (vibrateEnabled) haptic.performHapticFeedback(type)
    }
    // Getar kuat saat not panjang ditahan sampai habis
    val fullHolds = hud.notes.count { it.type == NoteType.HOLD && it.hitState == HitState.PERFECT }
    LaunchedEffect(fullHolds) {
        if (fullHolds > 0) buzz(HapticFeedbackType.LongPress)
    }
    val fever = when {
        hud.combo >= 100 -> 3
        hud.combo >= 50 -> 2
        hud.combo >= 25 -> 1
        else -> 0
    }
    val feverColor = when (fever) {
        3 -> Color(0xFF2E7BFF)
        2 -> Color(0xFFE0218A)
        else -> FireOrange
    }
    LaunchedEffect(fever) {
        if (fever > 0) buzz(HapticFeedbackType.LongPress)
    }
    var timeSec by remember { mutableFloatStateOf(0f) }
    val particles = remember { mutableStateListOf<SparkParticle>() }
    var lastJudgementId by remember { mutableStateOf(-1L) }

    // Drive continuous 60fps animation clock & particle physics
    LaunchedEffect(hud.paused) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    if (!hud.paused) {
                        timeSec += dt
                        for (i in particles.lastIndex downTo 0) {
                            val p = particles[i]
                            val nextLife = p.life - dt
                            if (nextLife <= 0f) {
                                particles.removeAt(i)
                            } else {
                                particles[i] = p.copy(
                                    x = p.x + p.vx * dt,
                                    y = p.y + p.vy * dt,
                                    vy = p.vy + 2.4f * dt,
                                    life = nextLife,
                                )
                            }
                        }
                    }
                }
                lastNs = ns
            }
        }
    }

    // Spawn spark burst & subtle haptic on hit
    LaunchedEffect(hud.latestJudgement?.id) {
        if (hud.hitEffects.isNotEmpty() && hud.hitEffects.last().id < lastJudgementId) lastJudgementId = 0L
        val fresh = hud.hitEffects.filter { it.id > lastJudgementId }
        if (fresh.isEmpty()) return@LaunchedEffect
        lastJudgementId = fresh.last().id
        val hits = fresh.filter { it.colorType != 3 }
        // Getar HP: halus saat kena, kuat hanya saat meleset
        buzz(if (hits.isEmpty()) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
        for (j in hits) {
            val cx = when (j.lane) {
                0 -> 0.17f
                2 -> 0.83f
                else -> 0.50f
            }
            val color = when (j.lane) {
                0 -> LaneGreen
                2 -> LaneBlue
                else -> LaneRed
            }
            spawnSparks(particles, cx, 0.86f, color, count = 9)
        }
    }

    // Continuous sparks while holding a note
    LaunchedEffect(hud.holdActiveLeft, hud.holdActiveCenter, hud.holdActiveRight, timeSec) {
        if (hud.paused) return@LaunchedEffect
        val tickBucket = (timeSec * 12f).toInt()
        if (tickBucket % 2 == 0) {
            if (hud.holdActiveLeft) spawnSparks(particles, 0.212f, 0.86f, LaneGreen, count = 2)
            if (hud.holdActiveCenter) spawnSparks(particles, 0.50f, 0.86f, LaneRed, count = 2)
            if (hud.holdActiveRight) spawnSparks(particles, 0.788f, 0.86f, LaneBlue, count = 2)
        }
    }

    // 4 senar tanpa getaran layar, supaya not stabil dibaca
    val shakeIntensity = if (hud.reduceFlashes || hud.lanes == 4) 0f else (hud.screenShake + hud.bassPulse * 0.25f)
    val shakeX = if (shakeIntensity > 0.12f) (sin(timeSec * 58f) * shakeIntensity * 14f).roundToInt() else 0
    val shakeY = if (shakeIntensity > 0.12f) (cos(timeSec * 51f) * shakeIntensity * 8f).roundToInt() else 0

    // Determine mascot blink: mirror player eyes when camera active; react to disc presses in touch mode
    val mascotBlinkLeft = if (blinkActive && eyeFrame.faceDetected) {
        eyeFrame.blinkLeft
    } else {
        (hud.discDepressLeft * 0.85f + hud.discDepressCenter * 0.7f).coerceIn(0f, 1f)
    }
    val mascotBlinkRight = if (blinkActive && eyeFrame.faceDetected) {
        eyeFrame.blinkRight
    } else {
        (hud.discDepressRight * 0.85f + hud.discDepressCenter * 0.7f).coerceIn(0f, 1f)
    }
    val isRecentMiss = hud.latestJudgement?.let {
        it.colorType == 3 && (System.currentTimeMillis() - it.createdAtMs) < 550L
    } ?: false

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(InkNight),
    ) {
        // 1. Panggung konser (lebar penuh, menempel di atas)
        Box(Modifier.fillMaxSize().offset { IntOffset(shakeX, shakeY) }) {
            com.example.ui.components.LiveBandStage(
                songTimeMs = hud.songTimeMs,
                bpm = hud.bpm,
                beatOffsetMs = hud.beatOffsetMs,
                reduceFlashes = hud.reduceFlashes,
            )
        }
        if (fever > 0) {
            val glow = if (hud.reduceFlashes) 0.14f else 0.14f + fever * 0.05f
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(feverColor.copy(alpha = glow), Color.Transparent, feverColor.copy(alpha = glow)))))
            if (hud.lanes != 4) Text(
                text = "FEVER $fever",
                fontFamily = MetalManiaFontFamily,
                fontSize = (22 + fever * 4).sp,
                color = feverColor,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 12.dp),
            )
        }

        val widthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
        // Mode 4 senar: cukup garis progres tipis, supaya tidak menabrak skor
        if (hud.lanes == 4) androidx.compose.material3.LinearProgressIndicator(
            progress = { (hud.songTimeMs.toFloat() / hud.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f) },
            modifier = Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.statusBars).fillMaxWidth().height(3.dp),
            color = LaneBlue,
            trackColor = Color.White.copy(alpha = 0.18f),
        )
        if (hud.lanes != 4) Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 44.dp)
                .width(if (widthDp < 400) 160.dp else 220.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xCC070920))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(songTitle, color = WarmWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text("${clock(hud.songTimeMs)} / ${clock(hud.durationMs)}   skor x${com.example.model.comboMultiplier(hud.combo)}", color = SoftBlueGrey, fontSize = 11.sp)
            androidx.compose.material3.LinearProgressIndicator(
                progress = { (hud.songTimeMs.toFloat() / hud.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = LaneBlue,
                trackColor = Color.White.copy(alpha = 0.18f),
            )
        }

        // 3. Full-bleed Steel Fretboard + 3D Puck Notes + Long Hold Tails + 3D Chrome-Rimmed Discs
        // Multi-touch pointer tracking directly across the 3 lanes (each lane = 1/3 screen width)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .testTag("fretboard_touch_surface")
                .pointerInput(hud.paused) {
                    if (hud.paused) return@pointerInput
                    awaitPointerEventScope {
                        val pointerLanes = mutableMapOf<PointerId, Int>()
                        val pointerStartY = mutableMapOf<PointerId, Float>()
                        val pointerSwiped = mutableSetOf<PointerId>()

                        while (true) {
                            val event = awaitPointerEvent()
                            val width = size.width.toFloat().coerceAtLeast(1f)
                            val height = size.height.toFloat().coerceAtLeast(1f)
                            val swipeThreshold = height * 0.085f

                            for (change in event.changes) {
                                val pid = change.id
                                val lane = ((change.position.x / width) * hud.lanes).toInt().coerceIn(0, hud.lanes - 1)

                                when {
                                    change.pressed && !change.previousPressed -> {
                                        pointerStartY[pid] = change.position.y
                                        // Lower ~65% acts as immediate lane disc hit/hold zone
                                        // 4 senar: hanya daerah tombol di bawah yang merespons
                                        if (change.position.y >= height * (if (hud.lanes == 4) 0.7f else 0.34f)) {
                                            pointerLanes[pid] = lane
                                            onLanePress(lane, false)
                                            buzz(HapticFeedbackType.TextHandleMove)
                                        }
                                        change.consume()
                                    }

                                    change.pressed && change.previousPressed -> {
                                        val startY = pointerStartY[pid] ?: change.position.y
                                        val held = pointerLanes[pid]
                                        if (hud.lanes == 4 && held != null && held != lane) {
                                            onLaneRelease(held)
                                            pointerLanes[pid] = lane
                                            onLanePress(lane, true)
                                        }
                                        if (hud.lanes != 4 && pid !in pointerSwiped && startY - change.position.y > swipeThreshold) {
                                            pointerSwiped.add(pid)
                                            onSwipeUpFirefly()
                                            buzz(HapticFeedbackType.LongPress)
                                        }
                                        change.consume()
                                    }

                                    !change.pressed && change.previousPressed -> {
                                        val heldLane = pointerLanes.remove(pid)
                                        if (heldLane != null) {
                                            onLaneRelease(heldLane)
                                        }
                                        pointerStartY.remove(pid)
                                        pointerSwiped.remove(pid)
                                        change.consume()
                                    }
                                }
                            }
                        }
                    }
                },
        ) {
            if (hud.lanes == 4) com.example.ui.components.Fretboard4(hud, Modifier.fillMaxSize(), songClock, speed)
            else FretboardCanvas(
                hud = hud,
                particles = particles,
                timeSec = timeSec,
                fireEnabled = fireEnabled,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // 4. Thunder Mode (x2) Star Icon Button on left side when meter is full
        AnimatedVisibility(
            visible = hud.overdriveMeter >= 1f && !hud.overdriveActive && !hud.paused,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 12.dp, top = 40.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .shadow(10.dp, CircleShape, ambientColor = LampYellow, spotColor = FireOrange)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(FireYellow, FireOrange, BloodRed),
                        ),
                    )
                    .border(2.5.dp, ChromeLight, CircleShape)
                    .clickable {
                        buzz(HapticFeedbackType.LongPress)
                        onTriggerOverdrive()
                    }
                    .testTag("thunder_mode_button"),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "Aktifkan Thunder Mode x2",
                        tint = DeepAbyss,
                        modifier = Modifier.size(26.dp),
                    )
                    Text(
                        text = "x2",
                        fontFamily = UnboundedFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp,
                        color = DeepAbyss,
                        lineHeight = 11.sp,
                    )
                }
            }
        }

        // Milestone combo: kecil di atas, tidak menutupi jalur not
        val milestone = when {
            hud.combo >= 100 -> hud.combo / 100 * 100
            hud.combo >= 50 -> 50
            hud.combo >= 25 -> 25
            else -> 0
        }
        var shownMilestone by remember { androidx.compose.runtime.mutableStateOf(0) }
        LaunchedEffect(milestone) {
            shownMilestone = milestone
            kotlinx.coroutines.delay(1200L)
            shownMilestone = 0
        }
        if (shownMilestone > 0 && !hud.paused && hud.lanes != 4) {
            androidx.compose.material3.Text(
                text = "COMBO $shownMilestone!",
                color = LampYellow,
                style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 128.dp),
            )
        }

        // 5. Big Floating Judgement Text (PAS! / BAGUS! / TERLEWAT)
        val judgement = hud.latestJudgement
        if (judgement != null && hud.lanes != 4) {
            val ageMs = (System.currentTimeMillis() - judgement.createdAtMs).coerceAtLeast(0L)
            if (ageMs < 680L) {
                val frac = ageMs / 680f
                val jColor = when (judgement.colorType) {
                    0 -> LampYellow
                    1 -> Coral
                    2 -> Tosca
                    else -> BloodRed
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(y = (-12 - frac * 38).dp)
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = judgement.label,
                        fontFamily = MetalManiaFontFamily,
                        fontSize = (42 + (1f - frac) * 10f).sp,
                        color = jColor.copy(alpha = (1f - frac * 0.9f).coerceIn(0f, 1f)),
                        textAlign = TextAlign.Center,
                        letterSpacing = 2.sp,
                    )
                    if (judgement.timing.isNotEmpty()) {
                        Text(judgement.timing, color = WarmWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    }
                }
            }
        }

        // 6. Top HUD Bar: Score (left) | DualEyeGuideHud (center if blink active) | 56dp Pause button (right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Left: Score & Combo / Thunder Mode status
            Column(modifier = Modifier.width(180.dp)) {
                Text(
                    text = formatScoreId(hud.score),
                    maxLines = 1,
                    fontFamily = UnboundedFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 26.sp,
                    color = WarmWhite,
                    lineHeight = 28.sp,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "${hud.accuracy}%",
                        fontFamily = UnboundedFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = LampYellow,
                    )
                    if (hud.combo > 1 && hud.lanes != 4) {
                        Text(
                            text = "${hud.combo}x",
                            fontFamily = UnboundedFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            color = if (hud.combo >= 20) FireOrange else Tosca,
                        )
                    }
                    if (hud.overdriveActive) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "Thunder Mode aktif",
                            tint = FireYellow,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                // Rock Meter: merah = bahaya
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .width(96.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(DeepAbyss.copy(alpha = 0.78f))
                        .border(0.8.dp, ChromeDark, RoundedCornerShape(3.dp)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(hud.rockMeter.coerceIn(0f, 1f))
                            .height(5.dp)
                            .background(
                                when {
                                    hud.rockMeter < 0.25f -> BloodRed
                                    hud.rockMeter < 0.55f -> LampYellow
                                    else -> Tosca
                                },
                            ),
                    )
                }
                // Compact overdrive charge bar
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .width(96.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(DeepAbyss.copy(alpha = 0.78f))
                        .border(0.8.dp, ChromeDark, RoundedCornerShape(3.dp)),
                ) {
                    val barFrac = if (hud.overdriveActive) {
                        (hud.overdriveRemainingSec / 8f).coerceIn(0f, 1f)
                    } else {
                        hud.overdriveMeter.coerceIn(0f, 1f)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(barFrac)
                            .height(5.dp)
                            .background(
                                Brush.horizontalGradient(
                                    if (hud.overdriveActive) listOf(FireYellow, FireOrange, BloodRed)
                                    else listOf(Tosca, LampYellow),
                                ),
                            ),
                    )
                }
            }

            // Center: Animated Dual-Eye Blink Guide HUD (<= 44dp tall, hidden in pure Sentuh mode)
            if (blinkActive) {
                DualEyeGuideHud(
                    nextNote = hud.nextGuideNote,
                    countdownFrac = hud.guideCountdownFrac,
                    matchedFlash = hud.guideMatchedFlash,
                )
            } else {
                Spacer(modifier = Modifier.width(8.dp))
            }

            // Right: 56dp Chrome/Blood-Red Pause button + small corner camera preview below it
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF471118), Color(0xFF21080B)),
                            ),
                        )
                        .border(
                            width = 1.6.dp,
                            brush = Brush.verticalGradient(listOf(ChromeLight, ChromeDark)),
                            shape = RoundedCornerShape(16.dp),
                        )
                        .clickable { onPause() }
                        .testTag("pause_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Pause,
                        contentDescription = "Jeda permainan",
                        tint = WarmWhite,
                        modifier = Modifier.size(30.dp),
                    )
                }

                if (blinkActive) {
                    CameraTrackingView(
                        eyeEngine = eyeEngine,
                        eyeFrame = eyeFrame,
                        cornerRadiusDp = 12,
                        showPreview = false,
                    )
                }
            }
        }

        // 7. Pause & Face-Lost Overlay
        if (hud.paused) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DeepAbyss.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 28.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.verticalGradient(listOf(ElevatedNavy, NightIndigo)),
                        )
                        .border(
                            width = 1.8.dp,
                            brush = Brush.verticalGradient(listOf(ChromeLight, ChromeDark)),
                            shape = RoundedCornerShape(24.dp),
                        )
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (hud.faceLostPaused || hud.resumeCountdown > 0) {
                        Text(
                            text = if (hud.resumeCountdown > 0) "${hud.resumeCountdown}" else "WAJAH HILANG",
                            fontFamily = MetalManiaFontFamily,
                            fontSize = if (hud.resumeCountdown > 0) 64.sp else 32.sp,
                            color = LampYellow,
                        )
                        Text(
                            text = if (hud.resumeCountdown > 0) {
                                "Bersiap. Tekan lagi not yang sedang ditahan."
                            } else {
                                "Arahkan wajah ke kamera untuk melanjutkan."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoftBlueGrey,
                            textAlign = TextAlign.Center,
                        )
                    } else {
                        Text(
                            text = "JEDA",
                            fontFamily = MetalManiaFontFamily,
                            fontSize = 38.sp,
                            color = WarmWhite,
                            letterSpacing = 2.sp,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(top = 4.dp),
                        ) {
                            Text(
                                text = "Skor ${formatScoreId(hud.score)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = LampYellow,
                            )
                            Text(
                                text = "• ${hud.accuracy}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = Tosca,
                            )
                        }
                    }

                    if (hud.resumeCountdown > 0) {
                        // tombol disembunyikan selama hitung mundur
                    } else if (showPauseSettings) {
                        com.example.ui.components.PauseSettings(
                            volume, onVolume, offsetMs, onOffset, fireEnabled, onFire,
                            vibrateEnabled, onVibrate, hud.reduceFlashes, onReduceFlashes,
                            failMode, onFailMode,
                            sfxVolume, onSfxVolume, speed, onSpeed,
                        )
                        GlossyButton(
                            text = "PILIH LAGU",
                            onClick = onChooseSong,
                            variant = GlossyVariant.GOLD,
                            icon = ELFlowIconType.SONG,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        androidx.compose.material3.TextButton(onClick = { showPauseSettings = false }) {
                            Text("Kembali", color = WarmWhite)
                        }
                    } else {
                    GlossyButton(
                        text = "LANJUTKAN",
                        onClick = onResume,
                        variant = GlossyVariant.GOLD,
                        icon = ELFlowIconType.PLAY,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "resume_button",
                    )
                    GlossyButton(
                        text = "RESTART",
                        onClick = onRestart,
                        variant = GlossyVariant.TOSCA,
                        icon = ELFlowIconType.RESTART,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "restart_button",
                    )
                    GlossyButton(
                        text = "PENGATURAN",
                        onClick = { showPauseSettings = true },
                        variant = GlossyVariant.TOSCA,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    GlossyButton(
                        text = "KELUAR",
                        onClick = onExitHome,
                        variant = GlossyVariant.CORAL,
                        icon = ELFlowIconType.HOME,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "exit_home_button",
                    )
                    }
                }
            }
        }
    }
}

@Composable
private fun FretboardCanvas(
    hud: GameplayHudState,
    particles: List<SparkParticle>,
    timeSec: Float,
    fireEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val deck = ImageBitmap.imageResource(com.example.R.drawable.button_deck)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Fretboard perspective geometry matching contoh-metal.png
        val topY = (w * 1.333f * 0.565f).coerceAtMost(h * 0.44f) // tepi depan penonton pada foto
        val deckH = w * 364f / 1086f
        val deckTop = h - deckH
        val hitY = deckTop + deckH * 0.47f // tepat di tengah tombol
        val bottomY = h
        val topHalfW = w * 0.17f
        val botHalfW = w * 0.432f // ujung lajur pas dengan tombol
        val cx = w * 0.5f

        fun lerpX(laneFrac: Float, p: Float): Float {
            // laneFrac: 0 = left outer rail, 1 = right outer rail
            val half = topHalfW + (botHalfW - topHalfW) * p
            return cx - half + laneFrac * (half * 2f)
        }

        fun yForP(p: Float): Float = topY + (hitY - topY) * p

        // Perspective curve so notes accelerate cleanly as they approach player
        fun persp(linearFrac: Float): Float = linearFrac.coerceIn(0f, 1.35f).pow(1.62f)

        // 1. Brushed dark steel fretboard deck
        val deckPath = Path().apply {
            moveTo(cx - topHalfW, topY)
            lineTo(cx + topHalfW, topY)
            lineTo(cx + botHalfW + w * 0.02f, bottomY)
            lineTo(cx - botHalfW - w * 0.02f, bottomY)
            close()
        }
        drawPath(
            path = deckPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF151A3A).copy(alpha = 0.90f),
                    Color(0xFF0A0D24).copy(alpha = 0.95f),
                    Color(0xFF04050F),
                ),
                startY = topY,
                endY = bottomY,
            ),
        )

        // Subtle lane glow strip when hitting or holding
        val laneGlows = floatArrayOf(
            (hud.hitFlashLeft + if (hud.holdActiveLeft) 0.45f else 0f).coerceAtMost(1f),
            (hud.hitFlashCenter + if (hud.holdActiveCenter) 0.45f else 0f).coerceAtMost(1f),
            (hud.hitFlashRight + if (hud.holdActiveRight) 0.45f else 0f).coerceAtMost(1f),
        )
        val laneColors = arrayOf(LaneGreen, LaneRed, LaneBlue)
        // Lampu sorot bergerak mengikuti bass
        for (i in 0..3) {
            val from = Offset(w * (0.1f + i * 0.27f), 0f)
            val to = Offset(from.x + sin(timeSec * (0.7f + i * 0.15f) + i) * w * 0.3f, topY)
            val beam = if (i % 2 == 0) LaneBlue else Color(0xFFE0218A)
            if (!hud.reduceFlashes) drawLine(beam.copy(alpha = 0.07f + hud.bassPulse * 0.12f), from, to, w * 0.06f, StrokeCap.Round)
        }
        for (lane in 0..2) {
            val g = laneGlows[lane]
            if (g > 0.03f) {
                val f0 = lane / 3f
                val f1 = (lane + 1) / 3f
                val glowPath = Path().apply {
                    moveTo(lerpX(f0, 0f), topY)
                    lineTo(lerpX(f1, 0f), topY)
                    lineTo(lerpX(f1, 1.05f), hitY + (hitY - topY) * 0.05f)
                    lineTo(lerpX(f0, 1.05f), hitY + (hitY - topY) * 0.05f)
                    close()
                }
                drawPath(
                    path = glowPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, laneColors[lane].copy(alpha = 0.22f * g)),
                        startY = topY,
                        endY = hitY,
                    ),
                )
            }
        }

        // 2. Scrolling horizontal steel fret bars synced to song BPM
        val beatMs = (60_000f / hud.bpm.coerceIn(50, 220)).coerceAtLeast(250f)
        val relBeatMs = (hud.songTimeMs - hud.beatOffsetMs).toFloat()
        val firstBeatIdx = kotlin.math.floor(relBeatMs / beatMs).toInt()
        for (b in firstBeatIdx..(firstBeatIdx + 10)) {
            val bt = b * beatMs
            val linear = 1f - ((bt - relBeatMs) / LOOKAHEAD_MS)
            if (linear !in 0f..1.08f) continue
            val p = persp(linear)
            val fy = yForP(p)
            drawLine(
                color = ChromeMid.copy(alpha = (0.18f + 0.34f * p).coerceAtMost(0.55f)),
                start = Offset(lerpX(0f, p), fy),
                end = Offset(lerpX(1f, p), fy),
                strokeWidth = 1.6f + p * 2.2f,
            )
        }

        // 3. Three colored center lane guide strings
        val stringCenters = floatArrayOf(1f / 6f, 0.5f, 5f / 6f)
        for (lane in 0..2) {
            drawLine(
                color = laneColors[lane].copy(alpha = 0.42f + laneGlows[lane] * 0.38f),
                start = Offset(lerpX(stringCenters[lane], 0f), topY),
                end = Offset(lerpX(stringCenters[lane], 1f), hitY),
                strokeWidth = 3.2f,
            )
        }

        // 4. Pembatas lajur tipis + rel neon biru seperti lintasan panggung
        for (edge in 1..2) {
            drawLine(
                color = Color(0xFF6F86FF).copy(alpha = 0.22f),
                start = Offset(lerpX(edge / 3f, 0f), topY),
                end = Offset(lerpX(edge / 3f, 1f), hitY),
                strokeWidth = 2f,
            )
        }
        val railGlow = 0.8f + hud.bassPulse * 0.6f
        for (side in intArrayOf(-1, 1)) {
            val start = Offset(cx + side * topHalfW, topY)
            val end = Offset(cx + side * (botHalfW + w * 0.02f), bottomY)
            drawLine(Color(0xFF2B5BFF).copy(alpha = (0.18f * railGlow).coerceAtMost(1f)), start, end, 26.dp.toPx() * 0.8f, StrokeCap.Round)
            drawLine(Color(0xFF3D8BFF).copy(alpha = (0.55f * railGlow).coerceAtMost(1f)), start, end, 8.dp.toPx(), StrokeCap.Round)
            drawLine(Color(0xFFCFE6FF), start, end, 2.5.dp.toPx(), StrokeCap.Round)
        }
        // Asap di kedua sisi bawah
        for (fx in floatArrayOf(0f, w)) {
            val center = Offset(fx, h * 0.95f + sin(timeSec * 0.8f + fx) * h * 0.008f)
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xFFAFC0FF).copy(alpha = 0.28f), Color.Transparent), center = center, radius = w * 0.34f),
                radius = w * 0.34f,
                center = center,
            )
        }

        // 5. Tombol 3D: gambar deck, turun saat ditekan
        drawImage(deck, dstOffset = IntOffset(0, deckTop.roundToInt()), dstSize = IntSize(w.roundToInt(), deckH.roundToInt()))
        val discDepresses = floatArrayOf(hud.discDepressLeft, hud.discDepressCenter, hud.discDepressRight)
        val discFlashes = floatArrayOf(hud.hitFlashLeft, hud.hitFlashCenter, hud.hitFlashRight)
        val holds = booleanArrayOf(hud.holdActiveLeft, hud.holdActiveCenter, hud.holdActiveRight)
        val discBaseRx = w * 0.115f
        val discBaseRy = discBaseRx * 0.57f
        val btnX = intArrayOf(231, 544, 855)
        val btnY = intArrayOf(167, 178, 168)
        val k = w / 1086f
        val sk = deck.width / 1086f
        for (lane in 0..2) {
            val press = maxOf(discDepresses[lane], if (holds[lane]) 1f else 0f).coerceIn(0f, 1f)
            val center = Offset(btnX[lane] * k, deckTop + btnY[lane] * k)
            val rx = 129f * k
            val ry = 74f * k
            val sink = press * 9.dp.toPx()
            if (press > 0.05f) {
                drawOval(Color(0xFF02030A), Offset(center.x - rx, center.y - ry), Size(rx * 2f, ry * 2f))
                val oval = Path().apply { addOval(Rect(center.x - rx, center.y - ry + sink, center.x + rx, center.y + ry + sink)) }
                clipPath(oval) {
                    drawImage(
                        deck,
                        srcOffset = IntOffset(((btnX[lane] - 129) * sk).roundToInt(), ((btnY[lane] - 74) * sk).roundToInt()),
                        srcSize = IntSize((258 * sk).roundToInt(), (148 * sk).roundToInt()),
                        dstOffset = IntOffset((center.x - rx).roundToInt(), (center.y - ry + sink).roundToInt()),
                        dstSize = IntSize((rx * 2f).roundToInt(), (ry * 2f).roundToInt()),
                    )
                }
            }
            val glow = maxOf(press, discFlashes[lane]).coerceIn(0f, 1f)
            if (glow > 0.05f) {
                drawOval(
                    brush = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.7f * glow), laneColors[lane].copy(alpha = 0.5f * glow), Color.Transparent), center = Offset(center.x, center.y + sink), radius = rx * 1.3f),
                    topLeft = Offset(center.x - rx * 1.3f, center.y - ry * 1.3f + sink),
                    size = Size(rx * 2.6f, ry * 2.6f),
                    blendMode = BlendMode.Plus,
                )
            }
        }

        // 6. Long HOLD Note Tails drawn beneath the puck heads
        val songMs = hud.songTimeMs.toFloat()
        for (n in hud.notes) {
            if (n.type != NoteType.HOLD) continue
            if (n.hitState == HitState.PERFECT || n.hitState == HitState.GOOD || n.hitState == HitState.MISS) continue
            val isBroken = n.hitState == HitState.BROKEN_HOLD
            val startLin = 1f - ((n.timeMs - songMs) / LOOKAHEAD_MS)
            val endLin = 1f - ((n.endTimeMs - songMs) / LOOKAHEAD_MS)
            if (startLin < 0f || endLin > 1.08f) continue

            val clampedStart = if (n.hitState == HitState.HOLDING) 1.0f else startLin.coerceIn(0f, 1.02f)
            val clampedEnd = endLin.coerceIn(0f, 1.02f)
            if (clampedStart <= clampedEnd) continue

            val pStart = persp(clampedStart)
            val pEnd = persp(clampedEnd)
            val lf = stringCenters[n.lane.coerceIn(0, 2)]
            val xStart = lerpX(lf, pStart)
            val yStart = yForP(pStart)
            val xEnd = lerpX(lf, pEnd)
            val yEnd = yForP(pEnd)

            val tailBaseColor = when (n.lane) {
                0 -> LaneGreen
                2 -> LaneBlue
                else -> LaneRed
            }
            val tailColor = if (isBroken) tailBaseColor.copy(alpha = 0.25f) else tailBaseColor
            val halfWStart = (w * 0.044f) * (0.45f + 0.55f * pStart)
            val halfWEnd = (w * 0.044f) * (0.45f + 0.55f * pEnd)

            val tailPath = Path().apply {
                moveTo(xEnd - halfWEnd, yEnd)
                lineTo(xEnd + halfWEnd, yEnd)
                lineTo(xStart + halfWStart, yStart)
                lineTo(xStart - halfWStart, yStart)
                close()
            }
            // Outer glow
            if (!isBroken) {
                val glowBoost = if (n.hitState == HitState.HOLDING) 0.55f else 0.26f
                drawPath(
                    path = tailPath,
                    color = tailColor.copy(alpha = glowBoost),
                    style = Stroke(width = 16f, cap = StrokeCap.Round),
                )
            }
            // Solid thick tail
            drawPath(
                path = tailPath,
                color = tailColor.copy(alpha = if (isBroken) 0.28f else 0.92f),
            )
            // Bright center core
            if (!isBroken) {
                drawLine(
                    color = Color.White.copy(alpha = if (n.hitState == HitState.HOLDING) 0.8f else 0.45f),
                    start = Offset(xEnd, yEnd),
                    end = Offset(xStart, yStart),
                    strokeWidth = (halfWStart * 0.36f).coerceAtLeast(3f),
                    cap = StrokeCap.Round,
                )
                if (fireEnabled && n.hitState == HitState.HOLDING) {
                    drawTailFire(Offset(xStart, yStart), Offset(xEnd, yEnd), halfWStart, timeSec)
                }
                // Rounded top cap
                drawCircle(
                    color = tailColor,
                    radius = halfWEnd,
                    center = Offset(xEnd, yEnd),
                )
            }
        }

        // Penghubung chord: not yang harus ditekan bersamaan
        hud.notes.filter { it.hitState == HitState.PENDING && it.type != NoteType.DARK }
            .groupBy { it.timeMs }
            .forEach { (time, group) ->
                val lin = 1f - ((time - songMs) / LOOKAHEAD_MS)
                if (group.size > 1 && lin in 0f..1.1f) {
                    val p = persp(lin)
                    val from = Offset(lerpX(stringCenters[group.minOf { it.lane }.coerceIn(0, 2)], p), yForP(p))
                    val to = Offset(lerpX(stringCenters[group.maxOf { it.lane }.coerceIn(0, 2)], p), yForP(p))
                    drawLine(Color(0xFF7FB2FF).copy(alpha = 0.45f), from, to, (6f + 14f * p) * 1.8f, StrokeCap.Round)
                    drawLine(Color.White, from, to, 3f + 5f * p, StrokeCap.Round)
                }
            }

        // 7. Thick 3D Cylindrical Puck Notes sorted back-to-front
        for (n in hud.notes) {
            if (n.hitState != HitState.PENDING) continue
            val lin = 1f - ((n.timeMs - songMs) / LOOKAHEAD_MS)
            if (lin !in -0.02f..1.14f) continue
            val p = persp(lin)
            val ny = yForP(p)
            val laneIdx = n.lane.coerceIn(0, 2)
            val nx = lerpX(stringCenters[laneIdx], p)
            val scale = (0.38f + 0.62f * p).coerceIn(0.32f, 1.15f)
            val nRx = discBaseRx * 0.86f * scale
            val nRy = nRx * 0.50f
            val nDepth = nRy * 0.36f

            when (n.type) {
                NoteType.FIREFLY -> {
                    // Glowing golden upward-pointing firefly orb (swipe up / raise eyebrows)
                    val pulse = 1f + sin(timeSec * 12f) * 0.12f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(LampYellowLight, LampYellow.copy(alpha = 0.65f), Color.Transparent),
                            center = Offset(nx, ny),
                            radius = nRx * 1.4f * pulse,
                        ),
                        radius = nRx * 1.4f * pulse,
                        center = Offset(nx, ny),
                    )
                    draw3DPuckDisc(
                        cx = nx,
                        cy = ny,
                        rx = nRx * 0.92f,
                        ry = nRy * 0.95f,
                        depth = nDepth,
                        topColor = LampYellowLight,
                        sideColor = FireOrange,
                        rimColor = Color.White,
                        centerColor = FireOrange,
                        glowAlpha = 0.8f,
                        isTarget = false,
                    )
                    // Small upward chevron inside
                    val chev = Path().apply {
                        moveTo(nx - nRx * 0.3f, ny + nRy * 0.12f)
                        lineTo(nx, ny - nRy * 0.32f)
                        lineTo(nx + nRx * 0.3f, ny + nRy * 0.12f)
                    }
                    drawPath(
                        path = chev,
                        color = DeepAbyss,
                        style = Stroke(width = 4.2f * scale, cap = StrokeCap.Round),
                    )
                }

                NoteType.DARK -> {
                    // Dark forbidden note = DO NOT BLINK
                    draw3DPuckDisc(
                        cx = nx,
                        cy = ny,
                        rx = nRx,
                        ry = nRy,
                        depth = nDepth,
                        topColor = Color(0xFF282032),
                        sideColor = Color(0xFF100B16),
                        rimColor = BloodRed,
                        centerColor = BloodRed,
                        glowAlpha = 0.35f,
                        isTarget = false,
                    )
                    drawLine(
                        color = BloodRed,
                        start = Offset(nx - nRx * 0.36f, ny - nRy * 0.3f),
                        end = Offset(nx + nRx * 0.36f, ny + nRy * 0.3f),
                        strokeWidth = 4.2f * scale,
                        cap = StrokeCap.Round,
                    )
                }

                else -> {
                    val topC = when (laneIdx) {
                        0 -> LaneGreen
                        2 -> LaneBlue
                        else -> LaneRed
                    }
                    val sideC = when (laneIdx) {
                        0 -> LaneGreenDeep
                        2 -> LaneBlueDeep
                        else -> LaneRedDeep
                    }
                    val rimC = when (laneIdx) {
                        0 -> LaneGreenLight
                        2 -> LaneBlueLight
                        else -> LaneRedLight
                    }
                    draw3DPuckDisc(
                        cx = nx,
                        cy = ny,
                        rx = nRx,
                        ry = nRy,
                        depth = nDepth,
                        topColor = topC,
                        sideColor = sideC,
                        rimColor = rimC,
                        centerColor = topC,
                        glowAlpha = if (n.type == NoteType.BOTH) 0.45f else 0.18f,
                        isTarget = false,
                    )
                }
            }
            if (n.starPhrase > 0) starMark(Offset(nx, ny), nRx * 0.55f)
        }

        if (fireEnabled) {
            fun discCenter(lane: Int) = Offset(lerpX(stringCenters[lane], 1f), hitY)
            val holding = booleanArrayOf(hud.holdActiveLeft, hud.holdActiveCenter, hud.holdActiveRight)
            // Fever: semua tombol menyala, makin besar tiap tingkat
            if (hud.combo >= 25) {
                val flameScale = if (hud.combo >= 100) 0.75f else if (hud.combo >= 50) 0.6f else 0.45f
                for (lane in 0..2) {
                    if (!holding[lane]) drawHoldFire(discCenter(lane), discBaseRx * flameScale, timeSec + lane, 0f, laneColors[lane])
                }
            }
            for (n in hud.notes) {
                if (n.type != NoteType.HOLD) continue
                val lane = n.lane.coerceIn(0, 2)
                val length = (n.endTimeMs - n.timeMs).coerceAtLeast(1L)
                if (n.hitState == HitState.HOLDING) {
                    val progress = (songMs - n.timeMs) / length
                    drawHoldFire(discCenter(lane), discBaseRx * 0.85f, timeSec, progress, laneColors[lane])
                    // Cincin pengisi: penuh = ledakan
                    drawArc(
                        color = Color.White,
                        startAngle = -90f,
                        sweepAngle = 360f * progress.coerceIn(0f, 1f),
                        useCenter = false,
                        topLeft = Offset(discCenter(lane).x - discBaseRx * 1.12f, hitY - discBaseRy * 1.25f),
                        size = Size(discBaseRx * 2.24f, discBaseRy * 2.5f),
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                    )
                } else if (n.hitState == HitState.PERFECT && length > 220L) {
                    val age = (songMs - (n.endTimeMs - 85L)) / 700f
                    if (age in 0f..1f) drawHoldBurst(discCenter(lane), discBaseRx, age, laneColors[lane], hud.reduceFlashes)
                }
            }
        }

        // Semburan tiap ketukan yang kena, seperti Guitar Hero
        hud.hitEffects.forEach { j ->
            val age = (System.currentTimeMillis() - j.createdAtMs) / 380f
            if (j.colorType != 3 && age in 0f..1f) {
                val lane = j.lane.coerceIn(0, 2)
                drawHoldBurst(Offset(lerpX(stringCenters[lane], 1f), hitY), discBaseRx * 0.75f, age, laneColors[lane], hud.reduceFlashes || !fireEnabled)
            }
        }

        // 8. Hit Sparks (capped at MAX_PARTICLES for locked 60fps)
        for (p in particles) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            drawCircle(
                color = p.color.copy(alpha = alpha),
                radius = p.radius * (0.4f + alpha * 0.8f),
                center = Offset(p.x * w, p.y * h),
            )
            drawCircle(
                color = Color.White.copy(alpha = alpha * 0.85f),
                radius = p.radius * 0.45f,
                center = Offset(p.x * w, p.y * h),
            )
        }
    }
}

private fun DrawScope.draw3DPuckDisc(
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
    depth: Float,
    topColor: Color,
    sideColor: Color,
    rimColor: Color,
    centerColor: Color,
    glowAlpha: Float,
    isTarget: Boolean,
) {
    val face = Size(rx * 2f, ry * 2f)
    if (glowAlpha > 0.05f) {
        drawOval(topColor.copy(alpha = 0.35f * glowAlpha), Offset(cx - rx * 1.3f, cy - ry * 1.3f), Size(rx * 2.6f, ry * 2.6f))
    }
    // bayangan, badan logam, bibir krom
    drawOval(Color.Black.copy(alpha = 0.55f), Offset(cx - rx, cy - ry + depth * 2f), face)
    drawOval(sideColor, Offset(cx - rx, cy - ry + depth), face)
    drawOval(Brush.verticalGradient(listOf(Color.White, Color(0xFF7D86A8), Color(0xFF2A2F4A)), cy - ry, cy + ry), Offset(cx - rx, cy - ry), face)
    // kubah berwarna + cincin neon
    drawOval(
        Brush.radialGradient(listOf(topColor, sideColor), center = Offset(cx, cy - ry * 0.2f), radius = rx),
        Offset(cx - rx * 0.86f, cy - ry * 0.82f), Size(rx * 1.72f, ry * 1.64f),
    )
    drawOval(Color.White, Offset(cx - rx * 0.56f, cy - ry * 0.52f), Size(rx * 1.12f, ry * 1.04f), style = Stroke(width = rx * 0.11f))
    drawOval(Color.White.copy(alpha = 0.35f), Offset(cx - rx * 0.5f, cy - ry * 0.72f), Size(rx, ry * 0.4f))
}

private fun clock(ms: Long): String {
    val sec = ms.coerceAtLeast(0L) / 1000L
    return "${sec / 60}:${(sec % 60).toString().padStart(2, '0')}"
}

private val LaneGreen = Color(0xFF2BE53B)
private val LaneGreenDeep = Color(0xFF0B6B1A)
private val LaneGreenLight = Color(0xFFB8FFC0)
private val LaneRed = Color(0xFFFF2B3D)
private val LaneRedDeep = Color(0xFF7A0714)
private val LaneRedLight = Color(0xFFFFB3BA)
private val LaneBlue = Color(0xFF1F8BFF)
private val LaneBlueDeep = Color(0xFF0A2E8A)
private val LaneBlueLight = Color(0xFFB5DBFF)

private fun formatScoreId(score: Int): String {
    val s = score.coerceAtLeast(0).toString()
    val sb = StringBuilder()
    var count = 0
    for (i in s.lastIndex downTo 0) {
        if (count > 0 && count % 3 == 0) sb.append('.')
        sb.append(s[i])
        count++
    }
    return sb.reverse().toString()
}

private fun spawnSparks(
    pool: MutableList<SparkParticle>,
    nx: Float,
    ny: Float,
    color: Color,
    count: Int,
) {
    repeat(count) {
        if (pool.size >= MAX_PARTICLES) {
            pool.removeAt(0)
        }
        val angle = Random.nextFloat() * PI.toFloat() * 1.1f + PI.toFloat() * 0.95f
        val speed = 0.22f + Random.nextFloat() * 0.45f
        val maxLife = 0.26f + Random.nextFloat() * 0.22f
        pool.add(
            SparkParticle(
                x = nx + (Random.nextFloat() - 0.5f) * 0.08f,
                y = ny + (Random.nextFloat() - 0.5f) * 0.02f,
                vx = cos(angle) * speed * 0.7f,
                vy = sin(angle) * speed * 0.9f,
                color = if (Random.nextBoolean()) color else ChromeLight,
                life = maxLife,
                maxLife = maxLife,
                radius = 4f + Random.nextFloat() * 5.5f,
            ),
        )
    }
}
