package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.ControlMode
import com.example.model.Difficulty
import com.example.model.EyeCalibration
import com.example.model.SongRecord
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight on-device persistence for calibration, offsets, control mode,
 * Metal Storm settings (reduce flashes, blink-in-touch, rhythm test), and song records.
 */
class LocalGameStorage(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("elflow_prefs", Context.MODE_PRIVATE)

    var hasSeenOpening: Boolean
        get() = prefs.getBoolean(KEY_SEEN_OPENING, false)
        set(value) = prefs.edit().putBoolean(KEY_SEEN_OPENING, value).apply()

    var hasCompletedTutorial: Boolean
        get() = prefs.getBoolean(KEY_DONE_TUTORIAL, false)
        set(value) = prefs.edit().putBoolean(KEY_DONE_TUTORIAL, value).apply()

    var soundEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_SOUND_ENABLED, value).apply()

    var controlMode: ControlMode
        get() = runCatching {
            ControlMode.valueOf(prefs.getString(KEY_CONTROL_MODE, ControlMode.SENTUH.name) ?: ControlMode.SENTUH.name)
        }.getOrDefault(ControlMode.SENTUH)
        set(value) = prefs.edit().putString(KEY_CONTROL_MODE, value.name).apply()

    /** Default OFF: "Aktifkan kedip di mode sentuh" */
    var blinkInTouchMode: Boolean
        get() = prefs.getBoolean(KEY_BLINK_IN_TOUCH, false)
        set(value) = prefs.edit().putBoolean(KEY_BLINK_IN_TOUCH, value).apply()

    /** Accessibility option: "Kurangi kilatan" */
    var reduceFlashes: Boolean
        get() = prefs.getBoolean(KEY_REDUCE_FLASHES, false)
        set(value) = prefs.edit().putBoolean(KEY_REDUCE_FLASHES, value).apply()

    /** Rhythm test click track on every note: "Uji ritme" */
    var rhythmTestMode: Boolean
        get() = prefs.getBoolean(KEY_RHYTHM_TEST, false)
        set(value) = prefs.edit().putBoolean(KEY_RHYTHM_TEST, value).apply()

    var latencyOffsetMs: Int
        get() = prefs.getInt(KEY_LATENCY_OFFSET, 0)
        set(value) = prefs.edit().putInt(KEY_LATENCY_OFFSET, value.coerceIn(-300, 300)).apply()

    var manualOffsetMs: Int
        get() = prefs.getInt(KEY_MANUAL_OFFSET, 0)
        set(value) = prefs.edit().putInt(KEY_MANUAL_OFFSET, value.coerceIn(-250, 250)).apply()

    val totalOffsetMs: Int
        get() = latencyOffsetMs + manualOffsetMs

    var musicVolume: Float
        get() = prefs.getFloat("music_volume", 1f)
        set(value) = prefs.edit().putFloat("music_volume", value.coerceIn(0f, 1f)).apply()

    var fireEffects: Boolean
        get() = prefs.getBoolean("fire_effects", true)
        set(value) = prefs.edit().putBoolean("fire_effects", value).apply()

    /** Mati = mode latihan (no-fail), perilaku bawaan. */
    var failMode: Boolean
        get() = prefs.getBoolean("fail_mode", false)
        set(value) = prefs.edit().putBoolean("fail_mode", value).apply()

    /** Bunyi saat tombol ditekan, bawaan mati. */
    var tapSound: Boolean
        get() = prefs.getBoolean("tap_sound", false)
        set(value) = prefs.edit().putBoolean("tap_sound", value).apply()

    var sfxVolume: Float
        get() = prefs.getFloat("sfx_volume", 1f)
        set(value) = prefs.edit().putFloat("sfx_volume", value.coerceIn(0f, 1f)).apply()

    fun loadProgress() = com.example.model.PlayerProgress(
        xp = prefs.getInt("xp", 0),
        unlocked = com.example.model.Achievement.values()
            .filter { it.name in prefs.getStringSet("badges", emptySet()).orEmpty() }.toSet(),
        sSongs = prefs.getStringSet("s_songs", emptySet()).orEmpty().toSet(),
        dailyDoneDay = prefs.getLong("daily_day", -1L),
        careerCleared = prefs.getInt("career", 0),
        top = prefs.getString("top_scores", "").orEmpty().lines().mapNotNull { line ->
            val f = line.split('\t')
            val score = f.getOrNull(0)?.toIntOrNull()
            if (f.size == 4 && score != null) com.example.model.ScoreEntry(score, f[1], f[2], f[3]) else null
        },
    )

    fun saveProgress(p: com.example.model.PlayerProgress) = prefs.edit()
        .putInt("xp", p.xp)
        .putLong("daily_day", p.dailyDoneDay)
        .putInt("career", p.careerCleared)
        .putString("top_scores", p.top.joinToString("\n") {
            "${it.score}\t${it.title.replace('\t', ' ').replace('\n', ' ')}\t${it.difficulty}\t${it.grade}"
        })
        .putStringSet("badges", p.unlocked.map { it.name }.toSet())
        .putStringSet("s_songs", p.sSongs)
        .apply()

    var vibration: Boolean
        get() = prefs.getBoolean("vibration", true)
        set(value) = prefs.edit().putBoolean("vibration", value).apply()

    /** Riwayat lagu: judul ke URI, terbaru di depan. */
    fun loadHistory(): List<Pair<String, String>> = runCatching {
        val arr = JSONArray(prefs.getString("song_history", "[]"))
        List(arr.length()) { arr.getJSONObject(it).let { o -> o.getString("t") to o.getString("u") } }
    }.getOrElse { emptyList() }

    fun addHistory(title: String, uri: String) {
        val arr = JSONArray()
        (listOf(title to uri) + loadHistory().filter { it.second != uri }).take(40).forEach {
            arr.put(JSONObject().put("t", it.first).put("u", it.second))
        }
        prefs.edit().putString("song_history", arr.toString()).apply()
    }

    fun removeHistory(uri: String) {
        val arr = JSONArray()
        loadHistory().filter { it.second != uri }.forEach {
            arr.put(JSONObject().put("t", it.first).put("u", it.second))
        }
        prefs.edit().putString("song_history", arr.toString()).apply()
    }

    fun loadCalibration(): EyeCalibration {
        val raw = prefs.getString(KEY_CALIBRATION, null) ?: return EyeCalibration()
        return runCatching {
            val obj = JSONObject(raw)
            EyeCalibration(
                leftOpen = obj.optDouble("leftOpen", 0.08).toFloat(),
                leftClosed = obj.optDouble("leftClosed", 0.72).toFloat(),
                rightOpen = obj.optDouble("rightOpen", 0.08).toFloat(),
                rightClosed = obj.optDouble("rightClosed", 0.72).toFloat(),
                leftCloseThresh = obj.optDouble("leftCloseThresh", 0.44).toFloat(),
                leftOpenThresh = obj.optDouble("leftOpenThresh", 0.28).toFloat(),
                rightCloseThresh = obj.optDouble("rightCloseThresh", 0.44).toFloat(),
                rightOpenThresh = obj.optDouble("rightOpenThresh", 0.28).toFloat(),
                wideThresh = obj.optDouble("wideThresh", 0.36).toFloat(),
                swapLeftRight = obj.optBoolean("swapLeftRight", false),
                isCalibrated = obj.optBoolean("isCalibrated", false),
            )
        }.getOrElse { EyeCalibration() }
    }

    fun saveCalibration(cal: EyeCalibration) {
        val obj = JSONObject().apply {
            put("leftOpen", cal.leftOpen.toDouble())
            put("leftClosed", cal.leftClosed.toDouble())
            put("rightOpen", cal.rightOpen.toDouble())
            put("rightClosed", cal.rightClosed.toDouble())
            put("leftCloseThresh", cal.leftCloseThresh.toDouble())
            put("leftOpenThresh", cal.leftOpenThresh.toDouble())
            put("rightCloseThresh", cal.rightCloseThresh.toDouble())
            put("rightOpenThresh", cal.rightOpenThresh.toDouble())
            put("wideThresh", cal.wideThresh.toDouble())
            put("swapLeftRight", cal.swapLeftRight)
            put("isCalibrated", cal.isCalibrated)
        }
        prefs.edit().putString(KEY_CALIBRATION, obj.toString()).apply()
    }

    fun loadRecords(): List<SongRecord> {
        val raw = prefs.getString(KEY_RECORDS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        SongRecord(
                            songKey = o.getString("songKey"),
                            title = o.getString("title"),
                            difficulty = o.optString("difficulty", Difficulty.NORMAL.name),
                            bestScore = o.optInt("bestScore", 0),
                            bestGrade = o.optString("bestGrade", "D"),
                            bestAccuracy = o.optInt("bestAccuracy", 0),
                            bestCombo = o.optInt("bestCombo", 0),
                            offsetMs = o.optInt("offsetMs", 0),
                            lastPlayedMs = o.optLong("lastPlayedMs", 0L),
                            perfect = o.optInt("perfect"),
                            good = o.optInt("good"),
                            miss = o.optInt("miss"),
                            great = o.optInt("great"),
                            playCount = o.optInt("playCount"),
                            recent = o.optJSONArray("recent")?.let { a -> List(a.length()) { a.getInt(it) } }.orEmpty(),
                        ),
                    )
                }
            }.sortedByDescending { it.lastPlayedMs }
        }.getOrElse { emptyList() }
    }

    fun saveRecord(
        songKey: String,
        title: String,
        difficulty: Difficulty,
        score: Int,
        grade: String,
        accuracy: Int,
        maxCombo: Int,
        offsetMs: Int,
        perfect: Int,
        good: Int,
        miss: Int,
        great: Int,
    ): Boolean {
        val current = loadRecords().toMutableList()
        val idx = current.indexOfFirst { it.songKey == songKey && it.difficulty == difficulty.name }
        val isNewRecord = if (idx >= 0) {
            val existing = current[idx]
            val better = score > existing.bestScore
            current[idx] = existing.copy(
                title = title,
                bestScore = maxOf(existing.bestScore, score),
                bestGrade = if (better) grade else existing.bestGrade,
                bestAccuracy = maxOf(existing.bestAccuracy, accuracy),
                bestCombo = maxOf(existing.bestCombo, maxCombo),
                offsetMs = offsetMs,
                lastPlayedMs = System.currentTimeMillis(),
                perfect = if (better) perfect else existing.perfect,
                good = if (better) good else existing.good,
                miss = if (better) miss else existing.miss,
                great = if (better) great else existing.great,
                playCount = existing.playCount + 1,
                recent = (existing.recent + score).takeLast(8),
            )
            better
        } else {
            current.add(
                0,
                SongRecord(
                    songKey = songKey,
                    title = title,
                    difficulty = difficulty.name,
                    bestScore = score,
                    bestGrade = grade,
                    bestAccuracy = accuracy,
                    bestCombo = maxCombo,
                    offsetMs = offsetMs,
                    lastPlayedMs = System.currentTimeMillis(),
                    perfect = perfect,
                    good = good,
                    miss = miss,
                    great = great,
                    playCount = 1,
                    recent = listOf(score),
                ),
            )
            true
        }

        val trimmed = current.take(40)
        val arr = JSONArray()
        trimmed.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("songKey", r.songKey)
                    put("title", r.title)
                    put("difficulty", r.difficulty)
                    put("bestScore", r.bestScore)
                    put("bestGrade", r.bestGrade)
                    put("bestAccuracy", r.bestAccuracy)
                    put("bestCombo", r.bestCombo)
                    put("offsetMs", r.offsetMs)
                    put("lastPlayedMs", r.lastPlayedMs)
                    put("perfect", r.perfect)
                    put("good", r.good)
                    put("miss", r.miss)
                    put("great", r.great)
                    put("playCount", r.playCount)
                    put("recent", JSONArray(r.recent))
                },
            )
        }
        prefs.edit().putString(KEY_RECORDS, arr.toString()).apply()
        return isNewRecord
    }

    private companion object {
        const val KEY_SEEN_OPENING = "seen_opening"
        const val KEY_DONE_TUTORIAL = "done_tutorial"
        const val KEY_SOUND_ENABLED = "sound_enabled"
        const val KEY_CONTROL_MODE = "control_mode"
        const val KEY_BLINK_IN_TOUCH = "blink_in_touch_mode"
        const val KEY_REDUCE_FLASHES = "reduce_flashes"
        const val KEY_RHYTHM_TEST = "rhythm_test_mode"
        const val KEY_LATENCY_OFFSET = "latency_offset_ms"
        const val KEY_MANUAL_OFFSET = "manual_offset_ms"
        const val KEY_CALIBRATION = "eye_calibration"
        const val KEY_RECORDS = "song_records"
    }
}
