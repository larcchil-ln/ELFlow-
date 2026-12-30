package com.example.ui.screens

import com.example.ui.theme.ChromeDark
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.model.GameResult
import com.example.ui.components.ELFlowIconType
import com.example.ui.components.GlossyButton
import com.example.ui.components.GlossyVariant
import com.example.ui.components.MetalStormStageCanvas
import com.example.ui.components.PosterPanel
import com.example.ui.theme.BloodRed
import com.example.ui.theme.ChromeLight
import com.example.ui.theme.Coral
import com.example.ui.theme.FireOrange
import com.example.ui.theme.LampYellow
import com.example.ui.theme.LampYellowLight
import com.example.ui.theme.MetalManiaFontFamily
import com.example.ui.theme.NightIndigo
import com.example.ui.theme.SoftBlueGrey
import com.example.ui.theme.Tosca
import com.example.ui.theme.WarmWhite
import java.io.File
import java.io.FileOutputStream

/**
 * Results screen showing final lit city skyline, S–D grade, accuracy, best combo,
 * and poster scorecard export/share as a real PNG image.
 */
@Composable
fun ResultsScreen(
    result: GameResult,
    onPlayAgain: () -> Unit,
    onPickAnotherSong: () -> Unit,
    onGoHome: () -> Unit,
) {
    val context = LocalContext.current
    var exportStatus by remember { mutableStateOf<String?>(null) }

    val gradeColor = when (result.grade) {
        "S" -> LampYellow
        "A" -> Tosca
        "B" -> LampYellowLight
        "C" -> SoftBlueGrey
        else -> Coral
    }

    Box(modifier = Modifier.fillMaxSize()) {
        MetalStormStageCanvas(
            cityLightProgress = (result.cityLightPct / 100f).coerceIn(0.10f, 1f),
            bassPulse = if (result.grade == "S" || result.grade == "A") 0.45f else 0.15f,
            combo = result.maxCombo,
            overdriveActive = result.grade == "S",
            lightningStrength = if (result.grade == "S") 0.55f else 0f,
            lightningSeed = 19,
            reduceFlashes = false,
            headParallaxX = 0f,
            headParallaxY = 0f,
            timeSec = 3.2f,
            fretboardHorizonYFrac = 0.72f,
            showFlamesAtBottom = result.grade == "S" || result.maxCombo >= 20,
            showBandAndCrowd = true,
            rainIntensity = 0.7f,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val stars = if (result.failed) 0 else when (result.grade) { "S" -> 3; "A", "B" -> 2; "C" -> 1; else -> 0 }
                Row(verticalAlignment = Alignment.Bottom) {
                    repeat(3) { i ->
                        Text("★", fontSize = if (i == 1) 62.sp else 46.sp, color = if (i < stars) LampYellow else ChromeDark)
                    }
                }
                if (result.isNewRecord) {
                    Text(
                        text = "REKOR BARU!",
                        style = MaterialTheme.typography.labelLarge,
                        color = FireOrange,
                    )
                }
                Text(
                    text = result.songTitle,
                    fontFamily = MetalManiaFontFamily,
                    fontSize = 30.sp,
                    color = WarmWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = if (result.failed) "GAGAL · ${result.difficulty.label}" else if (result.practice) "LATIHAN · ${result.difficulty.label}" else "${result.difficulty.label} · Panggung Terang ${result.cityLightPct}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = Tosca,
                )
                if (result.xpGained > 0) {
                    Text("+${result.xpGained} XP", style = MaterialTheme.typography.labelMedium, color = LampYellow)
                }
                if (result.dailyDone) {
                    Text("Tantangan harian selesai!", style = MaterialTheme.typography.labelMedium, color = Tosca)
                }
                if (result.careerCleared.isNotEmpty()) {
                    Text("Karier: panggung ${result.careerCleared} tuntas!", style = MaterialTheme.typography.labelMedium, color = LampYellow)
                }
                result.newBadges.forEach {
                    Text("Badge baru: $it", style = MaterialTheme.typography.labelMedium, color = LampYellow)
                }
            }

            PosterPanel(
                modifier = Modifier.fillMaxWidth().widthIn(max = 410.dp),
                borderColor = ChromeLight,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(NightIndigo)
                            .border(4.dp, gradeColor, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = result.grade,
                            fontFamily = MetalManiaFontFamily,
                            fontSize = 62.sp,
                            color = gradeColor,
                        )
                    }

                    Text(
                        text = "${result.score}",
                        style = MaterialTheme.typography.displayMedium,
                        color = WarmWhite,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        StatCell("Akurasi", "${result.accuracy}%", Tosca)
                        StatCell("Combo Terbaik", "${result.maxCombo}", LampYellow)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        StatCell("Pas", "${result.perfectCount}", LampYellowLight)
                        StatCell("Hebat", "${result.greatCount}", LampYellow)
                        StatCell("Bagus", "${result.goodCount}", Tosca)
                        StatCell("Luput", "${result.missCount}", Coral)
                    }

                    if (exportStatus != null) {
                        Text(
                            text = exportStatus!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = Tosca,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 410.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GlossyButton(
                        text = "Simpan Kartu",
                        icon = ELFlowIconType.TROPHY,
                        variant = GlossyVariant.TOSCA,
                        minHeight = 48.dp,
                        onClick = {
                            val ok = saveScorecardToGallery(context, result)
                            exportStatus = if (ok) "Kartu skor tersimpan di Galeri." else "Gagal menyimpan kartu skor."
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "save_scorecard_button",
                    )
                    GlossyButton(
                        text = "Bagikan",
                        icon = ELFlowIconType.SHARE,
                        variant = GlossyVariant.NIGHT,
                        minHeight = 48.dp,
                        onClick = {
                            shareScorecard(context, result)
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "share_scorecard_button",
                    )
                }

                GlossyButton(
                    text = "Main Lagi",
                    icon = ELFlowIconType.RESTART,
                    variant = GlossyVariant.GOLD,
                    onClick = onPlayAgain,
                    testTag = "results_replay_button",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GlossyButton(
                        text = "Pilih Lagu",
                        icon = ELFlowIconType.SONG,
                        variant = GlossyVariant.NIGHT,
                        minHeight = 48.dp,
                        onClick = onPickAnotherSong,
                        modifier = Modifier.weight(1f),
                        testTag = "results_songs_button",
                    )
                    GlossyButton(
                        text = "Beranda",
                        icon = ELFlowIconType.HOME,
                        variant = GlossyVariant.NIGHT,
                        minHeight = 48.dp,
                        onClick = onGoHome,
                        modifier = Modifier.weight(1f),
                        testTag = "results_home_button",
                    )
                }
            }
        }
    }
}

@Composable
private fun StatCell(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleLarge, color = color)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = SoftBlueGrey)
    }
}

