package com.example

import com.example.model.Judgement
import com.example.model.RockMeter
import org.junit.Assert.assertEquals
import org.junit.Test

class RockMeterTest {
    @Test
    fun missLowersAndMeterStaysInRange() {
        assertEquals(0.43f, RockMeter.next(RockMeter.START, Judgement.MISS), 0.001f)
        assertEquals(0f, RockMeter.next(0.01f, Judgement.MISS), 0f)
        assertEquals(1f, RockMeter.next(0.99f, Judgement.PERFECT), 0f)
    }
}
