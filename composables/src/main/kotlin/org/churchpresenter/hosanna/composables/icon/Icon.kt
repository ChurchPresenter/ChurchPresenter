package org.churchpresenter.hosanna.composables.icon

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.paint
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import org.churchpresenter.hosanna.composables.defaults.IconDefaults

/**
 * A picture that is not a control, drawn in one color.
 *
 * @param painter the picture.
 * @param contentDescription what a screen reader says; null for a picture that only decorates.
 * @param modifier applied to the icon.
 * @param tint the color it is drawn in; [Color.Unspecified] keeps the picture's own colors.
 */
@Composable
fun Icon(
    painter: Painter,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    val named = if (contentDescription != null) {
        Modifier.semantics {
            this.contentDescription = contentDescription
            role = Role.Image
        }
    } else {
        Modifier
    }
    val intrinsic = painter.intrinsicSize
    val unsized = intrinsic == Size.Unspecified || (intrinsic.width.isInfinite() && intrinsic.height.isInfinite())
    Box(
        modifier
            .then(if (unsized) Modifier.size(IconDefaults.Size) else Modifier)
            .paint(
                painter,
                contentScale = ContentScale.Fit,
                colorFilter = if (tint == Color.Unspecified) null else ColorFilter.tint(tint),
            )
            .then(named),
    )
}

/** [Icon] for a vector picture. */
@Composable
fun Icon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    Icon(rememberVectorPainter(imageVector), contentDescription, modifier, tint)
}
