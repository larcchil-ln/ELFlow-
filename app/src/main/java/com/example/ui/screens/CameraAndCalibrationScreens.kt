package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.EyeCalibration
import com.example.model.EyeFrame
import com.example.ui.components.CameraTrackingView
import com.example.ui.components.ELFlowIcon
import com.example.ui.components.ELFlowIconType
import com.example.ui.components.GlossyButton
import com.example.ui.components.GlossyIconButton
import com.example.ui.components.GlossyVariant
import com.example.ui.components.NightCityCanvas
import com.example.ui.components.PosterPanel
import com.example.ui.theme.Coral
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.LampYellow
import com.example.ui.theme.LampYellowLight
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NightIndigo
import com.example.ui.theme.PanelOutline
import com.example.ui.theme.SoftBlueGrey
import com.example.ui.theme.Tosca
import com.example.ui.theme.WarmWhite
import com.example.vision.EyeTrackingEngine
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Camera permission + on-demand MediaPipe face model download & caching screen.
 * Offers clear Indonesian explanation and graceful Touch Mode fallback if denied.
 */
@Composable
fun CameraPermissionScreen(
    hasCameraPermission: Boolean,
    permissionDeniedPermanently: Boolean,
    modelReady: Boolean,
    errorMessage: String?,
    onRequestPermission: () -> Unit,
    onContinueToCalibration: () -> Unit,
    onUseTouchMode: () -> Unit,
    onBack: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        NightCityCanvas(
            modifier = Modifier.fillMaxSize(),
            timeSec = 1.5f,
            lightProgress = 0.28f,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                GlossyIconButton(
                    icon = ELFlowIconType.BACK,
                    contentDescription = "Kembali",
                    onClick = onBack,
                    testTag = "camera_back_button",
                )
            }

            PosterPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp),
                borderColor = if (errorMessage != null || permissionDeniedPermanently) Coral else Tosca,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(NightIndigo)
                            .border(2.dp, LampYellow, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        ELFlowIcon(type = ELFlowIconType.CAMERA, size = 34.dp, tint = LampYellow)
                    }

                    Text(
                        text = "Izin Kamera Depan",
                        style = MaterialTheme.typography.headlineMedium,
                        color = WarmWhite,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "ELFlow memakai kamera depan dan model wajah bawaan (offline di perangkat) untuk membaca kedipan matamu secara langsung. Video tidak pernah direkam atau dikirim ke server mana pun.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = SoftBlueGrey,
                        textAlign = TextAlign.Center,
                    )

                    if (permissionDeniedPermanently) {
                        Text(
                            text = "Akses kamera ditolak. Kamu bisa mengaktifkannya di Pengaturan HP atau langsung bermain dengan Mode Sentuh.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Coral,
                            textAlign = TextAlign.Center,
                        )
                    } else if (errorMessage != null) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Coral,
                            textAlign = TextAlign.Center,
                        )
                    }

                    if (hasCameraPermission && modelReady) {
                        Text(
                            text = "Kamera dan model mata siap digunakan secara offline.",
                            style = MaterialTheme.typography.labelMedium,
                            color = Tosca,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlossyButton(
                    text = if (hasCameraPermission && modelReady) "Lanjut Kalibrasi" else "Aktifkan Kamera",
                    icon = ELFlowIconType.CAMERA,
                    variant = GlossyVariant.GOLD,
                    onClick = {
                        if (hasCameraPermission && modelReady) onContinueToCalibration()
                        else onRequestPermission()
                    },
                    testTag = "grant_camera_button",
                )
                GlossyButton(
                    text = "Lanjut Mode Sentuh",
                    icon = ELFlowIconType.TOUCH,
                    variant = GlossyVariant.NIGHT,
                    onClick = onUseTouchMode,
                    minHeight = 48.dp,
                    testTag = "fallback_touch_button",
                )
            }
        }
    }
}

/**
 * 5-second per-player eye calibration (open, blink left, blink right) with live mirrored camera
 * landmark test, swap-eyes toggle, and metronome latency calibration + manual offset slider.
 */
