package com.example

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun GamepadMappingScreen(pad: GamepadControls) {
    fun close() {
        pad.capturing = null
        pad.showMapping = false
    }
    BackHandler { close() }
    Column(
        modifier = Modifier.fillMaxSize()
            .background(Color(0xFF0B0E24))
            .clickable(enabled = true, onClick = {}) // tahan sentuhan agar tidak tembus
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("ATUR GAMEPAD", color = Color.White, fontSize = 26.sp)
        Text("Ketuk satu baris, lalu tekan tombol di gamepad.", color = Color.LightGray)
        PAD_SLOT_NAMES.forEachIndexed { slot, name ->
            Button(onClick = { pad.capturing = slot }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(name)
                    Text(
                        if (pad.capturing == slot) "Tekan tombol…"
                        else KeyEvent.keyCodeToString(pad.mapping[slot])
                            .removePrefix("KEYCODE_").removePrefix("BUTTON_").replace('_', ' '),
                    )
                }
            }
        }
        TextButton(onClick = { pad.capturing = null; pad.resetDefaults() }) { Text("Kembalikan ke bawaan") }
        TextButton(onClick = { close() }) { Text("Selesai") }
    }
}
