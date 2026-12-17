package com.lernspace.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import com.lernspace.app.core.i18n.LocalAppLanguage
import com.lernspace.app.data.local.AppSettingsManager

private val LightColorScheme = lightColorScheme(
    primary = BaseDark,
    onPrimary = BaseSurfaceCard,
    primaryContainer = BaseDarkContainer,
    secondary = Color(0xFF000000),
    secondaryContainer = Color(0xFFF4F4F5),
    tertiary = Color(0xFF18181B),
    background = BaseSurface,
    surface = BaseSurfaceCard,
    surfaceVariant = BaseSurfaceLow,
    surfaceContainerHighest = Color(0xFFE2E8F0),
    outline = Color(0xFF64748B),
    outlineVariant = BaseBorder,
    error = AccentRed,
    errorContainer = Color(0xFFFEF2F2)
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkHeading,
    onPrimary = DarkSurface,
    primaryContainer = DarkContainer,
    onPrimaryContainer = DarkHeading,
    secondary = DarkHeading,
    onSecondary = DarkSurface,
    secondaryContainer = DarkSurfaceLow,
    onSecondaryContainer = DarkTextPrimary,
    tertiary = Color(0xFFD4D4D8),
    background = DarkSurface,
    onBackground = DarkTextPrimary,
    surface = DarkSurfaceCard,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceLow,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerHighest = DarkContainer,
    outline = Color(0xFF717682),
    outlineVariant = DarkBorder,
    error = Color(0xFFF87171),
    errorContainer = Color(0xFF3B1B1E)
)

@Composable
fun LernspaceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    CompositionLocalProvider(
        LocalIsDarkTheme provides darkTheme,
        LocalAppLanguage provides AppSettingsManager.appLanguage
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
