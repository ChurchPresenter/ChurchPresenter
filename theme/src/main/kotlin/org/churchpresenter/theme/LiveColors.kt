package org.churchpresenter.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/*
 * The colour that marks what is on screen right now: the live column of a split browser and the
 * live row inside it.
 *
 * One per theme rather than one per light/dark half like [SemanticColors], because its job is to be
 * told apart at a glance from the theme's own selection colour (`primary`), and the nine themes'
 * primaries cover most of the wheel. Each is picked to sit well away from its theme's primary and to
 * read on its surface; no two themes share one, so an operator moving between machines learns which
 * colour means live on each. A custom theme takes the complement of its own accent.
 */

private val LIVE_LIGHT = Color(0xFFC62828) // crimson against slate grey
private val LIVE_WARM = Color(0xFF00796B) // teal against brown
private val LIVE_OCEAN = Color(0xFFD9480F) // burnt orange against blue-teal
private val LIVE_ROSE = Color(0xFF2E7D4F) // emerald against rose
private val LIVE_SLATE = Color(0xFFAD1457) // magenta against steel blue
private val LIVE_SAND = Color(0xFF1E5BC6) // royal blue against taupe
private val LIVE_DARK = Color(0xFFFF6B6B) // coral against light blue
private val LIVE_STUDIO = Color(0xFF4DD0E1) // cyan against gold
private val LIVE_MIDNIGHT = Color(0xFFFFB300) // amber against periwinkle
private val LIVE_FOREST = Color(0xFFFF7AB6) // pink against mint
private val LIVE_MOCHA = Color(0xFFA6E3A1) // green against lavender
private val LIVE_PLUM = Color(0xFF5EEAD4) // aqua against orchid

private const val CUSTOM_HUE_TURN = 180f
private const val FULL_TURN = 360f
private const val CUSTOM_SATURATION = 0.7f
private const val CUSTOM_LIGHTNESS_DARK = 0.65f
private const val CUSTOM_LIGHTNESS_LIGHT = 0.4f
private const val ON_LIVE_THRESHOLD = 0.5f

/** The live colour of [themeMode]; [systemDark] and [custom] resolve System and Custom as the scheme does. */
fun liveColorFor(
    themeMode: ThemeMode,
    systemDark: Boolean = true,
    custom: ThemeCustomization = ThemeCustomization(),
): Color = when (themeMode) {
    ThemeMode.LIGHT -> LIVE_LIGHT
    ThemeMode.DARK -> LIVE_DARK
    ThemeMode.SYSTEM -> if (systemDark) LIVE_DARK else LIVE_LIGHT
    ThemeMode.WARM -> LIVE_WARM
    ThemeMode.OCEAN -> LIVE_OCEAN
    ThemeMode.ROSE -> LIVE_ROSE
    ThemeMode.MIDNIGHT -> LIVE_MIDNIGHT
    ThemeMode.FOREST -> LIVE_FOREST
    ThemeMode.MOCHA -> LIVE_MOCHA
    ThemeMode.STUDIO -> LIVE_STUDIO
    ThemeMode.SLATE -> LIVE_SLATE
    ThemeMode.SAND -> LIVE_SAND
    ThemeMode.PLUM -> LIVE_PLUM
    ThemeMode.CUSTOM -> Color.hsl(
        (Hsl.of(custom.accent).hue + CUSTOM_HUE_TURN) % FULL_TURN,
        CUSTOM_SATURATION,
        if (custom.dark) CUSTOM_LIGHTNESS_DARK else CUSTOM_LIGHTNESS_LIGHT,
    )
}

internal val LocalLiveColor = staticCompositionLocalOf { LIVE_LIGHT }

/** `MaterialTheme.liveColor` -- what is on screen now, in this theme's own colour. */
val MaterialTheme.liveColor: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalLiveColor.current

/** Text and icons drawn on [liveColor]: black on the light ones, white on the dark. */
val MaterialTheme.onLiveColor: Color
    @Composable
    @ReadOnlyComposable
    get() = if (LocalLiveColor.current.luminance() > ON_LIVE_THRESHOLD) Color.Black else Color.White
