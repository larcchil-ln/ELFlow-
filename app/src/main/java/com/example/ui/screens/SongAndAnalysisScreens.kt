package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ControlMode
import com.example.model.Difficulty
import com.example.model.SongRecord
import com.example.ui.components.ELFlowIcon
import com.example.ui.components.ELFlowIconType
import com.example.ui.components.GlossyButton
import com.example.ui.components.GlossyIconButton
import com.example.ui.components.GlossyVariant
import com.example.ui.components.MetalStormStageCanvas
import com.example.ui.components.PosterPanel
import com.example.ui.theme.BloodRed
import com.example.ui.theme.ChromeDark
import com.example.ui.theme.ChromeLight
import com.example.ui.theme.ChromeMid
import com.example.ui.theme.Coral
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.LampYellow
import com.example.ui.theme.LampYellowLight
import com.example.ui.theme.MetalManiaFontFamily
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NightIndigo
import com.example.ui.theme.SoftBlueGrey
import com.example.ui.theme.Tosca
import com.example.ui.theme.UnboundedFontFamily
import com.example.ui.theme.WarmWhite
import kotlin.math.roundToInt

/**
 * Local song selection screen (Metal Storm):
 * - ControlModeSelector ("Kedip" / "Sentuh") before starting
 * - Difficulty selector showing touch/blink minimum gap (600 / 400 / 250-350 ms)
 * - Zero-permission SAF audio file picker (MP3/WAV/M4A/AAC/OGG/FLAC/Opus)
 * - Interactive 20s tutorial
 * - Settings gear (blink-in-touch, reduce flashes, Uji ritme + offset slider)
 */
