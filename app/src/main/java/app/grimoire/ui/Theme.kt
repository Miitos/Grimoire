package app.grimoire.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.grimoire.eink.LocalEInk

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrimoireTheme(eink: Boolean = false, content: @Composable () -> Unit) {
    if (eink) {
        // No ripples: each one is a cascade of slow refreshes on e-ink.
        CompositionLocalProvider(LocalEInk provides true, LocalRippleConfiguration provides null) {
            MaterialTheme(colorScheme = EInkColors, shapes = EInkShapes, content = content)
        }
    } else {
        MaterialTheme(
            colorScheme = if (isSystemInDarkTheme()) SuiteDarkColors else SuiteLightColors,
            shapes = SuiteShapes,
            content = content,
        )
    }
}

/**
 * Liseuse mode (Boox Color): always light, black ink on white paper, no pale tints (they vanish
 * on e-ink), and the accent dark and saturated so the colour layer still shows it.
 */
internal val EInkColors = lightColorScheme(
    primary = Color(0xFF6A0080),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE0B0EA),
    onPrimaryContainer = Color(0xFF000000),
    inversePrimary = Color(0xFFE0B0EA),
    secondary = Color(0xFF000000),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC8C8C8),
    onSecondaryContainer = Color(0xFF000000),
    tertiary = Color(0xFF7A1F2E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD8D8D8),
    onTertiaryContainer = Color(0xFF000000),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFEEEEEE),
    onSurfaceVariant = Color(0xFF1A1A1A),
    surfaceTint = Color(0xFFFFFFFF),
    inverseSurface = Color(0xFF000000),
    inverseOnSurface = Color(0xFFFFFFFF),
    error = Color(0xFFA00000),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFFFFF),
    onErrorContainer = Color(0xFFA00000),
    outline = Color(0xFF000000),
    outlineVariant = Color(0xFF555555),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF2F2F2),
    surfaceContainerHighest = Color(0xFFEEEEEE),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFE6E6E6),
)

/** Smaller roundings: curves are jagged on e-ink. */
internal val EInkShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp),
)
