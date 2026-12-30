package com.example.audio

import com.example.model.ChartNote
import com.example.model.Difficulty
import com.example.model.NoteType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Susun not ke 4 lajur mengikuti nada:
 * nada naik geser ke kanan, turun ke kiri, nada sama tetap di lajur yang sama.
 * Riff yang berulang (ritme dan arah nadanya sama) memakai pola lajur yang sama.
 */
internal fun arrangeFourLanes(
    source: List<ChartNote>,
    pcm: FloatArray,
    beatMs: Double,
    beatOffsetMs: Long,
    difficulty: Difficulty,
): List<ChartNote> {
    val expert = difficulty == Difficulty.EXPERT
    val relaxed = difficulty == Difficulty.SANTAI || difficulty == Difficulty.NORMAL
    val barMs = beatMs * 4
    val bars = source.groupBy { it.timeMs }.toSortedMap().entries
        .groupBy { floor((it.key - beatOffsetMs) / barMs).toInt() }
        .toSortedMap()

    val memory = HashMap<String, IntArray>()
    val busyUntil = LongArray(4)
    val out = mutableListOf<ChartNote>()
    var lane = 1
    var lastPitch = Float.NaN
    var id = 1

    for ((bar, entries) in bars) {
        val barStart = beatOffsetMs + bar * barMs
        val pitches = entries.map { pitchAt(pcm, it.key) }
        // Arah nada: -2 turun jauh, -1 turun, 0 sama, 1 naik, 2 naik jauh
        var previous = lastPitch
        val moves = pitches.map { p ->
            val diff = if (previous.isNaN()) 0f else p - previous
            previous = p
            when {
                diff >= 7f -> 2
                diff >= 1f -> 1
                diff <= -7f -> -2
                diff <= -1f -> -1
                else -> 0
            }
        }
        lastPitch = previous

        val signature = entries.indices.joinToString(",") { i ->
            val step = ((entries[i].key - barStart) / (beatMs / 4)).roundToInt()
            "$step:${moves[i]}:${entries[i].value.size > 1}"
        }
        val lanes = memory.getOrPut(signature) {
            var current = lane
            IntArray(entries.size) { i ->
                current = (current + moves[i]).coerceIn(0, 3)
                current
            }
        }

        entries.forEachIndexed { i, (time, group) ->
            lane = lanes[i]
            // Jeda napas di ketukan terakhir tiap 4 bar
            val breathing = relaxed && Math.floorMod(bar, 4) == 3 && time - barStart >= beatMs * 3
            // Selama menahan not, jari lain dibiarkan (kecuali Expert)
            val holding = !expert && busyUntil.any { time < it + 120L }
            if (breathing || holding) return@forEachIndexed

            val second = if (lane + 2 <= 3) lane + 2 else lane - 2
            val wanted = if (group.size > 1) listOf(lane, second) else listOf(lane)
            val hold = group.any { it.type == NoteType.HOLD }
            val end = if (hold) group.maxOf { it.endTimeMs } else time
            for (target in wanted) {
                if (time < busyUntil[target] + 80L) continue
                val type = when {
                    hold -> NoteType.HOLD
                    target == 0 -> NoteType.LEFT
                    target == 3 -> NoteType.RIGHT
                    else -> NoteType.BOTH
                }
                out.add(ChartNote(id++, time, end, type, target))
                if (hold) busyUntil[target] = end
            }
        }
    }
    return out
}

/** Perkiraan nada (nomor MIDI) sesaat setelah not dipetik, dicari di rentang E3 sampai A5. */
private fun pitchAt(pcm: FloatArray, timeMs: Long): Float {
    val rate = AudioChartAnalyzer.TARGET_SAMPLE_RATE
    val start = ((timeMs + 20L) * rate / 1000L).toInt().coerceIn(0, pcm.size)
    val count = minOf(4096, pcm.size - start)
    var weighted = 0.0
    var total = 0.0
    for (midi in 52..81) {
        val freq = 440.0 * 2.0.pow((midi - 69) / 12.0)
        val coeff = 2.0 * cos(2.0 * PI * freq / rate)
        var s1 = 0.0
        var s2 = 0.0
        for (i in 0 until count) {
            val s = pcm[start + i] + coeff * s1 - s2
            s2 = s1
            s1 = s
        }
        val power = (s1 * s1 + s2 * s2 - coeff * s1 * s2).coerceAtLeast(0.0)
        // Pangkat dua: nada yang paling menonjol lebih menentukan
        weighted += midi * power * power
        total += power * power
    }
    return if (total > 0.0) (weighted / total).toFloat() else 60f
}
