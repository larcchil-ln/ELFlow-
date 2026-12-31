package com.example

import android.content.Context
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.model.AppScreen

/** Urutan slot: lajur 1-4, star power, jeda. */
val PAD_SLOT_NAMES = listOf("Lajur 1", "Lajur 2", "Lajur 3", "Lajur 4", "Star power", "Jeda")
private val PAD_DEFAULTS = listOf(
    KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1,
    KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2,
    KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_START,
)
private const val STAR_SLOT = 4
private const val PAUSE_SLOT = 5

class GamepadControls(context: Context, private val viewModel: MainViewModel) {
    private val prefs = context.getSharedPreferences("gamepad", Context.MODE_PRIVATE)

    var mapping by mutableStateOf(PAD_DEFAULTS.mapIndexed { i, def -> prefs.getInt("slot$i", def) })
        private set
    var showMapping by mutableStateOf(false)
    /** Slot yang sedang menunggu tombol baru, null kalau tidak ada. */
    var capturing by mutableStateOf<Int?>(null)

    private val down = HashSet<Int>()
    private val heldLanes = HashMap<Int, Int>() // keyCode -> lajur
    private var leftTrigger = false
    private var rightTrigger = false

    fun resetDefaults() = save(PAD_DEFAULTS)

    private fun assign(slot: Int, code: Int) {
        val next = mapping.toMutableList()
        // Tombol yang sudah dipakai slot lain ditukar, supaya tidak dobel
        val other = next.indexOf(code)
        if (other >= 0) next[other] = next[slot]
        next[slot] = code
        save(next)
    }

    private fun save(next: List<Int>) {
        mapping = next
        val editor = prefs.edit()
        next.forEachIndexed { i, code -> editor.putInt("slot$i", code) }
        editor.apply()
    }

    fun handle(event: KeyEvent): Boolean = when (event.action) {
        KeyEvent.ACTION_DOWN -> press(event.keyCode, event.repeatCount > 0)
        KeyEvent.ACTION_UP -> release(event.keyCode)
        else -> false
    }

    /** L2/R2 di banyak gamepad dikirim sebagai sumbu analog, bukan tombol. */
    fun handle(event: MotionEvent): Boolean {
        val left = maxOf(event.getAxisValue(MotionEvent.AXIS_LTRIGGER), event.getAxisValue(MotionEvent.AXIS_BRAKE))
        val right = maxOf(event.getAxisValue(MotionEvent.AXIS_RTRIGGER), event.getAxisValue(MotionEvent.AXIS_GAS))
        var used = false
        // Ambang tekan dan lepas dibedakan supaya tidak bergetar di tengah
        val newLeft = left > if (leftTrigger) 0.3f else 0.5f
        if (newLeft != leftTrigger) {
            leftTrigger = newLeft
            used = if (newLeft) press(KeyEvent.KEYCODE_BUTTON_L2, false) else release(KeyEvent.KEYCODE_BUTTON_L2)
        }
        val newRight = right > if (rightTrigger) 0.3f else 0.5f
        if (newRight != rightTrigger) {
            rightTrigger = newRight
            val result = if (newRight) press(KeyEvent.KEYCODE_BUTTON_R2, false) else release(KeyEvent.KEYCODE_BUTTON_R2)
            used = used || result
        }
        return used
    }

    private fun press(code: Int, repeat: Boolean): Boolean {
        if (showMapping) {
            val slot = capturing ?: return false
            if (!KeyEvent.isGamepadButton(code) && code !in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT) return false
            if (!repeat) {
                assign(slot, code)
                capturing = null
            }
            return true
        }
        if (viewModel.screen.value != AppScreen.PLAYING) return false
        val slot = mapping.indexOf(code)
        if (slot < 0) return false
        // Tombol yang sama bisa datang dua kali (tombol + sumbu)
        if (repeat || !down.add(code)) return true
        val hud = viewModel.hud.value
        when (slot) {
            STAR_SLOT -> if (!hud.paused) viewModel.triggerOverdriveManual()
            PAUSE_SLOT ->
                if (!hud.paused) viewModel.pauseGame()
                else if (hud.resumeCountdown == 0) viewModel.resumeGame()
            else -> {
                // Mode 3 lajur: slot 1 kiri, slot 2 kanan, slot 3 dan 4 tengah
                val lane = if (hud.lanes == 4) slot else when (slot) { 0 -> 0; 1 -> 2; else -> 1 }
                heldLanes[code] = lane
                viewModel.onLanePress(lane)
            }
        }
        return true
    }

    private fun release(code: Int): Boolean {
        if (!down.remove(code)) return false
        heldLanes.remove(code)?.let(viewModel::onLaneRelease)
        return true
    }
}
