package org.churchpresenter.qa

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.qa.Question
import org.churchpresenter.core.models.qa.QuestionStatus
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.sharedui.composables.BibleListRowShape
import org.churchpresenter.sharedui.composables.bibleRowColors
import org.churchpresenter.sharedui.composables.rememberRowHover
import org.churchpresenter.sharedui.composables.rowPad
import org.churchpresenter.sharedui.composables.tabMovesFocus
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.qa_denied
import org.churchpresenter.strings.generated.resources.qa_done
import org.churchpresenter.strings.generated.resources.qa_edit_question_hint
import org.churchpresenter.strings.generated.resources.qa_show_less
import org.churchpresenter.strings.generated.resources.qa_show_more
import org.churchpresenter.strings.generated.resources.qa_submitter_device
import org.churchpresenter.strings.generated.resources.save
import org.churchpresenter.strings.generated.resources.tooltip_edit
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing01
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.jetbrains.compose.resources.stringResource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val DISPLAYED_ROW_ALPHA = 0.35f
private const val QUESTION_MAX_LINES = 3
private val SENDER_COLUMN_WIDTH = 72.dp

/** What a question's buttons do; each acts on the one question the row shows. */
internal class QuestionActions(
    val onApprove: () -> Unit,
    val onDeny: () -> Unit,
    val onMarkDone: () -> Unit,
    val onEdit: (String) -> Unit,
    val onDisplay: () -> Unit,
    val onDelete: () -> Unit,
)

/** A row's own state: the text being edited, and which of its prompts is open. */
@Stable
internal class QuestionRowState(text: String) {
    var editing by mutableStateOf(false)
    var editText by mutableStateOf(text)
    var confirmGoLive by mutableStateOf(false)
    var confirmDelete by mutableStateOf(false)
}

@Composable
internal fun QuestionRow(
    question: Question,
    isDisplayed: Boolean,
    isHistory: Boolean = false,
    onApprove: () -> Unit,
    onDeny: () -> Unit,
    onMarkDone: () -> Unit = {},
    onEdit: (String) -> Unit,
    onDisplay: () -> Unit,
    onDelete: () -> Unit,
) {
    val (hover, hovered) = rememberRowHover()
    val bgColor = if (isDisplayed) {
        AppTheme.colors.successContainer.copy(alpha = DISPLAYED_ROW_ALPHA)
    } else {
        bibleRowColors(selected = false, hovered = hovered).background
    }
    val statusColor = when (question.status) {
        QuestionStatus.PENDING -> AppTheme.colors.tertiary
        QuestionStatus.APPROVED -> AppTheme.colors.inverseSurface
        QuestionStatus.DENIED -> AppTheme.colors.error
        QuestionStatus.DONE -> AppTheme.colors.secondary
    }
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val state = remember(question.text) { QuestionRowState(question.text) }
    val actions = QuestionActions(onApprove, onDeny, onMarkDone, onEdit, onDisplay, onDelete)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(BibleListRowShape)
            .background(bgColor)
            .hoverable(hover)
            // The end stops 6dp short of the list's own 6dp, so the last action button's edge lines up
            // with the History button above it, 12dp from the panel's edge.
            .padding(start = rowPad(spacing12), end = spacing06, top = rowPad(spacing08), bottom = rowPad(spacing08)),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(8.dp).clip(AppTheme.shapes.tag).background(statusColor))
            Spacer(Modifier.width(8.dp))
            // The sender's name sits under the time, so every question starts at the same place
            // whether or not its sender gave one.
            Column(modifier = Modifier.width(SENDER_COLUMN_WIDTH)) {
                Text(
                    text = timeFormat.format(Date(question.timestamp)),
                    style = AppTheme.typography.caption,
                    color = AppTheme.colors.onSurfaceVariant,
                )
                if (question.submitterName.isNotBlank()) {
                    Text(
                        text = question.submitterName,
                        style = AppTheme.typography.captionSmall,
                        color = AppTheme.colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (!state.editing) {
                VoteBadges(question)
                StatusLabel(question.status, statusColor)
                SubmitterText(question, Modifier.weight(1f))
            } else {
                Spacer(Modifier.width(12.dp))
                EditField(state, Modifier.weight(1f).padding(end = spacing08))
            }

            if (!isHistory) {
                EditButtons(question, state, onEdit)
                if (!state.editing) {
                    StatusActions(question, isDisplayed, state, actions)
                    DeleteControl(state, onDelete)
                }
            }
        }
    }
}

