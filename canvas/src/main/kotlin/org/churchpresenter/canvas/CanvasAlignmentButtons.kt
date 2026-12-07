package org.churchpresenter.canvas

import androidx.compose.runtime.Composable
import org.churchpresenter.hosanna.composables.button.TextAlignmentButtons
import org.churchpresenter.hosanna.composables.model.TextAlignment
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.align_bottom
import org.churchpresenter.strings.generated.resources.align_center
import org.churchpresenter.strings.generated.resources.align_left
import org.churchpresenter.strings.generated.resources.align_middle
import org.churchpresenter.strings.generated.resources.align_right
import org.churchpresenter.strings.generated.resources.align_top
import org.jetbrains.compose.resources.stringResource

/**
 * Where text sits in its box, across and down, as the `left`/`center`/`right` and `top`/`center`/`bottom`
 * a scene stores. [onHorizontal] and [onVertical] get the stored word for the side picked.
 */
@Composable
internal fun CanvasAlignmentButtons(
    horizontal: String,
    vertical: String,
    onHorizontal: (String) -> Unit,
    onVertical: (String) -> Unit,
) {
    val names = mapOf(
        TextAlignment.Left to stringResource(Res.string.align_left),
        TextAlignment.Center to stringResource(Res.string.align_center),
        TextAlignment.Right to stringResource(Res.string.align_right),
        TextAlignment.Top to stringResource(Res.string.align_top),
        TextAlignment.Middle to stringResource(Res.string.align_middle),
        TextAlignment.Bottom to stringResource(Res.string.align_bottom),
    )
    TextAlignmentButtons(
        horizontal = ACROSS.entries.firstOrNull { it.value == horizontal }?.key,
        vertical = DOWN.entries.firstOrNull { it.value == vertical }?.key,
        onAlignmentChange = { picked ->
            ACROSS[picked]?.let(onHorizontal) ?: DOWN[picked]?.let(onVertical)
        },
        contentDescription = { names.getValue(it) },
        shown = names.keys,
    )
}

private val ACROSS = mapOf(
    TextAlignment.Left to "left",
    TextAlignment.Center to "center",
    TextAlignment.Right to "right",
)
private val DOWN = mapOf(
    TextAlignment.Top to "top",
    TextAlignment.Middle to "center",
    TextAlignment.Bottom to "bottom",
)
