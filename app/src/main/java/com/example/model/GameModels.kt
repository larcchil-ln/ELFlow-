package com.example.model

import androidx.compose.runtime.Immutable

enum class AppScreen {
    SPLASH,
    OPENING,
    TITLE,
    CAMERA_PERMISSION,
    CALIBRATION,
    SONG_SELECT,
    ANALYZING,
    COUNTDOWN,
    PLAYING,
    RESULTS,
}

enum class ControlMode(val label: String) {
    KEDIP("Kedip"),
    SENTUH("Sentuh"),
}

enum class Difficulty(
    val label: String,
    val minGapTouchMs: Long,
    val minGapBlinkMs: Long,
    val allowDoubles: Boolean,
    val maxHoldMsBlink: Long,
    val scoreMultiplier: Float,
) {
    SANTAI("Santai", 600L, 600L, false, 1800L, 1.0f),
    NORMAL("Normal", 400L, 400L, true, 2000L, 1.25f),
    GILA("Gila", 160L, 350L, true, 2000L, 1.6f),
    EXPERT("Expert", 105L, 350L, true, 2000L, 2.0f),
}

enum class NoteType(val label: String) {
    LEFT("Kiri"),
    RIGHT("Kanan"),
    BOTH("Dua Mata"),
    HOLD("Tahan"),
    FIREFLY("Kunang-kunang"),
    DARK("Jangan Kedip"),
}

enum class HitState {
    PENDING,
    HOLDING,
    PERFECT,
    GOOD,
    MISS,
    BROKEN_HOLD,
}

@Immutable
data class ChartNote(
    val id: Int,
    val timeMs: Long,
    val endTimeMs: Long,
    val type: NoteType,
    val lane: Int, // 0 = left (Gold), 1 = center/both (Blood Red), 2 = right (Tosca)
    val hitState: HitState = HitState.PENDING,
    val starPhrase: Int = 0, // 0 = not biasa
)

@Immutable
data class SongChart(
    val id: String,
    val title: String,
    val durationMs: Long,
    val bpm: Int,
    val beatOffsetMs: Long,
    val difficulty: Difficulty,
    val isTutorial: Boolean,
    val notes: List<ChartNote>,
    val bassEnvelope: FloatArray,
    val lightningTimesMs: LongArray = LongArray(0),
    val longSongWarning: Boolean = false,
    val lanes: Int = 3,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SongChart) return false
        return id == other.id && difficulty == other.difficulty && notes == other.notes
    }

    override fun hashCode(): Int = 31 * id.hashCode() + difficulty.hashCode()
}

@Immutable
data class EyeCalibration(
    val leftOpen: Float = 0.08f,
    val leftClosed: Float = 0.72f,
    val rightOpen: Float = 0.08f,
    val rightClosed: Float = 0.72f,
    val leftCloseThresh: Float = 0.44f,
    val leftOpenThresh: Float = 0.28f,
    val rightCloseThresh: Float = 0.44f,
    val rightOpenThresh: Float = 0.28f,
    val wideThresh: Float = 0.36f,
    val swapLeftRight: Boolean = false,
    val isCalibrated: Boolean = false,
)

@Immutable
data class NormPoint(val x: Float, val y: Float)

@Immutable
data class EyeFrame(
    val faceDetected: Boolean = false,
    val blinkLeft: Float = 0f,
    val blinkRight: Float = 0f,
    val wideScore: Float = 0f,
    val browUp: Float = 0f,
    val smile: Float = 0f,
    val gazeX: Float = 0f,
    val gazeY: Float = 0f,
    val headX: Float = 0f,
    val headY: Float = 0f,
    val eyeLandmarksLeft: List<NormPoint> = emptyList(),
    val eyeLandmarksRight: List<NormPoint> = emptyList(),
    val leftClosed: Boolean = false,
    val rightClosed: Boolean = false,
    val winkLeft: Boolean = false,
    val winkRight: Boolean = false,
    val bothClosed: Boolean = false,
    val wideOpen: Boolean = false,
    val timestampMs: Long = 0L,
)

enum class Judgement(val label: String, val points: Int) {
    PERFECT("PAS!", 300),
    GREAT("HEBAT!", 220),
    GOOD("BAGUS!", 150),
    MISS("TERLEWAT", 0),
}

/** Jendela penilaian (ms). Mode kedip diberi kelonggaran karena deteksi kamera lebih lambat. */
object TimingWindows {
    const val PERFECT = 45L
    const val GREAT = 90L
    const val GOOD = 140L
    const val BLINK_SCALE = 1.5f

