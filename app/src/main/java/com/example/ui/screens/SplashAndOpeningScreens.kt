package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ControlMode
import com.example.ui.components.DualEyeMascot
import com.example.ui.components.ELFlowIconType
import com.example.ui.components.GlossyButton
import com.example.ui.components.GlossyIconButton
import com.example.ui.components.GlossyVariant
import com.example.ui.components.MetalStormStageCanvas
import com.example.ui.theme.BloodRed
import com.example.ui.theme.ChromeDark
import com.example.ui.theme.ChromeLight
import com.example.ui.theme.ChromeMid
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.FireOrange
import com.example.ui.theme.InkNight
import com.example.ui.theme.LampYellow
import com.example.ui.theme.LampYellowLight
import com.example.ui.theme.LightningBlue
import com.example.ui.theme.LightningViolet
import com.example.ui.theme.MetalManiaFontFamily
import com.example.ui.theme.NightIndigo
import com.example.ui.theme.SoftBlueGrey
import com.example.ui.theme.Tosca
import com.example.ui.theme.UnboundedFontFamily
import com.example.ui.theme.WarmWhite
import kotlin.math.abs
import kotlin.math.sin

/**
 * Shared Metal Storm ELFlow wordmark rendered in Metal Mania with chrome/gold gradient & glow.
 */
@Composable
fun MetalStormLogo(
    modifier: Modifier = Modifier,
    fontSizeSp: Float = 66f,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        // Red shadow extrusion
        Text(
            text = "ELFlow",
            fontFamily = MetalManiaFontFamily,
            fontSize = fontSizeSp.sp,
            color = BloodRed,
            letterSpacing = 3.sp,
            modifier = Modifier.graphicsLayer { translationY = 8f },
        )
        // Bright gold-white chrome face
        Text(
            text = "ELFlow",
            fontFamily = MetalManiaFontFamily,
            fontSize = fontSizeSp.sp,
            letterSpacing = 3.sp,
            style = MaterialTheme.typography.displayLarge.copy(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White, LampYellowLight, LampYellow, FireOrange),
                ),
            ),
        )
    }
}

/**
 * Splash (~2.1s): Metal Storm charcoal void, lightning strikes as DualEyeMascot opens & blinks,
 * then ELFlow logo emerges in Metal Mania.
 */
@Composable
fun SplashScreen(
    reduceFlashes: Boolean = false,
    onFinished: () -> Unit,
) {
    var elapsed by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = System.nanoTime()
        while (elapsed < 2.2f) {
            withFrameNanos {
                elapsed = (System.nanoTime() - start) / 1_000_000_000f
            }
        }
        onFinished()
    }

    val eyeFade = ((elapsed - 0.3f) / 0.4f).coerceIn(0f, 1f)
    val blink = if (elapsed in 1.0f..1.26f) {
        abs(((elapsed - 1.0f) / 0.26f) - 0.5f) * 2f
    } else 1f
    val flash = if (elapsed in 1.15f..1.55f) (1f - (elapsed - 1.15f) / 0.4f) else 0f

    Box(modifier = Modifier.fillMaxSize().background(InkNight)) {
        MetalStormStageCanvas(
            cityLightProgress = 0.25f,
            bassPulse = flash * 0.6f,
            combo = 0,
            overdriveActive = false,
            lightningStrength = flash,
            lightningSeed = 11,
            reduceFlashes = reduceFlashes,
            headParallaxX = 0f,
            headParallaxY = 0f,
            timeSec = elapsed,
            fretboardHorizonYFrac = 0.68f,
            showFlamesAtBottom = false,
            showBandAndCrowd = false,
            rainIntensity = 0.65f,
        )

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            DualEyeMascot(
                blinkLeft = (1f - blink * eyeFade).coerceIn(0f, 1f),
                blinkRight = (1f - blink * eyeFade).coerceIn(0f, 1f),
                smile = 0.65f,
                modifier = Modifier
                    .fillMaxWidth(0.56f)
                    .height(114.dp)
                    .graphicsLayer { alpha = eyeFade },
            )
            Spacer(Modifier.height(10.dp))
            val logoAlpha = ((elapsed - 0.95f) / 0.42f).coerceIn(0f, 1f)
            MetalStormLogo(
                fontSizeSp = 68f,
                modifier = Modifier.graphicsLayer {
                    alpha = logoAlpha
                    scaleX = 0.85f + logoAlpha * 0.15f
                    scaleY = 0.85f + logoAlpha * 0.15f
                },
            )
            Text(
                text = "METAL STORM",
                fontFamily = UnboundedFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp,
                color = LightningBlue.copy(alpha = logoAlpha),
                letterSpacing = 5.sp,
            )
        }
    }
}

