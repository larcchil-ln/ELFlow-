package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import androidx.media3.common.AudioAttributes as Media3AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Media3 ExoPlayer audio engine synchronized directly with the game clock (`exoPlayer.currentPosition`).
 * Plays user-selected local audio URIs directly via SAF without copying the file.
 */
class AudioPlaybackEngine(context: Context) {
    private val appContext = context.applicationContext
    private var exoPlayer: ExoPlayer? = null
    @Volatile private var currentDurationMs: Long = 0L
    @Volatile private var isFinishedFlag: Boolean = false
    @Volatile private var lastObservedPosMs: Long = 0L
    @Volatile private var lastObservedNano: Long = 0L

    var volume: Float = 1f
        set(value) {
            field = value.coerceIn(0f, 1f)
            exoPlayer?.volume = field
        }

    fun loadUri(uri: Uri, durationMs: Long) {
        stop()
        currentDurationMs = durationMs.coerceAtLeast(1L)
        isFinishedFlag = false
        lastObservedPosMs = 0L
        lastObservedNano = System.nanoTime()

        val player = ensurePlayer()
        player.stop()
        player.clearMediaItems()
        player.setMediaItem(MediaItem.fromUri(uri))
        player.volume = volume
        player.prepare()
    }

    private fun ensurePlayer(): ExoPlayer {
        val existing = exoPlayer
        if (existing != null) return existing
        return ExoPlayer.Builder(appContext)
            .setAudioAttributes(
                Media3AudioAttributes.Builder()
                    .setUsage(C.USAGE_GAME)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .build()
            .also { p ->
                p.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_ENDED) {
                            isFinishedFlag = true
                        }
                    }
                })
                exoPlayer = p
            }
    }

    fun playFromStart() {
        val p = exoPlayer ?: return
        isFinishedFlag = false
        lastObservedPosMs = 0L
        lastObservedNano = System.nanoTime()
        p.seekTo(0L)
        p.volume = volume
        p.playWhenReady = true
        p.play()
    }

    fun pause() {
        val p = exoPlayer ?: return
        lastObservedPosMs = p.currentPosition.coerceAtLeast(0L)
        p.pause()
    }

    fun resume() {
        val p = exoPlayer ?: return
        lastObservedNano = System.nanoTime()
        p.playWhenReady = true
        p.play()
    }

    /**
     * Single source of truth song clock derived directly from Media3 ExoPlayer position
     * with tiny monotonic smoothing between frame polls. Must be called from the main thread.
     */
    fun currentSongTimeMs(): Long {
        val p = exoPlayer ?: return lastObservedPosMs
        val pos = p.currentPosition.coerceAtLeast(0L)
        val nowNano = System.nanoTime()
        if (!p.isPlaying) {
            lastObservedPosMs = pos
            lastObservedNano = nowNano
            return pos
        }
        if (pos != lastObservedPosMs) {
            lastObservedPosMs = pos
            lastObservedNano = nowNano
        }
        val interpMs = ((nowNano - lastObservedNano) / 1_000_000L).coerceIn(0L, 42L)
        val maxDur = if (p.duration > 0L) p.duration else currentDurationMs
        return (lastObservedPosMs + interpMs).coerceIn(0L, maxDur.coerceAtLeast(1L))
    }

    fun isFinished(): Boolean {
        val p = exoPlayer ?: return false
        return isFinishedFlag || (p.duration > 0L && p.currentPosition >= p.duration - 60L)
    }

    fun stop() {
        exoPlayer?.let {
            it.pause()
            it.seekTo(0L)
        }
        isFinishedFlag = false
    }

    fun release() {
        exoPlayer?.release()
        exoPlayer = null
        isFinishedFlag = false
        lastObservedPosMs = 0L
    }
}

/**
 * Lightweight PCM sound synthesizer (zero external audio files) for opening chime,
 * hit feedback, countdown beeps, overdrive shimmer, and latency metronome ticks.
 */
class SoundEffectsPlayer {
    @Volatile var enabled: Boolean = true
        set(value) {
            field = value
            if (!value) {
                stopMenuAmbience()
            } else if (ambienceRequested) {
                startAmbienceThreadIfNeeded()
            }
        }

