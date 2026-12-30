package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import androidx.media3.common.AudioAttributes as Media3AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.R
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

    /** Dipanggil saat audio dihentikan sistem (telepon, aplikasi lain, headset dicabut). */
    var onInterrupted: (() -> Unit)? = null

    var speed: Float = 1f
        set(value) {
            field = value.coerceIn(0.5f, 1f)
            exoPlayer?.setPlaybackSpeed(field)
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
        player.setPlaybackSpeed(speed)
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
            .setHandleAudioBecomingNoisy(true)
            .build()
            .also { p ->
                p.addListener(object : Player.Listener {
                    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                        if (!playWhenReady && (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS ||
                                reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY)
                        ) onInterrupted?.invoke()
                    }

                    override fun onPlaybackSuppressionReasonChanged(reason: Int) {
                        if (reason == Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS) onInterrupted?.invoke()
                    }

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
        val interpMs = ((nowNano - lastObservedNano) / 1_000_000L * speed).toLong().coerceIn(0L, 42L)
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
class SoundEffectsPlayer(context: Context) {
    private val appContext = context.applicationContext
    private var menuPlayer: MediaPlayer? = null

    @Volatile
    var volume: Float = 1f

    var musicVolume: Float = 1f
        set(value) {
            field = value.coerceIn(0f, 1f)
            menuPlayer?.setVolume(field, field)
        }

    @Volatile var enabled: Boolean = true
        set(value) {
            field = value
            if (!value) {
                pauseMenuMusic()
            } else if (ambienceRequested) {
                startMenuAmbience()
            }
        }

    private val sampleRate = 22050
    private var ambienceRequested: Boolean = false

    // Suara kena/meleset disiapkan sekali lalu diputar ulang, supaya tidak terlambat
    private val perfectVoices by lazy { voices(tone(0.13, 880.0, 1318.5, 26.0, 0.36)) }
    private val goodVoices by lazy { voices(tone(0.09, 587.33, 784.0, 32.0, 0.36)) }
    private val missVoices by lazy { voices(tone(0.16, 146.8, 155.6, 18.0, 0.40)) }
    private var voiceIndex = 0
    private val loadedVoices = mutableListOf<AudioTrack>()

    fun prepareGameSounds() {
        perfectVoices; goodVoices; missVoices
    }

    fun playHit(perfect: Boolean) = replay(if (perfect) perfectVoices else goodVoices)

    fun playMiss() = replay(missVoices)

    private fun tone(dur: Double, f0: Double, f1: Double, decay: Double, gain: Double) =
        ShortArray((sampleRate * dur).toInt()) { i ->
            val t = i.toDouble() / sampleRate
            val s = (sin(2.0 * PI * f0 * t) * 0.55 + sin(2.0 * PI * f1 * t) * 0.35) * exp(-t * decay) * gain
            (s * 32767.0).toInt().toShort()
        }

    private fun voices(data: ShortArray): List<AudioTrack> = List(3) {
        AudioTrack.Builder()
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
            .setBufferSizeInBytes(data.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
            .also {
                it.write(data, 0, data.size)
                loadedVoices.add(it)
            }
    }

    private fun replay(voices: List<AudioTrack>) {
        if (!enabled) return
        runCatching {
            val track = voices[voiceIndex++ % voices.size]
            track.stop()
            track.reloadStaticData()
            track.setVolume(volume)
            track.play()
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

    /** Musik latar berulang untuk layar menu saja. */
    fun startMenuAmbience() {
        ambienceRequested = true
        if (!enabled) return
        val player = menuPlayer ?: MediaPlayer.create(
            appContext,
            R.raw.menu_music,
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build(),
            0,
        )?.also {
            it.isLooping = true
            menuPlayer = it
        } ?: return
        player.setVolume(musicVolume, musicVolume)
        if (!player.isPlaying) player.start()
    }

    /** Jeda saja, supaya musik lanjut dari posisi terakhir saat kembali ke menu. */
    fun stopMenuAmbience() {
        ambienceRequested = false
        pauseMenuMusic()
    }

    fun releaseMenuMusic() {
        loadedVoices.forEach { it.release() }
        loadedVoices.clear()
        menuPlayer?.release()
        menuPlayer = null
    }

    private fun pauseMenuMusic() {
        menuPlayer?.let { if (it.isPlaying) it.pause() }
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
                track.setVolume(volume)
                track.play()
                Thread.sleep(((data.size * 1000L) / sampleRate) + 40L)
                track.stop()
                track.release()
            }
        }
    }
}