private fun renderScorecardBitmap(result: GameResult): Bitmap {
    val w = 900
    val h = 1200
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)

    // Exact tema.css sky radial gradient: circle at 50% 30%, #2B2F86 -> #0B1026
    val bgPaint = Paint().apply {
        shader = android.graphics.RadialGradient(
            w * 0.5f, h * 0.30f, maxOf(w, h) * 0.72f,
            intArrayOf(0xFF2B2F86.toInt(), 0xFF0B1026.toInt(), 0xFF0B1026.toInt()),
            floatArrayOf(0f, 0.70f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

    // Stylized lit skyline along bottom matching kota-*.svg fills
    val bPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val wPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val lightFrac = (result.cityLightPct / 100f).coerceIn(0.05f, 1f)
    val heights = intArrayOf(210, 320, 260, 380, 290, 340, 240, 360, 270)
    val bw = w / heights.size
    heights.forEachIndexed { i, bh ->
        bPaint.color = if (i % 3 == 0) 0xFF232866.toInt() else if (i % 3 == 1) 0xFF181C4C.toInt() else 0xFF0B0E2A.toInt()
        val left = i * bw + 4f
        val top = h - bh.toFloat()
        c.drawRect(left, top, left + bw - 8f, h.toFloat(), bPaint)
        for (r in 0 until (bh / 34)) {
            for (col in 0 until 3) {
                val threshold = ((i * 19 + r * 7 + col * 11) % 100) / 100f
                if (lightFrac >= threshold) {
                    wPaint.color = 0xFFFFC83D.toInt()
                    val wx = left + 16f + col * 24f
                    val wy = top + 20f + r * 30f
                    c.drawRoundRect(RectF(wx, wy, wx + 12f, wy + 18f), 3f, 3f, wPaint)
                }
            }
        }
    }

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    // ELFlow logo header matching logo-elflow.svg
    textPaint.textSize = 96f
    textPaint.color = 0xFF8A3208.toInt()
    textPaint.style = Paint.Style.FILL
    c.drawText("ELFlow", w / 2f, 134f, textPaint)

    val logoStroke = Paint(textPaint).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 5f
        strokeJoin = Paint.Join.ROUND
    }
    c.drawText("ELFlow", w / 2f, 122f, logoStroke)
    textPaint.shader = LinearGradient(
        0f, 52f, 0f, 126f,
        0xFFFFF3A6.toInt(), 0xFFFF9A1F.toInt(),
        Shader.TileMode.CLAMP,
    )
    c.drawText("ELFlow", w / 2f, 122f, textPaint)
    textPaint.shader = null

    // Signature cyan wave from logo-elflow.svg
    val wavePath = android.graphics.Path().apply {
        moveTo(w * 0.25f, 158f)
        quadTo(w * 0.375f, 132f, w * 0.5f, 158f)
        quadTo(w * 0.625f, 184f, w * 0.75f, 158f)
    }
    val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF35E0C8.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 10f
        strokeCap = Paint.Cap.ROUND
    }
    c.drawPath(wavePath, wavePaint)

    textPaint.color = 0xFFFFF6E0.toInt()
    textPaint.textSize = 28f
    c.drawText("KARTU SKOR KOTA MALAM", w / 2f, 212f, textPaint)

    // Grade Circle
    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 14f
        color = when (result.grade) {
            "S" -> 0xFFFFC83D.toInt()
            "A" -> 0xFF35E0C8.toInt()
            else -> 0xFFFF6B5E.toInt()
        }
    }
    c.drawCircle(w / 2f, 390f, 120f, ringPaint)
    textPaint.color = ringPaint.color
    textPaint.textSize = 150f
    c.drawText(result.grade, w / 2f, 444f, textPaint)

    // Song title & score
    textPaint.color = 0xFFFFF6E0.toInt()
    textPaint.textSize = 42f
    c.drawText(result.songTitle.take(26), w / 2f, 580f, textPaint)

    textPaint.color = 0xFFFFC83D.toInt()
    textPaint.textSize = 82f
    c.drawText("${result.score}", w / 2f, 685f, textPaint)

    textPaint.color = 0xFF35E0C8.toInt()
    textPaint.textSize = 36f
    c.drawText("${result.difficulty.label}  ·  Kota Terang ${result.cityLightPct}%", w / 2f, 745f, textPaint)

    textPaint.color = 0xFFFFF6E0.toInt()
    textPaint.textSize = 34f
    c.drawText(
        "Akurasi ${result.accuracy}%  ·  Combo ${result.maxCombo}  ·  Pas ${result.perfectCount}",
        w / 2f, 810f, textPaint,
    )
    return bmp
}

private fun saveScorecardToGallery(context: Context, result: GameResult): Boolean {
    return runCatching {
        val bmp = renderScorecardBitmap(result)
        val fileName = "ELFlow_${System.currentTimeMillis()}.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ELFlow")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        resolver.openOutputStream(uri)?.use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 96, out)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        bmp.recycle()
        true
    }.getOrDefault(false)
}

private fun shareScorecard(context: Context, result: GameResult) {
    runCatching {
        val bmp = renderScorecardBitmap(result)
        val dir = File(context.cacheDir, "scorecards").apply { mkdirs() }
        val file = File(dir, "elflow_score.png")
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        bmp.recycle()
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "Skorku di ELFlow: ${result.score} (${result.grade}) · Kota terang ${result.cityLightPct}%!")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan Kartu Skor ELFlow"))
    }
}
