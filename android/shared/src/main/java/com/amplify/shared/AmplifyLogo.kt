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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

/**
 * Original Amplify geometric "A" prism & audio-pulse emblem.
 * Intentionally distinct from Spotify's three curved horizontal bars.
 */
@Composable
fun AmplifyLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    showBadgeBackground: Boolean = false,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val grad = Brush.linearGradient(
            colors = listOf(AmplifyPalette.CyanBright, AmplifyPalette.ElectricBlue, AmplifyPalette.Cobalt),
            start = Offset(w * 0.2f, h * 0.08f),
            end = Offset(w * 0.85f, h * 0.92f),
        )
        if (showBadgeBackground) {
            drawRoundRect(
                color = Color(0xFF070C17),
                cornerRadius = CornerRadius(w * 0.24f, w * 0.24f),
            )
            drawRoundRect(
                brush = Brush.linearGradient(
                    listOf(AmplifyPalette.Cyan.copy(alpha = 0.35f), AmplifyPalette.Cobalt.copy(alpha = 0.35f))
                ),
                cornerRadius = CornerRadius(w * 0.24f, w * 0.24f),
                style = Stroke(width = w * 0.03f),
            )
        }
        val pad = if (showBadgeBackground) w * 0.14f else w * 0.04f
        val topX = w * 0.50f
        val topY = pad + h * 0.04f
        val botY = h - pad - h * 0.04f
        val leftX = pad + w * 0.08f
        val rightX = w - pad - w * 0.08f
        val strokeW = (w * 0.085f).coerceAtLeast(2f)

        // Outer segmented geometric "A" legs
        val outerA = Path().apply {
            moveTo(leftX, botY)
            lineTo(topX, topY)
            lineTo(rightX, botY)
        }
        drawPath(
            path = outerA,
            brush = grad,
            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Inner audio prism triangle
        val pTopY = topY + (botY - topY) * 0.31f
        val pBotY = topY + (botY - topY) * 0.60f
        val pHalfW = (rightX - leftX) * 0.20f
        val prism = Path().apply {
            moveTo(topX, pTopY)
            lineTo(topX - pHalfW, pBotY)
            lineTo(topX + pHalfW, pBotY)
            close()
        }
        drawPath(
            path = prism,
            brush = grad,
            style = Stroke(width = strokeW * 0.62f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Horizontal pulse wave across the crossbar of the "A"
        val wy = topY + (botY - topY) * 0.78f
        val wave = Path().apply {
            moveTo(leftX + (rightX - leftX) * 0.20f, wy)
            lineTo(topX - w * 0.08f, wy)
            lineTo(topX - w * 0.04f, wy - h * 0.06f)
            lineTo(topX, wy + h * 0.07f)
            lineTo(topX + w * 0.045f, wy - h * 0.045f)
            lineTo(topX + w * 0.08f, wy)
            lineTo(rightX - (rightX - leftX) * 0.20f, wy)
        }
        drawPath(
            path = wave,
            color = AmplifyPalette.CyanBright,
            style = Stroke(width = strokeW * 0.45f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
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
