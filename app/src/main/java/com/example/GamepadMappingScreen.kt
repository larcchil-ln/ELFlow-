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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.ButtonDefaults
import com.example.ui.theme.*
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
            .background(DeepAbyss)
            .clickable(enabled = true, onClick = {}) // tahan sentuhan agar tidak tembus
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("ATUR GAMEPAD", color = LampYellow, fontSize = 32.sp, fontFamily = MetalManiaFontFamily)
        Text("Ketuk satu baris, lalu tekan tombol di gamepad.", color = SoftBlueGrey)
        PAD_SLOT_NAMES.forEachIndexed { slot, name ->
            Button(
                onClick = { pad.capturing = slot },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = CutCornerShape(topStart = 16.dp, bottomEnd = 16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (pad.capturing == slot) BloodRed else ElevatedNavy,
                    contentColor = WarmWhite,
                ),
                border = BorderStroke(1.5.dp, LampYellow),
            ) {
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
        TextButton(onClick = { pad.capturing = null; pad.resetDefaults() }) { Text("Kembalikan ke bawaan", color = SoftBlueGrey) }
        TextButton(onClick = { close() }) { Text("Selesai", color = LampYellow) }
    }
}
