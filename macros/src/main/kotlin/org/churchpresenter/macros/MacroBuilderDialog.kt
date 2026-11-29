package org.churchpresenter.macros

import org.churchpresenter.dialogs.DialogFrame
import org.churchpresenter.dialogs.DialogFrameSpec
import org.churchpresenter.dialogs.appDialogFrame
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.settings.Macro
import org.churchpresenter.settings.macrosFromJson
import org.churchpresenter.settings.macrosToJson
import org.churchpresenter.sharedui.filechooser.FileChooser
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberDialogState
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.apply
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.control_open
import org.churchpresenter.strings.generated.resources.macro_builder_delete
import org.churchpresenter.strings.generated.resources.macro_builder_export
import org.churchpresenter.strings.generated.resources.macro_builder_import
import org.churchpresenter.strings.generated.resources.macro_builder_import_failed
import org.churchpresenter.strings.generated.resources.macro_builder_search
import org.churchpresenter.strings.generated.resources.macro_builder_subtitle
import org.churchpresenter.strings.generated.resources.macro_builder_title
import org.churchpresenter.strings.generated.resources.macros_title
import org.churchpresenter.strings.generated.resources.ok
import org.churchpresenter.theme.AppShape
import org.churchpresenter.theme.ProvideUiScale
import org.churchpresenter.theme.semantic
import androidx.compose.material3.ButtonDefaults
import org.churchpresenter.theme.components.GhostButton
import org.churchpresenter.theme.components.KeyButton
import org.churchpresenter.theme.components.RaisedButton
import org.churchpresenter.theme.components.SettingsTextField
import org.jetbrains.compose.resources.stringResource
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.io.path.readText
import kotlin.io.path.writeText

/**
 * The Macro Builder (`docs/SHOW_CONTROL.md`, Macros): every macro in a list, the one picked with its
 * name, key, icon, color and steps, and the action library its steps come from. Edits are kept
 * until Apply or OK; Cancel drops them.
 */
@Composable
fun MacroBuilderDialog(
    isVisible: Boolean,
    macros: List<Macro>,
    context: MacroBuilderContext,
    onSave: (List<Macro>) -> Unit,
    onDismiss: () -> Unit,
    /** Opens with a new macro added and picked. */
    startNew: Boolean = false,
    /** The window it opens in -- see [DialogFrame]. */
    frame: DialogFrame = appDialogFrame,
) {
    if (!isVisible) return
    // As big as the main window, and over it: the builder is a workspace, not a small dialog.
    val main = LocalMainWindowState.current
    val dialogState = rememberDialogState(
        position = main?.position ?: WindowPosition.PlatformDefault,
        size = main?.size ?: DpSize(BUILDER_WIDTH, BUILDER_HEIGHT),
    )
    frame(
        DialogFrameSpec(
            onClose = onDismiss,
            state = dialogState,
            title = stringResource(Res.string.macro_builder_title),
        ),
    ) {
        ProvideUiScale {
            val model = remember { MacroBuilderModel(macros, startNew) }
            MacroBuilderContent(model, context, onSave, onDismiss)
        }
    }
}

/** The builder's body, apart from its window so it can be drawn headless. */
@Composable
internal fun MacroBuilderContent(
    model: MacroBuilderModel,
    context: MacroBuilderContext,
    onSave: (List<Macro>) -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column {
            BuilderHeader(model)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(modifier = Modifier.weight(1f)) {
                MacroBuilderList(model, context.shortcuts, Modifier.width(LIST_WIDTH).fillMaxHeight())
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                MacroBuilderForm(model, context, Modifier.weight(1f).fillMaxHeight())
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                MacroBuilderAside(model, context.rows, Modifier.width(ASIDE_WIDTH).fillMaxHeight())
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            BuilderFooter(model, context.onOpenControl, onSave, onDismiss)
        }
    }
}

