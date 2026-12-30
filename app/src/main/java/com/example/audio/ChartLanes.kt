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
    // Jarak terdekat antar hentakan, supaya Gila dan Expert cepat tapi masih terbaca
    val minGap = when (difficulty) {
        Difficulty.EXPERT -> 120L
        Difficulty.GILA -> 160L
        else -> 0L
    }
    var lastTime = -10_000L
    var lastChord = -10_000L
    val relaxed = difficulty == Difficulty.SANTAI || difficulty == Difficulty.NORMAL
    val barMs = beatMs * 4
    val dense = difficulty == Difficulty.GILA || difficulty == Difficulty.EXPERT
    val bars = densify(source, beatMs, difficulty).groupBy { it.timeMs }.toSortedMap().entries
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
            val holding = busyUntil.any { time < it + 120L }
            if (breathing || holding || time - lastTime < minGap) return@forEachIndexed

            // Not cepat hanya boleh pindah satu lajur dari not sebelumnya
            val previousLane = out.lastOrNull()?.lane
            if (previousLane != null && time - lastTime < beatMs * 0.75) {
                lane = lane.coerceIn(previousLane - 1, previousLane + 1).coerceIn(0, 3)
            }

            val second = if (lane + 2 <= 3) lane + 2 else lane - 2
            val hold = group.any { it.type == NoteType.HOLD }
            val end = if (hold) group.maxOf { it.endTimeMs } else time
            // Akor hanya di ketukan, paling sering sekali tiap dua ketukan
            val offBeat = Math.floorMod(time - barStart.toLong(), beatMs.toLong().coerceAtLeast(1L))
            val onBeat = offBeat < 70L || offBeat > beatMs - 70.0
            val chord = group.size > 1 && onBeat && time - lastChord >= beatMs * (if (dense) 0.9 else 2.0)
            if (chord) lastChord = time
            // Bagian dua jari: deretan not kembar di lajur tetap, seperti game gitar
            val part = Math.floorMod(bar, 4)
            val twin = !hold && time - lastTime >= 180L &&
                ((difficulty == Difficulty.EXPERT && (part == 1 || part == 2)) ||
                    (difficulty == Difficulty.GILA && part == 2))
            lastTime = time
            val wanted = when {
                twin -> listOf(listOf(0, 2), listOf(1, 3), listOf(0, 3))[Math.floorMod(bar, 3)]
                chord -> listOf(lane, second)
                else -> listOf(lane)
            }
            if (twin) lane = wanted.first()
            for (target in wanted) {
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

/**
 * Gila dan Expert: isi sela kosong dengan not di setengah ketukan, dan jadikan
 * not tahan yang pendek sebagai ketukan biasa. Sela panjang (lagu diam) dibiarkan.
 */
private fun densify(source: List<ChartNote>, beatMs: Double, difficulty: Difficulty): List<ChartNote> {
    if (difficulty != Difficulty.GILA && difficulty != Difficulty.EXPERT) return source
    val notes = source.map {
        if (it.type == NoteType.HOLD && it.endTimeMs - it.timeMs < 700L) {
            it.copy(type = NoteType.LEFT, endTimeMs = it.timeMs)
        } else it
    }.sortedBy { it.timeMs }
    val minHole = beatMs * (if (difficulty == Difficulty.EXPERT) 0.9 else 1.4)
    val half = (beatMs / 2).toLong().coerceAtLeast(150L)
    val extra = mutableListOf<ChartNote>()
    var busy = 0L
    for (i in 0 until notes.size - 1) {
        busy = maxOf(busy, notes[i].endTimeMs)
        val next = notes[i + 1].timeMs
        val hole = next - busy
        if (hole < minHole || hole > beatMs * 3) continue
        var t = busy + half
        while (t <= next - half * 3 / 4) {
            extra.add(ChartNote(0, t, t, NoteType.LEFT, 0))
            t += half
        }
    }
    return (notes + extra).sortedBy { it.timeMs }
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
