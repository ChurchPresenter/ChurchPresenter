package org.churchpresenter.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.chip.FilterChip
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.liveshow.Cue
import org.churchpresenter.settings.MessageTemplate
import org.churchpresenter.settings.fillMessage
import org.churchpresenter.settings.messageTokens
import org.churchpresenter.sharedui.composables.SettingsScrollColumn
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.sharedui.utils.rememberCenteredDialogState
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.close
import org.churchpresenter.strings.generated.resources.delete_saved_string
import org.churchpresenter.strings.generated.resources.go_live
import org.churchpresenter.strings.generated.resources.message_clear
import org.churchpresenter.strings.generated.resources.message_on_air
import org.churchpresenter.strings.generated.resources.message_purpose
import org.churchpresenter.strings.generated.resources.message_save
import org.churchpresenter.strings.generated.resources.message_saved
import org.churchpresenter.strings.generated.resources.message_shows_as
import org.churchpresenter.strings.generated.resources.message_stays_up
import org.churchpresenter.strings.generated.resources.message_text
import org.churchpresenter.strings.generated.resources.message_text_hint
import org.churchpresenter.strings.generated.resources.message_title
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.ProvideUiScale
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

/**
 * Puts a message up (`docs/SHOW_CONTROL.md`, Messages): a saved one or one typed here, its
 * `{tokens}` filled in, for as long as asked or until cleared.
 */
@Composable
fun MessageDialog(
    isVisible: Boolean,
    templates: List<MessageTemplate>,
    onTemplatesChange: (List<MessageTemplate>) -> Unit,
    onAir: Cue.Message?,
    onGoLive: (Cue.Message) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
    /** The window it opens in -- see [DialogFrame]. */
    frame: DialogFrame = appDialogFrame,
) {
    if (!isVisible) return
    val dialogState = rememberCenteredDialogState(
        LocalMainWindowState.current,
        MESSAGE_DIALOG_WIDTH,
        MESSAGE_DIALOG_HEIGHT,
    )
    frame(
        DialogFrameSpec(
            onClose = onDismiss,
            state = dialogState,
            title = stringResource(Res.string.message_title),
        ),
    ) {
        ProvideUiScale {
            MessageDialogContent(templates, onTemplatesChange, onAir, onGoLive, onClear, onDismiss)
        }
    }
}

