package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.R
import kotlin.math.min

/** Logo ELFlow: jatuh masuk, lalu berdenyut pelan mengikuti ketukan. */
@Composable
fun HomeTitle(timeSec: () -> Float, reduceFlashes: Boolean, modifier: Modifier = Modifier) {
    val logo = ImageBitmap.imageResource(R.drawable.logo_title)
    Canvas(modifier) {
        val t = timeSec()
        val a = ((t - 0.15f) / 0.6f).coerceIn(0f, 1f)
        if (a <= 0f) return@Canvas
        val pulse = if (reduceFlashes) 0f else 0.02f * homeBeatKick(t)
        val scale = 1f + 0.6f * (1f - a) * (1f - a) + pulse
        val s = min(size.width / logo.width, size.height / logo.height) * scale
        val w = (logo.width * s).toInt()
        val h = (logo.height * s).toInt()
        drawImage(logo, dstOffset = IntOffset((size.width.toInt() - w) / 2, (size.height.toInt() - h) / 2),
            dstSize = IntSize(w, h), alpha = a)
    }
}
