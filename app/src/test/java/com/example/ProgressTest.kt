package com.example

import com.example.model.*
import org.junit.Assert.*
import org.junit.Test

class ProgressTest {
    @Test
    fun firstSongGivesXpAndBadges() {
        val r = GameResult("a", "A", Difficulty.EXPERT, 1000, 120, 100, "S", 120, 0, 0, 100, true, false)
        val p = PlayerProgress().afterSong(r)
        assertEquals(220, p.xp)
        assertTrue(Achievement.COMBO_MASTER in p.unlocked)
        assertFalse(Achievement.ROCKSTAR in p.unlocked)
    }
}
