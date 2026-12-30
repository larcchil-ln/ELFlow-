package com.example

import androidx.compose.runtime.collectAsState
import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppScreen
import com.example.model.ControlMode
import com.example.ui.components.LocalButtonClickSfx
import com.example.ui.components.MetalStormSettingsDialog
import com.example.ui.screens.AnalyzingScreen
import com.example.ui.screens.CalibrationScreen
import com.example.ui.screens.CameraPermissionScreen
import com.example.ui.screens.CountdownScreen
import com.example.ui.screens.GameplayScreen
import com.example.ui.screens.OpeningScreen
import com.example.ui.screens.ResultsScreen
import com.example.ui.screens.SongSelectScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.TitleScreen
import com.example.ui.theme.ELFlowTheme
import com.example.ui.theme.InkNight

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ELFlowTheme {
                ELFlowApp(viewModel = viewModel)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.handleAppPaused()
    }

    override fun onResume() {
        super.onResume()
        viewModel.handleAppResumed()
    }
}

@Composable
private fun ELFlowApp(viewModel: MainViewModel) {
    val context = LocalContext.current
    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val soundEnabled by viewModel.soundEnabled.collectAsStateWithLifecycle()
    val controlMode by viewModel.controlMode.collectAsStateWithLifecycle()
    val blinkInTouchMode by viewModel.blinkInTouchMode.collectAsStateWithLifecycle()
    val reduceFlashes by viewModel.reduceFlashes.collectAsStateWithLifecycle()
    val rhythmTestMode by viewModel.rhythmTestMode.collectAsStateWithLifecycle()
    val calibration by viewModel.calibration.collectAsStateWithLifecycle()
    val latencyOffsetMs by viewModel.latencyOffsetMs.collectAsStateWithLifecycle()
    val manualOffsetMs by viewModel.manualOffsetMs.collectAsStateWithLifecycle()
    val difficulty by viewModel.selectedDifficulty.collectAsStateWithLifecycle()
    val records by viewModel.records.collectAsStateWithLifecycle()
    val modelReady by viewModel.modelReady.collectAsStateWithLifecycle()
    val cameraError by viewModel.cameraError.collectAsStateWithLifecycle()
    val songError by viewModel.songError.collectAsStateWithLifecycle()
    val analyzeProgress by viewModel.analyzeProgress.collectAsStateWithLifecycle()
    val analyzeStatus by viewModel.analyzeStatus.collectAsStateWithLifecycle()
    val currentSongTitle by viewModel.currentSongTitle.collectAsStateWithLifecycle()
    val countdownValue by viewModel.countdownValue.collectAsStateWithLifecycle()
    val hud by viewModel.hud.collectAsStateWithLifecycle()
    val lastResult by viewModel.lastResult.collectAsStateWithLifecycle()
    val eyeFrame by viewModel.eyeFrame.collectAsStateWithLifecycle()

    var showSettingsDialog by remember { mutableStateOf(false) }

    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var cameraDenied by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPerm = granted
        if (granted) {
            cameraDenied = false
            viewModel.prepareFaceModelAndCalibrate()
        } else {
            cameraDenied = true
        }
    }

    // Zero-permission SAF audio document picker supporting MP3, WAV, M4A, AAC, OGG, FLAC, Opus
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.analyzeLocalAudio(uri)
        }
    }

    val isBlinkActive = controlMode == ControlMode.KEDIP || blinkInTouchMode

    BackHandler(enabled = screen != AppScreen.SPLASH && screen != AppScreen.TITLE) {
        when (screen) {
            AppScreen.OPENING -> viewModel.finishOpening()
            AppScreen.CAMERA_PERMISSION, AppScreen.CALIBRATION -> viewModel.goTitle()
            AppScreen.SONG_SELECT -> viewModel.goTitle()
            AppScreen.ANALYZING, AppScreen.COUNTDOWN -> viewModel.openSongSelect()
            AppScreen.PLAYING -> {
                if (hud.paused) viewModel.resumeGame() else viewModel.pauseGame()
            }
            AppScreen.RESULTS -> viewModel.openSongSelect()
            else -> {}
        }
    }

    CompositionLocalProvider(LocalButtonClickSfx provides viewModel::playButtonSfx) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(InkNight),
        ) {
            AnimatedContent(
                targetState = screen,
                transitionSpec = {
                    (slideInVertically(
                        animationSpec = tween(300, easing = FastOutSlowInEasing),
                        initialOffsetY = { it / 16 },
                    ) + fadeIn(tween(240))) togetherWith
                        (slideOutVertically(
                            animationSpec = tween(240, easing = FastOutSlowInEasing),
                            targetOffsetY = { -it / 16 },
                        ) + fadeOut(tween(180)))
                },
                label = "elflow_screen_transition",
            ) { target ->
                when (target) {
                    AppScreen.SPLASH -> SplashScreen(
                        reduceFlashes = reduceFlashes,
                        onFinished = viewModel::onSplashFinished,
                    )

                    AppScreen.OPENING -> OpeningScreen(
                        reduceFlashes = reduceFlashes,
                        onStartAudio = viewModel::unlockOpeningAudio,
                        onContinue = viewModel::finishOpening,
                    )

                    AppScreen.TITLE -> TitleScreen(
                        soundEnabled = soundEnabled,
                        controlMode = controlMode,
                        blinkInTouchMode = blinkInTouchMode,
                        reduceFlashes = reduceFlashes,
                        isCalibrated = calibration.isCalibrated,
                        onSelectControlMode = viewModel::setControlMode,
                        onStartPlay = { viewModel.onTitleStartClicked(hasCameraPerm) },
                        onPickSong = viewModel::openSongSelect,
                        onOpenCalibration = {
                            if (hasCameraPerm) {
                                viewModel.openCalibration()
                            } else {
                                viewModel.setControlMode(ControlMode.KEDIP)
                                viewModel.onTitleStartClicked(false)
                            }
                        },
                        onOpenSettings = { showSettingsDialog = true },
                        onToggleSound = viewModel::toggleSound,
                        onReplayOpening = viewModel::replayOpening,
                        progress = viewModel.progress.collectAsState().value,
                    )

                    AppScreen.CAMERA_PERMISSION -> CameraPermissionScreen(
                        hasCameraPermission = hasCameraPerm,
                        permissionDeniedPermanently = cameraDenied,
                        modelReady = modelReady,
                        errorMessage = cameraError,
                        onRequestPermission = {
                            if (hasCameraPerm) {
                                viewModel.prepareFaceModelAndCalibrate()
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        onContinueToCalibration = viewModel::prepareFaceModelAndCalibrate,
                        onUseTouchMode = {
                            viewModel.setControlMode(ControlMode.SENTUH)
                            viewModel.setBlinkInTouchMode(false)
                            viewModel.openSongSelect()
                        },
                        onBack = viewModel::goTitle,
                    )

                    AppScreen.CALIBRATION -> CalibrationScreen(
                        eyeEngine = viewModel.eyeEngine,
                        eyeFrame = eyeFrame,
                        currentCalibration = calibration,
                        latencyOffsetMs = latencyOffsetMs,
                        manualOffsetMs = manualOffsetMs,
                        onSaveCalibration = viewModel::saveCalibration,
                        onSaveLatencyOffset = viewModel::saveLatencyOffset,
                        onSaveManualOffset = viewModel::saveManualOffset,
                        onPlayMetronomeTick = viewModel::playMetronomeTick,
                        onDone = viewModel::openSongSelect,
                        onBack = viewModel::goTitle,
                    )

                    AppScreen.SONG_SELECT -> {
                        var showMore by remember { mutableStateOf(false) }
                        if (showMore) {
                            BackHandler { showMore = false }
                        SongSelectScreen(
                        progress = viewModel.progress.collectAsState().value,
                        selectedDifficulty = difficulty,
                        controlMode = controlMode,
                        blinkInTouchMode = blinkInTouchMode,
                        reduceFlashes = reduceFlashes,
                        rhythmTestMode = rhythmTestMode,
                        records = records,
                        history = viewModel.history.collectAsState().value,
                        onPlayHistory = { viewModel.analyzeLocalAudio(android.net.Uri.parse(it)) },
                        onPlayRecord = { uri, diff ->
                            viewModel.selectDifficulty(diff)
                            viewModel.analyzeLocalAudio(android.net.Uri.parse(uri))
                        },
                        errorMessage = songError,
                        onSelectControlMode = { mode ->
                            viewModel.setControlMode(mode)
                            if (mode == ControlMode.KEDIP && !hasCameraPerm) {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        onSelectDifficulty = viewModel::selectDifficulty,
                        onPickAudioFile = {
                            audioPickerLauncher.launch(arrayOf("audio/*", "application/ogg"))
                        },
                        onStartTutorial = viewModel::startTutorial,
                        onClearError = viewModel::clearSongError,
                        onOpenSettings = { showSettingsDialog = true },
                        onBack = { showMore = false },
                    )
                        } else {
                            com.example.ui.screens.SongBrowserScreen(
                                difficulty = difficulty,
                                onDifficulty = viewModel::selectDifficulty,
                                onPlay = viewModel::analyzeLocalAudio,
                                errorMessage = songError,
                                onBack = viewModel::goTitle,
                                onMore = { showMore = true },
                            )
                        }
                    }

                    AppScreen.ANALYZING -> AnalyzingScreen(
                        progress = analyzeProgress,
                        statusText = analyzeStatus,
                        reduceFlashes = reduceFlashes,
                    )

                    AppScreen.COUNTDOWN -> CountdownScreen(
                        countValue = countdownValue,
                        songTitle = currentSongTitle,
                        reduceFlashes = reduceFlashes,
                    )

                    AppScreen.PLAYING -> GameplayScreen(
                        hud = hud,
                        eyeEngine = viewModel.eyeEngine,
                        eyeFrame = eyeFrame,
                        blinkActive = isBlinkActive && hasCameraPerm,
                        onLanePress = viewModel::onLanePress,
                        onLaneRelease = viewModel::onLaneRelease,
                        onSwipeUpFirefly = viewModel::onSwipeUpFirefly,
                        onTriggerOverdrive = viewModel::triggerOverdriveManual,
                        onPause = viewModel::pauseGame,
                        onResume = viewModel::resumeGame,
                        onRestart = viewModel::replayCurrentSong,
                        onExitHome = viewModel::goTitle,
                        volume = viewModel.volume.collectAsState().value,
                        onVolume = viewModel::setVolume,
                        onChooseSong = viewModel::openSongSelect,
                        songTitle = viewModel.currentSongTitle.collectAsState().value,
                        offsetMs = viewModel.manualOffsetMs.collectAsState().value,
                        onOffset = viewModel::saveManualOffset,
                        fireEnabled = viewModel.fireEffects.collectAsState().value,
                        onFire = viewModel::setFireEffects,
                        vibrateEnabled = viewModel.vibration.collectAsState().value,
                        onVibrate = viewModel::setVibration,
                        onReduceFlashes = viewModel::setReduceFlashes,
                        failMode = viewModel.failMode.collectAsState().value,
                        onFailMode = viewModel::setFailMode,
                        sfxVolume = viewModel.sfxVolume.collectAsState().value,
                        onSfxVolume = viewModel::setSfxVolume,
                        speed = viewModel.practiceSpeed.collectAsState().value,
                        onSpeed = viewModel::setPracticeSpeed,
                    )

                    AppScreen.RESULTS -> {
                        val res = lastResult
                        if (res != null) {
                            ResultsScreen(
                                result = res,
                                onPlayAgain = viewModel::replayCurrentSong,
                                onPickAnotherSong = viewModel::openSongSelect,
                                onGoHome = viewModel::goTitle,
                            )
                        } else {
                            viewModel.goTitle()
                        }
                    }
                }
            }

            if (showSettingsDialog) {
                MetalStormSettingsDialog(
                    volume = viewModel.volume.collectAsState().value,
                    onVolume = viewModel::setVolume,
                    sfxVolume = viewModel.sfxVolume.collectAsState().value,
                    onSfxVolume = viewModel::setSfxVolume,
                    soundEnabled = soundEnabled,
                    blinkInTouchMode = blinkInTouchMode,
                    reduceFlashes = reduceFlashes,
                    rhythmTestMode = rhythmTestMode,
                    manualOffsetMs = manualOffsetMs,
                    onToggleSound = viewModel::toggleSound,
                    onToggleBlinkInTouch = { enabled ->
                        viewModel.setBlinkInTouchMode(enabled)
                        if (enabled && !hasCameraPerm) {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    onToggleReduceFlashes = viewModel::setReduceFlashes,
                    onToggleRhythmTest = viewModel::setRhythmTestMode,
                    onManualOffsetChange = viewModel::saveManualOffset,
                    onOpenCalibration = {
                        if (hasCameraPerm) {
                            viewModel.openCalibration()
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    onDismiss = { showSettingsDialog = false },
                )
            }
        }
    }
}