@Composable
fun SongSelectScreen(
    selectedDifficulty: Difficulty,
    controlMode: ControlMode,
    blinkInTouchMode: Boolean,
    reduceFlashes: Boolean,
    rhythmTestMode: Boolean,
    records: List<SongRecord>,
    errorMessage: String?,
    onSelectControlMode: (ControlMode) -> Unit,
    onSelectDifficulty: (Difficulty) -> Unit,
    onPickAudioFile: () -> Unit,
    onStartTutorial: () -> Unit,
    onClearError: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    history: List<Pair<String, String>> = emptyList(),
    onPlayHistory: (String) -> Unit = {},
) {
    val isBlinkActive = controlMode == ControlMode.KEDIP || blinkInTouchMode

    Box(modifier = Modifier.fillMaxSize()) {
        MetalStormStageCanvas(
            cityLightProgress = 0.48f,
            bassPulse = 0.2f,
            combo = 0,
            overdriveActive = false,
            lightningStrength = 0f,
            lightningSeed = 1,
            reduceFlashes = reduceFlashes,
            headParallaxX = 0f,
            headParallaxY = 0f,
            timeSec = 2.4f,
            fretboardHorizonYFrac = 0.72f,
            showFlamesAtBottom = false,
            showBandAndCrowd = false,
            rainIntensity = 0.5f,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlossyIconButton(
                    icon = ELFlowIconType.BACK,
                    contentDescription = "Kembali",
                    onClick = onBack,
                    testTag = "songs_back_button",
                )
                Text(
                    text = "PILIH LAGU",
                    fontFamily = MetalManiaFontFamily,
                    fontSize = 30.sp,
                    color = WarmWhite,
                    letterSpacing = 1.5.sp,
                )
                Surface(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(48.dp).testTag("songs_settings_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = NightIndigo.copy(alpha = 0.92f),
                    border = BorderStroke(1.5.dp, ChromeMid),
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
            }

            // Control Mode Selector
            ControlModeSelector(
                selectedMode = controlMode,
                onSelectMode = onSelectControlMode,
                modifier = Modifier.fillMaxWidth().widthIn(max = 440.dp),
            )

            if (rhythmTestMode) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(BloodRed.copy(alpha = 0.35f))
                        .border(1.dp, LampYellow, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "Mode Uji Ritme Aktif (Klik di tiap not)",
                        style = MaterialTheme.typography.labelSmall,
                        color = LampYellowLight,
                    )
                }
            }

            // Difficulty selector
            PosterPanel(
                modifier = Modifier.fillMaxWidth().widthIn(max = 440.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Tingkat Kesulitan",
                        style = MaterialTheme.typography.titleMedium,
                        color = WarmWhite,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Difficulty.entries.forEach { diff ->
                            val active = diff == selectedDifficulty
                            val shape = RoundedCornerShape(14.dp)
                            val accent = when (diff) {
                                Difficulty.SANTAI -> Tosca
                                Difficulty.NORMAL -> LampYellow
                                Difficulty.GILA -> Coral
                            }
                            val gapMs = if (isBlinkActive) diff.minGapBlinkMs else diff.minGapTouchMs
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(shape)
                                    .background(if (active) accent else NightIndigo)
                                    .border(1.5.dp, if (active) Color.White.copy(alpha = 0.7f) else ChromeDark, shape)
                                    .clickable { onSelectDifficulty(diff) }
                                    .padding(vertical = 10.dp, horizontal = 6.dp)
                                    .testTag("diff_${diff.name.lowercase()}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = diff.label,
                                    fontFamily = UnboundedFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (active) DeepAbyss else WarmWhite,
                                )
                                Text(
                                    text = "≥$gapMs ms",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) DeepAbyss.copy(alpha = 0.85f) else SoftBlueGrey,
                                )
                            }
                        }
                    }
                }
            }

            if (errorMessage != null) {
                PosterPanel(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 440.dp),
                    borderColor = BloodRed,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Coral,
                            modifier = Modifier.weight(1f),
                        )
                        GlossyIconButton(
                            icon = ELFlowIconType.CLOSE,
                            contentDescription = "Tutup pesan",
                            onClick = onClearError,
                            containerColor = Color.Transparent,
                        )
                    }
                }
            }

            // Pick local file + Tutorial CTA
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlossyButton(
                    text = "Pilih Lagu dari HP",
                    icon = ELFlowIconType.SONG,
                    variant = GlossyVariant.GOLD,
                    onClick = onPickAudioFile,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "pick_local_song_button",
                )
                GlossyButton(
                    text = "Tutorial Interaktif (20 Detik)",
                    icon = ELFlowIconType.PLAY,
                    variant = GlossyVariant.TOSCA,
                    onClick = onStartTutorial,
                    minHeight = 48.dp,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "start_tutorial_button",
                )
                Text(
                    text = "MP3, WAV, M4A, AAC, OGG, FLAC, Opus. File tidak disalin dan hanya diproses di perangkat.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSlate,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (history.isNotEmpty()) {
                Text(
                    text = "Riwayat Lagu (ketuk untuk main lagi)",
                    style = MaterialTheme.typography.titleMedium,
                    color = LampYellowLight,
                    modifier = Modifier.fillMaxWidth().widthIn(max = 440.dp),
                )
                androidx.compose.foundation.lazy.LazyRow(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 440.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(history.size) { i ->
                        androidx.compose.material3.AssistChip(
                            onClick = { onPlayHistory(history[i].second) },
                            label = { Text(history[i].first, color = WarmWhite, maxLines = 1) },
                        )
                    }
                }
            }

            // Records list
            Text(
                text = "Rekor Tersimpan",
                style = MaterialTheme.typography.titleMedium,
                color = LampYellowLight,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .padding(top = 2.dp),
            )

            if (records.isEmpty()) {
                PosterPanel(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 440.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ELFlowIcon(type = ELFlowIconType.TROPHY, size = 28.dp, tint = MutedSlate)
                        Text(
                            text = "Belum ada rekor. Mulai dari Tutorial atau pilih lagu favoritmu.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoftBlueGrey,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 440.dp)
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(records, key = { "${it.songKey}_${it.difficulty}" }) { rec ->
                        PosterPanel(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = ChromeDark,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(NightIndigo)
                                        .border(
                                            2.dp,
                                            when (rec.bestGrade) {
                                                "S" -> LampYellow
                                                "A" -> Tosca
                                                else -> SoftBlueGrey
                                            },
                                            CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = rec.bestGrade,
                                        fontFamily = MetalManiaFontFamily,
                                        fontSize = 24.sp,
                                        color = when (rec.bestGrade) {
                                            "S" -> LampYellow
                                            "A" -> Tosca
                                            else -> WarmWhite
                                        },
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rec.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = WarmWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${rec.difficulty} · Akurasi ${rec.bestAccuracy}% · Combo ${rec.bestCombo}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SoftBlueGrey,
                                    )
                                }
                                Text(
                                    text = "${rec.bestScore}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = LampYellow,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Analyzing screen where the storm stage charges up as the local song is decoded and charted.
 */
@Composable
fun AnalyzingScreen(
    progress: Float,
    statusText: String,
    reduceFlashes: Boolean = false,
) {
    var timeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = System.nanoTime()
        while (true) {
            withFrameNanos { timeSec = (System.nanoTime() - start) / 1_000_000_000f }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        MetalStormStageCanvas(
            cityLightProgress = progress * 0.7f,
            bassPulse = progress * 0.5f,
            combo = 0,
            overdriveActive = progress > 0.85f,
            lightningStrength = if (progress > 0.8f) 0.45f else 0f,
            lightningSeed = (timeSec * 2f).toInt(),
            reduceFlashes = reduceFlashes,
            headParallaxX = 0f,
            headParallaxY = 0f,
            timeSec = timeSec,
            fretboardHorizonYFrac = 0.65f,
            showFlamesAtBottom = false,
            showBandAndCrowd = true,
            rainIntensity = 0.75f,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            PosterPanel(
                modifier = Modifier.fillMaxWidth().widthIn(max = 380.dp),
                borderColor = ChromeLight,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "${(progress * 100).roundToInt()}%",
                        fontFamily = MetalManiaFontFamily,
                        fontSize = 48.sp,
                        color = LampYellow,
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.titleMedium,
                        color = WarmWhite,
                        textAlign = TextAlign.Center,
                    )
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(CircleShape),
                        color = Coral,
                        trackColor = NightIndigo,
                    )
                    Text(
                        text = "Panggung badai disusun mengikuti onset dan ketukan asli lagumu.",
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftBlueGrey,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/**
 * Animated 3-2-1 countdown overlay before gameplay starts.
 */
@Composable
fun CountdownScreen(
    countValue: Int,
    songTitle: String,
    reduceFlashes: Boolean = false,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        MetalStormStageCanvas(
            cityLightProgress = 0.35f,
            bassPulse = 0.4f,
            combo = 0,
            overdriveActive = countValue == 0,
            lightningStrength = if (countValue == 0) 0.75f else 0.15f,
            lightningSeed = countValue + 7,
            reduceFlashes = reduceFlashes,
            headParallaxX = 0f,
            headParallaxY = 0f,
            timeSec = (4 - countValue).toFloat(),
            fretboardHorizonYFrac = 0.65f,
            showFlamesAtBottom = countValue == 0,
            showBandAndCrowd = true,
            rainIntensity = 0.9f,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = songTitle,
                style = MaterialTheme.typography.titleLarge,
                color = SoftBlueGrey,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = if (countValue > 0) countValue.toString() else "GAS!",
                fontFamily = MetalManiaFontFamily,
                fontSize = 94.sp,
                color = when (countValue) {
                    3 -> Tosca
                    2 -> LampYellow
                    1 -> Coral
                    else -> LampYellowLight
                },
                letterSpacing = 3.sp,
            )
        }
    }
}
