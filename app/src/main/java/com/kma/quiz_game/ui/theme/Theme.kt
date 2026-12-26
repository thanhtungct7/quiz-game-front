package com.kma.quiz_game.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

// Các vai container và surfaceContainer được ghi rõ ra, và đó là cố ý: để mặc cho giá trị mặc định
// của Material thì chúng ra màu hoa oải hương, mà đó đúng là thứ thanh dưới và banner benchmark đã hiện.
private val DarkColorScheme = darkColorScheme(
    primary = Green500,
    onPrimary = SurfaceLight,
    primaryContainer = Color(0xFF1A3224),
    onPrimaryContainer = Green100,
    secondary = Sky500,
    onSecondary = SurfaceLight,
    secondaryContainer = Color(0xFF142F3E),
    onSecondaryContainer = Sky100,
    tertiary = Indigo500,
    error = Rose500,
    background = NightBg,
    onBackground = OnDarkPrimary,
    surface = NightSurface,
    onSurface = OnDarkPrimary,
    surfaceVariant = NightSurfaceHigh,
    onSurfaceVariant = Neutral400,
    surfaceContainerLowest = NightBg,
    surfaceContainerLow = Color(0xFF13202B),
    surfaceContainer = NightSurface,
    surfaceContainerHigh = NightSurfaceHigh,
    surfaceContainerHighest = NightSurfaceHighest,
    outline = NightBorder,
)

private val LightColorScheme = lightColorScheme(
    primary = Green500,
    onPrimary = SurfaceLight,
    primaryContainer = Green100,
    onPrimaryContainer = Green900,
    secondary = Sky500,
    onSecondary = SurfaceLight,
    secondaryContainer = Sky100,
    onSecondaryContainer = Sky900,
    tertiary = Indigo500,
    error = Rose500,
    background = BackgroundLight,
    onBackground = Neutral800,
    surface = SurfaceLight,
    onSurface = Neutral800,
    surfaceVariant = Neutral050,
    onSurfaceVariant = Neutral600,
    surfaceContainerLowest = SurfaceLight,
    surfaceContainerLow = SurfaceLight,
    surfaceContainer = SurfaceLight,
    surfaceContainerHigh = Neutral050,
    surfaceContainerHighest = Neutral100,
    outline = Neutral100,
)

val MaterialTheme.extendedColors: ExtendedColors
    @Composable
    @ReadOnlyComposable
    get() = LocalExtendedColors.current

@Composable
fun Quiz_gameTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = Shapes,
            content = content
        )
    }
}