    /** Batas terluar kena not. Mode sentuh makin ketat di tingkat tinggi; mode kedip tetap longgar. */
    fun good(difficulty: Difficulty, blink: Boolean): Long = when {
        blink -> (GOOD * BLINK_SCALE).toLong()
        difficulty == Difficulty.EXPERT -> 100L
        difficulty == Difficulty.GILA -> 120L
        else -> GOOD
    }
}

/** Pengali skor dari combo, dibatasi x4. */
fun comboMultiplier(combo: Int): Int = when {
    combo >= 30 -> 4
    combo >= 20 -> 3
    combo >= 10 -> 2
    else -> 1
}

fun accuracyPercent(perfect: Int, great: Int, good: Int, miss: Int): Int {
    val total = (perfect + great + good + miss).coerceAtLeast(1)
    return ((perfect + great * 0.8f + good * 0.55f) / total * 100f + 0.5f).toInt().coerceIn(0, 100)
}

/** Meter performa 0..1. Nilai awal untuk tuning lewat playtest. */
object RockMeter {
    const val START = 0.5f

    fun next(current: Float, judgement: Judgement, emptyPress: Boolean = false): Float {
        val delta = when (judgement) {
            Judgement.PERFECT -> 0.03f
            Judgement.GREAT -> 0.02f
            Judgement.GOOD -> 0.01f
            Judgement.MISS -> if (emptyPress) -0.03f else -0.07f
        }
        return (current + delta).coerceIn(0f, 1f)
    }
}

@Immutable
data class SongRecord(
    val songKey: String,
    val title: String,
    val difficulty: String,
    val bestScore: Int,
    val bestGrade: String,
    val bestAccuracy: Int,
    val bestCombo: Int,
    val offsetMs: Int,
    val lastPlayedMs: Long,
    val perfect: Int = 0,
    val good: Int = 0,
    val miss: Int = 0,
    val playCount: Int = 0,
    val recent: List<Int> = emptyList(),
    val great: Int = 0,
)

@Immutable
data class GameResult(
    val songKey: String,
    val songTitle: String,
    val difficulty: Difficulty,
    val score: Int,
    val maxCombo: Int,
    val accuracy: Int,
    val grade: String,
    val perfectCount: Int,
    val goodCount: Int,
    val missCount: Int,
    val cityLightPct: Int,
    val isNewRecord: Boolean,
    val isTutorial: Boolean,
    val greatCount: Int = 0,
    val failed: Boolean = false,
    val practice: Boolean = false,
    val xpGained: Int = 0,
    val dailyDone: Boolean = false,
    val careerCleared: String = "",
    val newBadges: List<String> = emptyList(),
)

@Immutable
data class FloatingJudgement(
    val id: Long,
    val label: String,
    val lane: Int,
    val createdAtMs: Long,
    val colorType: Int, // 0 gold, 1 red, 2 tosca, 3 miss
    val timing: String = "", // "Kecepetan" / "Telat"
)

@Immutable
data class GameplayHudState(
    val songTimeMs: Long = 0L,
    val durationMs: Long = 1L,
    val bpm: Int = 110,
    val beatOffsetMs: Long = 0L,
    val score: Int = 0,
    val combo: Int = 0,
    val maxCombo: Int = 0,
    val accuracy: Int = 100,
    val cityLightProgress: Float = 0f,
    val overdriveMeter: Float = 0f,
    val rockMeter: Float = RockMeter.START,
    val overdriveActive: Boolean = false,
    val overdriveRemainingSec: Float = 0f,
    val weatherTier: Int = 0,
    val bassPulse: Float = 0f,
    val screenShake: Float = 0f,
    val lightningStrength: Float = 0f,
    val lightningSeed: Int = 0,
    val paused: Boolean = false,
    val faceLostPaused: Boolean = false,
    val resumeCountdown: Int = 0,
    val perfectCount: Int = 0,
    val goodCount: Int = 0,
    val missCount: Int = 0,
    val notes: List<ChartNote> = emptyList(),
    val latestJudgement: FloatingJudgement? = null,
    val hitEffects: List<FloatingJudgement> = emptyList(),
    val nextGuideNote: ChartNote? = null,
    val guideCountdownFrac: Float = 0f,
    val guideMatchedFlash: Float = 0f,
    val discDepressLeft: Float = 0f,
    val discDepressCenter: Float = 0f,
    val discDepressRight: Float = 0f,
    val hitFlashLeft: Float = 0f,
    val hitFlashCenter: Float = 0f,
    val hitFlashRight: Float = 0f,
    val holdActiveLeft: Boolean = false,
    val holdActiveCenter: Boolean = false,
    val holdActiveRight: Boolean = false,
    val reduceFlashes: Boolean = false,
    val rhythmTestMode: Boolean = false,
    val isTutorial: Boolean = false,
    val lanes: Int = 3,
    val laneHeld: Int = 0, // bit per lajur yang sedang ditekan
)