    private val sampleRate = 22050
    @Volatile private var ambienceRequested: Boolean = false
    @Volatile private var ambienceRunning: Boolean = false
    private var ambienceThread: Thread? = null

    fun playOpeningChord() {
        if (!enabled) return
        playAsync {
            val dur = 1.65
            val out = ShortArray((sampleRate * dur).toInt())
            // Dark rock power-chord shimmer (A1, E2, A2, E3, A3) + distant thunder sweep
            val freqs = doubleArrayOf(110.0, 164.81, 220.0, 329.63, 440.0)
            var rng = 1337
            var lp = 0.0
            for (i in out.indices) {
                val t = i.toDouble() / sampleRate
                var s = 0.0
                for ((idx, f) in freqs.withIndex()) {
                    val delay = idx * 0.055
                    if (t >= delay) {
                        val lt = t - delay
                        val env = (1.0 - exp(-lt * 22.0)) * exp(-lt * 1.85)
                        val wave = sin(2.0 * PI * f * lt) * 0.72 + sin(4.0 * PI * f * lt) * 0.28
                        s += wave * env * 0.14
                    }
                }
                rng = rng * 1664525 + 1013904223
                val noise = ((rng ushr 16) and 0xFFFF) / 32768.0 - 1.0
                lp += (noise - lp) * 0.035
                val rumbleEnv = (1.0 - exp(-t * 4.0)) * exp(-t * 1.55)
                s += lp * rumbleEnv * 0.42
                out[i] = (s * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
            }
            out
        }
    }

    fun playHit(perfect: Boolean) {
        if (!enabled) return
        playAsync {
            val dur = if (perfect) 0.13 else 0.09
            val out = ShortArray((sampleRate * dur).toInt())
            val f0 = if (perfect) 880.0 else 587.33
            val f1 = if (perfect) 1318.5 else 784.0
            for (i in out.indices) {
                val t = i.toDouble() / sampleRate
                val env = exp(-t * (if (perfect) 26.0 else 32.0))
                val s = (sin(2.0 * PI * f0 * t) * 0.55 + sin(2.0 * PI * f1 * t) * 0.35) * env * 0.36
                out[i] = (s * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
            }
            out
        }
    }

    fun playOverdrive() {
        if (!enabled) return
        playAsync {
            val dur = 0.56
            val out = ShortArray((sampleRate * dur).toInt())
            var rng = 4201
            var lp = 0.0
            for (i in out.indices) {
                val t = i.toDouble() / sampleRate
                val freq = 220.0 + t * 980.0
                val env = (1.0 - exp(-t * 34.0)) * exp(-t * 3.8)
                val tone = (sin(2.0 * PI * freq * t) + 0.55 * sin(2.0 * PI * freq * 1.5 * t)) * env * 0.24
                rng = rng * 1664525 + 1013904223
                val noise = ((rng ushr 16) and 0xFFFF) / 32768.0 - 1.0
                lp += (noise - lp) * 0.08
                val crackle = lp * exp(-t * 4.5) * 0.28
                out[i] = ((tone + crackle) * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
            }
            out
        }
    }

    fun playCountdownTick(go: Boolean) {
        if (!enabled) return
        playAsync {
            val dur = if (go) 0.22 else 0.11
            val out = ShortArray((sampleRate * dur).toInt())
            val freq = if (go) 1046.5 else 523.25
            for (i in out.indices) {
                val t = i.toDouble() / sampleRate
                val env = exp(-t * if (go) 14.0 else 28.0)
                val s = sin(2.0 * PI * freq * t) * env * 0.34
                out[i] = (s * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
            }
            out
        }
    }

    fun playMetronomeClick() {
        if (!enabled) return
        playAsync {
            val dur = 0.055
            val out = ShortArray((sampleRate * dur).toInt())
            for (i in out.indices) {
                val t = i.toDouble() / sampleRate
                val env = exp(-t * 60.0)
                val s = sin(2.0 * PI * 980.0 * t) * env * 0.42
                out[i] = (s * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
            }
            out
        }
    }

    /** Sharp woodblock-style tick used in "Uji ritme" mode at each note timestamp. */
    fun playRhythmClick(accent: Boolean = false) {
        if (!enabled) return
        playAsync {
            val dur = 0.042
            val out = ShortArray((sampleRate * dur).toInt())
            val freq = if (accent) 1680.0 else 1320.0
            for (i in out.indices) {
                val t = i.toDouble() / sampleRate
                val env = exp(-t * 95.0)
                val s = (sin(2.0 * PI * freq * t) * 0.7 + sin(2.0 * PI * (freq * 2.1) * t) * 0.3) * env * 0.52
                out[i] = (s * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
            }
            out
        }
    }

    fun playButtonPop() {
        if (!enabled) return
        playAsync {
            val dur = 0.045
            val out = ShortArray((sampleRate * dur).toInt())
            for (i in out.indices) {
                val t = i.toDouble() / sampleRate
                val env = exp(-t * 75.0)
                val freq = 520.0 + t * 2400.0
                val s = sin(2.0 * PI * freq * t) * env * 0.24
                out[i] = (s * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
            }
            out
        }
    }

    /** Soft storm rain + occasional distant thunder rumble for menu screens ONLY. */
    fun startMenuAmbience() {
        ambienceRequested = true
        if (!enabled) return
        startAmbienceThreadIfNeeded()
    }

    fun stopMenuAmbience() {
        ambienceRequested = false
        ambienceRunning = false
        ambienceThread?.interrupt()
        ambienceThread = null
    }

    @Synchronized
    private fun startAmbienceThreadIfNeeded() {
        if (ambienceRunning && ambienceThread?.isAlive == true) return
        ambienceRunning = true
        ambienceThread = thread(start = true, isDaemon = true, name = "ELFlowStormAmbience") {
            var track: AudioTrack? = null
            try {
                val sr = 16000
                val chunkFrames = 2048
                val minBuf = AudioTrack.getMinBufferSize(
                    sr,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(chunkFrames * 4)
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                track.play()

                val buf = ShortArray(chunkFrames)
                var rng = 987654321
                var rainLp = 0.0
                var rainHp = 0.0
                var thunderLp = 0.0
                var sampleIdx = 0L
                var nextThunderAt = (sr * 3.8).toLong()
                var thunderStart = -1L

                while (ambienceRunning && ambienceRequested && enabled) {
                    for (i in 0 until chunkFrames) {
                        rng = rng * 1664525 + 1013904223
                        val white = ((rng ushr 16) and 0xFFFF) / 32768.0 - 1.0

                        // Gentle filtered rain hiss
                        rainLp += (white - rainLp) * 0.14
                        rainHp = rainHp * 0.96 + (rainLp - rainHp) * 0.04
                        var s = (rainLp - rainHp) * 0.065

                        // Occasional distant low thunder roll
                        if (sampleIdx >= nextThunderAt) {
                            thunderStart = sampleIdx
                            nextThunderAt = sampleIdx + (sr * (7.5 + ((rng ushr 24) % 6))).toLong()
                        }
                        if (thunderStart >= 0L) {
                            val lt = (sampleIdx - thunderStart).toDouble() / sr
                            if (lt < 3.4) {
                                thunderLp += (white - thunderLp) * 0.018
                                val swell = (1.0 - exp(-lt * 2.8)) * exp(-lt * 0.95)
                                s += thunderLp * swell * 0.42
                            } else {
                                thunderStart = -1L
                            }
                        }

                        buf[i] = (s * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
                        sampleIdx++
                    }
                    track.write(buf, 0, chunkFrames)
                }
            } catch (_: Throwable) {
                // Gracefully stop on interruption or audio focus issues
            } finally {
                ambienceRunning = false
                runCatching {
                    track?.stop()
                    track?.release()
                }
            }
        }
    }

    private fun playAsync(gen: () -> ShortArray) {
        thread(start = true, isDaemon = true, name = "ELFlowSfx") {
            runCatching {
                val data = gen()
                val byteCount = data.size * 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(byteCount.coerceAtLeast(1024))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(data, 0, data.size)
                track.play()
                Thread.sleep(((data.size * 1000L) / sampleRate) + 40L)
                track.stop()
                track.release()
            }
        }
    }
}