/** The dialog's body, apart from its window so it can be drawn headless. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MessageDialogContent(
    templates: List<MessageTemplate>,
    onTemplatesChange: (List<MessageTemplate>) -> Unit,
    onAir: Cue.Message?,
    onGoLive: (Cue.Message) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var picked by remember { mutableStateOf<MessageTemplate?>(null) }
    var text by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("") }
    var values by remember { mutableStateOf(mapOf<String, String>()) }
    val tokens = messageTokens(text)
    val shown = fillMessage(text, values).trim()

    Panel(modifier = Modifier.fillMaxWidth(), color = AppTheme.colors.surface) {
        Column {
            LiveToolDialogHeader(
                tool = LiveTool.MESSAGE,
                painter = rememberVectorPainter(Icons.AutoMirrored.Filled.Message),
                title = stringResource(Res.string.message_title),
                purpose = stringResource(Res.string.message_purpose),
                onClose = onDismiss,
            )
            SettingsScrollColumn(
                modifier = Modifier.weight(1f).padding(start = LIVE_TOOL_BODY_PADDING, end = spacing10),
                verticalArrangement = Arrangement.spacedBy(spacing12),
            ) {
                Spacer(Modifier.height(4.dp))
                if (templates.isNotEmpty()) {
                    LiveToolSectionLabel(stringResource(Res.string.message_saved))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing08)) {
                        templates.forEach { template ->
                            FilterChip(
                                label = template.name,
                                selected = picked?.id == template.id,
                                onSelectedChange = {
                                    picked = template
                                    text = template.text
                                    duration = template.durationSeconds?.toString().orEmpty()
                                    values = emptyMap()
                                },
                                modifier = Modifier.testTag(messageTemplateTag(template.id)),
                            )
                        }
                    }
                }
                TextField(
                    value = text,
                    onValueChange = { text = it },
                    label = stringResource(Res.string.message_text),
                    multiline = true,
                    placeholder = stringResource(Res.string.message_text_hint),
                    modifier = Modifier.fillMaxWidth().testTag(MESSAGE_TEXT_TAG),
                )
                InsertBlank { blank ->
                    text = if (text.isEmpty() || text.last().isWhitespace()) text + blank else "$text $blank"
                }
                tokens.forEach { token ->
                    TextField(
                        value = values[token].orEmpty(),
                        onValueChange = { values = values + (token to it) },
                        label = token,
                        modifier = Modifier.fillMaxWidth().testTag(messageTokenTag(token)),
                    )
                }
                LiveToolSectionLabel(stringResource(Res.string.message_stays_up))
                StaysUpFor(duration) { duration = it }
                LiveToolSectionLabel(stringResource(Res.string.message_shows_as))
                MessagePreview(shown, duration.toIntOrNull())
                onAir?.let { OnAirRow(it, onClear) }
                Spacer(Modifier.height(4.dp))
            }
            LiveToolDialogFooter {
                MessageButtons(
                    canSave = text.isNotBlank(),
                    canGoLive = shown.isNotEmpty(),
                    picked = picked,
                    onSave = {
                        val saved = (picked ?: MessageTemplate(id = newTemplateId(templates), name = "", text = ""))
                            .copy(name = templateName(text), text = text, durationSeconds = duration.toIntOrNull())
                        onTemplatesChange(templates.filterNot { it.id == saved.id } + saved)
                        picked = saved
                    },
                    onDelete = { template ->
                        onTemplatesChange(templates.filterNot { it.id == template.id })
                        picked = null
                    },
                    onGoLive = { onGoLive(Cue.Message(shown, picked?.name, duration.toIntOrNull())) },
                    onDismiss = onDismiss,
                )
            }
        }
    }
}

/** What is on air, with its Clear. */
@Composable
private fun OnAirRow(message: Cue.Message, onClear: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(Res.string.message_on_air) + ": " + message.text,
            style = AppTheme.typography.body,
            color = AppTheme.colors.error,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            icon = painterResource(IconRes.drawable.ic_close),
            contentDescription = stringResource(Res.string.message_clear),
            onClick = onClear,
            modifier = Modifier.testTag(MESSAGE_CLEAR_TAG),
            hierarchy = ButtonHierarchy.Tertiary,
            intent = ButtonIntent.Critical,
        )
    }
}

@Composable
@Suppress("LongParameterList")
private fun RowScope.MessageButtons(
    canSave: Boolean,
    canGoLive: Boolean,
    picked: MessageTemplate?,
    onSave: () -> Unit,
    onDelete: (MessageTemplate) -> Unit,
    onGoLive: () -> Unit,
    onDismiss: () -> Unit,
) {
    StandardButton(
        text = stringResource(Res.string.message_save),
        onClick = onSave,
        hierarchy = ButtonHierarchy.Tertiary,
        enabled = canSave,
    )
    if (picked != null) {
        StandardButton(
            text = stringResource(Res.string.delete_saved_string),
            onClick = { onDelete(picked) },
            hierarchy = ButtonHierarchy.Tertiary,
        )
    }
    Spacer(Modifier.weight(1f))
    StandardButton(
        text = stringResource(Res.string.close),
        onClick = onDismiss,
        hierarchy = ButtonHierarchy.Secondary,
        intent = ButtonIntent.Neutral,
    )
    LiveActionButton(
        label = stringResource(Res.string.go_live),
        enabled = canGoLive,
        onClick = onGoLive,
        modifier = Modifier.testTag(MESSAGE_GO_LIVE_TAG),
    )
}

/** A saved message's name: its text, cut to the first few words. */
internal fun templateName(text: String): String {
    val words = text.trim().split(Regex("\\s+"))
    val name = words.take(NAME_WORDS).joinToString(" ")
    return if (words.size > NAME_WORDS) "$name…" else name
}

/** An id no saved message has. */
internal fun newTemplateId(templates: List<MessageTemplate>): String =
    generateSequence(templates.size + 1) { it + 1 }.map { "message$it" }.first { id -> templates.none { it.id == id } }

internal const val MESSAGE_TEXT_TAG = "message_text"
internal const val MESSAGE_DURATION_TAG = "message_duration"
internal const val MESSAGE_GO_LIVE_TAG = "message_go_live"
internal const val MESSAGE_CLEAR_TAG = "message_clear"

internal fun messageTemplateTag(id: String) = "message_template_$id"

internal fun messageTokenTag(token: String) = "message_token_$token"

private const val NAME_WORDS = 4
internal const val DURATION_DIGITS = 4
