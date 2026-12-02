package org.churchpresenter.lottiegen.ui.components

import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import org.churchpresenter.theme.AppShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.LocalContentColor
import org.churchpresenter.lottiegen.ui.Tokens
import org.churchpresenter.theme.RaisedFill
import org.churchpresenter.theme.components.SegmentTrack
import org.churchpresenter.theme.components.SegmentTrackItem
import org.churchpresenter.theme.elevationPalette
import org.churchpresenter.theme.raised
import org.churchpresenter.theme.sunken

/** Hover tooltip wrapper for control-panel widgets. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HoverTooltip(text: String, content: @Composable () -> Unit) {
    TooltipArea(
        tooltip = {
            Surface(
                shape = AppShape(6.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface
            ) {
                Text(
                    text,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        },
        content = content
    )
}

/** The amber used to warn that a field won't render — not a Material or [Tokens] role. */
private val WarningAmber = Color(0xFFFFC107)

/** Marks a field whose own "Hide X" checkbox is checked elsewhere in the panel. */
@Composable
fun HiddenFieldWarning(tooltip: String) {
    HoverTooltip(tooltip) {
        Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            Icon(
                Icons.Default.Warning,
                contentDescription = null,
                tint = WarningAmber,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * A square check: sunken while clear, a raised accent key with a check mark when ticked -- the
 * app's own checkbox look.
 */
@Composable
fun LottieCheckbox(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = elevationPalette()
    val boxShape = AppShape(5.dp)
    Row(
        modifier = modifier.clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .size(17.dp)
                .then(
                    if (checked) {
                        Modifier.raised(boxShape, palette.accent, palette, lift = 2.dp)
                    } else {
                        Modifier.sunken(boxShape, palette)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    tint = palette.accent.ink,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
        Text(
            label,
            fontSize = 12.5.sp,
            color = if (checked) Tokens.PrimaryText else Tokens.LabelText,
            maxLines = 1
        )
    }
}

/**
 * A segmented control: the app's sunken track with the chosen option raised. [selectedIndex] may
 * be -1 when the current config matches no preset, in which case every segment renders flat.
 */
@Composable
fun SegmentedButtons(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    SegmentTrack(modifier = modifier.fillMaxWidth(), shape = AppShape(9.dp)) {
        labels.forEachIndexed { i, label ->
            val active = i == selectedIndex
            SegmentTrackItem(
                selected = active,
                onClick = { onSelect(i) },
                modifier = Modifier.weight(1f).height(28.dp),
            ) {
                Text(
                    label,
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = LocalContentColor.current,
                    maxLines = 1
                )
            }
        }
    }
}

/** The primary action (Download JSON / Save Lower Third). */
@Composable
fun AccentButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    StandardButton(text = text, onClick = onClick, modifier = modifier)
}

/** The neutral secondary action. */
@Composable
fun SubtleButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    StandardButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        hierarchy = ButtonHierarchy.Secondary,
        intent = ButtonIntent.Neutral,
    )
}

/** The small ✕ used to remove a saved preset or color theme -- a destructive key. */
@Composable
fun DeleteIconButton(onClick: () -> Unit, contentDescription: String = "Delete") {
    SmallIconButton(Icons.Default.Close, onClick, contentDescription, elevationPalette().danger)
}

/** The small pencil that opens a row's fuller controls. */
@Composable
fun EditIconButton(onClick: () -> Unit, contentDescription: String = "Edit") {
    SmallIconButton(Icons.Default.Edit, onClick, contentDescription, elevationPalette().key)
}

/** A 24dp raised key around one icon, the shape the ✕ and the pencil share. */
@Composable
private fun SmallIconButton(icon: ImageVector, onClick: () -> Unit, contentDescription: String, fill: RaisedFill) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .raisedKey(AppShape(6.dp), fill, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = fill.ink,
            modifier = Modifier.size(13.dp)
        )
    }
}