@Composable
private fun BuilderHeader(model: MacroBuilderModel) {
    val scope = rememberCoroutineScope()
    var importFailed by remember { mutableStateOf(false) }
    val title = stringResource(Res.string.macro_builder_title)
    val filter = FileNameExtensionFilter(stringResource(Res.string.macros_title), MACRO_EXTENSION, "json")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().height(HEADER_HEIGHT)
            .background(MaterialTheme.colorScheme.background).padding(horizontal = 16.dp),
    ) {
        Icon(
            Icons.Outlined.Bolt,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(
            stringResource(Res.string.macro_builder_subtitle),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (importFailed) {
            Text(
                stringResource(Res.string.macro_builder_import_failed),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.weight(1f))
        SettingsTextField(
            value = model.query,
            onValueChange = { model.query = it },
            placeholder = { Text(stringResource(Res.string.macro_builder_search), fontSize = 13.sp) },
            modifier = Modifier.width(SEARCH_WIDTH),
        )
        SmallKey(onClick = {
            scope.launch {
                val file = FileChooser.platformInstance.chooseSingle(null, listOf(filter), title, false)
                    ?: return@launch
                val read = withContext(Dispatchers.IO) { runCatching { file.readText() }.getOrNull() }
                val macros = read?.let(::macrosFromJson)
                importFailed = macros == null
                macros?.let(model::import)
            }
        }) { Text(stringResource(Res.string.macro_builder_import), fontSize = 12.sp) }
        SmallKey(onClick = {
            scope.launch {
                val file = FileChooser.platformInstance.save(null, "macros.$MACRO_EXTENSION", listOf(filter), title)
                    ?: return@launch
                val text = macrosToJson(model.saved())
                withContext(Dispatchers.IO) { runCatching { file.writeText(text) } }
            }
        }) { Text(stringResource(Res.string.macro_builder_export), fontSize = 12.sp) }
    }
}

@Composable
private fun BuilderFooter(
    model: MacroBuilderModel,
    onOpenControl: (() -> Unit)?,
    onSave: (List<Macro>) -> Unit,
    onDismiss: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth().height(FOOTER_HEIGHT)
            .background(MaterialTheme.colorScheme.background).padding(horizontal = 16.dp),
    ) {
        // Not built yet: Test run on Preview -- runs on the preview only, the screens untouched.
        GhostButton(shape = AppShape(9.dp), onClick = model::deleteSelected, enabled = model.selected != null) {
            Text(stringResource(Res.string.macro_builder_delete), color = MaterialTheme.colorScheme.error)
        }
        onOpenControl?.let { open ->
            GhostButton(shape = AppShape(9.dp), onClick = open) { Text(stringResource(Res.string.control_open)) }
        }
        Box(Modifier.weight(1f))
        GhostButton(shape = AppShape(9.dp), onClick = onDismiss) {
            Text(stringResource(Res.string.cancel), color = MaterialTheme.colorScheme.primary)
        }
        // The design's green Apply, beside the accent OK.
        KeyButton(
            shape = AppShape(7.dp),
            onClick = { onSave(model.saved()) },
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.semantic.successContainer,
                contentColor = MaterialTheme.semantic.onSuccessContainer,
            ),
        ) { Text(stringResource(Res.string.apply), fontWeight = FontWeight.SemiBold) }
        RaisedButton(shape = AppShape(7.dp), onClick = {
            onSave(model.saved())
            onDismiss()
        }) { Text(stringResource(Res.string.ok), fontWeight = FontWeight.Bold) }
    }
}

private const val MACRO_EXTENSION = "macros"
private val BUILDER_WIDTH = 1280.dp
private val BUILDER_HEIGHT = 820.dp
private val HEADER_HEIGHT = 56.dp
private val FOOTER_HEIGHT = 60.dp
private val SEARCH_WIDTH = 260.dp
private val LIST_WIDTH = 228.dp
private val ASIDE_WIDTH = 300.dp
