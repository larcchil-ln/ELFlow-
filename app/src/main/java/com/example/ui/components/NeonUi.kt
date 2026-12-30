package com.example.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.example.ui.theme.MetalManiaFontFamily
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.model.Achievement
import com.example.model.PlayerProgress
import com.example.ui.theme.*

@Composable
fun NeonMenuButton(text: String, subtitle: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = false, big: Boolean = false) {
    val shape = RoundedCornerShape(topStart = 22.dp, topEnd = 8.dp, bottomEnd = 22.dp, bottomStart = 8.dp)
    Column(
        modifier
            .shadow(10.dp, shape, ambientColor = Tosca, spotColor = Tosca)
            .clip(shape)
            .background(Brush.verticalGradient(if (primary) listOf(LampYellow, FireOrange) else listOf(ElevatedNavy, ToscaDeep)))
            .border(1.5.dp, if (primary) LampYellowLight else PanelOutline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = if (big) 18.dp else 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val color = if (primary) DeepAbyss else WarmWhite
        val titleStyle = if (primary) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge
        androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            if (big) androidx.compose.foundation.Canvas(Modifier.padding(end = 8.dp).size(24.dp, 28.dp)) {
                drawPath(androidx.compose.ui.graphics.Path().apply {
                    moveTo(0f, 0f); lineTo(size.width, size.height / 2f); lineTo(0f, size.height); close()
                }, color)
            }
        Text(
            if (big) text.filter { it.isLetterOrDigit() || it == ' ' }.trim() else text,
            color = color,
            maxLines = 1,
            // Font sama dengan judul "PENGATURAN"
            style = if (big) titleStyle.copy(fontFamily = MetalManiaFontFamily, fontWeight = FontWeight.Normal,
                fontSize = 48.sp, lineHeight = 54.sp, letterSpacing = 2.sp) else titleStyle,
        )
        }
        if (subtitle.isNotEmpty()) Text(
            subtitle,
            color = color,
            style = if (big) MaterialTheme.typography.labelSmall.copy(fontFamily = MetalManiaFontFamily,
                fontSize = 18.sp, lineHeight = 22.sp, letterSpacing = 1.sp) else MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun NeonCard(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(SurfacePoster).border(1.5.dp, PanelOutline, shape)
            .padding(16.dp).heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

@Composable
fun LeaderboardDialog(progress: PlayerProgress, onDismiss: () -> Unit) = Dialog(onDismiss) {
    NeonCard {
        Text("PAPAN SKOR", color = LampYellow, style = MaterialTheme.typography.titleLarge)
        if (progress.top.isEmpty()) Text("Belum ada skor. Mainkan satu lagu dulu.", color = SoftBlueGrey)
        progress.top.forEachIndexed { i, e ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${i + 1}", color = if (i < 3) LampYellow else SoftBlueGrey)
                Text("${e.title}\n${e.difficulty} · ${e.grade}", color = WarmWhite, maxLines = 2,
                    style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                Text("${e.score}", color = LampYellow)
            }
        }
        TextButton(onClick = onDismiss) { Text("Tutup", color = WarmWhite) }
    }
}

@Composable
fun ProfileDialog(progress: PlayerProgress, onDismiss: () -> Unit) = Dialog(onDismiss) {
    NeonCard {
        Text("PROFIL", color = WarmWhite, style = MaterialTheme.typography.titleLarge)
        Image(painterResource(R.drawable.profile_avatar), contentDescription = null,
            modifier = Modifier.size(92.dp).clip(CircleShape).border(2.dp, Tosca, CircleShape))
        Text("Player · Lv. ${progress.level}", color = WarmWhite, style = MaterialTheme.typography.titleMedium)
        LinearProgressIndicator(
            progress = { progress.xpInLevel.toFloat() / PlayerProgress.XP_PER_LEVEL },
            modifier = Modifier.fillMaxWidth(), color = LightningBlue, trackColor = ElevatedNavy,
        )
        Text("${progress.xpInLevel} / ${PlayerProgress.XP_PER_LEVEL} XP", color = SoftBlueGrey, style = MaterialTheme.typography.labelSmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf(
                "Skor Terbaik" to "${progress.top.firstOrNull()?.score ?: 0}",
                "Karier" to "${progress.careerCleared}",
                "Badge" to "${progress.unlocked.size}/${Achievement.values().size}",
            ).forEach { (label, value) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, color = SoftBlueGrey, style = MaterialTheme.typography.labelSmall)
                    Text(value, color = LampYellow, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        Achievement.values().forEach { a ->
            val got = a in progress.unlocked
            Text("${if (got) "★" else "☆"} ${a.title}: ${a.description}", color = if (got) LampYellow else SoftBlueGrey,
                style = MaterialTheme.typography.labelMedium, modifier = Modifier.fillMaxWidth())
        }
        TextButton(onClick = onDismiss) { Text("Tutup", color = WarmWhite) }
    }
}
