package com.finora.app.presentation.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val LightColors = lightColorScheme(
    primary = FinoraPrimary,
    onPrimary = Color.White,
    secondary = FinoraSecondary,
    onSecondary = Color.White,
    background = FinoraBackgroundLight,
    onBackground = FinoraTextPrimaryLight,
    surface = FinoraSurfaceLight,
    onSurface = FinoraTextPrimaryLight,
    surfaceVariant = FinoraSurfaceVariantLight,
    onSurfaceVariant = FinoraTextSecondaryLight,
    outline = FinoraBorderLight,
    error = FinoraDanger,
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = FinoraSecondary,
    onPrimary = Color.White,
    secondary = Color(0xFF60A5FA),
    onSecondary = FinoraPrimary,
    background = FinoraBackgroundDark,
    onBackground = FinoraTextPrimaryDark,
    surface = FinoraSurfaceDark,
    onSurface = FinoraTextPrimaryDark,
    surfaceVariant = FinoraSurfaceVariantDark,
    onSurfaceVariant = FinoraTextSecondaryDark,
    outline = FinoraBorderDark,
    error = Color(0xFFF87171),
    onError = FinoraPrimary
)

val FinoraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun FinoraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            @Suppress("DEPRECATION")
            window.statusBarColor = Color.Transparent.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = Color.Transparent.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FinoraTypography,
        shapes = FinoraShapes,
        content = content
    )
}
