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
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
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
import com.example.ui.components.HomeStageCanvas
import com.example.ui.components.homeBeatKick
import com.example.ui.components.MetalStormStageCanvas
import com.example.ui.theme.BloodRed
import com.example.ui.theme.ChromeDark
import com.example.ui.theme.ChromeLight
import com.example.ui.theme.ChromeMid
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.ElevatedNavy
import com.example.ui.theme.PanelOutline
import com.example.ui.theme.ToscaDeep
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
 * - Poster panggung animatif (lihat HomeStageCanvas)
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
    progress: com.example.model.PlayerProgress = com.example.model.PlayerProgress(),
) {
    var dialog by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    if (dialog == 1) com.example.ui.components.LeaderboardDialog(progress) { dialog = 0 }
    if (dialog == 2) com.example.ui.components.ProfileDialog(progress) { dialog = 0 }
    // State waktu hanya dibaca saat menggambar, jadi layar tidak di-recompose tiap frame.
    val timeState = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = System.nanoTime()
        while (true) {
            withFrameNanos {
                timeState.floatValue = (System.nanoTime() - start) / 1_000_000_000f
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        HomeStageCanvas(
            timeSec = { timeState.floatValue },
            reduceFlashes = reduceFlashes,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Tombol atas diletakkan di sudut supaya logo poster tidak tertutup
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                GlossyIconButton(
                    icon = if (soundEnabled) ELFlowIconType.SOUND_ON else ELFlowIconType.SOUND_OFF,
                    contentDescription = if (soundEnabled) "Matikan suara" else "Nyalakan suara",
                    onClick = onToggleSound,
                    modifier = Modifier.size(40.dp),
                    tint = if (soundEnabled) LampYellow else SoftBlueGrey,
                    testTag = "toggle_sound_button",
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = onOpenSettings,
                        modifier = Modifier.size(40.dp).testTag("title_settings_button"),
                        shape = RoundedCornerShape(12.dp),
                        color = NightIndigo.copy(alpha = 0.92f),
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, ChromeMid),
                        shadowElevation = 6.dp,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Pengaturan",
                                tint = ChromeLight,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    GlossyIconButton(
                        icon = ELFlowIconType.PLAY,
                        contentDescription = "Putar ulang pembukaan",
                        onClick = onReplayOpening,
                        modifier = Modifier.size(40.dp),
                        tint = Tosca,
                        testTag = "replay_opening_button",
                    )
                }
            }

        }

        // Menu di bagian bawah-tengah: di atas barisan penonton dan equalizer
        val density = LocalDensity.current
        val statusDp = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val menuTop = maxOf(
                statusDp + 100.dp,
                minOf(maxHeight * 0.69f - 112.dp, maxHeight - 320.dp),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = menuTop, start = 30.dp, end = 30.dp)
                    .widthIn(max = 400.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(DeepAbyss.copy(alpha = 0.82f))
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    text = when {
                        controlMode == ControlMode.SENTUH && !blinkInTouchMode -> "Mode Sentuh · Tanpa Kamera"
                        controlMode == ControlMode.SENTUH && blinkInTouchMode -> "Mode Sentuh + Kedip Aktif"
                        isCalibrated -> "Mode Kedip · Kalibrasi Siap"
                        else -> "Mode Kedip · Kamera Depan Offline"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (controlMode == ControlMode.SENTUH) LampYellow else Tosca,
                )

                // Mode Kontrol Selector (Kedip vs Sentuh)
                ControlModeSelector(
                    selectedMode = controlMode,
                    onSelectMode = onSelectControlMode,
                    modifier = Modifier.fillMaxWidth(),
                )

                // Tombol utama berdenyut mengikuti beat
                com.example.ui.components.NeonMenuButton("▶  PLAY", "Mulai Petualangan", onStartPlay,
                    Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val pulse = 1f + 0.025f * homeBeatKick(timeState.floatValue)
                            scaleX = pulse
                            scaleY = pulse
                        }
                        .testTag("title_start_button"),
                    primary = true)

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HomeTile(Icons.Rounded.LibraryMusic, "Pilih Lagu", onPickSong,
                        Modifier.weight(1f).testTag("title_songs_button"))
                    HomeTile(Icons.Rounded.EmojiEvents, "Skor", { dialog = 1 }, Modifier.weight(1f))
                    HomeTile(Icons.Rounded.Person, "Profil", { dialog = 2 }, Modifier.weight(1f))
                    HomeTile(Icons.Rounded.Tune, "Kalibrasi", onOpenCalibration,
                        Modifier.weight(1f).testTag("title_calibrate_button"))
                }
            }
        }
    }
}

/** Tombol kotak kecil bergaya game musik. */
@Composable
private fun HomeTile(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(topStart = 16.dp, topEnd = 6.dp, bottomEnd = 16.dp, bottomStart = 6.dp)
    Column(
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(ElevatedNavy.copy(alpha = 0.84f), ToscaDeep.copy(alpha = 0.84f))))
            .border(1.3.dp, PanelOutline, shape)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = LampYellow, modifier = Modifier.size(22.dp))
        Text(label, color = WarmWhite, maxLines = 1, style = MaterialTheme.typography.labelSmall)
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
