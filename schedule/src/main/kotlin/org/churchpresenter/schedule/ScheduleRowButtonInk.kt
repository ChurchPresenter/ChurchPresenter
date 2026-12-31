package org.churchpresenter.schedule

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import org.churchpresenter.sharedui.utils.Utils
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.StateAlpha

/** [accent] where it reads on [cardBg], a pressed button's wash included, else white or black. */
internal fun rowButtonInkColor(accent: Color, cardBg: Color): Color =
    Utils.ensureContrast(accent, accent.copy(alpha = StateAlpha.PRESSED).compositeOver(cardBg))

/** Draws the row's buttons in [rowButtonInkColor], fading with [alpha]. */
@Composable
internal fun Modifier.rowButtonInk(cardBg: Color, alpha: Float = 1f): Modifier {
    val ink = rowButtonInkColor(AppTheme.colors.primary, cardBg)
    return graphicsLayer {
        this.alpha = alpha
        colorFilter = ColorFilter.tint(ink)
    }
}
