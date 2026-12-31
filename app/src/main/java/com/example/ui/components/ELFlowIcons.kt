package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.Cream

enum class ELFlowIconType {
    PLAY,
    PAUSE,
    RESTART,
    HOME,
    SONG,
    CAMERA,
    SETTINGS,
    SOUND_ON,
    SOUND_OFF,
    TROPHY,
    TOUCH,
    CALIBRATE,
    CLOSE,
    SHARE,
    BACK,
    SPARK,
}

/**
 * Renders the exact supplied ELFlow SVG icons (res/drawable/ic_elflow_*.xml).
 */
@Composable
fun ELFlowIcon(
    type: ELFlowIconType,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = Cream,
) {
    val art = when (type) {
        ELFlowIconType.PAUSE -> R.drawable.ui_pause
        ELFlowIconType.RESTART -> R.drawable.ui_retry
        ELFlowIconType.HOME -> R.drawable.ui_home
        ELFlowIconType.SONG -> R.drawable.ui_song
        ELFlowIconType.SETTINGS -> R.drawable.ui_settings
        ELFlowIconType.BACK -> R.drawable.ui_back
        else -> null
    }
    if (art != null) {
        androidx.compose.foundation.Image(
            painter = painterResource(art),
            contentDescription = null,
            modifier = modifier.size(size),
            alpha = tint.alpha,
        )
        return
    }

    val drawableRes = when (type) {
        ELFlowIconType.PLAY -> R.drawable.ic_elflow_main
        ELFlowIconType.PAUSE -> R.drawable.ic_elflow_jeda
        ELFlowIconType.RESTART -> R.drawable.ic_elflow_ulang
        ELFlowIconType.HOME -> R.drawable.ic_elflow_beranda
        ELFlowIconType.SONG -> R.drawable.ic_elflow_lagu
        ELFlowIconType.CAMERA -> R.drawable.ic_elflow_kamera
        ELFlowIconType.SETTINGS -> R.drawable.ic_elflow_pengaturan
        ELFlowIconType.SOUND_ON -> R.drawable.ic_elflow_suara
        ELFlowIconType.SOUND_OFF -> R.drawable.ic_elflow_suara_mati
        ELFlowIconType.TROPHY -> R.drawable.ic_elflow_piala
        ELFlowIconType.TOUCH -> R.drawable.ic_elflow_sentuh
        ELFlowIconType.CALIBRATE -> R.drawable.ic_elflow_kalibrasi
        ELFlowIconType.CLOSE -> R.drawable.ic_elflow_tutup
        else -> null
    }

    if (drawableRes != null) {
        Icon(
            painter = painterResource(drawableRes),
            contentDescription = null,
            modifier = modifier.size(size),
            tint = tint,
        )
        return
    }

    // Companion icons matching the exact 64x64 stroke-6 cream geometry
    Canvas(modifier = modifier.size(size)) {
        val unit = this.size.minDimension / 64f
        val stroke = Stroke(width = 6f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (type) {
            ELFlowIconType.SHARE -> {
                drawCircle(tint, radius = 6f * unit, center = Offset(48f * unit, 16f * unit), style = stroke)
                drawCircle(tint, radius = 6f * unit, center = Offset(16f * unit, 32f * unit), style = stroke)
                drawCircle(tint, radius = 6f * unit, center = Offset(48f * unit, 48f * unit), style = stroke)
                drawLine(tint, Offset(21.5f * unit, 29f * unit), Offset(42.5f * unit, 19f * unit), 6f * unit, StrokeCap.Round)
                drawLine(tint, Offset(21.5f * unit, 35f * unit), Offset(42.5f * unit, 45f * unit), 6f * unit, StrokeCap.Round)
            }

            ELFlowIconType.BACK -> {
                val arrow = Path().apply {
                    moveTo(36f * unit, 14f * unit)
                    lineTo(18f * unit, 32f * unit)
                    lineTo(36f * unit, 50f * unit)
                }
                drawPath(arrow, color = tint, style = stroke)
                drawLine(tint, Offset(18f * unit, 32f * unit), Offset(50f * unit, 32f * unit), 6f * unit, StrokeCap.Round)
            }

            ELFlowIconType.SPARK -> {
                val star = Path().apply {
                    moveTo(32f * unit, 8f * unit)
                    quadraticTo(32f * unit, 32f * unit, 56f * unit, 32f * unit)
                    quadraticTo(32f * unit, 32f * unit, 32f * unit, 56f * unit)
                    quadraticTo(32f * unit, 32f * unit, 8f * unit, 32f * unit)
                    quadraticTo(32f * unit, 32f * unit, 32f * unit, 8f * unit)
                    close()
                }
                drawPath(star, color = tint)
            }

            else -> Unit
        }
    }
}
