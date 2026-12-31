package com.example.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.ChartNote
import com.example.model.Difficulty
import com.example.model.NoteType
import com.example.model.SongChart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class AnalyzedAudio(
    val chart: SongChart,
    val playbackUri: Uri,
)

/**
 * Offline on-device audio analyzer (MediaExtractor + MediaCodec + Radix-2 FFT spectral flux).
 * - Every note lands on real audio onsets / quantized beats (never random).
 * - Detects true sustained hold notes (stable energy > 400 ms after onset).
 * - Sparse in quiet verses, denser in loud choruses.
 * - Strict rules per difficulty & control mode (Santai 600ms no doubles, Normal 400ms, Gila 250ms touch / 350ms blink).
 * - Extracts strong accent timestamps for Metal Storm lightning strikes.
 */
object AudioChartAnalyzer {
    const val TARGET_SAMPLE_RATE = 22050
    private const val FFT_SIZE = 1024
    private const val HOP_SIZE = 512 // ~23.2 ms per frame
    private const val MAX_ANALYZE_SECONDS = 600

    private val SUPPORTED_EXTENSIONS = setOf("mp3", "wav", "m4a", "aac", "ogg", "flac", "opus")
    private val SUPPORTED_MIME_KEYWORDS = listOf("mpeg", "mp3", "wav", "x-wav", "mp4", "m4a", "aac", "ogg", "flac", "opus", "vorbis")

    suspend fun analyzeUri(
        context: Context,
        uri: Uri,
        difficulty: Difficulty,
        isBlinkMode: Boolean,
        onProgress: (Float, String) -> Unit,
    ): Result<AnalyzedAudio> = withContext(Dispatchers.IO) {
        runCatching {
            val rawFileName = queryDisplayName(context, uri)
            val ext = rawFileName.substringAfterLast('.', "").lowercase()
            val mime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
            val supportedByExt = ext.isNotEmpty() && ext in SUPPORTED_EXTENSIONS
            val supportedByMime = SUPPORTED_MIME_KEYWORDS.any { mime.contains(it) }
            if (ext.isNotEmpty() && !supportedByExt && !supportedByMime) {
                throw IllegalStateException(
                    "Format .$ext belum didukung. Pilih file MP3, WAV, M4A, AAC, OGG, FLAC, atau Opus.",
                )
            }

            val displayName = rawFileName
                .substringBeforeLast('.')
                .ifBlank { "Lagu Pilihan" }
                .take(42)

            onProgress(0.08f, "Membuka file audio lokal…")
            val decoded = decodeToMono22k(context, uri) { frac ->
                onProgress(0.08f + frac * 0.44f, "Mendekode audio di perangkat…")
            }

            if (decoded.samples.size < TARGET_SAMPLE_RATE) {
                throw IllegalStateException("File audio terlalu pendek atau tidak terbaca.")
            }

            val durationMs = (decoded.samples.size.toLong() * 1000L) / TARGET_SAMPLE_RATE
            val longWarning = decoded.wasTruncated || durationMs > MAX_ANALYZE_SECONDS * 1000L

            onProgress(0.56f, "Memindai onset, ketukan, & not tahan…")
            val chart = buildChartFromPcm(
                songId = "${uri.hashCode()}_${durationMs}",
                title = displayName,
                pcm = decoded.samples,
                difficulty = difficulty,
                isBlinkMode = isBlinkMode,
                longSongWarning = longWarning,
                onProgress = { frac ->
                    onProgress(0.56f + frac * 0.42f, "Menyusun fretboard Metal Storm…")
                },
            )

            onProgress(1f, "Panggung siap dihantam!")
            AnalyzedAudio(chart = chart, playbackUri = uri)
        }
    }

