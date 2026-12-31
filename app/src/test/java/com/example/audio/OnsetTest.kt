package com.example.audio

import org.junit.Assert.assertEquals
import org.junit.Test

class OnsetTest {
    @Test
    fun pukulanTerkuatDipertahankan() {
        val source = listOf(Onset(1000, 1f), Onset(1100, 3f), Onset(1200, 2f), Onset(1500, 1f))
        assertEquals(listOf(1100L, 1500L), thinOnsets(source, 150L).map { it.timeMs })
    }
}