@Composable
fun CalibrationScreen(
    eyeEngine: EyeTrackingEngine,
    eyeFrame: EyeFrame,
    currentCalibration: EyeCalibration,
    latencyOffsetMs: Int,
    manualOffsetMs: Int,
    onSaveCalibration: (EyeCalibration) -> Unit,
    onSaveLatencyOffset: (Int) -> Unit,
    onSaveManualOffset: (Int) -> Unit,
    onPlayMetronomeTick: () -> Unit,
    onDone: () -> Unit,
    onBack: () -> Unit,
) {
    // 0 = idle/test, 1 = open (1.8s), 2 = left blink (1.6s), 3 = right blink (1.6s), 4 = done
    var phase by remember { mutableIntStateOf(0) }
    var phaseProgress by remember { mutableFloatStateOf(0f) }
    var swapEyes by remember { mutableStateOf(currentCalibration.swapLeftRight) }
    var showLatencyTab by remember { mutableStateOf(false) }

    val leftOpenSamples = remember { mutableStateListOf<Float>() }
    val leftCloseSamples = remember { mutableStateListOf<Float>() }
    val rightOpenSamples = remember { mutableStateListOf<Float>() }
    val rightCloseSamples = remember { mutableStateListOf<Float>() }
    val wideSamples = remember { mutableStateListOf<Float>() }

    // Latency metronome state
    var metroRunning by remember { mutableStateOf(false) }
    var metroBeatTimeMs by remember { mutableStateOf(0L) }
    var measuredDeltas = remember { mutableStateListOf<Int>() }
    var latestLatencyReadout by remember { mutableStateOf(latencyOffsetMs) }
    var tapPulse by remember { mutableStateOf(false) }

    LaunchedEffect(phase) {
        if (phase !in 1..3) return@LaunchedEffect
        val durationMs = when (phase) {
            1 -> 1800L
            else -> 1600L
        }
        val start = System.currentTimeMillis()
        while (true) {
            val dt = System.currentTimeMillis() - start
            phaseProgress = (dt.toFloat() / durationMs).coerceIn(0f, 1f)
            if (dt >= durationMs) break
            delay(32)
        }
        if (phase < 3) {
            phase++
        } else {
            val cal = EyeTrackingEngine.computeCalibration(
                leftOpenSamples = leftOpenSamples.toList(),
                leftCloseSamples = leftCloseSamples.toList(),
                rightOpenSamples = rightOpenSamples.toList(),
                rightCloseSamples = rightCloseSamples.toList(),
                wideSamples = wideSamples.toList(),
                swapLeftRight = swapEyes,
            )
            onSaveCalibration(cal)
            phase = 4
        }
    }

    // Collect real frames during each calibration stage
    LaunchedEffect(eyeFrame.timestampMs, phase) {
        if (!eyeFrame.faceDetected) return@LaunchedEffect
        when (phase) {
            1 -> {
                leftOpenSamples.add(eyeFrame.blinkLeft)
                rightOpenSamples.add(eyeFrame.blinkRight)
                wideSamples.add(eyeFrame.wideScore)
            }
            2 -> leftCloseSamples.add(eyeFrame.blinkLeft)
            3 -> rightCloseSamples.add(eyeFrame.blinkRight)
        }
    }

    // Metronome loop for latency calibration (100 BPM = 600 ms)
    LaunchedEffect(metroRunning) {
        if (!metroRunning) return@LaunchedEffect
        measuredDeltas.clear()
        while (metroRunning) {
            metroBeatTimeMs = System.currentTimeMillis()
            tapPulse = true
            onPlayMetronomeTick()
            delay(140)
            tapPulse = false
            delay(460)
        }
    }

    val animLeftBar by animateFloatAsState(eyeFrame.blinkLeft, label = "l_bar")
    val animRightBar by animateFloatAsState(eyeFrame.blinkRight, label = "r_bar")

    Box(modifier = Modifier.fillMaxSize()) {
        NightCityCanvas(
            modifier = Modifier.fillMaxSize(),
            timeSec = 2f,
            lightProgress = if (phase == 4) 0.72f else 0.35f,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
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
                    onClick = {
                        metroRunning = false
                        onBack()
                    },
                    testTag = "calibration_back_button",
                )
                Text(
                    text = if (showLatencyTab) "Kalibrasi Latensi" else "Kalibrasi Mata",
                    style = MaterialTheme.typography.headlineMedium,
                    color = WarmWhite,
                )
                Spacer(Modifier.size(48.dp))
            }

            // Tab toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlossyButton(
                    text = "Deteksi Mata",
                    variant = if (!showLatencyTab) GlossyVariant.TOSCA else GlossyVariant.NIGHT,
                    minHeight = 44.dp,
                    onClick = {
                        metroRunning = false
                        showLatencyTab = false
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "tab_eye_cal",
                )
                GlossyButton(
                    text = "Latensi",
                    variant = if (showLatencyTab) GlossyVariant.TOSCA else GlossyVariant.NIGHT,
                    minHeight = 44.dp,
                    onClick = { showLatencyTab = true },
                    modifier = Modifier.weight(1f),
                    testTag = "tab_latency_cal",
                )
            }

            if (!showLatencyTab) {
                // Mirrored front camera preview with live eye landmarks
                Box(
                    modifier = Modifier
                        .size(width = 230.dp, height = 190.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CameraTrackingView(
                        eyeEngine = eyeEngine,
                        eyeFrame = eyeFrame,
                        modifier = Modifier.fillMaxSize(),
                        cornerRadiusDp = 24,
                        showLandmarks = true,
                    )
                    if (!eyeFrame.faceDetected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(DeepAbyss.copy(alpha = 0.85f))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "Arahkan wajah ke kamera",
                                style = MaterialTheme.typography.labelSmall,
                                color = Coral,
                            )
                        }
                    }
                }

                // Live eye mirror test bars
                PosterPanel(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Uji Cermin (Kiri layar = Mata kirimu)",
                            style = MaterialTheme.typography.labelMedium,
                            color = SoftBlueGrey,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            EyeMeterColumn(
                                label = "Mata Kiri",
                                value = animLeftBar,
                                closed = eyeFrame.leftClosed,
                                accent = LampYellow,
                                modifier = Modifier.weight(1f),
                            )
                            EyeMeterColumn(
                                label = "Mata Kanan",
                                value = animRightBar,
                                closed = eyeFrame.rightClosed,
                                accent = Tosca,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Tukar Kiri / Kanan",
                                style = MaterialTheme.typography.bodyMedium,
                                color = WarmWhite,
                            )
                            Switch(
                                checked = swapEyes,
                                onCheckedChange = { checked ->
                                    swapEyes = checked
                                    val updated = currentCalibration.copy(swapLeftRight = checked)
                                    onSaveCalibration(updated)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = DeepAbyss,
                                    checkedTrackColor = LampYellow,
                                ),
                            )
                        }
                    }
                }

                // 5-second calibration instruction panel
                PosterPanel(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
                    borderColor = when (phase) {
                        2 -> LampYellow
                        3 -> Tosca
                        4 -> Tosca
                        else -> PanelOutline
                    },
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val (titleText, hintText) = when (phase) {
                            1 -> "Tahap 1/3 · Mata Terbuka" to "Lihat lurus ke layar dan buka kedua mata dengan santai."
                            2 -> "Tahap 2/3 · Kedip Kiri" to "Kedipkan mata KIRIMU beberapa kali."
                            3 -> "Tahap 3/3 · Kedip Kanan" to "Kedipkan mata KANANMU beberapa kali."
                            4 -> "Kalibrasi Selesai!" to "Ambang hysteresis kiri & kanan sudah tersimpan untuk matamu."
                            else -> "Kalibrasi 5 Detik" to "Tekan tombol di bawah untuk menyesuaikan sensitivitas kedipan."
                        }
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.titleLarge,
                            color = when (phase) {
                                2 -> LampYellow
                                3, 4 -> Tosca
                                else -> WarmWhite
                            },
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = hintText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoftBlueGrey,
                            textAlign = TextAlign.Center,
                        )
                        if (phase in 1..3) {
                            LinearProgressIndicator(
                                progress = { phaseProgress },
                                modifier = Modifier.fillMaxWidth().height(10.dp).clip(CircleShape),
                                color = if (phase == 2) LampYellow else Tosca,
                                trackColor = NightIndigo,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlossyButton(
                        text = if (phase == 4) "Ulangi" else "Mulai 5 Detik",
                        icon = ELFlowIconType.CALIBRATE,
                        variant = GlossyVariant.NIGHT,
                        enabled = phase !in 1..3,
                        onClick = {
                            leftOpenSamples.clear()
                            leftCloseSamples.clear()
                            rightOpenSamples.clear()
                            rightCloseSamples.clear()
                            wideSamples.clear()
                            phase = 1
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "start_calibration_button",
                    )
                    GlossyButton(
                        text = "Lanjut",
                        icon = ELFlowIconType.PLAY,
                        variant = GlossyVariant.GOLD,
                        onClick = onDone,
                        modifier = Modifier.weight(1f),
                        testTag = "finish_calibration_button",
                    )
                }
            } else {
                // Latency Calibration tab
                PosterPanel(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
                    borderColor = if (tapPulse) LampYellow else Tosca,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(86.dp)
                                .clip(CircleShape)
                                .background(if (tapPulse) LampYellow else NightIndigo)
                                .border(3.dp, Tosca, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            ELFlowIcon(
                                type = ELFlowIconType.SPARK,
                                size = 38.dp,
                                tint = if (tapPulse) DeepAbyss else LampYellow,
                            )
                        }
                        Text(
                            text = "Ikuti Ketukan Metronom",
                            style = MaterialTheme.typography.titleLarge,
                            color = WarmWhite,
                        )
                        Text(
                            text = "Ketuk tombol tiap kali mendengar bunyi tik. Jendela nilai: Pas ±90 ms, Bagus ±180 ms.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoftBlueGrey,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Offset Latensi: ${latestLatencyReadout} ms (${measuredDeltas.size}/8)",
                            style = MaterialTheme.typography.labelLarge,
                            color = LampYellowLight,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            GlossyButton(
                                text = if (metroRunning) "Stop" else "Mulai Tik",
                                variant = if (metroRunning) GlossyVariant.CORAL else GlossyVariant.TOSCA,
                                onClick = { metroRunning = !metroRunning },
                                modifier = Modifier.weight(1f),
                                testTag = "metro_toggle_button",
                            )
                            GlossyButton(
                                text = "Ketuk!",
                                variant = GlossyVariant.GOLD,
                                enabled = metroRunning,
                                onClick = {
                                    if (metroBeatTimeMs > 0L) {
                                        val delta = (System.currentTimeMillis() - metroBeatTimeMs).toInt()
                                        val wrapped = if (delta > 300) delta - 600 else delta
                                        if (wrapped in -260..260) {
                                            measuredDeltas.add(wrapped)
                                            val avg = measuredDeltas.average().roundToInt()
                                            latestLatencyReadout = avg
                                            onSaveLatencyOffset(avg)
                                            if (measuredDeltas.size >= 8) metroRunning = false
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                testTag = "metro_tap_button",
                            )
                        }
                    }
                }

                PosterPanel(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Geser Offset Manual",
                                style = MaterialTheme.typography.titleMedium,
                                color = WarmWhite,
                            )
                            Text(
                                text = "${if (manualOffsetMs > 0) "+" else ""}${manualOffsetMs} ms",
                                style = MaterialTheme.typography.labelLarge,
                                color = Tosca,
                            )
                        }
                        Slider(
                            value = manualOffsetMs.toFloat(),
                            onValueChange = { onSaveManualOffset(it.roundToInt()) },
                            valueRange = -250f..250f,
                            colors = SliderDefaults.colors(
                                thumbColor = LampYellow,
                                activeTrackColor = Tosca,
                                inactiveTrackColor = NightIndigo,
                            ),
                        )
                        Text(
                            text = "Total offset aktif: ${latencyOffsetMs + manualOffsetMs} ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = SoftBlueGrey,
                        )
                    }
                }

                GlossyButton(
                    text = "Simpan & Lanjut",
                    icon = ELFlowIconType.PLAY,
                    variant = GlossyVariant.GOLD,
                    onClick = {
                        metroRunning = false
                        onDone()
                    },
                    modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
                    testTag = "latency_done_button",
                )
            }
        }
    }
}

@Composable
private fun EyeMeterColumn(
    label: String,
    value: Float,
    closed: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(NightIndigo.copy(alpha = 0.85f))
            .border(1.5.dp, if (closed) Coral else accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = WarmWhite,
        )
        LinearProgressIndicator(
            progress = { value.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
            color = if (closed) Coral else accent,
            trackColor = DeepAbyss,
        )
        Text(
            text = if (closed) "KEDIP" else "TERBUKA ${(value * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelSmall,
            color = if (closed) Coral else accent,
        )
    }
}
