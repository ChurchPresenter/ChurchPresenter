package org.churchpresenter.hosanna.composables.surface

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import org.churchpresenter.hosanna.composables.defaults.DividerDefaults
import org.churchpresenter.theme.AppTheme

/** A line across the width, between what is above and what is below. */
@Composable
fun HorizontalDivider(
    modifier: Modifier = Modifier,
    thickness: Dp = DividerDefaults.Thickness,
    color: Color = AppTheme.colors.outlineVariant,
) {
    Canvas(modifier.fillMaxWidth().height(thickness)) {
        val middle = thickness.toPx() / 2
        drawLine(color, Offset(0f, middle), Offset(size.width, middle), thickness.toPx())
    }
}

/** A line down the height, between what is on either side. */
@Composable
fun VerticalDivider(
    modifier: Modifier = Modifier,
    thickness: Dp = DividerDefaults.Thickness,
    color: Color = AppTheme.colors.outlineVariant,
) {
    Canvas(modifier.fillMaxHeight().width(thickness)) {
        val middle = thickness.toPx() / 2
        drawLine(color, Offset(middle, 0f), Offset(middle, size.height), thickness.toPx())
    }
}