/** Upvote and downvote counts, when a question has any. */
@Composable
private fun VoteBadges(question: Question) {
    if (question.upvotes <= 0 && question.downvotes <= 0) return
    Row(modifier = Modifier.padding(end = spacing06), horizontalArrangement = Arrangement.spacedBy(spacing02)) {
        if (question.upvotes > 0) {
            Panel(shape = AppTheme.shapes.tag, color = AppTheme.colors.secondaryContainer) {
                Text(
                    text = "▲ ${question.upvotes}",
                    style = AppTheme.typography.captionSmall,
                    color = AppTheme.colors.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = spacing04, vertical = spacing01),
                )
            }
        }
        if (question.downvotes > 0) {
            Panel(shape = AppTheme.shapes.tag, color = AppTheme.colors.errorContainer) {
                Text(
                    text = "▼ ${question.downvotes}",
                    style = AppTheme.typography.captionSmall,
                    color = AppTheme.colors.onErrorContainer,
                    modifier = Modifier.padding(horizontal = spacing04, vertical = spacing01),
                )
            }
        }
    }
}

/** "Done" or "Denied" beside a question that is either; nothing otherwise. */
@Composable
private fun StatusLabel(status: QuestionStatus, color: Color) {
    val label = when (status) {
        QuestionStatus.DONE -> stringResource(Res.string.qa_done)
        QuestionStatus.DENIED -> stringResource(Res.string.qa_denied)
        else -> return
    }
    Text(
        text = label,
        style = AppTheme.typography.captionSmall,
        color = color,
        modifier = Modifier.padding(end = spacing08),
    )
}

/** The question itself; who sent it, in full, and their device are in the tooltip. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SubmitterText(question: Question, modifier: Modifier) {
    TooltipArea(
        tooltip = { SubmitterTooltip(question) },
        tooltipPlacement = TooltipPlacement.ComponentRect(
            anchor = Alignment.BottomStart,
            offset = DpOffset(0.dp, 4.dp),
        ),
        modifier = modifier,
    ) {
        ExpandableQuestionText(question, Modifier.fillMaxWidth().padding(horizontal = spacing04))
    }
}

/**
 * The question, shown whole, with Show less under it when it runs past [QUESTION_MAX_LINES] to cut
 * it to that; the line breaks the sender typed are kept.
 */
@Composable
private fun ExpandableQuestionText(question: Question, modifier: Modifier) {
    var expanded by remember(question.id) { mutableStateOf(true) }
    var overflows by remember(question.id, question.text) { mutableStateOf(false) }
    Column(modifier = modifier) {
        Text(
            text = question.text,
            style = AppTheme.typography.body,
            color = AppTheme.colors.onSurface,
            maxLines = if (expanded) Int.MAX_VALUE else QUESTION_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { layout ->
                overflows = if (expanded) layout.lineCount > QUESTION_MAX_LINES else layout.hasVisualOverflow
            },
        )
        if (overflows) {
            StandardButton(
                text = stringResource(if (expanded) Res.string.qa_show_less else Res.string.qa_show_more),
                onClick = { expanded = !expanded },
                hierarchy = ButtonHierarchy.Tertiary,
            )
        }
    }
}

@Composable
private fun SubmitterTooltip(question: Question) {
    if (question.submitterName.isBlank() && question.submitterDeviceId.isBlank()) {
        Box {}
        return
    }
    Panel(
        color = AppTheme.colors.inverseSurface,
        shape = AppTheme.shapes.xs,
        tonalElevation = 4.dp,
    ) {
        Column(modifier = Modifier.padding(horizontal = spacing08, vertical = spacing04)) {
            if (question.submitterName.isNotBlank()) {
                Text(
                    text = question.submitterName,
                    color = AppTheme.colors.inverseOnSurface,
                    style = AppTheme.typography.caption,
                )
            }
            if (question.submitterDeviceId.isNotBlank()) {
                Text(
                    text = stringResource(Res.string.qa_submitter_device, question.submitterDeviceId),
                    color = AppTheme.colors.inverseOnSurface,
                    style = AppTheme.typography.caption,
                )
            }
        }
    }
}

/** Edit, or Save and Cancel while the question is being edited. */
@Composable
private fun EditButtons(question: Question, state: QuestionRowState, onEdit: (String) -> Unit) = with(state) {
    val strSave = stringResource(Res.string.save)
    val strEdit = stringResource(Res.string.tooltip_edit)
    val strCancel = stringResource(Res.string.cancel)
    QAIconButton(
        tooltip = if (editing) strSave else strEdit,
        icon = if (editing) Icons.Default.Check else Icons.Default.Edit,
        onClick = {
            if (editing) {
                if (editText.isNotBlank() && editText.trim() != question.text) onEdit(editText)
                editing = false
            } else {
                editText = question.text
                editing = true
            }
        },
        intent = if (editing) ButtonIntent.Neutral else ButtonIntent.Warning,
    )
    if (editing) {
        QAIconButton(
            tooltip = strCancel,
            icon = Icons.Default.Close,
            onClick = {
                editText = question.text
                editing = false
            },
        )
    }
}

/** The question's text, being edited in place. */
@Composable
private fun EditField(state: QuestionRowState, modifier: Modifier) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    TextField(
        value = state.editText,
        onValueChange = { state.editText = it },
        modifier = modifier.focusRequester(focus).tabMovesFocus(),
        placeholder = stringResource(Res.string.qa_edit_question_hint),
        multiline = true,
        compact = true,
    )
}