/**
 * Opening (~7.5s, skippable): Storm builds, lightning strikes the ELFlow Metal Mania logo,
 * mascot eyes ignite in the rain, then "MULAI".
 */
@Composable
fun OpeningScreen(
    reduceFlashes: Boolean = false,
    onStartAudio: () -> Unit,
    onContinue: () -> Unit,
) {
    var elapsed by remember { mutableFloatStateOf(0f) }
    var audioUnlocked by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val start = System.nanoTime()
        while (elapsed < 7.8f) {
            withFrameNanos {
                elapsed = (System.nanoTime() - start) / 1_000_000_000f
            }
        }
    }

    val flash = when {
        elapsed in 1.6f..1.92f -> 1f - (elapsed - 1.6f) / 0.32f
        elapsed in 3.3f..3.65f -> 1f - (elapsed - 3.3f) / 0.35f
        elapsed in 4.6f..5.05f -> 1f - (elapsed - 4.6f) / 0.45f
        else -> 0f
    }
    val showLogo = elapsed >= 3.35f
    val cityLight = ((elapsed - 2.6f) / 3.0f).coerceIn(0.05f, 0.85f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                if (!audioUnlocked) {
                    audioUnlocked = true
                    onStartAudio()
                }
            },
    ) {
        MetalStormStageCanvas(
            cityLightProgress = cityLight,
            bassPulse = flash * 0.7f,
            combo = if (elapsed > 4.6f) 24 else 0,
            overdriveActive = elapsed > 4.6f,
            lightningStrength = flash,
            lightningSeed = (elapsed * 3f).toInt(),
            reduceFlashes = reduceFlashes,
            headParallaxX = 0f,
            headParallaxY = 0f,
            timeSec = elapsed,
            fretboardHorizonYFrac = 0.68f,
            showFlamesAtBottom = elapsed > 4.4f,
            showBandAndCrowd = true,
            rainIntensity = 1.1f,
        )

        // Bolt striking right into the ELFlow logo around 3.3s
        if (flash > 0.08f && !reduceFlashes) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val bolt = Path().apply {
                    moveTo(w * 0.56f, 0f)
                    lineTo(w * 0.47f, h * 0.14f)
                    lineTo(w * 0.54f, h * 0.24f)
                    lineTo(w * 0.49f, h * 0.40f)
                }
                drawPath(bolt, LightningViolet.copy(alpha = 0.45f * flash), style = Stroke(24f, cap = StrokeCap.Round, join = StrokeJoin.Miter))
                drawPath(bolt, LightningBlue.copy(alpha = 0.9f * flash), style = Stroke(9f, cap = StrokeCap.Round, join = StrokeJoin.Miter))
                drawPath(bolt, Color.White.copy(alpha = 0.9f * flash), style = Stroke(3.5f, cap = StrokeCap.Round))
            }
        }

        // Skip button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.TopEnd,
        ) {
            GlossyIconButton(
                icon = ELFlowIconType.CLOSE,
                contentDescription = "Lewati pembukaan",
                onClick = {
                    if (!audioUnlocked) onStartAudio()
                    onContinue()
                },
                testTag = "skip_opening_button",
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(Modifier.height(36.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val eyeAlpha = ((elapsed - 1.2f) / 0.6f).coerceIn(0f, 1f)
                if (eyeAlpha > 0.01f) {
                    val blinkAmt = if (elapsed in 2.6f..2.9f) 1f else 0f
                    DualEyeMascot(
                        blinkLeft = blinkAmt,
                        blinkRight = blinkAmt,
                        overdriveActive = elapsed > 4.6f,
                        modifier = Modifier
                            .fillMaxWidth(0.58f)
                            .height(114.dp)
                            .graphicsLayer { alpha = eyeAlpha },
                    )
                }

                Spacer(Modifier.height(14.dp))
                val caption = when {
                    elapsed < 2.0f -> "Badai mulai mengguncang panggung malam…"
                    elapsed < 3.35f -> "Satu kedipan menyalakan petir dan api."
                    else -> ""
                }
                if (caption.isNotEmpty()) {
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.titleMedium,
                        color = LampYellowLight,
                        textAlign = TextAlign.Center,
                    )
                }

                AnimatedVisibility(
                    visible = showLogo,
                    enter = fadeIn(tween(380)) + scaleIn(tween(380), initialScale = 0.8f),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        MetalStormLogo(fontSizeSp = 72f)
                        Text(
                            text = "METAL STORM",
                            fontFamily = UnboundedFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            color = LightningBlue,
                            letterSpacing = 5.sp,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Sentuh piringan baja atau kedipkan mata sesuai ritme.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = WarmWhite,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            Box(
                modifier = Modifier.fillMaxWidth().widthIn(max = 380.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (showLogo) {
                    GlossyButton(
                        text = "MULAI",
                        icon = ELFlowIconType.PLAY,
                        variant = GlossyVariant.CORAL,
                        onClick = {
                            if (!audioUnlocked) onStartAudio()
                            onContinue()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "opening_start_button",
                    )
                } else {
                    Text(
                        text = if (audioUnlocked) "Ketuk × untuk melewati" else "Ketuk layar untuk suara guntur pembukaan",
                        style = MaterialTheme.typography.labelMedium,
                        color = SoftBlueGrey,
                    )
                }
            }
        }
    }
}

/**
 * Main Title screen (Metal Storm):
 * - Storm stage background with rain, spotlights, occasional lightning
 * - DualEyeMascot + MetalStormLogo
 * - Explicit "Kedip" / "Sentuh" control mode toggle BEFORE starting
 * - Settings gear button (blink-in-touch, reduce flashes, Uji ritme, offset slider)
 */
@Composable
fun TitleScreen(
    soundEnabled: Boolean,
    controlMode: ControlMode,
    blinkInTouchMode: Boolean,
    reduceFlashes: Boolean,
    isCalibrated: Boolean,
    onSelectControlMode: (ControlMode) -> Unit,
    onStartPlay: () -> Unit,
    onPickSong: () -> Unit,
    onOpenCalibration: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleSound: () -> Unit,
    onReplayOpening: () -> Unit,
) {
    var timeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = System.nanoTime()
        while (true) {
            withFrameNanos {
                timeSec = (System.nanoTime() - start) / 1_000_000_000f
            }
        }
    }

    val blinkCycle = timeSec % 2.9f
    val blinkVal = if (blinkCycle in 2.55f..2.80f) {
        1f - abs(((blinkCycle - 2.55f) / 0.25f) - 0.5f) * 2f
    } else 0f
    val stormPulse = ((sin(timeSec * 2.2f) + 1f) * 0.5f) * 0.4f
    val menuFlash = if ((timeSec % 6.2f) in 0f..0.28f) (1f - (timeSec % 6.2f) / 0.28f) * 0.72f else 0f

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(com.example.R.drawable.title_hero),
            contentDescription = null,
            contentScale = androidx.compose.ui.layout.ContentScale.FillWidth,
            alignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxWidth(),
        )
        // Gelapkan bagian bawah supaya logo dan tombol tetap terbaca, plus kilatan halus
        Box(
            Modifier.fillMaxSize().background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.46f to Color.Transparent,
                    0.64f to Color.Black.copy(alpha = 0.75f),
                    1f to Color.Black,
                ),
            ),
        )
        if (!reduceFlashes) {
            Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = menuFlash * 0.10f + stormPulse * 0.04f)))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlossyIconButton(
                        icon = if (soundEnabled) ELFlowIconType.SOUND_ON else ELFlowIconType.SOUND_OFF,
                        contentDescription = if (soundEnabled) "Matikan suara" else "Nyalakan suara",
                        onClick = onToggleSound,
                        tint = if (soundEnabled) LampYellow else SoftBlueGrey,
                        testTag = "toggle_sound_button",
                    )
                    GlossyIconButton(
                        icon = ELFlowIconType.PLAY,
                        contentDescription = "Putar ulang pembukaan",
                        onClick = onReplayOpening,
                        tint = Tosca,
                        testTag = "replay_opening_button",
                    )
                }
                Surface(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(48.dp).testTag("title_settings_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = NightIndigo.copy(alpha = 0.92f),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, ChromeMid),
                    shadowElevation = 6.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Pengaturan",
                            tint = ChromeLight,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            MetalStormLogo(fontSizeSp = 56f)
            Text(
                text = "METAL STORM",
                fontFamily = UnboundedFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp,
                color = LightningBlue,
                letterSpacing = 5.sp,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = when {
                    controlMode == ControlMode.SENTUH && !blinkInTouchMode -> "Mode Sentuh · Tanpa Kamera"
                    controlMode == ControlMode.SENTUH && blinkInTouchMode -> "Mode Sentuh + Kedip Aktif"
                    isCalibrated -> "Mode Kedip · Kalibrasi Siap"
                    else -> "Mode Kedip · Kamera Depan Offline"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (controlMode == ControlMode.SENTUH) LampYellow else Tosca,
            )

            Spacer(Modifier.height(14.dp))

            // Mode Kontrol Selector (Kedip vs Sentuh)
            ControlModeSelector(
                selectedMode = controlMode,
                onSelectMode = onSelectControlMode,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 400.dp)
                    .padding(bottom = 12.dp),
            )

            // Primary actions
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 400.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlossyButton(
                    text = "MULAI MAIN",
                    icon = ELFlowIconType.PLAY,
                    variant = GlossyVariant.CORAL,
                    onClick = onStartPlay,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "title_start_button",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlossyButton(
                        text = "Pilih Lagu",
                        icon = ELFlowIconType.SONG,
                        variant = GlossyVariant.GOLD,
                        onClick = onPickSong,
                        modifier = Modifier.weight(1f),
                        testTag = "title_songs_button",
                    )
                    GlossyButton(
                        text = "Kalibrasi",
                        icon = ELFlowIconType.CALIBRATE,
                        variant = GlossyVariant.TOSCA,
                        onClick = onOpenCalibration,
                        modifier = Modifier.weight(1f),
                        testTag = "title_calibrate_button",
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

/**
 * Reusable pill toggle letting players choose "Kedip" or "Sentuh" before starting.
 */
@Composable
fun ControlModeSelector(
    selectedMode: ControlMode,
    onSelectMode: (ControlMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(DeepAbyss.copy(alpha = 0.9f))
            .border(1.4.dp, ChromeDark, shape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ControlMode.entries.forEach { mode ->
            val active = mode == selectedMode
            val accent = if (mode == ControlMode.KEDIP) Tosca else LampYellow
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) accent else Color.Transparent)
                    .clickable { onSelectMode(mode) }
                    .testTag("control_mode_${mode.name.lowercase()}"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (mode == ControlMode.KEDIP) Icons.Rounded.Visibility else Icons.Rounded.TouchApp,
                    contentDescription = mode.label,
                    tint = if (active) DeepAbyss else SoftBlueGrey,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    text = mode.label,
                    fontFamily = UnboundedFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = if (active) DeepAbyss else WarmWhite,
                )
            }
        }
    }
}
