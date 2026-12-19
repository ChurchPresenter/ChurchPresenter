package org.churchpresenter.macros

import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.SearchField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.dialogs.DialogFrame
import org.churchpresenter.dialogs.DialogFrameSpec
import org.churchpresenter.dialogs.appDialogFrame
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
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
import org.churchpresenter.strings.generated.resources.macro_builder_export
import org.churchpresenter.strings.generated.resources.macro_builder_import
import org.churchpresenter.strings.generated.resources.macro_builder_import_failed
import org.churchpresenter.strings.generated.resources.macro_builder_search
import org.churchpresenter.strings.generated.resources.search_clear
import org.churchpresenter.strings.generated.resources.macro_builder_subtitle
import org.churchpresenter.strings.generated.resources.macro_builder_title
import org.churchpresenter.strings.generated.resources.macros_title
import org.churchpresenter.strings.generated.resources.ok
import org.churchpresenter.theme.ProvideUiScale
import org.jetbrains.compose.resources.stringResource
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.io.path.readText
import kotlin.io.path.writeText
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16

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
            MacroBuilderContent(model, context, onSave, onDismiss = onDismiss)
        }
    }
}

/** The builder's body, apart from its window so it can be drawn headless. */
@Composable
internal fun MacroBuilderContent(
    model: MacroBuilderModel,
    context: MacroBuilderContext,
    onSave: (List<Macro>) -> Unit,
    /** The file chooser Import and Export open; the platform's own, unless a test passes a stand-in. */
    fileChooser: FileChooser = FileChooser.platformInstance,
    onDismiss: () -> Unit,
) {
    Panel(modifier = Modifier.fillMaxSize(), color = AppTheme.colors.surface) {
        Column {
            BuilderHeader(model, fileChooser)
            HorizontalDivider(color = AppTheme.colors.outlineVariant)
            BuilderColumns(model, context, Modifier.weight(1f))
            HorizontalDivider(color = AppTheme.colors.outlineVariant)
            BuilderFooter(model, onSave, onDismiss)
        }
    }
}

@Composable
private fun BuilderColumns(model: MacroBuilderModel, context: MacroBuilderContext, modifier: Modifier) {
    var listWidth by remember { mutableStateOf(LIST_WIDTH) }
    var asideWidth by remember { mutableStateOf(ASIDE_WIDTH) }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val spare = maxWidth - FORM_MIN_WIDTH
        val list = listWidth.coerceIn(minOf(LIST_MIN_WIDTH, spare - asideWidth), spare - asideWidth)
        val aside = asideWidth.coerceIn(minOf(ASIDE_MIN_WIDTH, spare - list), spare - list)
        Row(Modifier.fillMaxSize()) {
            MacroBuilderList(model, context.shortcuts, Modifier.width(list).fillMaxHeight())
            MacroPanelSplitter(onResize = {
                listWidth = resizedColumnWidth(list, it, invert = false, LIST_MIN_WIDTH, spare - aside)
            })
            MacroBuilderForm(model, context, Modifier.weight(1f).fillMaxHeight())
            MacroPanelSplitter(onResize = {
                asideWidth = resizedColumnWidth(aside, it, invert = true, ASIDE_MIN_WIDTH, spare - list)
            })
            MacroBuilderAside(model, context.rows, Modifier.width(aside).fillMaxHeight())
        }
    }
}

@Composable
private fun BuilderHeader(model: MacroBuilderModel, fileChooser: FileChooser) {
    val scope = rememberCoroutineScope()
    var importFailed by remember { mutableStateOf(false) }
    val title = stringResource(Res.string.macro_builder_title)
    val filter = FileNameExtensionFilter(stringResource(Res.string.macros_title), MACRO_EXTENSION, "json")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing12),
        modifier = Modifier.fillMaxWidth().height(HEADER_HEIGHT)
            .background(AppTheme.colors.background).padding(horizontal = spacing16),
    ) {
        Icon(
            Icons.Outlined.Bolt,
            contentDescription = null,
            tint = AppTheme.colors.primary,
            modifier = Modifier.size(18.dp),
        )
        Text(title, fontSize = AppTheme.typography.title.fontSize, fontWeight = FontWeight.Bold)
        Text(
            stringResource(Res.string.macro_builder_subtitle),
            fontSize = AppTheme.typography.caption.fontSize,
            color = AppTheme.colors.onSurfaceVariant,
        )
        if (importFailed) {
            Text(
                stringResource(Res.string.macro_builder_import_failed),
                fontSize = AppTheme.typography.caption.fontSize,
                color = AppTheme.colors.error,
            )
        }
        Spacer(Modifier.weight(1f))
        SearchField(
            query = model.query,
            onQueryChange = { model.query = it },
            placeholder = stringResource(Res.string.macro_builder_search),
            clearContentDescription = stringResource(Res.string.search_clear),
            modifier = Modifier.width(SEARCH_WIDTH),
            compact = true,
        )
        StandardButton(
            text = stringResource(Res.string.macro_builder_import),
            hierarchy = ButtonHierarchy.Secondary,
            onClick = {
            scope.launch {
                val file = fileChooser.chooseSingle(null, listOf(filter), title, false)
                    ?: return@launch
                val read = withContext(Dispatchers.IO) { runCatching { file.readText() }.getOrNull() }
                val macros = read?.let(::macrosFromJson)
                importFailed = macros == null
                macros?.let(model::import)
            }
        })
        StandardButton(
            text = stringResource(Res.string.macro_builder_export),
            hierarchy = ButtonHierarchy.Secondary,
            onClick = {
            scope.launch {
                val file = fileChooser.save(null, "macros.$MACRO_EXTENSION", listOf(filter), title)
                    ?: return@launch
                val text = macrosToJson(model.saved())
                withContext(Dispatchers.IO) { runCatching { file.writeText(text) } }
            }
        })
    }
}

@Composable
private fun BuilderFooter(
    model: MacroBuilderModel,
    onSave: (List<Macro>) -> Unit,
    onDismiss: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing10),
        modifier = Modifier.fillMaxWidth().height(FOOTER_HEIGHT)
            .background(AppTheme.colors.background).padding(horizontal = spacing16),
    ) {
        // Not built yet: Test run on Preview -- runs on the preview only, the screens untouched.
        Box(Modifier.weight(1f))
        StandardButton(
            text = stringResource(Res.string.cancel),
            onClick = onDismiss,
            hierarchy = ButtonHierarchy.Tertiary,
        )
        // The design's green Apply, beside the accent OK.
        StandardButton(
            text = stringResource(Res.string.apply),
            onClick = { onSave(model.saved()) },
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Success,
        )
        StandardButton(
            text = stringResource(Res.string.ok),
            onClick = {
                onSave(model.saved())
                onDismiss()
            },
            hierarchy = ButtonHierarchy.Primary,
        )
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
private val LIST_MIN_WIDTH = 180.dp
private val ASIDE_MIN_WIDTH = 240.dp
private val FORM_MIN_WIDTH = 420.dp
