package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Difficulty
import com.example.model.SongRecord
import com.example.ui.theme.*
import java.text.DateFormat
import java.util.Date

internal fun gradeColor(grade: String): Color = when (grade) {
    "S" -> LampYellow
    "A" -> Tosca
    "B" -> Coral
    else -> SoftBlueGrey
}

/** Kunci rekor = "${uri.hashCode()}_${durasi}", jadi URI bisa dicari lagi dari riwayat. */
internal fun uriFor(record: SongRecord, history: List<Pair<String, String>>): String? =
    history.firstOrNull { record.songKey.startsWith("${android.net.Uri.parse(it.second).hashCode()}_") }?.second

@Composable
fun SongLibrary(
    records: List<SongRecord>,
    history: List<Pair<String, String>>,
    onPlayHistory: (String) -> Unit,
    onPlayRecord: (String, Difficulty) -> Unit,
    modifier: Modifier = Modifier,
) {
    var tab by remember { mutableStateOf(0) }
    var selected by remember { mutableStateOf<SongRecord?>(null) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(CircleShape).background(NightIndigo).padding(4.dp),
        ) {
            listOf("Rekor (${records.size})", "Riwayat (${history.size})").forEachIndexed { i, label ->
                Text(
                    text = label,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (tab == i) DeepAbyss else SoftBlueGrey,
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(if (tab == i) LampYellow else Color.Transparent)
                        .clickable { tab = i }
                        .padding(vertical = 10.dp),
                )
            }
        }

        if ((tab == 0 && records.isEmpty()) || (tab == 1 && history.isEmpty())) {
            Text(
                text = if (tab == 0) "Belum ada rekor. Mainkan satu lagu sampai selesai." else "Belum ada riwayat. Pilih lagu dari HP.",
                color = SoftBlueGrey,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            )
        }

        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (tab == 0) {
                items(records) { r ->
                    SongRow(
                        badge = r.bestGrade,
                        accent = gradeColor(r.bestGrade),
                        title = r.title,
                        subtitle = "${r.difficulty}, akurasi ${r.bestAccuracy}%",
                        trailing = "${r.bestScore}",
                        onClick = { selected = r },
                    )
                }
            } else {
                items(history) { (title, uri) ->
                    SongRow("▶", Tosca, title, "Ketuk untuk main lagi", "") { onPlayHistory(uri) }
                }
            }
        }
    }

    selected?.let { r ->
        val uri = uriFor(r, history)
        AlertDialog(
            onDismissRequest = { selected = null },
            containerColor = ElevatedNavy,
            title = { Text(r.title, color = WarmWhite, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = { RecordStats(r) },
            confirmButton = {
                TextButton(
                    enabled = uri != null,
                    onClick = {
                        selected = null
                        val diff = Difficulty.entries.firstOrNull { it.name == r.difficulty } ?: Difficulty.NORMAL
                        uri?.let { onPlayRecord(it, diff) }
                    },
                ) { Text(if (uri != null) "Mainkan lagi" else "Pilih ulang file-nya", color = if (uri != null) LampYellow else MutedSlate) }
            },
            dismissButton = { TextButton(onClick = { selected = null }) { Text("Tutup", color = SoftBlueGrey) } },
        )
    }
}

@Composable
private fun SongRow(badge: String, accent: Color, title: String, subtitle: String, trailing: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(NightIndigo, DeepAbyss)))
            .border(1.2.dp, accent.copy(alpha = 0.7f), shape)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(62.dp).clip(RoundedCornerShape(12.dp))
                .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Tosca, ToscaDeep))),
            contentAlignment = Alignment.Center,
        ) {
            Text(badge, color = WarmWhite, style = MaterialTheme.typography.headlineSmall)
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = WarmWhite, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, color = SoftBlueGrey, style = MaterialTheme.typography.labelSmall)
        }
        Column(horizontalAlignment = Alignment.End) {
            if (trailing.isNotEmpty()) Text(trailing, color = LampYellow, style = MaterialTheme.typography.labelLarge)
            Text(
                "PLAY",
                color = WarmWhite,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.clip(CircleShape).background(ToscaDeep).border(1.dp, Tosca, CircleShape)
                    .padding(horizontal = 16.dp, vertical = 5.dp),
            )
        }
    }
}

@Composable
internal fun RecordStats(r: SongRecord) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StatLine("Skor terbaik", "${r.bestScore}", LampYellow)
        StatLine("Peringkat", r.bestGrade, gradeColor(r.bestGrade))
        StatLine("Akurasi tertinggi", "${r.bestAccuracy}%", Tosca)
        StatLine("Combo tertinggi", "${r.bestCombo}", Coral)
        StatLine("Tingkat", r.difficulty, WarmWhite)
        if (r.lastPlayedMs > 0) {
            StatLine("Terakhir main", DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(r.lastPlayedMs)), WarmWhite)
        }

        val total = r.perfect + r.great + r.good + r.miss
        if (total > 0) {
            Text("Ketukan di permainan terbaik", color = SoftBlueGrey, style = MaterialTheme.typography.labelMedium)
            Row(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape)) {
                listOf(r.perfect to LampYellow, r.great to LampYellowLight, r.good to Tosca, r.miss to BloodRed).forEach { (n, c) ->
                    if (n > 0) Box(Modifier.weight(n.toFloat()).fillMaxHeight().background(c))
                }
            }
            Text("Pas ${r.perfect}, hebat ${r.great}, bagus ${r.good}, terlewat ${r.miss}", color = WarmWhite, style = MaterialTheme.typography.labelSmall)
        } else {
            Text("Rincian ketukan muncul setelah kamu memecahkan rekor ini.", color = MutedSlate, style = MaterialTheme.typography.labelSmall)
        }

        if (r.recent.size > 1) {
            Text("Skor ${r.recent.size} permainan terakhir (dimainkan ${r.playCount}x)", color = SoftBlueGrey, style = MaterialTheme.typography.labelMedium)
            val max = r.recent.max().coerceAtLeast(1)
            Row(Modifier.fillMaxWidth().height(56.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                r.recent.forEach {
                    Box(Modifier.weight(1f).fillMaxHeight((it.toFloat() / max).coerceAtLeast(0.05f)).background(LampYellow))
                }
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String, color: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = SoftBlueGrey)
        Text(value, color = color, style = MaterialTheme.typography.titleMedium)
    }
}
