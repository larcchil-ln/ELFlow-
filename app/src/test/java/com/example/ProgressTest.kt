package com.example

import com.example.model.*
import org.junit.Assert.*
import org.junit.Test

class ProgressTest {
    @Test
    fun firstSongGivesXpAndBadges() {
        val r = GameResult("a", "A", Difficulty.EXPERT, 1000, 120, 100, "S", 120, 0, 0, 100, true, false)
        val p = PlayerProgress().afterSong(r)
        assertEquals(370, p.xp) // 220 lagu + 150 panggung pertama
        assertEquals(1, p.careerCleared)
        assertEquals(1000, p.top.single().score)
        assertTrue(Achievement.COMBO_MASTER in p.unlocked)
        assertFalse(Achievement.ROCKSTAR in p.unlocked)
    }
}
