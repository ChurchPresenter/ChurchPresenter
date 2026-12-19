package org.churchpresenter.theme

import androidx.compose.ui.graphics.Color

/** The chip behind a live tool's icon, and the icon on it. */
data class LiveToolTint(val chip: Color, val icon: Color)

/** A live tool's tint in a dark theme and in a light one. */
data class LiveToolTints(val dark: LiveToolTint, val light: LiveToolTint)

/** The hue each live tool is told apart by. */
object LiveToolPalette {
    val message = LiveToolTints(
        LiveToolTint(Color(0xFF1E3A56), Color(0xFF92D0FF)),
        LiveToolTint(Color(0xFFD8EEFF), Color(0xFF0465AF)),
    )
    val props = LiveToolTints(
        LiveToolTint(Color(0xFF3D3052), Color(0xFFD5BAFF)),
        LiveToolTint(Color(0xFFEFE6FF), Color(0xFF714CA6)),
    )
    val macros = LiveToolTints(
        LiveToolTint(Color(0xFF1B412A), Color(0xFF8EE0AB)),
        LiveToolTint(Color(0xFFD7F4E0), Color(0xFF00793D)),
    )
    val clear = LiveToolTints(
        LiveToolTint(Color(0xFF532B28), Color(0xFFFFAEA6)),
        LiveToolTint(Color(0xFFFFE2DE), Color(0xFFA43B38)),
    )
    val preview = LiveToolTints(
        LiveToolTint(Color(0xFF043F4D), Color(0xFF6EDBFC)),
        LiveToolTint(Color(0xFFCFF2FE), Color(0xFF00739A)),
    )
}
