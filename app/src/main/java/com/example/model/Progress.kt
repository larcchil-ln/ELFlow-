package com.example.model

import kotlin.math.roundToInt

enum class Achievement(val title: String, val description: String) {
    FIRST_ROCK("First Rock", "Selesaikan lagu pertama"),
    COMBO_MASTER("Combo Master", "Capai 100 combo"),
    FLAWLESS("Flawless", "Selesaikan lagu tanpa MISS"),
    SPEED_DEMON("Speed Demon", "Selesaikan lagu di Expert"),
    ROCKSTAR("Rockstar", "Dapat nilai S di 3 lagu berbeda"),
}

data class PlayerProgress(
    val xp: Int = 0,
    val unlocked: Set<Achievement> = emptySet(),
    val sSongs: Set<String> = emptySet(),
) {
    val level: Int get() = xp / XP_PER_LEVEL + 1
    val xpInLevel: Int get() = xp % XP_PER_LEVEL

    /** Hanya dipanggil untuk lagu yang selesai penuh (bukan tutorial, latihan, atau gagal). */
    fun afterSong(r: GameResult): PlayerProgress {
        val gained = 20 + (r.accuracy * r.difficulty.scoreMultiplier).roundToInt()
        val s = if (r.grade == "S") sSongs + r.songKey else sSongs
        val earned = buildSet {
            add(Achievement.FIRST_ROCK)
            if (r.maxCombo >= 100) add(Achievement.COMBO_MASTER)
            if (r.missCount == 0 && r.perfectCount + r.greatCount + r.goodCount > 0) add(Achievement.FLAWLESS)
            if (r.difficulty == Difficulty.EXPERT) add(Achievement.SPEED_DEMON)
            if (s.size >= 3) add(Achievement.ROCKSTAR)
        }
        return PlayerProgress(xp + gained, unlocked + earned, s)
    }

    companion object {
        const val XP_PER_LEVEL = 500
    }
}
