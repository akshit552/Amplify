package com.amplify.shared

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object AmplifyPalette {
    val Obsidian = Color(0xFF060A11)
    val RailSurface = Color(0xFF090E17)
    val CardSurface = Color(0xFF121923)
    val CardSurfaceHover = Color(0xFF192434)
    val PillSurface = Color(0xFF151E2B)
    val GlassStroke = Color(0x28FFFFFF)
    val Cyan = Color(0xFF22D3EE)
    val CyanBright = Color(0xFF5EEBFF)
    val ElectricBlue = Color(0xFF18B8FF)
    val Cobalt = Color(0xFF2563EB)
    val Purple = Color(0xFF7C3AED)
    val TextPrimary = Color(0xFFF4F8FF)
    val TextMuted = Color(0xFFA2B2C8)
    val TextFaint = Color(0xFF6E7F97)
    val Error = Color(0xFFFF6B9E)
    val Success = Color(0xFF2DD4BF)

    val BrandGradient = Brush.linearGradient(listOf(Cyan, ElectricBlue, Cobalt))
    val LikedGradient = Brush.linearGradient(listOf(Color(0xFF6D28D9), Color(0xFF60A5FA)))
}

private val AmplifyDarkColors = darkColorScheme(
    primary = AmplifyPalette.ElectricBlue,
    onPrimary = Color(0xFF041320),
    secondary = AmplifyPalette.Cyan,
    onSecondary = Color(0xFF041320),
    background = AmplifyPalette.Obsidian,
    onBackground = AmplifyPalette.TextPrimary,
    surface = AmplifyPalette.CardSurface,
    onSurface = AmplifyPalette.TextPrimary,
    surfaceVariant = AmplifyPalette.PillSurface,
    onSurfaceVariant = AmplifyPalette.TextMuted,
    error = AmplifyPalette.Error,
)

@Composable
fun AmplifyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AmplifyDarkColors,
        content = content,
    )
}