    /**
     * Synthesized 20-second interactive tutorial WAV played through Media3 ExoPlayer.
     */
    fun createInteractiveTutorial(context: Context, fourLanes: Boolean): AnalyzedAudio {
        val durationSec = 22.0
        val totalSamples = (TARGET_SAMPLE_RATE * durationSec).toInt()
        val pcm = FloatArray(totalSamples)
        val bpm = 100.0
        val beatSec = 60.0 / bpm

        var b = 0
        while (b * beatSec < durationSec - 0.5) {
            val startIdx = (b * beatSec * TARGET_SAMPLE_RATE).toInt()
            // Punchy rock kick
            val kickLen = (0.20 * TARGET_SAMPLE_RATE).toInt()
            for (i in 0 until kickLen) {
                val pos = startIdx + i
                if (pos >= totalSamples) break
                val t = i.toDouble() / TARGET_SAMPLE_RATE
                val freq = 155.0 * Math.exp(-t * 19.0) + 46.0
                val env = Math.exp(-t * 10.5)
                pcm[pos] += (sin(2.0 * PI * freq * t) * env * 0.48).toFloat()
            }
            // Power-chord-like grit pluck
            val noteFreq = when (b % 8) {
                0, 4 -> 164.81 // E3
                1, 5 -> 196.00 // G3
                2, 6 -> 220.00 // A3
                else -> 246.94 // B3
            }
            val pluckLen = (0.44 * TARGET_SAMPLE_RATE).toInt()
            for (i in 0 until pluckLen) {
                val pos = startIdx + i
                if (pos >= totalSamples) break
                val t = i.toDouble() / TARGET_SAMPLE_RATE
                val env = Math.exp(-t * 4.5)
                val tone = sin(2.0 * PI * noteFreq * t) * 0.55 +
                    sin(2.0 * PI * noteFreq * 1.5 * t) * 0.32 +
                    sin(2.0 * PI * noteFreq * 2.0 * t) * 0.18
                pcm[pos] += (tone * env * 0.25).toFloat()
            }
            b++
        }

        val maxAbs = pcm.maxOfOrNull { abs(it) }?.coerceAtLeast(0.01f) ?: 1f
        val norm = 0.85f / maxAbs
        for (i in pcm.indices) pcm[i] *= norm

        val notes = listOf(
            ChartNote(1, 3600L, 3600L, NoteType.LEFT, 0),
            ChartNote(2, 4800L, 4800L, NoteType.LEFT, 0),
            ChartNote(3, 6300L, 6300L, NoteType.RIGHT, 2),
            ChartNote(4, 7500L, 7500L, NoteType.RIGHT, 2),
            ChartNote(5, 9000L, 9000L, NoteType.BOTH, 1),
            ChartNote(6, 10200L, 10200L, NoteType.BOTH, 1),
            ChartNote(7, 11600L, 12900L, NoteType.HOLD, 0),
            ChartNote(8, 13900L, 15100L, NoteType.HOLD, 2),
            ChartNote(9, 16200L, 16200L, NoteType.FIREFLY, 1),
            ChartNote(10, 17800L, 17800L, NoteType.LEFT, 0),
            ChartNote(11, 18700L, 18700L, NoteType.RIGHT, 2),
            ChartNote(12, 19600L, 20500L, NoteType.HOLD, 1),
        )

        val bassEnvelope = computeBassEnvelope(pcm)
        val wavFile = File(context.cacheDir, "elflow_tutorial_20s.wav")
        writeMonoWav(wavFile, pcm, TARGET_SAMPLE_RATE)

        return AnalyzedAudio(
            chart = SongChart(
                id = "elflow_tutorial_20s",
                title = "Tutorial Badai",
                durationMs = 22_000L,
                bpm = 100,
                beatOffsetMs = 0L,
                difficulty = Difficulty.SANTAI,
                isTutorial = true,
                notes = if (fourLanes) toFourLanes(notes, 600.0) else notes,
                lanes = if (fourLanes) 4 else 3,
                bassEnvelope = bassEnvelope,
                lightningTimesMs = longArrayOf(9000L, 16200L, 19600L),
            ),
            playbackUri = Uri.fromFile(wavFile),
        )
    }

