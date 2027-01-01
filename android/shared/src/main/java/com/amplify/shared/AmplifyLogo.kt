package com.amplify.shared

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

/**
 * Renders the official Amplify blue-wave emblem across Android Phone & Android TV.
 */
@Composable
fun AmplifyLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    @Suppress("UNUSED_PARAMETER") showBadgeBackground: Boolean = false,
) {
    Image(
        painter = painterResource(id = R.drawable.amplify_logo),
        contentDescription = "Amplify",
        modifier = modifier.size(size),
    )
}

@Composable
fun AnimatedWaveformBars(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    color: Color = AmplifyPalette.ElectricBlue,
    barCount: Int = 5,
) {
    val transition = rememberInfiniteTransition(label = "waveform")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhase",
    )
    Canvas(modifier = modifier) {
        val barW = (size.width / (barCount * 2f - 1f)).coerceAtLeast(2f)
        val gap = barW
        for (i in 0 until barCount) {
            val hFrac = if (isPlaying) {
                0.28f + 0.68f * ((kotlin.math.sin(phase + i * 1.15f) + 1f) / 2f)
            } else {
                0.25f + (if (i % 2 == 0) 0.12f else 0.30f)
            }
            val barH = (size.height * hFrac).coerceAtLeast(3f)
            val x = i * (barW + gap)
            val y = (size.height - barH) / 2f
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}

@Composable
fun QrCodeImage(
    content: String,
    sizeDp: Dp = 180.dp,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(content) {
        runCatching {
            val sizePx = 512
            val hints = mapOf(EncodeHintType.MARGIN to 1)
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(sizePx * sizePx)
            val fg = android.graphics.Color.rgb(6, 10, 17)
            val bg = android.graphics.Color.WHITE
            for (y in 0 until sizePx) {
                val rowOffset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[rowOffset + x] = if (matrix.get(x, y)) fg else bg
                }
            }
            Bitmap.createBitmap(pixels, sizePx, sizePx, Bitmap.Config.ARGB_8888)
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Amplify Pairing QR Code",
            modifier = modifier.size(sizeDp),
        )
    }
}
