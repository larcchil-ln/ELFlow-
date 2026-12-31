package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.GameplayHudState
import com.example.model.comboMultiplier
import com.example.ui.theme.MetalManiaFontFamily

@Composable
internal fun rememberFlames(): List<ImageBitmap> =
    listOf(R.drawable.skin_flame_0, R.drawable.skin_flame_1, R.drawable.skin_flame_2, R.drawable.skin_flame_3)
        .map { ImageBitmap.imageResource(it) }

@Composable
internal fun rememberSkins(vararg ids: Int): List<ImageBitmap> = ids.map { ImageBitmap.imageResource(it) }

/** Gambar dengan lebar [width], tinggi mengikuti rasio, berpusat di [center]. */
internal fun DrawScope.sprite(image: ImageBitmap, center: Offset, width: Float, alpha: Float = 1f) {
    val height = width * image.height / image.width
    drawImage(
        image,
        dstOffset = IntOffset((center.x - width / 2f).toInt(), (center.y - height / 2f).toInt()),
        dstSize = IntSize(width.toInt(), height.toInt()),
        alpha = alpha.coerceIn(0f, 1f),
    )
}

/** Skor, pengali, akurasi, rock meter (merah-hijau), dan star power (ungu). */
@Composable
fun ArenaScoreHud(hud: GameplayHudState, scoreText: String) {
    val shape = CutCornerShape(topStart = 14.dp, bottomEnd = 14.dp)
    val purple = Color(0xFFB45CFF)
    Column(
        Modifier.width(176.dp)
            .background(Color(0xE60E0816), shape)
            .border(BorderStroke(1.5.dp, purple), shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(scoreText, color = Color.White, fontFamily = MetalManiaFontFamily, fontSize = 30.sp, maxLines = 1)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(42.dp).border(3.dp, purple, CircleShape), contentAlignment = Alignment.Center) {
                val mult = comboMultiplier(hud.combo) * if (hud.overdriveActive) 2 else 1
                Text("x$mult", color = Color.White, fontFamily = MetalManiaFontFamily, fontSize = 20.sp)
            }
            Text("${hud.accuracy}%", color = Color(0xFFFFD21F), fontFamily = MetalManiaFontFamily, fontSize = 18.sp)
        }
        val rock = hud.rockMeter.coerceIn(0f, 1f)
        val rockColor = if (rock < 0.25f) Color(0xFFFF3B30) else if (rock < 0.55f) Color(0xFFFFC83D) else Color(0xFF35E05A)
        ArenaBar(rock, Brush.horizontalGradient(listOf(rockColor, rockColor)))
        val power = if (hud.overdriveActive) hud.overdriveRemainingSec / 8f else hud.overdriveMeter
        ArenaBar(power.coerceIn(0f, 1f), Brush.horizontalGradient(listOf(Color(0xFF7A12D9), Color(0xFFF07CFF))))
    }
}

@Composable
private fun ArenaBar(fraction: Float, brush: Brush) {
    Box(Modifier.fillMaxWidth().height(8.dp).drawBehind {
        drawRect(Color(0xFF2A2233))
        drawRect(brush, size = Size(size.width * fraction, size.height))
        drawRect(Color(0x66FFFFFF), style = Stroke(1.dp.toPx()))
    })
}
