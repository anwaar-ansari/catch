package com.anwaa.catchapp.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val CatchColors = lightColorScheme(
    primary = Moss,
    onPrimary = White,
    primaryContainer = MossSoft,
    onPrimaryContainer = MossDark,
    secondary = Terracotta,
    onSecondary = White,
    secondaryContainer = TerracottaSoft,
    onSecondaryContainer = Ink,
    tertiary = Lime,
    onTertiary = Ink,
    tertiaryContainer = LimeSoft,
    onTertiaryContainer = Ink,
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = PaperDeep,
    onSurfaceVariant = InkSoft,
    surfaceContainerLowest = White,
    surfaceContainerLow = Card,
    surfaceContainer = PaperDeep,
    surfaceContainerHigh = Sage,
    surfaceContainerHighest = MossSoft,
    outline = LineStrong,
    outlineVariant = Line,
    error = Error,
    onError = White,
    errorContainer = ErrorSoft,
    onErrorContainer = Ink,
    scrim = Ink,
)

@Composable
fun CatchTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = Paper.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = true
            controller.isAppearanceLightNavigationBars = true
        }
    }
    MaterialTheme(
        colorScheme = CatchColors,
        typography = CatchTypography,
        shapes = CatchShapes,
        content = content,
    )
}
