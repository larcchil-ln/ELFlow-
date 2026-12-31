package com.example

import com.example.model.Difficulty
import com.example.model.Judgement
import com.example.model.RockMeter
import com.example.model.TimingWindows
import org.junit.Assert.assertEquals
import org.junit.Test

class TimingTest {
    @Test
    fun jendelaSentuhMakinKetat() {
        assertEquals(140L, TimingWindows.good(Difficulty.NORMAL, blink = false))
        assertEquals(120L, TimingWindows.good(Difficulty.GILA, blink = false))
        assertEquals(100L, TimingWindows.good(Difficulty.EXPERT, blink = false))
        assertEquals(210L, TimingWindows.good(Difficulty.EXPERT, blink = true))
    }

    @Test
    fun pencetKosongLebihRinganDariNotTerlewat() {
        assertEquals(0.47f, RockMeter.next(0.5f, Judgement.MISS, emptyPress = true), 0.001f)
        assertEquals(0.43f, RockMeter.next(0.5f, Judgement.MISS), 0.001f)
    }
}
