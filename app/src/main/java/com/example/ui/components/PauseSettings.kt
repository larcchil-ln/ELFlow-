package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.theme.*

@Composable
fun PauseSettings(
    volume: Float,
    onVolume: (Float) -> Unit,
    offsetMs: Int,
    onOffset: (Int) -> Unit,
    fire: Boolean,
    onFire: (Boolean) -> Unit,
    vibrate: Boolean,
    onVibrate: (Boolean) -> Unit,
    reduceFlashes: Boolean,
    onReduceFlashes: (Boolean) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Pengaturan", color = LampYellow, style = MaterialTheme.typography.titleLarge)
        Text("Volume musik ${(volume * 100).toInt()}%", color = WarmWhite)
        Slider(value = volume, onValueChange = onVolume)

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Sinkron ketukan", color = WarmWhite)
                Text("Naikkan jika ketukanmu selalu telat", color = SoftBlueGrey, style = MaterialTheme.typography.labelSmall)
            }
            TextButton(onClick = { onOffset(offsetMs - 10) }) { Text("−", color = LampYellow) }
            Text("$offsetMs ms", color = WarmWhite)
            TextButton(onClick = { onOffset(offsetMs + 10) }) { Text("+", color = LampYellow) }
        }

        SettingSwitch("Efek api", fire, onFire)
        SettingSwitch("Getaran", vibrate, onVibrate)
        SettingSwitch("Kurangi kilatan", reduceFlashes, onReduceFlashes)
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = WarmWhite, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
