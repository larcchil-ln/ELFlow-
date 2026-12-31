package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.R
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Bingkai gambar yang bisa melar tanpa membuat ujungnya gepeng.
 * [capX]/[capY] = bagian tepi gambar (0..0.5) yang bentuknya dipertahankan.
 */
internal fun DrawScope.drawSkinFrame(img: ImageBitmap, capX: Float, capY: Float, alpha: Float = 1f) {
    val sx = (img.width * capX).roundToInt()
    val sy = (img.height * capY).roundToInt()
    val scale = if (sy == 0) size.height / img.height else min(size.width / img.width, size.height / img.height)
    val dx = min((sx * scale).roundToInt(), size.width.toInt() / 2)
    val dy = min((sy * scale).roundToInt(), size.height.toInt() / 2)
    val srcX = intArrayOf(0, sx, img.width - sx, img.width)
    val dstX = intArrayOf(0, dx, size.width.toInt() - dx, size.width.toInt())
    val srcY = if (sy == 0) intArrayOf(0, img.height) else intArrayOf(0, sy, img.height - sy, img.height)
    val dstY = if (sy == 0) intArrayOf(0, size.height.toInt()) else intArrayOf(0, dy, size.height.toInt() - dy, size.height.toInt())
    for (i in 0 until 3) for (j in 0 until srcY.size - 1) {
        val sw = srcX[i + 1] - srcX[i]
        val sh = srcY[j + 1] - srcY[j]
        val dw = dstX[i + 1] - dstX[i]
        val dh = dstY[j + 1] - dstY[j]
        if (sw <= 0 || sh <= 0 || dw <= 0 || dh <= 0) continue
        drawImage(img, IntOffset(srcX[i], srcY[j]), IntSize(sw, sh), IntOffset(dstX[i], dstY[j]), IntSize(dw, dh), alpha = alpha)
    }
}

@Composable
internal fun Modifier.skinFrame(@DrawableRes id: Int, capX: Float, capY: Float = 0f, alpha: Float = 1f): Modifier {
    val img = ImageBitmap.imageResource(id)
    return drawBehind { drawSkinFrame(img, capX, capY, alpha) }
}

/** Gambar memenuhi layar tanpa gepeng (bagian lebih dipotong). */
internal fun DrawScope.drawCover(img: ImageBitmap) {
    val s = max(size.width / img.width, size.height / img.height)
    val w = (img.width * s).roundToInt()
    val h = (img.height * s).roundToInt()
    drawImage(img, dstOffset = IntOffset((size.width.toInt() - w) / 2, (size.height.toInt() - h) / 2), dstSize = IntSize(w, h))
}

@Composable
fun SkinProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val frame = ImageBitmap.imageResource(R.drawable.loading_frame)
    val fill = ImageBitmap.imageResource(R.drawable.loading_fill)
    Box(modifier.drawWithContent {
        drawSkinFrame(frame, 0.2f, 0f)
        val inset = size.width * 0.07f
        val h = size.height * 0.34f
        val w = (size.width - inset * 2) * progress.coerceIn(0f, 1f)
        clipRect(inset, (size.height - h) / 2, inset + w, (size.height + h) / 2) {
            drawImage(fill, dstOffset = IntOffset(inset.toInt(), ((size.height - h) / 2).toInt()),
                dstSize = IntSize((size.width - inset * 2).toInt(), h.toInt()))
        }
    })
}
