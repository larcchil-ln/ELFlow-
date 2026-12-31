package com.example

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AnalyzedAudio
import com.example.audio.AudioChartAnalyzer
import com.example.audio.AudioPlaybackEngine
import com.example.audio.SoundEffectsPlayer
import com.example.data.LocalGameStorage
import com.example.model.AppScreen
import com.example.model.ChartNote
import com.example.model.ControlMode
import com.example.model.Difficulty
import com.example.model.EyeCalibration
import com.example.model.EyeFrame
import com.example.model.FloatingJudgement
import com.example.model.GameResult
import com.example.model.GameplayHudState
import com.example.model.HitState
import com.example.model.Judgement
import com.example.model.NoteType
import com.example.model.SongChart
import com.example.model.SongRecord
import com.example.model.TimingWindows
import com.example.model.accuracyPercent
import com.example.model.comboMultiplier
import com.example.model.markStarPhrases
import com.example.model.settleStarPhrase
import com.example.model.STAR_PHRASE_GAIN
import com.example.model.RockMeter
import com.example.vision.EyeTrackingEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Core ELFlow ViewModel (Metal Storm):
 * - Real MediaPipe FaceLandmarker LIVE_STREAM (only active when KEDIP or blinkInTouchMode ON)
 * - Media3 ExoPlayer playback synced via `currentPosition`
 * - Multi-touch lane press/release + hold scoring ticks + BROKEN_HOLD + swipe-up firefly
 * - Shared dedupe so hybrid touch+blink never double-counts the same note
 * - Lightning rate limiter (max 3 flashes/sec), "Kurangi kilatan", and "Uji ritme" click track
 * - Storm rain/thunder ambience active ONLY on menu screens (muted during gameplay)
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = LocalGameStorage(application)
    val eyeEngine = EyeTrackingEngine()
    private val audioEngine = AudioPlaybackEngine(application)
    private val sfx = SoundEffectsPlayer(application).apply {
        musicVolume = storage.musicVolume
        enabled = storage.soundEnabled
        volume = storage.sfxVolume
    }

    private val _screen = MutableStateFlow(AppScreen.SPLASH)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _soundEnabled = MutableStateFlow(storage.soundEnabled)
    val soundEnabled: StateFlow<Boolean> = _soundEnabled.asStateFlow()

    private val _controlMode = MutableStateFlow(storage.controlMode)
    val controlMode: StateFlow<ControlMode> = _controlMode.asStateFlow()

    private val _blinkInTouchMode = MutableStateFlow(storage.blinkInTouchMode)
    val blinkInTouchMode: StateFlow<Boolean> = _blinkInTouchMode.asStateFlow()

    private val _reduceFlashes = MutableStateFlow(storage.reduceFlashes)
    val reduceFlashes: StateFlow<Boolean> = _reduceFlashes.asStateFlow()

    private val _rhythmTestMode = MutableStateFlow(storage.rhythmTestMode)
    val rhythmTestMode: StateFlow<Boolean> = _rhythmTestMode.asStateFlow()

    private val _calibration = MutableStateFlow(storage.loadCalibration())
    val calibration: StateFlow<EyeCalibration> = _calibration.asStateFlow()

    private val _latencyOffsetMs = MutableStateFlow(storage.latencyOffsetMs)
    val latencyOffsetMs: StateFlow<Int> = _latencyOffsetMs.asStateFlow()

    private val _manualOffsetMs = MutableStateFlow(storage.manualOffsetMs)
    val manualOffsetMs: StateFlow<Int> = _manualOffsetMs.asStateFlow()

    private val _selectedDifficulty = MutableStateFlow(Difficulty.NORMAL)
    val selectedDifficulty: StateFlow<Difficulty> = _selectedDifficulty.asStateFlow()

    private val _records = MutableStateFlow<List<SongRecord>>(storage.loadRecords())
    val records: StateFlow<List<SongRecord>> = _records.asStateFlow()

    private val _modelReady = MutableStateFlow(false)
    val modelReady: StateFlow<Boolean> = _modelReady.asStateFlow()

    private val _cameraError = MutableStateFlow<String?>(null)
    val cameraError: StateFlow<String?> = _cameraError.asStateFlow()

    private val _songError = MutableStateFlow<String?>(null)
    val songError: StateFlow<String?> = _songError.asStateFlow()

    private val _analyzeProgress = MutableStateFlow(0f)
    val analyzeProgress: StateFlow<Float> = _analyzeProgress.asStateFlow()

    private val _analyzeStatus = MutableStateFlow("Menyiapkan panggung badai…")
    val analyzeStatus: StateFlow<String> = _analyzeStatus.asStateFlow()

    private val _currentSongTitle = MutableStateFlow("ELFlow")
    val currentSongTitle: StateFlow<String> = _currentSongTitle.asStateFlow()

    private val _countdownValue = MutableStateFlow(3)
    val countdownValue: StateFlow<Int> = _countdownValue.asStateFlow()

    private val _hud = MutableStateFlow(GameplayHudState())
    val hud: StateFlow<GameplayHudState> = _hud.asStateFlow()

    private val _lastResult = MutableStateFlow<GameResult?>(null)
    val lastResult: StateFlow<GameResult?> = _lastResult.asStateFlow()

    val eyeFrame: StateFlow<EyeFrame> = eyeEngine.eyeFrame

    /** Derived: true when camera + MediaPipe FaceLandmarker + DualEyeGuideHud should be active. */
    val isBlinkTrackingActive: Boolean
        get() = _controlMode.value == ControlMode.KEDIP || _blinkInTouchMode.value

    private var currentAnalyzed: AnalyzedAudio? = null
    private var gameLoopJob: Job? = null
    private var countdownJob: Job? = null

    private var mutableNotes: MutableList<ChartNote> = mutableListOf()
    private val touchLaneHeldCount = IntArray(4)
    private val clickedNoteIds = mutableSetOf<Int>()
    private var nextLightningIdx = 0
    private var lastLightningWallMs = 0L
    private var lightningStrength = 0f
    private var lightningSeed = 1

    private var prevWinkLeft = false
    private var prevWinkRight = false
    private var prevBothClosed = false
    private var prevWideOpen = false
    private var bothClosedStartMs = 0L
    private var lastFaceSeenMs = 0L
    private var resumeJob: kotlinx.coroutines.Job? = null
    private var holdGraceUntilWall = 0L
    private var lastHoldTickWallMs = 0L
    private var lastNoteHitWallMs = 0L
    private var lastNoteHitLane = -1

    private var judgementSeq = 0L
    private var overdriveEndMs = 0L
    private var overdriveCooldownUntilMs = 0L
    private var hitFlashLeft = 0f
    private var hitFlashCenter = 0f
    private var hitFlashRight = 0f
    private var discDepressLeft = 0f
    private var discDepressCenter = 0f
    private var discDepressRight = 0f
    private var guideMatchedFlash = 0f
    private var screenShake = 0f
    private var score = 0
    private var combo = 0
    private var maxCombo = 0
    private var perfectCount = 0
    private var goodCount = 0
    private var greatCount = 0
    /** Penilaian awal not panjang, dipakai saat ekornya selesai. */
    private val holdStarts = mutableMapOf<Int, Judgement>()
    private var missCount = 0
    private var overdriveMeter = 0f

    init {
        eyeEngine.updateCalibration(_calibration.value)
        if (isBlinkTrackingActive) {
            initFaceModelInternal()
        }
    }

    private fun initFaceModelInternal(): Boolean {
        if (_modelReady.value) return true
        val ok = eyeEngine.initialize(getApplication())
        _modelReady.value = ok
        _cameraError.value = if (ok) null else (eyeEngine.errorMessage.value ?: "Gagal memuat model face_landmarker.task dari assets.")
        return ok
    }

    private fun updateMenuAmbienceFor(screen: AppScreen) {
        val isMenu = screen == AppScreen.TITLE ||
            screen == AppScreen.SONG_SELECT ||
            screen == AppScreen.CALIBRATION ||
            screen == AppScreen.CAMERA_PERMISSION ||
            screen == AppScreen.RESULTS
        if (isMenu && _soundEnabled.value) {
            sfx.startMenuAmbience()
        } else {
            sfx.stopMenuAmbience()
        }
    }

    fun onSplashFinished() {
        _screen.value = AppScreen.TITLE
        updateMenuAmbienceFor(AppScreen.TITLE)
    }

    fun unlockOpeningAudio() = Unit

    fun finishOpening() {
        storage.hasSeenOpening = true
        _screen.value = AppScreen.TITLE
        updateMenuAmbienceFor(AppScreen.TITLE)
    }

    fun replayOpening() {
        sfx.stopMenuAmbience()
        _screen.value = AppScreen.OPENING
    }

    fun toggleSound() {
        val next = !_soundEnabled.value
        _soundEnabled.value = next
        storage.soundEnabled = next
        sfx.enabled = next
        audioEngine.volume = if (next) storage.musicVolume else 0f
        updateMenuAmbienceFor(_screen.value)
    }

    fun setControlMode(mode: ControlMode) {
        _controlMode.value = mode
        storage.controlMode = mode
        if (isBlinkTrackingActive) {
            initFaceModelInternal()
        }
    }

    fun setBlinkInTouchMode(enabled: Boolean) {
        _blinkInTouchMode.value = enabled
        storage.blinkInTouchMode = enabled
        if (enabled) {
            initFaceModelInternal()
        }
    }

    fun setReduceFlashes(enabled: Boolean) {
        _reduceFlashes.value = enabled
        storage.reduceFlashes = enabled
        _hud.value = _hud.value.copy(reduceFlashes = enabled)
    }

    fun setRhythmTestMode(enabled: Boolean) {
        _rhythmTestMode.value = enabled
        storage.rhythmTestMode = enabled
        _hud.value = _hud.value.copy(rhythmTestMode = enabled)
    }

    fun goTitle() {
        stopGameplay()
        _screen.value = AppScreen.TITLE
        updateMenuAmbienceFor(AppScreen.TITLE)
    }

    fun onTitleStartClicked(hasCameraPerm: Boolean) {
        if (!isBlinkTrackingActive) {
            // Pure Sentuh mode skips camera permission completely!
            openSongSelect()
        } else if (!hasCameraPerm || !_calibration.value.isCalibrated) {
            _screen.value = AppScreen.CAMERA_PERMISSION
            updateMenuAmbienceFor(AppScreen.CAMERA_PERMISSION)
        } else {
            initFaceModelInternal()
            openSongSelect()
        }
    }

    fun openSongSelect() {
        stopGameplay()
        _songError.value = null
        _screen.value = AppScreen.SONG_SELECT
        updateMenuAmbienceFor(AppScreen.SONG_SELECT)
    }

    fun openCalibration() {
        stopGameplay()
        val ok = initFaceModelInternal()
        if (ok) {
            _screen.value = AppScreen.CALIBRATION
            updateMenuAmbienceFor(AppScreen.CALIBRATION)
        } else {
            _screen.value = AppScreen.CAMERA_PERMISSION
            updateMenuAmbienceFor(AppScreen.CAMERA_PERMISSION)
        }
    }

    fun prepareFaceModelAndCalibrate() {
        val ok = initFaceModelInternal()
        if (ok) {
            _screen.value = AppScreen.CALIBRATION
            updateMenuAmbienceFor(AppScreen.CALIBRATION)
        }
    }

    fun saveCalibration(cal: EyeCalibration) {
        _calibration.value = cal
        eyeEngine.updateCalibration(cal)
        storage.saveCalibration(cal)
    }

    fun saveLatencyOffset(ms: Int) {
        storage.latencyOffsetMs = ms
        _latencyOffsetMs.value = storage.latencyOffsetMs
    }

    fun saveManualOffset(ms: Int) {
        storage.manualOffsetMs = ms
        _manualOffsetMs.value = storage.manualOffsetMs
    }

    fun playMetronomeTick() {
        sfx.playMetronomeClick()
    }

    fun playButtonSfx() {
        sfx.playButtonPop()
    }

    fun selectDifficulty(diff: Difficulty) {
        _selectedDifficulty.value = diff
    }

    fun clearSongError() {
        _songError.value = null
    }

    private val _history = MutableStateFlow(storage.loadHistory())
    val history = _history.asStateFlow()

    private val _volume = MutableStateFlow(storage.musicVolume)
    val volume = _volume.asStateFlow()

    fun setVolume(value: Float) {
        storage.musicVolume = value
        _volume.value = value
        audioEngine.volume = if (_soundEnabled.value) value else 0f
        sfx.musicVolume = value
    }

    private val _fireEffects = MutableStateFlow(storage.fireEffects)
    val fireEffects = _fireEffects.asStateFlow()
    fun setFireEffects(on: Boolean) {
        storage.fireEffects = on
        _fireEffects.value = on
    }

    private val _vibration = MutableStateFlow(storage.vibration)
    val vibration = _vibration.asStateFlow()
    private val _failMode = MutableStateFlow(storage.failMode)
    val failMode = _failMode.asStateFlow()
    fun setFailMode(on: Boolean) {
        storage.failMode = on
        _failMode.value = on
    }

    private var rockMeter = RockMeter.START
    private var songFailed = false

    private val _sfxVolume = MutableStateFlow(storage.sfxVolume)
    val sfxVolume = _sfxVolume.asStateFlow()
    fun setSfxVolume(value: Float) {
        storage.sfxVolume = value
        sfx.volume = value
        _sfxVolume.value = value
    }

    private val _practiceSpeed = MutableStateFlow(1f)
    val practiceSpeed = _practiceSpeed.asStateFlow()
    private var usedPractice = false
    fun setPracticeSpeed(value: Float) {
        audioEngine.speed = value
        _practiceSpeed.value = audioEngine.speed
        if (value < 1f) usedPractice = true
    }

    init {
        audioEngine.onInterrupted = { pauseGame() }
    }

    private val _progress = MutableStateFlow(storage.loadProgress())
    val progress = _progress.asStateFlow()

    fun setVibration(on: Boolean) {
        storage.vibration = on
        _vibration.value = on
    }

    fun analyzeLocalAudio(uri: Uri) {
        runCatching {
            getApplication<Application>().contentResolver.takePersistableUriPermission(
                uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        _songError.value = null
        _analyzeProgress.value = 0.04f
        _analyzeStatus.value = "Membuka file audio lokal…"
        sfx.stopMenuAmbience()
        _screen.value = AppScreen.ANALYZING

        audioEngine.stop()
        currentAnalyzed = null

        viewModelScope.launch {
            val result = AudioChartAnalyzer.analyzeUri(
                context = getApplication(),
                uri = uri,
                difficulty = _selectedDifficulty.value,
                isBlinkMode = isBlinkTrackingActive,
                onProgress = { prog, text ->
                    _analyzeProgress.value = prog
                    _analyzeStatus.value = text
                },
            )
            result.onSuccess { analyzed ->
                currentAnalyzed = analyzed
                storage.addHistory(analyzed.chart.title, uri.toString())
                _history.value = storage.loadHistory()
                if (analyzed.chart.longSongWarning) {
                    _songError.value = "Lagu lebih dari 10 menit — dianalisis bagian 11 menit pertama agar hemat memori."
                }
                startCountdown()
            }.onFailure { err ->
                _songError.value = err.localizedMessage
                    ?: "Format tidak didukung. Pilih MP3, WAV, M4A, AAC, OGG, FLAC, atau Opus."
                openSongSelect()
            }
        }
    }

    fun startTutorial() {
        _songError.value = null
        sfx.stopMenuAmbience()
        audioEngine.stop()
        currentAnalyzed = AudioChartAnalyzer.createInteractiveTutorial(getApplication(), !isBlinkTrackingActive)
        startCountdown()
    }

    fun replayCurrentSong() {
        if (currentAnalyzed != null) {
            startCountdown()
        } else {
            openSongSelect()
        }
    }

    private fun startCountdown() {
        stopGameplay()
        sfx.stopMenuAmbience()
        val analyzed = currentAnalyzed ?: return
        _currentSongTitle.value = analyzed.chart.title
        audioEngine.loadUri(analyzed.playbackUri, analyzed.chart.durationMs)
        audioEngine.volume = if (_soundEnabled.value) storage.musicVolume else 0f

        resetGameplayMetrics(analyzed.chart)
        _screen.value = AppScreen.COUNTDOWN
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            for (c in 3 downTo 1) {
                _countdownValue.value = c
                sfx.playCountdownTick(go = false)
                delay(700L)
            }
            _countdownValue.value = 0
            sfx.playCountdownTick(go = true)
            delay(360L)
            beginPlaying()
        }
    }

    private fun resetGameplayMetrics(chart: SongChart) {
        val fresh = chart.notes.map { it.copy(hitState = HitState.PENDING) }
        mutableNotes = (if (chart.isTutorial) fresh else markStarPhrases(fresh)).toMutableList()
        touchLaneHeldCount.fill(0)
        clickedNoteIds.clear()
        nextLightningIdx = 0
        lastLightningWallMs = 0L
        lightningStrength = 0f
        lightningSeed = 1
        score = 0
        combo = 0
        maxCombo = 0
        perfectCount = 0
        goodCount = 0
        greatCount = 0
        holdStarts.clear()
        missCount = 0
        overdriveMeter = 0f
        overdriveEndMs = 0L
        rockMeter = RockMeter.START
        songFailed = false
        usedPractice = audioEngine.speed < 1f
        overdriveCooldownUntilMs = 0L
        hitFlashLeft = 0f
        hitFlashCenter = 0f
        hitFlashRight = 0f
        discDepressLeft = 0f
        discDepressCenter = 0f
        discDepressRight = 0f
        guideMatchedFlash = 0f
        screenShake = 0f
        prevWinkLeft = false
        prevWinkRight = false
        prevBothClosed = false
        prevWideOpen = false
        bothClosedStartMs = 0L
        lastFaceSeenMs = System.currentTimeMillis()
        lastHoldTickWallMs = 0L
        lastNoteHitWallMs = 0L
        lastNoteHitLane = -1

        _hud.value = GameplayHudState(
            durationMs = chart.durationMs,
            bpm = chart.bpm,
            beatOffsetMs = chart.beatOffsetMs,
            notes = mutableNotes.toList(),
            reduceFlashes = _reduceFlashes.value,
            rhythmTestMode = _rhythmTestMode.value,
            isTutorial = chart.isTutorial,
            lanes = chart.lanes,
        )
    }

    private fun beginPlaying() {
        val analyzed = currentAnalyzed ?: return
        sfx.stopMenuAmbience()
        _screen.value = AppScreen.PLAYING
        lastFaceSeenMs = System.currentTimeMillis() + 3000L // beri waktu kamera menyala
        audioEngine.playFromStart()
        startGameLoop(analyzed.chart)
    }

    private fun startGameLoop(chart: SongChart) {
        gameLoopJob?.cancel()
        runCatching { sfx.prepareGameSounds() }
        gameLoopJob = viewModelScope.launch {
            while (_screen.value == AppScreen.PLAYING) {
                val nowWall = System.currentTimeMillis()
                val frame = eyeFrame.value
                val currentHud = _hud.value
                val blinkActive = isBlinkTrackingActive

                hitFlashLeft = (hitFlashLeft - 0.085f).coerceAtLeast(0f)
                hitFlashCenter = (hitFlashCenter - 0.085f).coerceAtLeast(0f)
                hitFlashRight = (hitFlashRight - 0.085f).coerceAtLeast(0f)
                guideMatchedFlash = (guideMatchedFlash - 0.09f).coerceAtLeast(0f)
                lightningStrength = (lightningStrength - 0.075f).coerceAtLeast(0f)
                screenShake = (screenShake - 0.09f).coerceAtLeast(0f)

                // Smooth disc depression from touch OR blink!
                val targetDepLeft = if (touchLaneHeldCount[0] > 0 || (blinkActive && frame.faceDetected && frame.leftClosed)) 1f else 0f
                val targetDepCenter = if (touchLaneHeldCount[1] > 0 || (blinkActive && frame.faceDetected && frame.bothClosed)) 1f else 0f
                val targetDepRight = if (touchLaneHeldCount[2] > 0 || (blinkActive && frame.faceDetected && frame.rightClosed)) 1f else 0f
                discDepressLeft += (targetDepLeft - discDepressLeft) * 0.45f
                discDepressCenter += (targetDepCenter - discDepressCenter) * 0.45f
                discDepressRight += (targetDepRight - discDepressRight) * 0.45f

                if (currentHud.paused && !currentHud.faceLostPaused) {
                    delay(32L)
                    continue
                }

                // Auto-pause when face disappears ONLY in pure KEDIP mode
                if (_controlMode.value == ControlMode.KEDIP && _modelReady.value) {
                    if (frame.faceDetected) {
                        lastFaceSeenMs = nowWall
                        if (currentHud.faceLostPaused && currentHud.resumeCountdown == 0) {
                            for (c in 3 downTo 1) {
                                _hud.value = _hud.value.copy(resumeCountdown = c)
                                sfx.playCountdownTick(go = false)
                                delay(650L)
                            }
                            _hud.value = _hud.value.copy(faceLostPaused = false, paused = false, resumeCountdown = 0)
                            audioEngine.resume()
                            continue
                        }
                    } else if (!currentHud.faceLostPaused && nowWall - lastFaceSeenMs > 800L) {
                        audioEngine.pause()
                        _hud.value = _hud.value.copy(paused = true, faceLostPaused = true, resumeCountdown = 0)
                        delay(50L)
                        continue
                    } else if (currentHud.faceLostPaused) {
                        delay(60L)
                        continue
                    }
                }

                // Single source of truth song clock from Media3 ExoPlayer
                val rawSongMs = audioEngine.currentSongTimeMs()
                val songMs = (rawSongMs - (storage.totalOffsetMs * audioEngine.speed).toLong()).coerceAtLeast(0L)

                // "Uji ritme" audible click right at each note timestamp
                if (_rhythmTestMode.value) {
                    for (n in mutableNotes) {
                        if (n.id !in clickedNoteIds && songMs >= n.timeMs - 10L && songMs <= n.timeMs + 70L) {
                            clickedNoteIds.add(n.id)
                            sfx.playRhythmClick(accent = n.type == NoteType.BOTH || n.type == NoteType.FIREFLY)
                        }
                    }
                }

                // Trigger rate-limited lightning bolts (max 3 flashes/sec => >= 340ms gap)
                while (nextLightningIdx < chart.lightningTimesMs.size && chart.lightningTimesMs[nextLightningIdx] <= songMs + 40L) {
                    val lt = chart.lightningTimesMs[nextLightningIdx]
                    nextLightningIdx++
                    if (songMs - lt < 240L && nowWall - lastLightningWallMs >= 340L) {
                        lastLightningWallMs = nowWall
                        lightningStrength = if (_reduceFlashes.value) 0.42f else 0.95f
                        lightningSeed++
                    }
                }

                // Real MediaPipe blink inputs (active in KEDIP or hybrid touch+blink)
                if (blinkActive && frame.faceDetected) {
                    if (frame.winkLeft && !prevWinkLeft) handlePlayerInput(NoteType.LEFT, songMs, nowWall)
                    if (frame.winkRight && !prevWinkRight) handlePlayerInput(NoteType.RIGHT, songMs, nowWall)
                    if (frame.bothClosed && !prevBothClosed) handlePlayerInput(NoteType.BOTH, songMs, nowWall)
                    if (frame.wideOpen && !prevWideOpen) handlePlayerInput(NoteType.FIREFLY, songMs, nowWall)

                    if (frame.bothClosed) {
                        if (bothClosedStartMs == 0L) bothClosedStartMs = nowWall
                        if (overdriveMeter >= 1f && nowWall - bothClosedStartMs > 300L && nowWall > overdriveCooldownUntilMs) {
                            activateOverdrive(nowWall)
                        }
                    } else {
                        bothClosedStartMs = 0L
                    }

                    // Dark note penalty when blinking during forbidden window
                    for (i in mutableNotes.indices) {
                        val n = mutableNotes[i]
                        if (n.type == NoteType.DARK && n.hitState == HitState.PENDING) {
                            if (songMs in (n.timeMs + 60L)..(n.endTimeMs - 40L) && (frame.leftClosed || frame.rightClosed)) {
                                mutableNotes[i] = n.copy(hitState = HitState.MISS)
                                registerJudgement(Judgement.MISS, n.lane, n.type, nowWall)
                            }
                        }
                    }

                    prevWinkLeft = frame.winkLeft
                    prevWinkRight = frame.winkRight
                    prevBothClosed = frame.bothClosed
                    prevWideOpen = frame.wideOpen
                }

                // Update active HOLD notes (continuous scoring ticks + early release BROKEN_HOLD)
                var holdActiveL = false
                var holdActiveC = false
                var holdActiveR = false
                val overdriveMult = if (nowWall < overdriveEndMs) 2f else 1f
                val shouldTickHoldScore = (nowWall - lastHoldTickWallMs) >= 95L

                for (i in mutableNotes.indices) {
                    val n = mutableNotes[i]
                    if (n.type == NoteType.HOLD && n.hitState == HitState.HOLDING) {
                        val laneHeldByTouch = touchLaneHeldCount[n.lane.coerceIn(0, 3)] > 0
                        val laneHeldByBlink = blinkActive && frame.faceDetected && when (n.lane) {
                            0 -> frame.leftClosed
                            2 -> frame.rightClosed
                            else -> frame.bothClosed || frame.leftClosed || frame.rightClosed
                        }
                        val held = laneHeldByTouch || laneHeldByBlink

                        if (songMs >= n.endTimeMs - 85L) {
                            mutableNotes[i] = n.copy(hitState = HitState.PERFECT)
                            registerJudgement(holdStarts[n.id] ?: Judgement.PERFECT, n.lane, n.type, nowWall, starPhrase = n.starPhrase)
                        } else if (!held && songMs > n.timeMs + 220L && nowWall > holdGraceUntilWall) {
                            // Released too early -> dim & break the tail!
                            mutableNotes[i] = n.copy(hitState = HitState.BROKEN_HOLD)
                            registerJudgement(Judgement.MISS, n.lane, n.type, nowWall, starPhrase = n.starPhrase)
                        } else {
                            when (n.lane) {
                                0 -> holdActiveL = true
                                2 -> holdActiveR = true
                                else -> holdActiveC = true
                            }
                            if (shouldTickHoldScore) {
                                score += (22f * overdriveMult).roundToInt()
                                if (chart.isTutorial) overdriveMeter = (overdriveMeter + 0.006f).coerceAtMost(1f)
                            }
                        }
                    } else if (n.hitState == HitState.PENDING) {
                        if (n.type == NoteType.DARK && songMs > n.endTimeMs) {
                            mutableNotes[i] = n.copy(hitState = HitState.PERFECT)
                            registerJudgement(Judgement.PERFECT, n.lane, n.type, nowWall)
                        } else if (n.type != NoteType.DARK && songMs > n.timeMs + goodWindowMs()) {
                            mutableNotes[i] = n.copy(hitState = HitState.MISS)
                            registerJudgement(Judgement.MISS, n.lane, n.type, nowWall, starPhrase = n.starPhrase)
                        }
                    }
                }
                if (shouldTickHoldScore && (holdActiveL || holdActiveC || holdActiveR)) {
                    lastHoldTickWallMs = nowWall
                }

                val overdriveActive = nowWall < overdriveEndMs
                val odRemSec = if (overdriveActive) ((overdriveEndMs - nowWall) / 1000f).coerceAtLeast(0f) else 0f

                val totalCount = mutableNotes.size.coerceAtLeast(1)
                val litScore = perfectCount + greatCount * 0.85f + goodCount * 0.65f
                val cityProgress = (litScore / totalCount).coerceIn(0f, 1f)

                val accuracy = accuracyPercent(perfectCount, greatCount, goodCount, missCount)

                val envIdx = ((songMs / 50L).toInt()).coerceIn(0, chart.bassEnvelope.lastIndex)
                val bassPulse = chart.bassEnvelope[envIdx]

                // Compute next guide note (~1050ms lookahead) for DualEyeGuideHud
                val guideWindowMs = 1050f
                var nextGuide: ChartNote? = null
                var guideFrac = 1f
                for (n in mutableNotes) {
                    if (n.hitState != HitState.PENDING) continue
                    val dt = n.timeMs - songMs
                    if (dt in -120L..1050L) {
                        nextGuide = n
                        guideFrac = (dt.coerceAtLeast(0L) / guideWindowMs).coerceIn(0f, 1f)
                        break
                    }
                }

                val weatherTier = when {
                    overdriveActive -> 3
                    combo >= 20 -> 2
                    combo >= 8 -> 1
                    else -> 0
                }

                _hud.value = _hud.value.copy(
                    songTimeMs = songMs,
                    durationMs = chart.durationMs,
                    bpm = chart.bpm,
                    beatOffsetMs = chart.beatOffsetMs,
                    score = score,
                    combo = combo,
                    maxCombo = maxCombo,
                    accuracy = accuracy,
                    cityLightProgress = cityProgress,
                    overdriveMeter = overdriveMeter,
                    rockMeter = rockMeter,
                    overdriveActive = overdriveActive,
                    overdriveRemainingSec = odRemSec,
                    weatherTier = weatherTier,
                    bassPulse = bassPulse,
                    screenShake = screenShake,
                    lightningStrength = lightningStrength,
                    lightningSeed = lightningSeed,
                    perfectCount = perfectCount,
                    goodCount = goodCount,
                    missCount = missCount,
                    notes = mutableNotes.toList(),
                    nextGuideNote = nextGuide,
                    guideCountdownFrac = guideFrac,
                    guideMatchedFlash = guideMatchedFlash,
                    discDepressLeft = discDepressLeft,
                    discDepressCenter = discDepressCenter,
                    discDepressRight = discDepressRight,
                    hitFlashLeft = hitFlashLeft,
                    hitFlashCenter = hitFlashCenter,
                    hitFlashRight = hitFlashRight,
                    holdActiveLeft = holdActiveL,
                    holdActiveCenter = holdActiveC,
                    holdActiveRight = holdActiveR,
                    reduceFlashes = _reduceFlashes.value,
                    rhythmTestMode = _rhythmTestMode.value,
                    isTutorial = chart.isTutorial,
                )

                if (songFailed || audioEngine.isFinished() || rawSongMs >= chart.durationMs - 60L) {
                    finishSong(chart)
                    break
                }

                delay(16L)
            }
        }
    }

    /** Posisi lagu saat ini, dibaca layar di setiap frame. */
    fun songTimeNow(): Long =
        (audioEngine.currentSongTimeMs() - (storage.totalOffsetMs * audioEngine.speed).toLong()).coerceAtLeast(0L)

    /** Multi-touch lane press handler (0=Gold/Left, 1=Red/Center/Both, 2=Tosca/Right). */
    fun removeFromHistory(uri: String) {
        storage.removeHistory(uri)
        _history.value = storage.loadHistory()
    }

    fun onLanePress(lane: Int, fromSlide: Boolean = false) {
        val lanes = _hud.value.lanes
        val idx = lane.coerceIn(0, lanes - 1)
        touchLaneHeldCount[idx]++
        _hud.value = _hud.value.copy(laneHeld = _hud.value.laneHeld or (1 shl idx))
        if (_screen.value != AppScreen.PLAYING || _hud.value.paused) return
        val songMs = (audioEngine.currentSongTimeMs() - (storage.totalOffsetMs * audioEngine.speed).toLong()).coerceAtLeast(0L)
        val nowWall = System.currentTimeMillis()
        val inputType = when (idx) {
            0 -> NoteType.LEFT
            lanes - 1 -> NoteType.RIGHT
            else -> NoteType.BOTH
        }
        handlePlayerInput(
            inputType, songMs, nowWall,
            pressedLane = if (lanes == 4) idx else -1,
            penaltyLane = if (fromSlide) -1 else idx,
        )
    }

    /** Multi-touch lane release handler. */
    fun onLaneRelease(lane: Int) {
        val idx = lane.coerceIn(0, 3)
        touchLaneHeldCount[idx] = (touchLaneHeldCount[idx] - 1).coerceAtLeast(0)
        if (touchLaneHeldCount[idx] == 0) {
            _hud.value = _hud.value.copy(laneHeld = _hud.value.laneHeld and (1 shl idx).inv())
        }
    }

    /** Upward swipe anywhere on fretboard catches Firefly notes. */
    fun onSwipeUpFirefly() {
        if (_screen.value != AppScreen.PLAYING || _hud.value.paused) return
        val songMs = (audioEngine.currentSongTimeMs() - (storage.totalOffsetMs * audioEngine.speed).toLong()).coerceAtLeast(0L)
        handlePlayerInput(NoteType.FIREFLY, songMs, System.currentTimeMillis())
    }

    fun triggerOverdriveManual() {
        val nowWall = System.currentTimeMillis()
        if (overdriveMeter >= 1f && nowWall > overdriveCooldownUntilMs) {
            activateOverdrive(nowWall)
        }
    }

    private fun activateOverdrive(nowWall: Long) {
        overdriveMeter = 0f
        overdriveEndMs = nowWall + 8000L
        overdriveCooldownUntilMs = nowWall + 8500L
        screenShake = if (_reduceFlashes.value) 0f else 0.85f
        if (!_reduceFlashes.value) {
            lightningStrength = 0.95f
            lightningSeed++
        }
        sfx.playOverdrive()
    }

    private fun handlePlayerInput(input: NoteType, songMs: Long, nowWall: Long, pressedLane: Int = -1, penaltyLane: Int = -1) {
        when (input) {
            NoteType.LEFT -> hitFlashLeft = 1f
            NoteType.RIGHT -> hitFlashRight = 1f
            NoteType.BOTH -> hitFlashCenter = 1f
            NoteType.FIREFLY -> {
                hitFlashLeft = 0.6f
                hitFlashCenter = 1f
                hitFlashRight = 0.6f
            }
            else -> {}
        }

        // Dedupe hybrid touch+blink inputs arriving within 110ms on the same lane
        val inputLane = when (input) {
            NoteType.LEFT -> 0
            NoteType.RIGHT -> 2
            else -> 1
        }
        if (pressedLane < 0 && isBlinkTrackingActive && inputLane == lastNoteHitLane && nowWall - lastNoteHitWallMs < 110L) {
            return
        }

        var bestIdx = -1
        var bestTimeMs = Long.MAX_VALUE
        for (i in mutableNotes.indices) {
            val n = mutableNotes[i]
            if (n.hitState != HitState.PENDING) continue
            if (n.type == NoteType.DARK) continue
            val matches = if (pressedLane >= 0) n.lane == pressedLane else when (n.type) {
                NoteType.LEFT -> input == NoteType.LEFT
                NoteType.RIGHT -> input == NoteType.RIGHT
                NoteType.BOTH -> input == NoteType.BOTH
                NoteType.HOLD -> (n.lane == 0 && input == NoteType.LEFT) ||
                    (n.lane == 2 && input == NoteType.RIGHT) ||
                    (n.lane == 1 && input == NoteType.BOTH)
                NoteType.FIREFLY -> input == NoteType.FIREFLY || input == NoteType.BOTH
                NoteType.DARK -> false
            }
            if (!matches) continue
            val absDt = abs(songMs - n.timeMs)
            // Not tertua yang masih bisa dikenai, supaya urutan tidak loncat
            if (absDt <= goodWindowMs() && n.timeMs < bestTimeMs) {
                bestTimeMs = n.timeMs
                bestIdx = i
            }
        }

        if (bestIdx < 0) {
            if (penaltyLane >= 0) penalizeEmptyPress(penaltyLane, songMs, nowWall)
            return
        }

        val note = mutableNotes[bestIdx]
        val bestAbsDelta = abs(songMs - note.timeMs)
        val scale = if (isBlinkTrackingActive) TimingWindows.BLINK_SCALE else 1f
        val judgement = when {
            bestAbsDelta <= TimingWindows.PERFECT * scale -> Judgement.PERFECT
            bestAbsDelta <= TimingWindows.GREAT * scale -> Judgement.GREAT
            else -> Judgement.GOOD
        }
        if (storage.tapSound) sfx.playHit(judgement == Judgement.PERFECT)
        lastNoteHitWallMs = nowWall
        lastNoteHitLane = note.lane // lajur terakhir
        guideMatchedFlash = 1f

        val offset = songMs - note.timeMs
        val timing = when {
            abs(offset) <= 25L -> ""
            offset < 0 -> "Kecepetan"
            else -> "Telat"
        }
        if (note.type == NoteType.HOLD && note.endTimeMs > note.timeMs + 220L) {
            judgementSeq++
            _hud.value = _hud.value.copy(
                latestJudgement = FloatingJudgement(judgementSeq, judgement.label, note.lane, nowWall, note.lane.coerceIn(0, 2), timing),
            )
            mutableNotes[bestIdx] = note.copy(hitState = HitState.HOLDING)
            holdStarts[note.id] = judgement
            lastHoldTickWallMs = nowWall
        } else {
            mutableNotes[bestIdx] = note.copy(
                hitState = if (judgement == Judgement.PERFECT) HitState.PERFECT else HitState.GOOD,
            )
            registerJudgement(judgement, note.lane, note.type, nowWall, timing, note.starPhrase)
        }
    }

    private fun goodWindowMs(): Long = TimingWindows.good(
        currentAnalyzed?.chart?.difficulty ?: Difficulty.NORMAL,
        isBlinkTrackingActive,
    )

    /** Pencetan yang tidak mengenai not apa pun: combo putus dan rock meter turun. */
    private fun penalizeEmptyPress(lane: Int, songMs: Long, nowWall: Long) {
        // Kedipan alami tidak boleh dihukum, tutorial juga tidak
        if (isBlinkTrackingActive || currentAnalyzed?.chart?.isTutorial == true) return
        // Intro, jeda panjang, dan akhir lagu bebas; menekan ulang not tahan juga bebas
        val busy = mutableNotes.any {
            it.hitState == HitState.PENDING && it.type != NoteType.DARK && it.timeMs - songMs in 0L..1500L
        }
        val holdingThisLane = mutableNotes.any { it.hitState == HitState.HOLDING && it.lane == lane }
        // 3 lajur: awal geseran ke atas untuk kunang-kunang jangan dihukum
        val swipeTarget = _hud.value.lanes != 4 && mutableNotes.any {
            it.hitState == HitState.PENDING && it.type == NoteType.FIREFLY && abs(songMs - it.timeMs) <= 300L
        }
        if (!busy || holdingThisLane || swipeTarget) return

        // Salah pencet di tengah rangkaian bintang juga menghanguskannya
        mutableNotes.filter { it.hitState == HitState.PENDING }.minByOrNull { it.timeMs }
            ?.takeIf { it.timeMs - songMs <= 300L }
            ?.let { settleStarPhrase(mutableNotes, it.starPhrase, hit = false) }
        combo = 0
        rockMeter = RockMeter.next(rockMeter, Judgement.MISS, emptyPress = true)
        if (rockMeter <= 0f && _failMode.value) songFailed = true
        if (storage.tapSound) sfx.playMiss()
        judgementSeq++
        _hud.value = _hud.value.copy(
            combo = 0,
            latestJudgement = FloatingJudgement(judgementSeq, "MELESET!", lane, nowWall, 3, ""),
        )
    }

    private fun registerJudgement(judgement: Judgement, lane: Int, type: NoteType, nowWall: Long, timing: String = "", starPhrase: Int = 0) {
        if (settleStarPhrase(mutableNotes, starPhrase, judgement != Judgement.MISS)) {
            overdriveMeter = (overdriveMeter + STAR_PHRASE_GAIN).coerceAtMost(1f)
        }
        // Tutorial tetap mengisi dari tiap kena, supaya fiturnya sempat dicoba
        val tutorial = currentAnalyzed?.chart?.isTutorial == true
        val overdriveMult = if (nowWall < overdriveEndMs) 2f else 1f
        val diffMult = currentAnalyzed?.chart?.difficulty?.scoreMultiplier ?: 1f

        when (judgement) {
            Judgement.PERFECT -> {
                perfectCount++
                combo++
                maxCombo = maxOf(maxCombo, combo)
                score += (judgement.points * diffMult * overdriveMult * comboMultiplier(combo)).roundToInt()
                if (tutorial) overdriveMeter = (overdriveMeter + 0.085f).coerceAtMost(1f)
                screenShake = if (_reduceFlashes.value) 0f else {
                    if (type == NoteType.BOTH || type == NoteType.FIREFLY) 0.6f else 0.4f
                }
            }
            Judgement.GREAT -> {
                greatCount++
                screenShake = if (_reduceFlashes.value) 0f else 0.35f
                combo++
                maxCombo = maxOf(maxCombo, combo)
                score += (judgement.points * diffMult * overdriveMult * comboMultiplier(combo)).roundToInt()
                if (tutorial) overdriveMeter = (overdriveMeter + 0.065f).coerceAtMost(1f)
            }
            Judgement.GOOD -> {
                goodCount++
                screenShake = if (_reduceFlashes.value) 0f else 0.35f
                combo++
                maxCombo = maxOf(maxCombo, combo)
                score += (judgement.points * diffMult * overdriveMult * comboMultiplier(combo)).roundToInt()
                if (tutorial) overdriveMeter = (overdriveMeter + 0.045f).coerceAtMost(1f)
            }
            Judgement.MISS -> {
                missCount++
                screenShake = if (_reduceFlashes.value) 0f else 0.9f
                combo = 0
                if (storage.tapSound) sfx.playMiss()
            }
        }

        rockMeter = RockMeter.next(rockMeter, judgement)
        if (rockMeter <= 0f && _failMode.value && currentAnalyzed?.chart?.isTutorial != true) {
            songFailed = true
        }

        val label = when (judgement) {
            Judgement.PERFECT -> if (type == NoteType.HOLD) "MEMBARA!" else "PAS!"
            Judgement.GREAT -> "HEBAT!"
            Judgement.GOOD -> "BAGUS!"
            Judgement.MISS -> "TERLEWAT"
        }
        val colorType = when (judgement) {
            Judgement.MISS -> 3
            else -> lane.coerceIn(0, 2) // 0=Gold, 1=Red, 2=Tosca
        }
        judgementSeq++
        val effect = FloatingJudgement(judgementSeq, label, lane, nowWall, colorType, timing)
        _hud.value = _hud.value.copy(
            latestJudgement = effect,
            hitEffects = _hud.value.hitEffects.filter { nowWall - it.createdAtMs < 400L } + effect,
        )
    }

    private fun finishSong(chart: SongChart) {
        stopGameplay()
        val total = (perfectCount + greatCount + goodCount + missCount).coerceAtLeast(1)
        val accuracy = accuracyPercent(perfectCount, greatCount, goodCount, missCount)
        val grade = when {
            songFailed -> "D"
            accuracy >= 94 -> "S"
            accuracy >= 82 -> "A"
            accuracy >= 68 -> "B"
            accuracy >= 50 -> "C"
            else -> "D"
        }
        val cityLightPct = (((perfectCount + greatCount * 0.85f + goodCount * 0.65f) / total) * 100f).roundToInt().coerceIn(0, 100)

        val isNewRecord = if (chart.isTutorial) {
            storage.hasCompletedTutorial = true
            false
        } else if (songFailed || usedPractice) {
            false // lagu gagal tidak disimpan sebagai rekor
        } else {
            val saved = storage.saveRecord(
                songKey = chart.id,
                title = chart.title,
                difficulty = chart.difficulty,
                score = score,
                grade = grade,
                accuracy = accuracy,
                maxCombo = maxCombo,
                offsetMs = storage.totalOffsetMs,
                perfect = perfectCount,
                good = goodCount,
                great = greatCount,
                miss = missCount,
            )
            _records.value = storage.loadRecords()
            saved
        }

        _lastResult.value = GameResult(
            songKey = chart.id,
            songTitle = chart.title,
            difficulty = chart.difficulty,
            score = score,
            maxCombo = maxCombo,
            accuracy = accuracy,
            grade = grade,
            perfectCount = perfectCount,
            goodCount = goodCount,
            greatCount = greatCount,
            missCount = missCount,
            cityLightPct = cityLightPct,
            isNewRecord = isNewRecord,
            isTutorial = chart.isTutorial,
            failed = songFailed,
            practice = usedPractice,
        )
        val done = _lastResult.value
        if (done != null && !chart.isTutorial && !songFailed && !usedPractice) {
            val before = _progress.value
            val after = before.afterSong(done, com.example.model.DailyChallenge.today())
            storage.saveProgress(after)
            _progress.value = after
            _lastResult.value = done.copy(
                xpGained = after.xp - before.xp,
                dailyDone = after.dailyDoneDay != before.dailyDoneDay,
                careerCleared = if (after.careerCleared > before.careerCleared) before.nextStage?.title.orEmpty() else "",
                newBadges = (after.unlocked - before.unlocked).map { it.title },
            )
        }
        _screen.value = AppScreen.RESULTS
        updateMenuAmbienceFor(AppScreen.RESULTS)
    }

    fun pauseGame() {
        if (_screen.value != AppScreen.PLAYING) return
        resumeJob?.cancel()
        audioEngine.pause()
        touchLaneHeldCount.fill(0)
        _hud.value = _hud.value.copy(paused = true, faceLostPaused = false, resumeCountdown = 0)
    }

    fun resumeGame() {
        if (_screen.value != AppScreen.PLAYING) return
        resumeJob?.cancel()
        resumeJob = viewModelScope.launch {
            for (c in 3 downTo 1) {
                _hud.value = _hud.value.copy(paused = true, faceLostPaused = false, resumeCountdown = c)
                delay(700L)
            }
            lastFaceSeenMs = System.currentTimeMillis()
            holdGraceUntilWall = lastFaceSeenMs + 900L
            _hud.value = _hud.value.copy(paused = false, resumeCountdown = 0)
            audioEngine.resume()
        }
    }

    fun handleAppPaused() {
        sfx.stopMenuAmbience()
        if (_screen.value == AppScreen.PLAYING && !_hud.value.paused) {
            pauseGame()
        }
    }

    fun handleAppResumed() {
        updateMenuAmbienceFor(_screen.value)
    }

    private fun stopGameplay() {
        resumeJob?.cancel()
        holdGraceUntilWall = 0L
        countdownJob?.cancel()
        gameLoopJob?.cancel()
        touchLaneHeldCount.fill(0)
        audioEngine.stop()
    }

    override fun onCleared() {
        super.onCleared()
        stopGameplay()
        sfx.stopMenuAmbience()
        sfx.releaseMenuMusic()
        audioEngine.release()
        eyeEngine.release()
    }
}
