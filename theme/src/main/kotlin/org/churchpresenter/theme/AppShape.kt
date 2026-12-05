package org.churchpresenter.theme

import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * What the app's own surfaces draw of the radius they are written with. It is not a setting: how
 * rounded the app is, is [ROUNDNESS].
 *
 * The corners are plain circular ones, not squircles. A squircle was tried: every one is an arbitrary
 * path, which Skia fills, clips and shadows without the fast path it has for a rounded rectangle, and
 * animated screens drew about four times slower -- for a curve that differs by under half a pixel at
 * the three-to-nine dp these corners come to.
 */
const val CORNER_SCALE = 0.6f

/** [size] × [CORNER_SCALE] × [ROUNDNESS]. Feature code names a role of `AppTheme.shapes` instead. */
@Suppress("FunctionNaming") // Stands in for a constructor, as Compose's own RoundedCornerShape(...) does.
fun AppShape(size: Dp): RoundedCornerShape = RoundedCornerShape(size * CORNER_SCALE * ROUNDNESS)

/** [AppShape] with a radius per corner, each × [CORNER_SCALE]. Omitted corners are square. */
@Suppress("FunctionNaming") // Stands in for a constructor, as Compose's own RoundedCornerShape(...) does.
fun AppShape(
    topStart: Dp = 0.dp,
    topEnd: Dp = 0.dp,
    bottomEnd: Dp = 0.dp,
    bottomStart: Dp = 0.dp,
): RoundedCornerShape = RoundedCornerShape(
    topStart = topStart * CORNER_SCALE * ROUNDNESS,
    topEnd = topEnd * CORNER_SCALE * ROUNDNESS,
    bottomEnd = bottomEnd * CORNER_SCALE * ROUNDNESS,
    bottomStart = bottomStart * CORNER_SCALE * ROUNDNESS,
)

/** [AppShape] with every corner [percent] of the shorter side -- not scaled, so 50 is still a pill. */
@Suppress("FunctionNaming") // Stands in for a constructor, as Compose's own RoundedCornerShape(...) does.
fun AppShape(percent: Int): RoundedCornerShape = RoundedCornerShape(percent)

/** [AppShape] with every corner [corner], used as given. */
@Suppress("FunctionNaming") // Stands in for a constructor, as Compose's own RoundedCornerShape(...) does.
fun AppShape(corner: CornerSize): RoundedCornerShape = RoundedCornerShape(corner)
