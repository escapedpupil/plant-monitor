package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.ThemeMode

private val LightColorScheme = lightColorScheme(
    primary = SagePrimary,
    onPrimary = IvorySurface,
    primaryContainer = SagePrimaryContainer,
    onPrimaryContainer = SageOnPrimaryContainer,
    secondary = TerracottaSecondary,
    onSecondary = IvorySurface,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = TerracottaOnContainer,
    tertiary = MossTertiary,
    onTertiary = IvorySurface,
    tertiaryContainer = MossContainer,
    background = CreamBackground,
    onBackground = InkPrimary,
    surface = IvorySurface,
    onSurface = InkPrimary,
    surfaceVariant = WarmSandContainer,
    onSurfaceVariant = InkSecondary,
    outline = WarmLine,
    outlineVariant = WarmLine.copy(alpha = 0.6f),
    error = SoftError
)

private val SoftErrorDark = androidx.compose.ui.graphics.Color(0xFFE08C83)

private val DarkColorScheme = darkColorScheme(
    primary = NightSagePrimary,
    onPrimary = NightBackground,
    primaryContainer = NightSageContainer,
    onPrimaryContainer = NightSageOnContainer,
    secondary = NightTerracotta,
    onSecondary = NightBackground,
    secondaryContainer = NightTerracottaContainer,
    onSecondaryContainer = NightInkPrimary,
    tertiary = NightMossTertiary,
    onTertiary = NightBackground,
    background = NightBackground,
    onBackground = NightInkPrimary,
    surface = NightSurface,
    onSurface = NightInkPrimary,
    surfaceVariant = NightContainer,
    onSurfaceVariant = NightInkSecondary,
    outline = NightLine,
    outlineVariant = NightLine.copy(alpha = 0.6f),
    error = SoftErrorDark
)

private val BotanicalShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ZhiYuTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val botanicalColors = if (darkTheme) DarkBotanicalColors else LightBotanicalColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalBotanicalColors provides botanicalColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = BotanicalShapes,
            content = content
        )
    }
}
