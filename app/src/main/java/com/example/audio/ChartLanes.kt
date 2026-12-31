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
    val full = addOnsets(source, pcm, difficulty, minGap)
    val times = full.map { it.timeMs }.distinct().sorted()
    var lastBigBar = -100
    var lastQuadBar = -100
    val bars = full.groupBy { it.timeMs }.toSortedMap().entries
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
            var hold = group.any { it.type == NoteType.HOLD }
            var end = if (hold) group.maxOf { it.endTimeMs } else time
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
            // Nada panjang di ketukan: tahan 2 jari (Gila) sampai 3-4 jari (Expert)
            val gap = (times.getOrNull(times.binarySearch(time) + 1) ?: (time + 2000L)) - time
            val length = if (dense && onBeat && gap >= 450L && bar - lastBigBar >= 2) {
                minOf(sustainMs(pcm, time), gap - 120L, 2000L)
            } else 0L
            val big = length >= 330L
            if (big) {
                hold = true
                end = time + length
                lastBigBar = bar
            }
            val quad = big && difficulty == Difficulty.EXPERT && bar - lastQuadBar >= 8
            if (quad) lastQuadBar = bar
            val wanted = when {
                quad -> listOf(0, 1, 2, 3)
                big && difficulty == Difficulty.EXPERT -> if (lane < 2) listOf(0, 1, 2) else listOf(1, 2, 3)
                big -> listOf(lane, second)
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
 * Gila dan Expert: tambahkan not dari pukulan asli lagu di tiga rentang suara
 * (rendah: kick/bass, tengah: gitar/piano/vokal, tinggi: snare/simbal).
 * Tidak ada not karangan: bagian yang tidak punya pukulan tetap kosong.
 */
private fun addOnsets(source: List<ChartNote>, pcm: FloatArray, difficulty: Difficulty, minGap: Long): List<ChartNote> {
    if (difficulty != Difficulty.GILA && difficulty != Difficulty.EXPERT) return source
    val notes = source.map {
        if (it.type == NoteType.HOLD && it.endTimeMs - it.timeMs < 700L) {
            it.copy(type = NoteType.LEFT, endTimeMs = it.timeMs)
        } else it
    }
    val rate = AudioChartAnalyzer.TARGET_SAMPLE_RATE
    val hop = 256
    val frames = pcm.size / hop
    if (frames < 4) return notes
    val bands = Array(3) { FloatArray(frames) }
    var low = 0f
    var mid = 0f
    for (f in 0 until frames) {
        for (i in f * hop until (f + 1) * hop) {
            val x = pcm[i]
            low += 0.045f * (x - low)
            mid += 0.5f * (x - mid)
            bands[0][f] += low * low
            bands[1][f] += (mid - low) * (mid - low)
            bands[2][f] += (x - mid) * (x - mid)
        }
        for (b in 0..2) bands[b][f] = kotlin.math.sqrt(bands[b][f] / hop)
    }
    val flux = FloatArray(frames)
    for (b in 0..2) {
        val mean = bands[b].average().toFloat().coerceAtLeast(1e-4f)
        for (f in 2 until frames) flux[f] += (bands[b][f] - bands[b][f - 2]).coerceAtLeast(0f) / mean
    }
    val sensitivity = if (difficulty == Difficulty.EXPERT) 1.35f else 1.7f
    val around = rate / hop / 2 // setengah detik
    val taken = java.util.TreeSet(notes.map { it.timeMs })
    val extra = mutableListOf<ChartNote>()
    var sum = 0f
    for (f in 0 until minOf(around, frames)) sum += flux[f]
    for (f in 0 until frames - 1) {
        if (f + around < frames) sum += flux[f + around]
        if (f - around - 1 >= 0) sum -= flux[f - around - 1]
        val average = sum / (minOf(frames - 1, f + around) - maxOf(0, f - around) + 1)
        val v = flux[f]
        if (f < 1 || v < 0.25f || v < average * sensitivity || v < flux[f - 1] || v < flux[f + 1]) continue
        val time = f.toLong() * hop * 1000L / rate
        if (time < 1500L || time > pcm.size * 1000L / rate - 800L) continue
        val before = taken.floor(time)
        val after = taken.ceiling(time)
        if ((before != null && time - before < minGap) || (after != null && after - time < minGap)) continue
        // Jangan menimpa not tahan yang sudah ada
        if (notes.any { it.type == NoteType.HOLD && time > it.timeMs && time < it.endTimeMs }) continue
        taken.add(time)
        extra.add(ChartNote(0, time, time, NoteType.LEFT, 0))
    }
    return (notes + extra).sortedBy { it.timeMs }
}

/** Berapa lama bunyi setelah [timeMs] masih bertahan cukup keras. */
private fun sustainMs(pcm: FloatArray, timeMs: Long): Long {
    val rate = AudioChartAnalyzer.TARGET_SAMPLE_RATE
    val window = rate / 10
    fun level(index: Int): Float {
        val start = ((timeMs + 20L) * rate / 1000L).toInt() + index * window
        if (start < 0 || start + window > pcm.size) return 0f
        var sum = 0f
        for (i in start until start + window) sum += pcm[i] * pcm[i]
        return kotlin.math.sqrt(sum / window)
    }
    val first = level(0)
    if (first <= 0.01f) return 0L
    var count = 1
    while (count < 20 && level(count) >= first * 0.55f) count++
    return count * 100L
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

// ---------- Chart mode sentuh: satu daftar pukulan asli, tingkat bawah hanya mengurangi ----------

internal data class Onset(val timeMs: Long, val strength: Float)

/** Buang pukulan yang terlalu rapat, yang paling kuat dipertahankan. */
internal fun thinOnsets(source: List<Onset>, minGapMs: Long): List<Onset> {
    val taken = java.util.TreeMap<Long, Onset>()
    for (o in source.sortedByDescending { it.strength }) {
        val before = taken.floorKey(o.timeMs)
        val after = taken.ceilingKey(o.timeMs)
        if (before != null && o.timeMs - before < minGapMs) continue
        if (after != null && after - o.timeMs < minGapMs) continue
        taken[o.timeMs] = o
    }
    return taken.values.toList()
}

private fun detectOnsets(pcm: FloatArray): List<Onset> {
    val rate = AudioChartAnalyzer.TARGET_SAMPLE_RATE
    val hop = 256
    val frames = pcm.size / hop
    if (frames < 4) return emptyList()
    val bands = Array(3) { FloatArray(frames) }
    var low = 0f
    var mid = 0f
    for (f in 0 until frames) {
        for (i in f * hop until (f + 1) * hop) {
            val x = pcm[i]
            low += 0.045f * (x - low)
            mid += 0.5f * (x - mid)
            bands[0][f] += low * low
            bands[1][f] += (mid - low) * (mid - low)
            bands[2][f] += (x - mid) * (x - mid)
        }
        for (b in 0..2) bands[b][f] = kotlin.math.sqrt(bands[b][f] / hop)
    }
    val flux = FloatArray(frames)
    val level = FloatArray(frames) { bands[0][it] + bands[1][it] + bands[2][it] }
    for (b in 0..2) {
        val mean = bands[b].average().toFloat().coerceAtLeast(1e-4f)
        for (f in 2 until frames) flux[f] += (bands[b][f] - bands[b][f - 2]).coerceAtLeast(0f) / mean
    }
    val silence = level.average().toFloat() * 0.08f
    val around = rate / hop / 2
    val endMs = pcm.size * 1000L / rate
    val out = mutableListOf<Onset>()
    for (f in 1 until frames - 1) {
        val v = flux[f]
        if (v < 0.14f || v < flux[f - 1] || v < flux[f + 1] || level[f + 1] < silence) continue
        var sum = 0f
        val from = maxOf(0, f - around)
        val to = minOf(frames - 1, f + around)
        for (i in from..to) sum += flux[i]
        if (v < sum / (to - from + 1) * 1.08f) continue
        val time = f.toLong() * hop * 1000L / rate
        if (time >= 1500L && time <= endMs - 800L) out.add(Onset(time, v))
    }
    return out
}

internal fun buildTouchChart(
    pcm: FloatArray,
    beatMs: Double,
    beatOffsetMs: Long,
    difficulty: Difficulty,
): List<ChartNote> {
    // Bertingkat: setiap level adalah bagian dari level di atasnya
    val expert = thinOnsets(detectOnsets(pcm), 70L)
    val gila = thinOnsets(expert, 150L)
    val normal = thinOnsets(gila, 300L)
    val picked = when (difficulty) {
        Difficulty.EXPERT -> expert
        Difficulty.GILA -> gila
        Difficulty.NORMAL -> normal
        Difficulty.SANTAI -> thinOnsets(normal, 600L)
    }
    if (picked.isEmpty()) return emptyList()

    val strengths = picked.map { it.strength }.sorted()
    val chordShare = when (difficulty) {
        Difficulty.EXPERT -> 0.32f
        Difficulty.GILA -> 0.18f
        Difficulty.NORMAL -> 0.06f
        Difficulty.SANTAI -> 0f
    }
    val chordFloor = if (chordShare == 0f) Float.MAX_VALUE
    else strengths[((strengths.size - 1) * (1f - chordShare)).toInt()]
    val sorted = { q: Float -> strengths[((strengths.size - 1) * q).toInt()] }
    val holdFloor = sorted(0.45f)
    val doubleFloor = sorted(0.70f)
    val tripleFloor = sorted(0.90f)
    val hard = difficulty == Difficulty.EXPERT || difficulty == Difficulty.GILA
    var busyUntil = 0L
    var lastHold = 0L
    val top = if (difficulty == Difficulty.SANTAI) 2 else 3
    val expertTimes = java.util.TreeSet(expert.map { it.timeMs })

    val memory = HashMap<String, IntArray>()
    val out = mutableListOf<ChartNote>()
    var lane = 1
    var direction = 1
    var lastPitch = Float.NaN
    var lastTime = -10_000L
    var id = 1
    val barMs = beatMs * 4
    val bars = picked.indices.groupBy { floor((picked[it].timeMs - beatOffsetMs) / barMs).toInt() }

    for ((bar, indices) in bars.toSortedMap()) {
        val moves = indices.map { i ->
            val pitch = pitchAt(pcm, picked[i].timeMs)
            val diff = if (lastPitch.isNaN()) 0f else pitch - lastPitch
            lastPitch = pitch
            if (diff >= 1f) 1 else if (diff <= -1f) -1 else 0
        }
        val signature = indices.indices.joinToString(",") { n ->
            val step = ((picked[indices[n]].timeMs - beatOffsetMs - bar * barMs) / (beatMs / 4)).roundToInt()
            "$step:${moves[n]}"
        }
        // Bagian lagu yang berulang memakai pola lajur yang sama
        val lanes = memory.getOrPut(signature) {
            var previous = lastTime
            var repeats = 0
            IntArray(indices.size) { n ->
                val time = picked[indices[n]].timeMs
                val fast = time - previous < 220L
                previous = time
                if (moves[n] != 0) direction = moves[n]
                // Expert/Gila: nada datar jadi lompatan dua lajur, tidak diam di tempat
                val jump = hard && !fast && moves[n] == 0
                var next = lane + if (fast) direction else if (jump) direction * 2 else moves[n]
                if (jump && next !in 0..top) {
                    direction = -direction
                    next = lane + direction * 2
                }
                // Rentetan cepat jadi tangga yang memantul di ujung
                if (fast && next !in 0..top) {
                    direction = -direction
                    next = lane + direction
                }
                next = next.coerceIn(0, top)
                repeats = if (next == lane) repeats + 1 else 0
                if (repeats >= 2) {
                    next = if (lane < top) lane + 1 else lane - 1
                    repeats = 0
                }
                lane = next
                next
            }
        }

        indices.forEachIndexed { n, i ->
            val onset = picked[i]
            val time = onset.timeMs
            lane = lanes[n]
            // Masih di dalam not panjang: jangan ditumpuk not lain
            if (time < busyUntil) return@forEachIndexed
            // Nada yang berdengung (jreng / nyiiing) jadi not tahan
            val gap = (expertTimes.higher(time) ?: (time + 3000L)) - time
            val sustain = sustainMs(pcm, time)
            val ringing = sustain >= 500L && onset.strength >= holdFloor && time - lastHold >= barMs * 4
            val overdue = time - lastHold >= barMs * 8 && sustain >= 300L && onset.strength >= doubleFloor
            val quiet = gap >= 550L && sustain >= 400L
            val length = when {
                ringing || overdue -> sustain.coerceIn(700L, 1800L)
                quiet -> minOf(sustain, gap - 150L, 2500L)
                else -> 0L
            }
            val hold = length >= 400L
            if (hold) {
                busyUntil = time + length + 120L
                lastHold = time
            }
            val nextTime = picked.getOrNull(i + 1)?.timeMs ?: Long.MAX_VALUE
            val chord = if (hold) difficulty != Difficulty.SANTAI && onset.strength >= doubleFloor
            else onset.strength >= chordFloor && minOf(time - lastTime, nextTime - time) >= (if (difficulty == Difficulty.EXPERT) 130L else 200L)
            val second = if (lane + 2 <= top) lane + 2 else maxOf(0, lane - 2)
            val triple = hold && difficulty == Difficulty.EXPERT && onset.strength >= tripleFloor
            val targets = when {
                triple -> listOf(lane, second, (0..top).first { it != lane && it != second })
                chord -> listOf(lane, second)
                else -> listOf(lane)
            }
            for (target in targets.distinct()) {
                val type = when {
                    hold -> NoteType.HOLD
                    target == 0 -> NoteType.LEFT
                    target == 3 -> NoteType.RIGHT
                    else -> NoteType.BOTH
                }
                out.add(ChartNote(id++, time, if (hold) time + length else time, type, target))
            }
            lastTime = time
        }
    }
    return out
}
