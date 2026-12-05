package org.churchpresenter.theme

import androidx.compose.foundation.LocalScrollbarStyle
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp

/** The Dark theme, with Material's own container tones: the standalone Converter has always drawn those. */
private val ConverterColorScheme = colorSchemeFor(ThemeMode.DARK).copy(
    surfaceContainer = darkColorScheme().surfaceContainer,
    surfaceContainerHigh = darkColorScheme().surfaceContainerHigh,
)

/**
 * The theme of the Converter run on its own, with no app around it to follow. Inside the app the
 * Converter draws in the app's theme and must not be wrapped in this.
 */
@Composable
fun ConverterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ConverterColorScheme,
        typography = AppTypography,
        shapes = Shapes(
            extraSmall = DefaultAppShapes.tag,
            small = DefaultAppShapes.chip,
            medium = DefaultAppShapes.control,
            large = DefaultAppShapes.card,
            extraLarge = DefaultAppShapes.panel,
        ),
    ) {
        CompositionLocalProvider(
            LocalScrollbarStyle provides ScrollbarStyle(
                minimalHeight = 16.dp,
                thickness = 5.dp,
                shape = DefaultAppShapes.tag,
                hoverDurationMillis = 150,
                unhoverColor = ConverterColorScheme.onSurface.copy(alpha = 0.25f),
                hoverColor = ConverterColorScheme.onSurface.copy(alpha = 0.45f),
            ),
            content = content,
        )
    }
}
