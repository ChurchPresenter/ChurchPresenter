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

/** Draws the row's buttons in the accent where it reads on [cardBg], else in white or black. */
@Composable
internal fun Modifier.rowButtonInk(cardBg: Color, alpha: Float = 1f): Modifier {
    val accent = AppTheme.colors.primary
    val pressedBg = accent.copy(alpha = StateAlpha.PRESSED).compositeOver(cardBg)
    val ink = Utils.ensureContrast(accent, pressedBg)
    return graphicsLayer {
        this.alpha = alpha
        colorFilter = ColorFilter.tint(ink)
    }
}
