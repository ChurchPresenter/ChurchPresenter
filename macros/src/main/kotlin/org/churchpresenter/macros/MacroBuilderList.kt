package org.churchpresenter.macros

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.settings.Macro
import org.churchpresenter.sharedui.models.MACRO_ACTIONS
import org.churchpresenter.sharedui.utils.ShortcutMap
import org.churchpresenter.sharedui.utils.label
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.macro_builder_list_title
import org.churchpresenter.strings.generated.resources.macro_builder_new
import org.churchpresenter.strings.generated.resources.macro_builder_untitled
import org.churchpresenter.theme.keyboardFocusRing
import org.churchpresenter.theme.semantic
import org.jetbrains.compose.resources.stringResource

/** The key that runs the Run Macro key [slot] (from 1), as it reads on screen, or blank for none. */
@Composable
fun slotKeyLabel(shortcuts: ShortcutMap, slot: Int): String =
    MACRO_ACTIONS.getOrNull(slot - 1)?.let { action -> shortcuts.chordsFor(action).firstOrNull() }?.label().orEmpty()

/** Every macro, the one picked lit, and New macro under them. */
@Composable
internal fun MacroBuilderList(model: MacroBuilderModel, shortcuts: ShortcutMap, modifier: Modifier = Modifier) {
    val query = model.query.trim()
    val shown = model.drafts.withIndex().filter { query.isEmpty() || it.value.name.contains(query, ignoreCase = true) }
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainer).padding(
            horizontal = 10.dp,
            vertical = 14.dp,
        ),
    ) {
        Text(
            stringResource(Res.string.macro_builder_list_title, model.drafts.size),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, bottom = 6.dp),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
        ) {
            shown.forEach { (index, macro) ->
                MacroListRow(
                    macro,
                    macroColor(macro, index),
                    slotKeyLabel(shortcuts, macro.keySlot),
                    macro.id == model.selectedId,
                ) {
                    model.select(macro.id)
                }
            }
        }
        val newShape = RoundedCornerShape(7.dp)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            modifier = Modifier.fillMaxWidth().height(ROW_HEIGHT)
                .dashedBorder(MaterialTheme.colorScheme.outline, 7.dp)
                .keyboardFocusRing(newShape)
                .clip(newShape)
                .clickable(role = Role.Button) { model.addMacro("") },
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(15.dp))
            Text(stringResource(Res.string.macro_builder_new), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun MacroListRow(macro: Macro, color: Color, keyLabel: String, selected: Boolean, onPick: () -> Unit) {
    val shape = RoundedCornerShape(7.dp)
    val vector = remember(macro.icon) { MacroIcons.icon(macro.icon) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(ROW_HEIGHT)
            .keyboardFocusRing(shape)
            .clip(shape)
            .background(if (selected) MaterialTheme.semantic.successContainer else Color.Transparent)
            .clickable(role = Role.Tab, onClick = onPick)
            .padding(horizontal = 10.dp),
    ) {
        Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
            if (vector != null) {
                Icon(vector, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            } else {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
            }
        }
        Text(
            macro.name.ifBlank { stringResource(Res.string.macro_builder_untitled) },
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (selected) MaterialTheme.semantic.onSuccessContainer else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(keyLabel, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val ROW_HEIGHT = 34.dp
