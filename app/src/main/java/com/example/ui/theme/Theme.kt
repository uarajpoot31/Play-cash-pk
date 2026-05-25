package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    secondary = GoldPrimary,
    tertiary = EmeraldLight,
    background = CharcoalBg,
    surface = SlateSurface,
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    onBackground = Color(0xFFECEFF1),
    onSurface = Color(0xFFECEFF1),
    error = NeonError
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldDark,
    secondary = GoldSecondary,
    tertiary = EmeraldPrimary,
    background = PremiumWhiteBg,
    surface = CleanWhiteSurface,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFF1E293B),
    onSurface = Color(0xFF1E293B),
    error = NeonError
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true, // We can toggle this from UI
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
