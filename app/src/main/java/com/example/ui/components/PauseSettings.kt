package com.example.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
    failMode: Boolean,
    onFailMode: (Boolean) -> Unit,
    sfxVolume: Float,
    onSfxVolume: (Float) -> Unit,
    speed: Float,
    onSpeed: (Float) -> Unit,
) {
    Column(Modifier.fillMaxWidth().heightIn(max = 340.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Pengaturan", color = LampYellow, style = MaterialTheme.typography.titleLarge)
        Text("Volume musik ${(volume * 100).toInt()}%", color = WarmWhite)
        Slider(value = volume, onValueChange = onVolume)
        Text("Volume efek suara ${(sfxVolume * 100).toInt()}%", color = WarmWhite)
        Slider(value = sfxVolume, onValueChange = onSfxVolume)
        Text("Tempo latihan", color = WarmWhite)
        Row(Modifier.fillMaxWidth()) {
            listOf(0.7f, 0.85f, 1f).forEach { s ->
                TextButton(onClick = { onSpeed(s) }, modifier = Modifier.weight(1f)) {
                    Text("${(s * 100).toInt()}%", color = if (speed == s) LampYellow else SoftBlueGrey, maxLines = 1)
                }
            }
        }

        Text("Sinkron ketukan", color = WarmWhite)
        Text("Naikkan jika ketukanmu selalu telat", color = SoftBlueGrey, style = MaterialTheme.typography.labelSmall)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            TextButton(onClick = { onOffset(offsetMs - 10) }) { Text("−", color = LampYellow) }
            Text("$offsetMs ms", color = WarmWhite, maxLines = 1)
            TextButton(onClick = { onOffset(offsetMs + 10) }) { Text("+", color = LampYellow) }
        }

        val context = androidx.compose.ui.platform.LocalContext.current
        val storage = androidx.compose.runtime.remember { com.example.data.LocalGameStorage(context) }
        var tapSound by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(storage.tapSound) }
        SettingSwitch("Bunyi saat ditekan", tapSound) { tapSound = it; storage.tapSound = it }
        SettingSwitch("Efek api", fire, onFire)
        SettingSwitch("Getaran", vibrate, onVibrate)
        SettingSwitch("Kurangi kilatan", reduceFlashes, onReduceFlashes)
        SettingSwitch("Bisa gagal (Rock Meter)", failMode, onFailMode)
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = WarmWhite, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
