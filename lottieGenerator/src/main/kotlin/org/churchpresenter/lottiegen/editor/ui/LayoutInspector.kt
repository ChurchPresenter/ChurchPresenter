package org.churchpresenter.lottiegen.editor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.NumberField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.lottiegen.editor.EditorState
import org.churchpresenter.lottiegen.spec.LayoutSpec
import org.churchpresenter.lottiegen.spec.SlotKind
import org.churchpresenter.lottiegen.spec.SlotSpec
import org.churchpresenter.lottiegen.spec.VisibilityRule
import org.churchpresenter.lottiegen.ui.Strings
import org.churchpresenter.lottiegen.ui.components.CollapsibleSection
import org.churchpresenter.lottiegen.ui.components.LottieTextField
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing08

/** Editor for the spec's content-block layout: slot list + block-level options. */
@Composable
fun LayoutInspector(state: EditorState) {
    val layout = state.spec.layout

    fun update(transform: (LayoutSpec) -> LayoutSpec) {
        state.updateSpec { it.copy(layout = transform(it.layout)) }
    }

    CollapsibleSection(Strings.editorSectionLayout, initiallyExpanded = true) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing08)) {
            NumberField(
                Strings.editorBlockHeight,
                layout.blockHeightEm,
                onCommit = { new -> update { it.copy(blockHeightEm = new) } },
                modifier = Modifier.fillMaxWidth(),
            )
            CheckboxRow(
                label = Strings.editorCenterSingleLine,
                checked = layout.centerSingleLine,
                onCheckedChange = { new -> update { it.copy(centerSingleLine = new) } },
            )

            Text(
                Strings.editorSlots,
                style = AppTheme.typography.captionSemiBold,
                color = AppTheme.colors.onSurfaceVariant,
            )
            layout.slots.forEachIndexed { index, slot ->
                SlotEditor(
                    slot = slot,
                    onChange = { new -> update { it.copy(slots = it.slots.replaceAt(index, new)) } },
                    onMove = { delta ->
                        update {
                            val target = index + delta
                            if (target < 0 || target >= it.slots.size) {
                                it
                            } else {
                                val slots = it.slots.toMutableList()
                                val moved = slots.removeAt(index)
                                slots.add(target, moved)
                                it.copy(slots = slots)
                            }
                        }
                    },
                    onRemove = { update { it.copy(slots = it.slots.filterIndexed { i, _ -> i != index }) } },
                )
            }
            StandardButton(
                text = Strings.editorAddSlot,
                onClick = {
                    update {
                        val ids = it.slots.map { slot -> slot.id }.toSet()
                        var i = 1
                        while ("slot$i" in ids) i++
                        it.copy(slots = it.slots + SlotSpec("slot$i", SlotKind.FIXED, widthEm = 1.0))
                    }
                },
                hierarchy = ButtonHierarchy.Tertiary,
            )
        }
    }
}

@Composable
private fun SlotEditor(
    slot: SlotSpec,
    onChange: (SlotSpec) -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing08)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing08),
        ) {
            LottieTextField(
                value = slot.id,
                onValueChange = { onChange(slot.copy(id = it)) },
                label = Strings.editorSlotId,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                icon = rememberVectorPainter(Icons.Default.KeyboardArrowUp),
                contentDescription = Strings.editorMoveUp,
                onClick = { onMove(-1) },
                size = IconButtonSize.Small,
                hierarchy = ButtonHierarchy.Tertiary,
                intent = ButtonIntent.Neutral,
            )
            IconButton(
                icon = rememberVectorPainter(Icons.Default.KeyboardArrowDown),
                contentDescription = Strings.editorMoveDown,
                onClick = { onMove(+1) },
                size = IconButtonSize.Small,
                hierarchy = ButtonHierarchy.Tertiary,
                intent = ButtonIntent.Neutral,
            )
            IconButton(
                icon = rememberVectorPainter(Icons.Default.Delete),
                contentDescription = Strings.editorDelete,
                onClick = onRemove,
                size = IconButtonSize.Small,
                hierarchy = ButtonHierarchy.Tertiary,
                intent = ButtonIntent.Critical,
            )
        }
        OptionDropdown(
            label = Strings.editorSlotKind,
            options = SlotKind.entries,
            selected = slot.kind,
            display = { EditorLabels.slotKind(it) },
            onSelect = { onChange(slot.copy(kind = it)) },
        )
        if (slot.kind == SlotKind.FIXED) {
            NumberField(
                Strings.editorWidthEm,
                slot.widthEm,
                onCommit = { onChange(slot.copy(widthEm = it)) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing08)) {
            NumberField(
                Strings.editorGapBefore,
                slot.gapBeforeEm,
                onCommit = { onChange(slot.copy(gapBeforeEm = it)) },
                modifier = Modifier.weight(1f),
            )
            NumberField(
                Strings.editorGapAfter,
                slot.gapAfterEm,
                onCommit = { onChange(slot.copy(gapAfterEm = it)) },
                modifier = Modifier.weight(1f),
            )
        }
        for (rule in VisibilityRule.entries.filter { it != VisibilityRule.ALWAYS }) {
            CheckboxRow(
                label = EditorLabels.rule(rule),
                checked = rule in slot.visibleWhen,
                onCheckedChange = { checked ->
                    onChange(
                        slot.copy(
                            visibleWhen = if (checked) slot.visibleWhen + rule else slot.visibleWhen - rule,
                        ),
                    )
                },
            )
        }
    }
}

private fun <T> List<T>.replaceAt(index: Int, item: T): List<T> =
    mapIndexed { i, current -> if (i == index) item else current }
