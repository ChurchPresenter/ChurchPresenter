package org.churchpresenter.theme

import androidx.compose.ui.graphics.Color

/** What a stored color that cannot be read is drawn as, outside a composition. */
object FallbackColors {
    /** A swatch of an unknown color. */
    val swatch: Color = Color.Gray

    /** Ink or paper of an unknown color. */
    val ink: Color = Color.Black
}
