package com.example

import com.example.model.*
import org.junit.Assert.*
import org.junit.Test

class StarPowerTest {
    private fun chart() = markStarPhrases(List(60) { ChartNote(it, it * 500L, it * 500L, NoteType.LEFT, 0) }).toMutableList()

    @Test
    fun tuntasMemberiHadiah() {
        val notes = chart()
        val ids = notes.indices.filter { notes[it].starPhrase == 1 }
        assertEquals(8, ids.size)
        val results = ids.map {
            notes[it] = notes[it].copy(hitState = HitState.PERFECT)
            settleStarPhrase(notes, 1, hit = true)
        }
        assertEquals(List(7) { false } + true, results)
    }

    @Test
    fun melesetMenghanguskan() {
        val notes = chart()
        assertFalse(settleStarPhrase(notes, 1, hit = false))
        assertTrue(notes.none { it.starPhrase == 1 })
    }

    @Test
    fun pengaliNaikTiapSepuluh() {
        assertEquals(listOf(1, 2, 3, 4), listOf(9, 10, 20, 30).map { comboMultiplier(it) })
    }
}
