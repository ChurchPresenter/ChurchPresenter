package org.churchpresenter.lottiegen.editor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Rectangle
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.outlined.ChangeHistory
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.Menu
import org.churchpresenter.hosanna.composables.field.MenuItem
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.interaction.rowClick
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.lottiegen.editor.EditorState
import org.churchpresenter.lottiegen.editor.NewElementKind
import org.churchpresenter.lottiegen.editor.addElement
import org.churchpresenter.lottiegen.editor.moveElement
import org.churchpresenter.lottiegen.editor.removeElement
import org.churchpresenter.lottiegen.spec.BackgroundElement
import org.churchpresenter.lottiegen.spec.ElementSpec
import org.churchpresenter.lottiegen.spec.EllipseElement
import org.churchpresenter.lottiegen.spec.ImageElement
import org.churchpresenter.lottiegen.spec.LogoElement
import org.churchpresenter.lottiegen.spec.PathElement
import org.churchpresenter.lottiegen.spec.PolygonElement
import org.churchpresenter.lottiegen.spec.RectElement
import org.churchpresenter.lottiegen.spec.TextElement
import org.churchpresenter.lottiegen.ui.Strings
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08

/**
 * The layer stack: elements listed top → bottom in z-order (first = topmost layer),
 * with selection, reorder, delete, and an add-element menu.
 */
@Composable
fun ElementListPanel(state: EditorState) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                Strings.editorElements,
                style = AppTheme.typography.subtitle,
                color = AppTheme.colors.onSurfaceVariant,
            )
            AddElementButton(state)
        }

        for (element in state.spec.elements) {
            ElementRow(state, element)
        }
    }
}

@Composable
private fun AddElementButton(state: EditorState) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        EditorTooltip(Strings.editorTipAddElement) {
            StandardButton(
                text = Strings.editorAddElement,
                onClick = { expanded = true },
                hierarchy = ButtonHierarchy.Tertiary,
            )
        }
        Menu(
            expanded = expanded,
            onDismiss = { expanded = false },
        ) {
            for (kind in NewElementKind.entries) {
                MenuItem(
                    label = newElementLabel(kind),
                    onClick = {
                        expanded = false
                        state.updateSpec { it.addElement(kind) }
                        state.selectElement(state.spec.elements.firstOrNull()?.id)
                    },
                )
            }
        }
    }
}

@Composable
private fun ElementRow(state: EditorState, element: ElementSpec) {
    val selected = element.id == state.selectedElementId
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (selected) {
                    AppTheme.colors.primary.copy(alpha = 0.12f)
                } else {
                    AppTheme.colors.surface
                },
                AppTheme.shapes.tag,
            )
            .rowClick { state.selectElement(if (selected) null else element.id) }
            .padding(horizontal = spacing04, vertical = spacing02),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = elementIcon(element),
            contentDescription = null,
            tint = if (selected) {
                AppTheme.colors.primary
            } else {
                AppTheme.colors.onSurfaceVariant
            },
            modifier = Modifier.size(16.dp),
        )
        Text(
            element.name,
            style = AppTheme.typography.body,
            color = if (selected) {
                AppTheme.colors.primary
            } else {
                AppTheme.colors.onSurface
            },
            modifier = Modifier.weight(1f).padding(start = spacing08),
        )
        EditorTooltip(Strings.editorTipMoveUp) {
            IconButton(
                icon = rememberVectorPainter(Icons.Default.KeyboardArrowUp),
                contentDescription = Strings.editorMoveUp,
                onClick = { state.updateSpec { it.moveElement(element.id, -1) } },
                size = IconButtonSize.Small,
                hierarchy = ButtonHierarchy.Tertiary,
                intent = ButtonIntent.Neutral,
            )
        }
        EditorTooltip(Strings.editorTipMoveDown) {
            IconButton(
                icon = rememberVectorPainter(Icons.Default.KeyboardArrowDown),
                contentDescription = Strings.editorMoveDown,
                onClick = { state.updateSpec { it.moveElement(element.id, +1) } },
                size = IconButtonSize.Small,
                hierarchy = ButtonHierarchy.Tertiary,
                intent = ButtonIntent.Neutral,
            )
        }
        EditorTooltip(Strings.editorTipDeleteElement) {
            IconButton(
                icon = rememberVectorPainter(Icons.Default.Delete),
                contentDescription = Strings.editorDelete,
                onClick = {
                    if (selected) state.selectElement(null)
                    state.updateSpec { it.removeElement(element.id) }
                },
                size = IconButtonSize.Small,
                hierarchy = ButtonHierarchy.Tertiary,
                intent = ButtonIntent.Critical,
            )
        }
    }
}

private fun elementIcon(element: ElementSpec): ImageVector = when (element) {
    is RectElement -> Icons.Default.CropSquare
    is EllipseElement -> Icons.Default.Circle
    is PolygonElement -> Icons.Outlined.ChangeHistory
    is PathElement -> Icons.Default.Gesture
    is TextElement -> Icons.Default.TextFields
    is LogoElement -> Icons.Default.Image
    is ImageElement -> Icons.Outlined.Photo
    is BackgroundElement -> Icons.Default.Rectangle
}

private fun newElementLabel(kind: NewElementKind): String = when (kind) {
    NewElementKind.RECT -> Strings.editorElementRect
    NewElementKind.ELLIPSE -> Strings.editorElementEllipse
    NewElementKind.POLYGON -> Strings.editorElementPolygon
    NewElementKind.PATH -> Strings.editorElementPath
    NewElementKind.NAME_TEXT -> Strings.editorElementNameText
    NewElementKind.INFO_TEXT -> Strings.editorElementInfoText
    NewElementKind.LOGO -> Strings.editorElementLogo
    NewElementKind.IMAGE -> Strings.editorElementImage
    NewElementKind.BACKGROUND -> Strings.editorElementBackground
}
