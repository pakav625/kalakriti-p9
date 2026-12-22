package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val KalakrutiLightColorScheme = lightColorScheme(
    primary = DeepMaroon,
    onPrimary = Color.White,
    primaryContainer = DeepMaroonSoft,
    onPrimaryContainer = DeepMaroonDark,
    secondary = AntiqueGold,
    onSecondary = Color.White,
    secondaryContainer = AntiqueGoldLight,
    onSecondaryContainer = DarkBrown,
    tertiary = AntiqueGoldDark,
    onTertiary = Color.White,
    background = WarmIvory,
    onBackground = DarkBrown,
    surface = WarmIvory,
    onSurface = DarkBrown,
    surfaceVariant = SandBeige,
    onSurfaceVariant = MutedBrown,
    surfaceContainerLowest = CardSurface,
    surfaceContainerLow = WarmIvory,
    surfaceContainer = SandBeige,
    surfaceContainerHigh = SandBeigeElevated,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder.copy(alpha = 0.65f),
    error = HeritageError,
    onError = Color.White,
    errorContainer = HeritageErrorBg,
    onErrorContainer = HeritageError,
    inverseSurface = DarkBrown,
    inverseOnSurface = WarmIvory,
    inversePrimary = AntiqueGoldLight
)

val KalakrutiShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun KalakrutiTheme(
    content: @Composable () -> Unit
) {
    val colorScheme = KalakrutiLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = true
                    isAppearanceLightNavigationBars = true
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = KalakrutiTypography,
        shapes = KalakrutiShapes,
        content = content
    )
}
