package com.example.footballprediction

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object Palette {
    val Navy = Color(0xFF050B1A)
    val Surface = Color(0xFF0E1A36)
    val SurfaceHigh = Color(0xFF17274D)
    val Outline = Color(0xFF243767)
    val Royal = Color(0xFF4169E1)
    val RoyalBright = Color(0xFF7C9BFF)
    val Sky = Color(0xFF52C7FF)
    val Text = Color(0xFFF4F7FF)
    val TextSoft = Color(0xFF9DACD0)
    val Live = Color(0xFFFF5D6C)
    val Amber = Color(0xFFFFC857)

    val Background = Brush.verticalGradient(listOf(Color(0xFF0B1638), Navy, Navy))
    val Hero = Brush.linearGradient(listOf(Color(0xFF1B2F7A), Color(0xFF4169E1)))
    val Bar = Brush.horizontalGradient(listOf(Royal, Sky))
}

private val AppTypography = Typography(
    headlineMedium = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold),
    titleLarge = TextStyle(fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
)

@Composable
fun FootballTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Palette.Royal,
            onPrimary = Color.White,
            background = Palette.Navy,
            onBackground = Palette.Text,
            surface = Palette.Surface,
            onSurface = Palette.Text
        ),
        typography = AppTypography,
        content = content
    )
}
