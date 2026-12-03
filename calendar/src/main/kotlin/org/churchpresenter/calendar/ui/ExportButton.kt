package org.churchpresenter.calendar.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.calendar.generated.resources.Res
import org.churchpresenter.calendar.generated.resources.calendar_export_pdf
import org.churchpresenter.calendar.generated.resources.calendar_export_public
import org.churchpresenter.calendar.generated.resources.calendar_export_public_sub
import org.churchpresenter.calendar.generated.resources.calendar_export_staff
import org.churchpresenter.calendar.generated.resources.calendar_export_staff_sub
import org.churchpresenter.calendar.model.PdfAudience
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import org.churchpresenter.calendar.generated.resources.calendar_export_choose
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.icons.generated.resources.ic_arrow_down
import org.churchpresenter.icons.generated.resources.ic_check
import org.jetbrains.compose.resources.painterResource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.StateAlpha
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.padding

/**
 * Export as a split button: the left half exports the copy last chosen, the right half names it
 * and opens the choice between the public and the staff copy -- picking one exports it.
 *
 * The kit has no split button, so this one is drawn here from the kit's own roles: the secondary
 * neutral button's fill and ink, its hover layer, its label type and its corner, and the kit
 * menu's surface for the choice.
 */
@Composable
internal fun ExportSplitButton(
    audience: PdfAudience,
    onExport: (PdfAudience) -> Unit,
) {
    val colors = AppTheme.colors
    val ink = colors.onSecondaryContainer
    val shape = AppTheme.shapes.m
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .height(SPLIT_HEIGHT)
                .clip(shape)
                .background(colors.secondaryContainer),
        ) {
            SplitHalf(onClick = { onExport(audience) }, start = 12.dp, end = 12.dp) {
                Icon(
                    rememberVectorPainter(Icons.Filled.PictureAsPdf),
                    contentDescription = null,
                    tint = ink,
                    modifier = Modifier.size(16.dp),
                )
                SplitText(stringResource(Res.string.calendar_export_pdf), ink)
            }
            Box(
                Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .padding(vertical = 7.dp)
                    .background(ink.copy(alpha = DIVIDER_ALPHA))
            )
            val choose = stringResource(Res.string.calendar_export_choose)
            SplitHalf(
                onClick = { open = true },
                start = 10.dp,
                end = 6.dp,
                modifier = Modifier.semantics { contentDescription = choose },
            ) {
                SplitText(audienceLabel(audience), colors.primary)
                Icon(
                    painterResource(IconRes.drawable.ic_arrow_down),
                    contentDescription = null,
                    tint = ink,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.width(MENU_WIDTH),
            shape = AppTheme.shapes.l,
            containerColor = colors.surfaceContainerHigh,
        ) {
            PdfAudience.entries.forEach { entry ->
                DropdownMenuItem(
                    text = {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            Text(
                                text = audienceLabel(entry),
                                style = AppTheme.typography.label,
                                color = colors.onSurface,
                            )
                            Text(
                                text = stringResource(
                                    if (entry == PdfAudience.PUBLIC) {
                                        Res.string.calendar_export_public_sub
                                    } else {
                                        Res.string.calendar_export_staff_sub
                                    }
                                ),
                                style = AppTheme.typography.caption,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    },
                    trailingIcon = if (entry == audience) {
                        {
                            Icon(
                                painterResource(IconRes.drawable.ic_check),
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        open = false
                        onExport(entry)
                    },
                )
            }
        }
    }
}

/** One half of the split button: its own hover and press layer over the shared fill. */
@Composable
private fun SplitHalf(
    onClick: () -> Unit,
    start: Dp,
    end: Dp,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val layer = when {
        pressed -> StateAlpha.PRESSED
        hovered -> StateAlpha.HOVER
        else -> 0f
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        modifier = modifier
            .fillMaxHeight()
            .background(AppTheme.colors.onSecondaryContainer.copy(alpha = layer))
            .hoverable(source)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(start = start, end = end),
        content = content,
    )
}

@Composable
private fun SplitText(text: String, color: Color) {
    Text(text = text, style = AppTheme.typography.label, color = color, maxLines = 1, softWrap = false)
}

@Composable
private fun audienceLabel(audience: PdfAudience): String = stringResource(
    if (audience == PdfAudience.PUBLIC) Res.string.calendar_export_public else Res.string.calendar_export_staff
)

private val SPLIT_HEIGHT = 34.dp
private val MENU_WIDTH = 300.dp
private const val DIVIDER_ALPHA = 0.25f