    private fun writeMonoWav(file: File, samples: FloatArray, sampleRate: Int) {
        val dataSize = samples.size * 2
        val byteBuf = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)
        byteBuf.put("RIFF".toByteArray())
        byteBuf.putInt(36 + dataSize)
        byteBuf.put("WAVE".toByteArray())
        byteBuf.put("fmt ".toByteArray())
        byteBuf.putInt(16)
        byteBuf.putShort(1)
        byteBuf.putShort(1)
        byteBuf.putInt(sampleRate)
        byteBuf.putInt(sampleRate * 2)
        byteBuf.putShort(2)
        byteBuf.putShort(16)
        byteBuf.put("data".toByteArray())
        byteBuf.putInt(dataSize)
        for (s in samples) {
            byteBuf.putShort((s * 32767f).toInt().coerceIn(-32768, 32767).toShort())
        }
        file.writeBytes(byteBuf.array())
    }

    private data class DecodedPcm(val samples: FloatArray, val wasTruncated: Boolean)

    private fun decodeToMono22k(
        context: Context,
        uri: Uri,
        onProgress: (Float) -> Unit,
    ): DecodedPcm {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
        } catch (err: Exception) {
            val wav = tryDecodeWavFallback(context, uri)
            if (wav != null) return wav
            throw IllegalStateException("Format audio tidak didukung atau file rusak/ber-DRM.")
        }

        var audioTrackIdx = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) {
                audioTrackIdx = i
                format = f
                break
            }
        }
        if (audioTrackIdx < 0 || format == null) {
            extractor.release()
            throw IllegalStateException("Tidak ada jalur audio di file ini.")
        }

        val mime = format.getString(MediaFormat.KEY_MIME)
            ?: throw IllegalStateException("Codec audio tidak dikenal.")
        val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
            format.getLong(MediaFormat.KEY_DURATION)
        } else 0L
        val maxSamplesCap = TARGET_SAMPLE_RATE * 660
        val wasTruncated = durationUs > 660_000_000L

        extractor.selectTrack(audioTrackIdx)
        val codec = try {
            MediaCodec.createDecoderByType(mime)
        } catch (err: Exception) {
            extractor.release()
            val wav = tryDecodeWavFallback(context, uri)
            if (wav != null) return wav
            throw IllegalStateException("Codec $mime tidak didukung. Pilih MP3, WAV, M4A, AAC, OGG, FLAC, atau Opus.")
        }

        codec.configure(format, null, null, 0)
        codec.start()

        val outputChunk = FloatChunkCollector(
            initialCapacity = if (durationUs > 0L) {
                ((durationUs / 1_000_000.0) * TARGET_SAMPLE_RATE).toInt().coerceIn(22050, maxSamplesCap)
            } else TARGET_SAMPLE_RATE * 180,
            maxSamples = maxSamplesCap,
        )

        var inputChannels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
            format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
        } else 1
        var inputSampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
            format.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
        } else TARGET_SAMPLE_RATE
        var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT
        var resamplePos = 0.0

        val bufferInfo = MediaCodec.BufferInfo()
        var sawInputEos = false
        var sawOutputEos = false

        try {
            while (!sawOutputEos && outputChunk.size < maxSamplesCap) {
                if (!sawInputEos) {
                    val inIdx = codec.dequeueInputBuffer(8000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                sawInputEos = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 8000)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            inputChannels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            inputSampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            pcmEncoding = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val monoBuf = decodeBufferToMono(outBuf, inputChannels, pcmEncoding)
                            val ratio = inputSampleRate.toDouble() / TARGET_SAMPLE_RATE.toDouble()
                            while (resamplePos < monoBuf.size && outputChunk.size < maxSamplesCap) {
                                val idx = resamplePos.toInt()
                                val frac = (resamplePos - idx).toFloat()
                                val s0 = monoBuf[idx]
                                val s1 = if (idx + 1 < monoBuf.size) monoBuf[idx + 1] else s0
                                outputChunk.add(s0 + (s1 - s0) * frac)
                                resamplePos += ratio
                            }
                            resamplePos -= monoBuf.size
                            if (resamplePos < 0.0) resamplePos = 0.0
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if (durationUs > 0L) {
                            onProgress((bufferInfo.presentationTimeUs.toFloat() / durationUs).coerceIn(0f, 1f))
                        }
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            sawOutputEos = true
                        }
                    }
                }
            }
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            runCatching { extractor.release() }
        }

        return DecodedPcm(outputChunk.toArray(), wasTruncated)
    }

    private fun decodeBufferToMono(buf: ByteBuffer, channels: Int, pcmEncoding: Int): FloatArray {
        val dup = buf.slice().order(ByteOrder.LITTLE_ENDIAN)
        return if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
            val frames = (dup.remaining() / 4) / channels
            FloatArray(frames) {
                var sum = 0f
                for (c in 0 until channels) sum += dup.float
                (sum / channels).coerceIn(-1f, 1f)
            }
        } else {
            val frames = (dup.remaining() / 2) / channels
            FloatArray(frames) {
                var sum = 0f
                for (c in 0 until channels) sum += dup.short / 32768f
                (sum / channels).coerceIn(-1f, 1f)
            }
        }
    }

    private fun tryDecodeWavFallback(context: Context, uri: Uri): DecodedPcm? {
        return runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(16384)
                var read: Int
                while (input.read(buf).also { read = it } != -1) out.write(buf, 0, read)
                out.toByteArray()
            } ?: return null

            if (bytes.size < 44 || String(bytes, 0, 4) != "RIFF") return null
            val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val channels = bb.getShort(22).toInt().coerceAtLeast(1)
            val sampleRate = bb.getInt(24).coerceAtLeast(8000)
            if (bb.getShort(34).toInt() != 16) return null

            var offset = 12
            var dataStart = 44
            var dataLen = bytes.size - 44
            while (offset + 8 < bytes.size) {
                val id = String(bytes, offset, 4)
                val sz = bb.getInt(offset + 4)
                if (id == "data") {
                    dataStart = offset + 8
                    dataLen = sz.coerceAtMost(bytes.size - dataStart)
                    break
                }
                offset += 8 + sz.coerceAtLeast(0)
            }
            val totalFrames = dataLen / (2 * channels)
            val mono = FloatArray(totalFrames)
            bb.position(dataStart)
            for (i in 0 until totalFrames) {
                var sum = 0f
                for (c in 0 until channels) sum += bb.short / 32768f
                mono[i] = sum / channels
            }
            val ratio = sampleRate.toDouble() / TARGET_SAMPLE_RATE.toDouble()
            val outLen = (mono.size / ratio).toInt().coerceAtMost(TARGET_SAMPLE_RATE * 660)
            val resampled = FloatArray(outLen) { i ->
                val p = i * ratio
                val idx = p.toInt().coerceAtMost(mono.lastIndex)
                val f = (p - idx).toFloat()
                val s1 = if (idx + 1 < mono.size) mono[idx + 1] else mono[idx]
                mono[idx] + (s1 - mono[idx]) * f
            }
            DecodedPcm(resampled, false)
        }.getOrNull()
    }

    private fun buildChartFromPcm(
        songId: String,
        title: String,
        pcm: FloatArray,
        difficulty: Difficulty,
        isBlinkMode: Boolean,
        longSongWarning: Boolean,
        onProgress: (Float) -> Unit,
    ): SongChart {
        val durationMs = (pcm.size.toLong() * 1000L) / TARGET_SAMPLE_RATE
        val frameCount = ((pcm.size - FFT_SIZE).coerceAtLeast(0) / HOP_SIZE) + 1
        val frameMs = (HOP_SIZE * 1000.0) / TARGET_SAMPLE_RATE.toDouble()
        val hann = FloatArray(FFT_SIZE) { i -> (0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))).toFloat() }

        val freqPerBin = TARGET_SAMPLE_RATE.toFloat() / FFT_SIZE.toFloat()
        val bassStart = (40f / freqPerBin).toInt().coerceAtLeast(1)
        val bassEnd = (220f / freqPerBin).toInt().coerceAtLeast(bassStart + 1)
        val midStart = (220f / freqPerBin).toInt()
        val midEnd = (4500f / freqPerBin).toInt().coerceAtMost(FFT_SIZE / 2 - 1)

        val bassFlux = FloatArray(frameCount)
        val midFlux = FloatArray(frameCount)
        val frameEnergy = FloatArray(frameCount)
        val prevMag = FloatArray(FFT_SIZE / 2)
        val real = FloatArray(FFT_SIZE)
        val imag = FloatArray(FFT_SIZE)

        for (f in 0 until frameCount) {
            val offset = f * HOP_SIZE
            var rmsSum = 0f
            for (i in 0 until FFT_SIZE) {
                val sample = if (offset + i < pcm.size) pcm[offset + i] else 0f
                rmsSum += sample * sample
                real[i] = sample * hann[i]
                imag[i] = 0f
            }
            frameEnergy[f] = sqrt(rmsSum / FFT_SIZE)
            fft(real, imag)

            var bf = 0f
            var mf = 0f
            for (k in bassStart until FFT_SIZE / 2) {
                val mag = sqrt(real[k] * real[k] + imag[k] * imag[k])
                val diff = mag - prevMag[k]
                if (diff > 0f) {
                    if (k <= bassEnd) bf += diff
                    else if (k in midStart..midEnd) mf += diff
                }
                prevMag[k] = mag
            }
            bassFlux[f] = bf
            midFlux[f] = mf

            if (f % 150 == 0 && frameCount > 0) {
                onProgress(0.1f + (f.toFloat() / frameCount) * 0.65f)
            }
        }

        val totalFlux = FloatArray(frameCount) { bassFlux[it] * 1.15f + midFlux[it] }
        val minPeakFrames = when (difficulty) {
            Difficulty.SANTAI -> 18
            Difficulty.NORMAL -> 12
            Difficulty.GILA -> if (isBlinkMode) 8 else 7
            Difficulty.EXPERT -> if (isBlinkMode) 6 else 4
        }
        val bassPeakFrames = pickOnsetPeaks(bassFlux, thresholdMult = 1.40f, minGapFrames = minPeakFrames)
        val midPeakFrames = pickOnsetPeaks(midFlux, thresholdMult = 1.46f, minGapFrames = minPeakFrames)
        val allPeaks = pickOnsetPeaks(totalFlux, thresholdMult = 1.32f, minGapFrames = 8)

        val (bpm, beatOffsetMs) = estimateBpmAndOffset(allPeaks)
        val beatMs = 60_000.0 / bpm.toDouble()
        // Santai: main beats only; Normal: beat + half-beat; Gila: detailed onset quantized to quarter-beat
        val subdivMs = when (difficulty) {
            Difficulty.SANTAI -> beatMs
            Difficulty.NORMAL -> beatMs / 2.0
            Difficulty.GILA, Difficulty.EXPERT -> beatMs / 4.0
        }

        val avgSongEnergy = frameEnergy.average().toFloat().coerceAtLeast(0.01f)
        val maxSongEnergy = frameEnergy.maxOrNull()?.coerceAtLeast(0.05f) ?: 1f

        // Detect strong accent timestamps for Metal Storm lightning bolts (spaced >= 1100 ms)
        val lightningList = mutableListOf<Long>()
        var lastBoltMs = -2000L
        val strongFluxThresh = (totalFlux.maxOrNull() ?: 1f) * 0.56f
        for (fIdx in allPeaks) {
            val tMs = (fIdx * frameMs).toLong()
            if (totalFlux[fIdx] >= strongFluxThresh && tMs - lastBoltMs >= 1100L) {
                lightningList.add(tMs)
                lastBoltMs = tMs
            }
        }

        data class Candidate(
            val timeMs: Long,
            val bassStrength: Float,
            val midStrength: Float,
            val holdDurationMs: Long,
            val sectionLoudness: Float,
        )

        fun measureHoldDurationMs(startFrame: Int): Long {
            val onsetE = frameEnergy.getOrElse(startFrame) { 0f }
            val sustainFloor = maxOf(avgSongEnergy * 0.68f, onsetE * 0.52f)
            var endF = startFrame
            val maxFrames = ((if (isBlinkMode) difficulty.maxHoldMsBlink else 2800L) / frameMs).toInt()
            for (k in startFrame + 1 until (startFrame + maxFrames).coerceAtMost(frameCount)) {
                if (frameEnergy[k] >= sustainFloor) {
                    endF = k
                } else {
                    break
                }
            }
            val durMs = ((endF - startFrame) * frameMs).toLong()
            // Strict rule B: energy must stay stable > 0.4s (400 ms) after onset to become a HOLD note!
            return if (durMs >= 420L) durMs else 0L
        }

        fun localLoudness(frameIdx: Int): Float {
            val s = (frameIdx - 60).coerceAtLeast(0)
            val e = (frameIdx + 60).coerceAtMost(frameCount - 1)
            var sum = 0f
            for (i in s..e) sum += frameEnergy[i]
            return ((sum / (e - s + 1)) / maxSongEnergy).coerceIn(0f, 1f)
        }

        val merged = mutableMapOf<Long, Triple<Float, Float, Int>>()

        // Not ditaruh tepat di hentakan aslinya, bukan dipaksa ke grid BPM perkiraan.
        // Flux memuncak saat hentakan berada di sekitar 60% jendela FFT, jadi dikompensasi.
        val windowLagMs = FFT_SIZE * 0.6 * 1000.0 / TARGET_SAMPLE_RATE
        fun quantize(frameIdx: Int): Long {
            val t = (frameIdx * frameMs + windowLagMs).toLong()
                .coerceIn(800L, (durationMs - 600L).coerceAtLeast(800L))
            // Bass dan mid dari hentakan yang sama digabung jadi satu not
            return merged.keys.firstOrNull { abs(it - t) <= 45L } ?: t
        }

        bassPeakFrames.forEach { fIdx ->
            val q = quantize(fIdx)
            val prev = merged[q] ?: Triple(0f, 0f, fIdx)
            merged[q] = Triple(prev.first + bassFlux[fIdx], prev.second, fIdx)
        }
        midPeakFrames.forEach { fIdx ->
            val q = quantize(fIdx)
            val prev = merged[q] ?: Triple(0f, 0f, fIdx)
            merged[q] = Triple(prev.first, prev.second + midFlux[fIdx], fIdx)
        }

        // Isi bagian kosong (mis. intro gitar pelan) dengan onset yang lebih lemah
        val strongTimes = merged.keys.toList()
        pickOnsetPeaks(midFlux, thresholdMult = if (isBlinkMode) 1.10f else 1.03f, minGapFrames = minPeakFrames).forEach { fIdx ->
            val q = quantize(fIdx)
            val audible = frameEnergy[fIdx] > avgSongEnergy * 0.06f
            if (audible && strongTimes.none { abs(it - q) < beatMs * (if (isBlinkMode) 2.0 else 0.8) }) {
                merged[q] = Triple(0f, midFlux[fIdx], fIdx)
            }
        }

        // Gila/Expert: ambil juga onset yang lebih halus (double kick, riff cepat).
        // Tetap dari onset asli lagu, jadi not tetap menempel pada musik.
        if (difficulty == Difficulty.GILA || difficulty == Difficulty.EXPERT) {
            val mult = if (difficulty == Difficulty.EXPERT) 1.02f else 1.18f
            val spacing = difficulty.minGapTouchMs * 3 / 4
            for ((flux, isBass) in listOf(bassFlux to true, midFlux to false)) {
                pickOnsetPeaks(flux, thresholdMult = mult, minGapFrames = minPeakFrames).forEach { fIdx ->
                    val q = quantize(fIdx)
                    if (frameEnergy[fIdx] > avgSongEnergy * (if (difficulty == Difficulty.EXPERT) 0.2f else 0.35f) && merged.keys.none { abs(it - q) < spacing }) {
                        merged[q] = Triple(if (isBass) flux[fIdx] else 0f, if (isBass) 0f else flux[fIdx], fIdx)
                    }
                }
            }
        }

        val candidates = merged.keys.sorted().map { tMs ->
            val (bs, ms, fIdx) = merged[tMs]!!
            Candidate(
                timeMs = tMs,
                bassStrength = bs,
                midStrength = ms,
                holdDurationMs = measureHoldDurationMs(fIdx),
                sectionLoudness = localLoudness(fIdx),
            )
        }

        val minGapMs = if (isBlinkMode) difficulty.minGapBlinkMs else difficulty.minGapTouchMs * 7 / 10

        val notes = mutableListOf<ChartNote>()
        var lastNoteStartMs = -minGapMs
        var lastHoldEndByLane = LongArray(3) { -1L }
        var noteId = 1
        var countSinceFirefly = 0
        var countSinceChord = 0
        var chordIndex = 0
        val dense = difficulty == Difficulty.GILA || difficulty == Difficulty.EXPERT
        val chordEvery = when (difficulty) {
            Difficulty.EXPERT -> if (isBlinkMode) 4 else 3
            Difficulty.GILA -> 6
            else -> 12
        }

        var holdIndex = 0
        var lastTapLane = -1
        var runDir = 1
        var sameLaneCount = 0
        // Pola lajur mode Sentuh: ganti tiap 2 bar supaya tidak monoton
        val patterns = if (difficulty == Difficulty.EXPERT) {
            listOf(intArrayOf(0, 1, 2, 0, 2, 1), intArrayOf(2, 0, 1, 2, 1, 0), intArrayOf(0, 2, 1, 2, 0, 1))
        } else {
            listOf(intArrayOf(0, 1, 2, 1), intArrayOf(0, 0, 2, 2), intArrayOf(2, 1, 0, 1), intArrayOf(0, 2, 1, 1))
        }
        var tapStep = 0

        // Not baru muncul setelah lagunya benar-benar masuk (intro sunyi/pelan dilewati),
        // minimal 3 detik supaya pemain sempat siap, maksimal 15 detik.
        val window = (1000.0 / frameMs).toInt().coerceAtLeast(1)
        var introFrame = 0
        var rolling = 0f
        for (i in 0 until frameCount) {
            rolling += frameEnergy[i]
            if (i >= window) rolling -= frameEnergy[i - window]
            if (i >= window && rolling / window >= avgSongEnergy * 0.12f) {
                introFrame = i - window / 2
                break
            }
        }
        val firstNoteMs = (introFrame * frameMs).toLong()
            .coerceIn(1500L, 15_000L) // intro gitar atau piano pelan ikut dimainkan
            .coerceAtMost(durationMs / 3)

        for (cand in candidates) {
            if (cand.timeMs < firstNoteMs || cand.timeMs > durationMs - 800L) continue
            val near = candidates.filter { abs(it.timeMs - cand.timeMs) <= 4000L }
            val nb = cand.bassStrength / near.maxOf { it.bassStrength }.coerceAtLeast(0.01f)
            val nm = cand.midStrength / near.maxOf { it.midStrength }.coerceAtLeast(0.01f)
            val strength = (nb + nm) * 0.5f

            // Quiet sections stay sparse, chorus/loud sections get denser!
            val sectionMinStrength = when {
                cand.sectionLoudness < 0.30f -> 0.15f
                cand.sectionLoudness < 0.58f -> 0.18f
                else -> 0.12f
            }
            if (strength < (if (isBlinkMode) sectionMinStrength else sectionMinStrength * 0.45f) && !dense) continue

            // Respect minimum gap (Santai 600ms, Normal 400ms, Gila 250ms touch / 350ms blink)
            if (cand.timeMs - lastNoteStartMs < minGapMs) continue
            // Jangan sampai not lemah menggeser aksen kuat yang datang tepat sesudahnya
            val power = cand.bassStrength + cand.midStrength
            if (candidates.any {
                    it.timeMs > cand.timeMs && it.timeMs - cand.timeMs < minGapMs &&
                        it.bassStrength + it.midStrength > power * 1.5f
                }
            ) continue

            // In Gila mode allow tapping another lane while holding a long note!
            val freeLanes = (0..2).filter { cand.timeMs >= lastHoldEndByLane[it] - 40L }
            if (freeLanes.isEmpty()) continue
            val holding = freeLanes.size < 3
            if (holding && !dense) continue

            countSinceFirefly++
            countSinceChord++

            // Chord: Normal dua sisi, Gila semua pasangan, Expert bisa tiga lajur di aksen terkuat
            val chordLanes = when {
                difficulty == Difficulty.EXPERT && strength > 0.75f -> listOf(0, 1, 2)
                dense -> listOf(listOf(0, 2), listOf(0, 1), listOf(1, 2))[chordIndex % 3]
                else -> listOf(0, 2)
            }
            val chordReady = !holding && difficulty.allowDoubles && countSinceChord >= chordEvery &&
                nb > 0.50f && nm > 0.45f && cand.sectionLoudness > 0.45f
            val canHold = !holding && cand.holdDurationMs >= 420L &&
                (difficulty != Difficulty.SANTAI || noteId % 5 == 0)

            val lane: Int
            val type: NoteType
            val endMs: Long

            when {
                countSinceFirefly >= 16 && strength > 0.58f -> {
                    type = NoteType.FIREFLY
                    lane = 1
                    endMs = cand.timeMs
                    countSinceFirefly = 0
                }
                // Hold ganda (Expert bisa tiga lajur) pada nada panjang
                !isBlinkMode && !holding && difficulty.allowDoubles && cand.holdDurationMs >= 420L &&
                    countSinceChord >= chordEvery / 2 && strength > 0.4f && cand.sectionLoudness > 0.45f -> {
                    countSinceChord = 0
                    chordIndex++
                    val holdEnd = (cand.timeMs + cand.holdDurationMs.coerceAtMost(1800L)).coerceAtMost(durationMs - 400L)
                    for (l in chordLanes) {
                        notes.add(ChartNote(noteId++, cand.timeMs, holdEnd, NoteType.HOLD, l))
                        lastHoldEndByLane[l] = holdEnd
                    }
                    lastNoteStartMs = cand.timeMs
                    continue
                }
                chordReady -> {
                    countSinceChord = 0
                    chordIndex++
                    if (!isBlinkMode) {
                        for (l in chordLanes) {
                            val laneType = when (l) {
                                0 -> NoteType.LEFT
                                2 -> NoteType.RIGHT
                                else -> NoteType.BOTH
                            }
                            notes.add(ChartNote(noteId++, cand.timeMs, cand.timeMs, laneType, l))
                        }
                        lastNoteStartMs = cand.timeMs
                        continue
                    }
                    type = NoteType.BOTH
                    lane = 1
                    endMs = cand.timeMs
                }
                canHold -> {
                    val preferredLane = holdIndex++ % 3 // bergiliran agar semua warna muncul
                    lane = if (preferredLane in freeLanes) preferredLane else freeLanes.first()
                    type = NoteType.HOLD
                    endMs = (cand.timeMs + cand.holdDurationMs.coerceAtMost(1800L)).coerceAtMost(durationMs - 400L)
                    lastHoldEndByLane[lane] = endMs
                }
                else -> {
                    val phrase = (cand.timeMs / (beatMs * 8)).toInt()
                    val pattern = patterns[(phrase + if (nm > nb) 1 else 0) % patterns.size]
                    val preferredLane = when {
                        dense && !isBlinkMode -> pattern[tapStep++ % pattern.size]
                        nb > nm * 1.15f -> 0
                        nm > nb * 1.15f -> 2
                        else -> 1
                    }
                    var picked = if (preferredLane in freeLanes) preferredLane else freeLanes.first()
                    // Rentetan cepat jadi pola tangga, tidak menumpuk di satu lajur
                    if (dense && lastTapLane >= 0 && cand.timeMs - lastNoteStartMs < maxOf(170.0, beatMs * 0.6).toLong()) {
                        if (lastTapLane + runDir !in 0..2) runDir = -runDir
                        val step = lastTapLane + runDir
                        picked = if (step in freeLanes) step else freeLanes.firstOrNull { it != lastTapLane } ?: picked
                    }
                    // Gila/Expert: paling banyak dua not beruntun di lajur yang sama
                    sameLaneCount = if (picked == lastTapLane) sameLaneCount + 1 else 1
                    if (dense && sameLaneCount > 2) {
                        picked = freeLanes.filter { it != lastTapLane }.let { if (it.isEmpty()) picked else it[noteId % it.size] }
                        sameLaneCount = 1
                    }
                    lane = picked
                    lastTapLane = picked
                    type = when (lane) {
                        0 -> NoteType.LEFT
                        2 -> NoteType.RIGHT
                        else -> NoteType.BOTH
                    }
                    endMs = cand.timeMs
                }
            }

            notes.add(ChartNote(noteId++, cand.timeMs, endMs, type, lane))
            lastNoteStartMs = cand.timeMs
        }

        // Only if audio has virtually zero detected flux (e.g. pure sine drone), anchor notes strictly to estimated beat grid
        if (notes.size < 6 && durationMs > 4000L) {
            notes.clear()
            var t = firstNoteMs + beatOffsetMs
            var idx = 0
            while (t < durationMs - 900L) {
                val lane = idx % 3
                val type = when (lane) {
                    0 -> NoteType.LEFT
                    2 -> NoteType.RIGHT
                    else -> NoteType.BOTH
                }
                notes.add(ChartNote(idx + 1, t, t, type, lane))
                t += maxOf(minGapMs, beatMs.toLong())
                idx++
            }
        }

        onProgress(0.95f)
        return SongChart(
            id = songId,
            title = title,
            durationMs = durationMs,
            bpm = bpm,
            beatOffsetMs = beatOffsetMs,
            difficulty = difficulty,
            isTutorial = false,
            notes = if (isBlinkMode) notes else buildTouchChart(pcm, beatMs, beatOffsetMs, difficulty)
                // Audio tanpa hentakan jelas (mis. dengung) tetap memakai susunan lama
                .takeIf { it.size >= 6 } ?: arrangeFourLanes(notes, pcm, beatMs, beatOffsetMs, difficulty),
            lanes = if (isBlinkMode) 3 else 4,
            bassEnvelope = computeBassEnvelope(pcm),
            lightningTimesMs = lightningList.toLongArray(),
            longSongWarning = longSongWarning,
        )
    }

    /**
     * Susun ulang ke 4 lajur dengan pola frasa yang rapi (tangga, zig-zag, bolak-balik).
     * Waktu not tidak diubah, jadi tetap menempel pada hentakan lagu. Akor maksimal 2 not.
     */
    private fun toFourLanes(source: List<ChartNote>, beatMs: Double): List<ChartNote> {
        val patterns = listOf(
            intArrayOf(0, 1, 2, 3), intArrayOf(3, 2, 1, 0), intArrayOf(1, 2, 1, 2),
            intArrayOf(0, 2, 1, 3), intArrayOf(2, 3, 2, 1), intArrayOf(1, 0, 1, 2),
        )
        val pairs = listOf(0 to 1, 2 to 3, 1 to 2, 0 to 3)
        val busyUntil = LongArray(4)
        val out = mutableListOf<ChartNote>()
        var phrase = -1
        var step = 0
        var chord = 0
        var id = 1
        source.groupBy { it.timeMs }.toSortedMap().forEach { (time, group) ->
            val p = (time / (beatMs * 8)).toInt()
            if (p != phrase) {
                phrase = p
                step = 0
            }
            val free = (0..3).filter { time >= busyUntil[it] + 80L }
            if (free.isEmpty()) return@forEach
            val lanes = if (group.size > 1 && free.size > 1) {
                val (a, b) = pairs[chord++ % pairs.size]
                if (a in free && b in free) listOf(a, b) else free.take(2)
            } else {
                val wanted = patterns[phrase % patterns.size][step++ % 4]
                listOf(free.minByOrNull { abs(it - wanted) } ?: free.first())
            }
            val base = group.first()
            val end = group.maxOf { it.endTimeMs }
            val hold = base.type == NoteType.HOLD
            lanes.forEach { lane ->
                val type = when {
                    hold -> NoteType.HOLD
                    lane == 0 -> NoteType.LEFT
                    lane == 3 -> NoteType.RIGHT
                    else -> NoteType.BOTH
                }
                out.add(ChartNote(id++, time, if (hold) end else time, type, lane))
                if (hold) busyUntil[lane] = end
            }
        }
        return out
    }

    private fun pickOnsetPeaks(flux: FloatArray, thresholdMult: Float, minGapFrames: Int): List<Int> {
        val peaks = mutableListOf<Int>()
        val halfWin = 18
        var lastPeak = -minGapFrames
        for (i in 1 until flux.size - 1) {
            val start = (i - halfWin).coerceAtLeast(0)
            val end = (i + halfWin).coerceAtMost(flux.lastIndex)
            var sum = 0f
            for (j in start..end) sum += flux[j]
            val mean = sum / (end - start + 1)
            val threshold = mean * thresholdMult + 0.08f
            val v = flux[i]
            if (v > threshold && v >= flux[i - 1] && v >= flux[i + 1] && i - lastPeak >= minGapFrames) {
                peaks.add(i)
                lastPeak = i
            }
        }
        return peaks
    }

    private fun estimateBpmAndOffset(peakFrames: List<Int>): Pair<Int, Long> {
        if (peakFrames.size < 4) return 112 to 0L
        val frameMs = (HOP_SIZE * 1000.0) / TARGET_SAMPLE_RATE.toDouble()
        val histogram = IntArray(181)
        for (i in peakFrames.indices) {
            for (j in i + 1 until (i + 6).coerceAtMost(peakFrames.size)) {
                val dtMs = (peakFrames[j] - peakFrames[i]) * frameMs
                if (dtMs <= 120.0 || dtMs > 2000.0) continue
                var bpm = 60_000.0 / dtMs
                while (bpm < 72.0) bpm *= 2.0
                while (bpm > 168.0) bpm /= 2.0
                val rounded = bpm.roundToInt().coerceIn(72, 168)
                histogram[rounded] += 2
                if (rounded > 72) histogram[rounded - 1] += 1
                if (rounded < 168) histogram[rounded + 1] += 1
            }
        }
        var bestBpm = 112
        var bestScore = -1
        for (b in 72..168) {
            if (histogram[b] > bestScore) {
                bestScore = histogram[b]
                bestBpm = b
            }
        }
        val beatMs = 60_000.0 / bestBpm.toDouble()
        val offsetMs = (peakFrames.first() * frameMs % beatMs).toLong()
        return bestBpm to offsetMs
    }

    private fun computeBassEnvelope(pcm: FloatArray): FloatArray {
        val binsPerSec = 20
        val step = (TARGET_SAMPLE_RATE / binsPerSec).coerceAtLeast(256)
        val count = (pcm.size / step).coerceAtLeast(1)
        val env = FloatArray(count)
        var maxVal = 0.01f
        var lp = 0f
        for (b in 0 until count) {
            val s = b * step
            var energy = 0f
            for (i in 0 until step) {
                val idx = s + i
                if (idx >= pcm.size) break
                lp += 0.08f * (pcm[idx] - lp)
                energy += lp * lp
            }
            val rms = sqrt(energy / step)
            env[b] = rms
            if (rms > maxVal) maxVal = rms
        }
        val inv = 1f / maxVal
        for (b in env.indices) env[b] = (env[b] * inv).coerceIn(0f, 1f)
        return env
    }

    private fun fft(real: FloatArray, imag: FloatArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenR = cos(ang).toFloat()
            val wLenI = sin(ang).toFloat()
            for (i in 0 until n step len) {
                var wR = 1f
                var wI = 0f
                val half = len shr 1
                for (k in 0 until half) {
                    val uR = real[i + k]
                    val uI = imag[i + k]
                    val vR = real[i + k + half] * wR - imag[i + k + half] * wI
                    val vI = real[i + k + half] * wI + imag[i + k + half] * wR
                    real[i + k] = uR + vR
                    imag[i + k] = uI + vI
                    real[i + k + half] = uR - vR
                    imag[i + k + half] = uI - vI
                    val nextWR = wR * wLenR - wI * wLenI
                    wI = wR * wLenI + wI * wLenR
                    wR = nextWR
                }
            }
            len = len shl 1
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx) ?: "Lagu Pilihan"
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Lagu Pilihan"
    }

    private class FloatChunkCollector(initialCapacity: Int, private val maxSamples: Int) {
        private var data = FloatArray(initialCapacity.coerceAtLeast(4096))
        var size = 0
            private set

        fun add(value: Float) {
            if (size >= maxSamples) return
            if (size >= data.size) {
                data = data.copyOf((data.size * 3 / 2).coerceAtMost(maxSamples))
            }
            data[size++] = value
        }

        fun toArray(): FloatArray = data.copyOf(size)
    }
}
