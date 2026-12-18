package dev.gaurav.cointrack

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val sans = FontFamily(
    Font(R.font.dm_regular),
    Font(R.font.dm_medium, FontWeight.Medium),
    Font(R.font.dm_semibold, FontWeight.SemiBold),
    Font(R.font.dm_bold, FontWeight.Bold)
)

internal fun typeStyle(size: Int, weight: Int) = TextStyle(
    fontFamily = sans, fontWeight = FontWeight(weight), fontSize = size.sp,
    fontFeatureSettings = "tnum",
    letterSpacing = (if (size >= 24) -.033 * size else if (size >= 16) -.25 else 0.0).sp,
    lineHeight = (size * if (size >= 24) 1.16 else 1.32).sp
)

private val type = Typography(
    displayLarge = typeStyle(62, 700), displayMedium = typeStyle(52, 700), displaySmall = typeStyle(40, 700),
    headlineLarge = typeStyle(34, 700), headlineMedium = typeStyle(30, 700), headlineSmall = typeStyle(26, 700),
    titleLarge = typeStyle(22, 700), titleMedium = typeStyle(17, 600), titleSmall = typeStyle(15, 600),
    bodyLarge = typeStyle(16, 500), bodyMedium = typeStyle(14, 500), bodySmall = typeStyle(13, 500),
    labelLarge = typeStyle(15, 600), labelMedium = typeStyle(13, 600), labelSmall = typeStyle(12, 600)
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(20.dp), extraLarge = RoundedCornerShape(28.dp)
)

internal fun Palette.scheme(): ColorScheme {
    val base = if (night) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent, onPrimary = on, primaryContainer = soft, onPrimaryContainer = text,
        inversePrimary = if (night) on else surface,
        secondary = secondary, onSecondary = on, secondaryContainer = tint(secondary), onSecondaryContainer = text,
        tertiary = positive, onTertiary = on, tertiaryContainer = tint(positive), onTertiaryContainer = text,
        background = paper, onBackground = text, surface = paper, onSurface = text,
        surfaceVariant = surface, onSurfaceVariant = faint, surfaceTint = accent,
        inverseSurface = text, inverseOnSurface = paper, outline = outline, outlineVariant = rule,
        error = alert, onError = onAlert, errorContainer = tint(alert), onErrorContainer = text,
        surfaceDim = if (night) paper else raised, surfaceBright = if (night) raised else surface,
        surfaceContainerLowest = if (night) paper else surface, surfaceContainerLow = lerp(paper, surface, .6f),
        surfaceContainer = surface, surfaceContainerHigh = lerp(surface, raised, .55f), surfaceContainerHighest = raised
    )
}

private val LocalPalette = compositionLocalOf<Palette> { error("CointrackTheme is missing") }
val colors: Palette @Composable get() = LocalPalette.current

@Composable
internal fun rememberPalette(appearance: Appearance): Palette {
    val dark = isSystemInDarkTheme()
    return remember(appearance, dark) { appearance.palette(dark) }
}

@Composable
fun CointrackTheme(palette: Palette, content: @Composable () -> Unit) {
    val scheme = remember(palette) { palette.scheme() }
    val selection = remember(palette) { TextSelectionColors(palette.accent, palette.accent.copy(alpha = .32f)) }
    MaterialTheme(colorScheme = scheme, typography = type, shapes = shapes) {
        CompositionLocalProvider(
            LocalPalette provides palette, LocalContentColor provides palette.text,
            LocalTextSelectionColors provides selection, content = content
        )
    }
}
