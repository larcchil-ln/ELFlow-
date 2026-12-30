package com.example.model

import kotlin.math.roundToInt

enum class Achievement(val title: String, val description: String) {
    FIRST_ROCK("First Rock", "Selesaikan lagu pertama"),
    COMBO_MASTER("Combo Master", "Capai 100 combo"),
    FLAWLESS("Flawless", "Selesaikan lagu tanpa MISS"),
    SPEED_DEMON("Speed Demon", "Selesaikan lagu di Expert"),
    ROCKSTAR("Rockstar", "Dapat nilai S di 3 lagu berbeda"),
}

/** Satu tantangan per hari, bergiliran menurut tanggal. */
enum class DailyChallenge(val description: String) {
    ACCURACY("Selesaikan lagu dengan akurasi minimal 85%"),
    COMBO("Capai 50 combo dalam satu lagu"),
    HARD("Selesaikan lagu di Gila atau Expert");

    fun isMet(r: GameResult) = when (this) {
        ACCURACY -> r.accuracy >= 85
        COMBO -> r.maxCombo >= 50
        HARD -> r.difficulty == Difficulty.GILA || r.difficulty == Difficulty.EXPERT
    }

    companion object {
        const val BONUS_XP = 100
        fun forDay(day: Long) = values()[(day % values().size).toInt()]
        fun today(): Long {
            val now = System.currentTimeMillis()
            return (now + java.util.TimeZone.getDefault().getOffset(now)) / 86_400_000L
        }
    }
}

/** Karier: panggung dibuka berurutan. Satu lagu selesai menuntaskan paling banyak satu panggung. */
enum class CareerStage(val title: String, val minDifficulty: Difficulty, val minAccuracy: Int) {
    GARASI("Garasi", Difficulty.SANTAI, 60),
    KAFE("Kafe", Difficulty.NORMAL, 70),
    KLUB("Klub", Difficulty.NORMAL, 85),
    FESTIVAL("Festival", Difficulty.GILA, 70),
    ARENA("Arena", Difficulty.GILA, 85),
    LEGENDA("Legenda", Difficulty.EXPERT, 75);

    val goal: String get() = "${minDifficulty.label} ke atas, akurasi $minAccuracy%"

    fun isMet(r: GameResult) = r.difficulty.ordinal >= minDifficulty.ordinal && r.accuracy >= minAccuracy

    companion object {
        const val BONUS_XP = 150
    }
}

data class ScoreEntry(val score: Int, val title: String, val difficulty: String, val grade: String)

data class PlayerProgress(
    val xp: Int = 0,
    val unlocked: Set<Achievement> = emptySet(),
    val sSongs: Set<String> = emptySet(),
    val dailyDoneDay: Long = -1L,
    val careerCleared: Int = 0,
    val top: List<ScoreEntry> = emptyList(),
) {
    val level: Int get() = xp / XP_PER_LEVEL + 1
    val xpInLevel: Int get() = xp % XP_PER_LEVEL
    val nextStage: CareerStage? get() = CareerStage.values().getOrNull(careerCleared)

    /** Hanya dipanggil untuk lagu yang selesai penuh (bukan tutorial, latihan, atau gagal). */
    fun afterSong(r: GameResult, day: Long = -1L): PlayerProgress {
        val daily = day >= 0 && day != dailyDoneDay && DailyChallenge.forDay(day).isMet(r)
        val gained = 20 + (r.accuracy * r.difficulty.scoreMultiplier).roundToInt()
        val s = if (r.grade == "S") sSongs + r.songKey else sSongs
        val earned = buildSet {
            add(Achievement.FIRST_ROCK)
            if (r.maxCombo >= 100) add(Achievement.COMBO_MASTER)
            if (r.missCount == 0 && r.perfectCount + r.greatCount + r.goodCount > 0) add(Achievement.FLAWLESS)
            if (r.difficulty == Difficulty.EXPERT) add(Achievement.SPEED_DEMON)
            if (s.size >= 3) add(Achievement.ROCKSTAR)
        }
        val bonus = if (daily) DailyChallenge.BONUS_XP else 0
        val cleared = nextStage?.isMet(r) == true
        val careerBonus = if (cleared) CareerStage.BONUS_XP else 0
        val entry = ScoreEntry(r.score, r.songTitle, r.difficulty.label, r.grade)
        return PlayerProgress(
            xp = xp + gained + bonus + careerBonus,
            unlocked = unlocked + earned,
            sSongs = s,
            dailyDoneDay = if (daily) day else dailyDoneDay,
            careerCleared = careerCleared + if (cleared) 1 else 0,
            top = (top + entry).sortedByDescending { it.score }.take(10),
        )
    }

    companion object {
        const val XP_PER_LEVEL = 500
    }
}
