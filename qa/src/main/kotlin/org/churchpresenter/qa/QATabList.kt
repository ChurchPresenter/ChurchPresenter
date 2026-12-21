package org.churchpresenter.qa

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.core.models.qa.Question
import org.churchpresenter.diagnostics.CrashReporter
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.surface.AlertDialog
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_chat_bubble
import org.churchpresenter.icons.generated.resources.ic_delete
import org.churchpresenter.icons.generated.resources.ic_layer_qr
import org.churchpresenter.icons.generated.resources.ic_play
import org.churchpresenter.icons.generated.resources.ic_refresh
import org.churchpresenter.sharedui.composables.EmptyStateButton
import org.churchpresenter.sharedui.composables.EmptyStateContent
import org.churchpresenter.sharedui.composables.EmptyStateSecondaryButton
import org.churchpresenter.sharedui.composables.rowPad
import org.churchpresenter.sharedui.filechooser.FileChooser
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.qa_clear
import org.churchpresenter.strings.generated.resources.qa_clear_all_confirm_message
import org.churchpresenter.strings.generated.resources.qa_clear_all_questions
import org.churchpresenter.strings.generated.resources.qa_delete_all_history
import org.churchpresenter.strings.generated.resources.qa_delete_session
import org.churchpresenter.strings.generated.resources.qa_empty_body
import org.churchpresenter.strings.generated.resources.qa_empty_resume_last
import org.churchpresenter.strings.generated.resources.qa_empty_start
import org.churchpresenter.strings.generated.resources.qa_empty_title
import org.churchpresenter.strings.generated.resources.qa_export_clear
import org.churchpresenter.strings.generated.resources.qa_export_to_file
import org.churchpresenter.strings.generated.resources.qa_import_from_file
import org.churchpresenter.strings.generated.resources.qa_join_hide
import org.churchpresenter.strings.generated.resources.qa_join_show
import org.churchpresenter.strings.generated.resources.qa_no_approved
import org.churchpresenter.strings.generated.resources.qa_no_denied
import org.churchpresenter.strings.generated.resources.qa_no_finished
import org.churchpresenter.strings.generated.resources.qa_no_history
import org.churchpresenter.strings.generated.resources.qa_resume_session
import org.churchpresenter.strings.generated.resources.qa_session_label
import org.churchpresenter.strings.generated.resources.qa_start_session_hint
import org.churchpresenter.strings.generated.resources.qa_waiting_body
import org.churchpresenter.strings.generated.resources.qa_waiting_title
import org.churchpresenter.strings.generated.resources.save
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing16
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.swing.filechooser.FileNameExtensionFilter
import org.churchpresenter.icons.generated.resources.Res as IconRes

/** What an empty list says, which depends on the filter and on whether a session is running. */
@Composable
internal fun QATabScope.EmptyNotice() {
    val questionsView = selectedFilter == 0 || selectedFilter == 1 || selectedFilter == FILTER_QUEUED
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when {
            questionsView && sessionActive -> WaitingForQuestions()
            questionsView && isServerRunning -> NoSessionRunning()
            else -> Text(
                when (selectedFilter) {
                    0, 1, FILTER_QUEUED -> stringResource(Res.string.qa_start_session_hint)
                    2 -> stringResource(Res.string.qa_no_approved)
                    FILTER_FINISHED -> stringResource(Res.string.qa_no_finished)
                    FILTER_DENIED -> stringResource(Res.string.qa_no_denied)
                    FILTER_HISTORY -> stringResource(Res.string.qa_no_history)
                    else -> ""
                },
                style = AppTheme.typography.reading,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
    }
}

/** No session yet: what one does, and starting one -- or picking the last one up again. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QATabScope.NoSessionRunning() {
    EmptyStateContent(
        icon = IconRes.drawable.ic_chat_bubble,
        neutral = false,
        title = stringResource(Res.string.qa_empty_title),
        body = stringResource(Res.string.qa_empty_body),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing08, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(spacing08),
        ) {
            EmptyStateButton(stringResource(Res.string.qa_empty_start), IconRes.drawable.ic_play) {
                showNewSessionDialog = true
            }
            // Sessions are filed newest first.
            sessions.firstOrNull()?.let { last ->
                EmptyStateSecondaryButton(
                    stringResource(Res.string.qa_empty_resume_last),
                    IconRes.drawable.ic_refresh,
                ) { qaManager.resumeSession(last.id) }
            }
        }
    }
}

/** A session with no questions yet: where people join, and putting that on screen. */
@Composable
private fun QATabScope.WaitingForQuestions() {
    EmptyStateContent(
        icon = IconRes.drawable.ic_chat_bubble,
        neutral = true,
        title = stringResource(Res.string.qa_waiting_title),
        body = stringResource(Res.string.qa_waiting_body),
        hint = "$serverUrl/qa",
    ) {
        EmptyStateSecondaryButton(
            stringResource(if (showQROnDisplay) Res.string.qa_join_hide else Res.string.qa_join_show),
            IconRes.drawable.ic_layer_qr,
            ::toggleJoinInfoOnScreen,
        )
    }
}

/** Which finished session the history shows, and resume, export, import and delete over it. */
@Composable
internal fun QATabScope.HistoryActions(session: QASession) {
    val options = sessions.map { it.id to sessionLabel(it) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing16, vertical = spacing08),
        horizontalArrangement = Arrangement.spacedBy(spacing08),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Dropdown(
            entries = options.map { MenuEntry.Item(key = it.first, label = it.second) },
            selectedKey = session.id,
            onSelect = { selectedSessionId = it },
            modifier = Modifier.weight(1f, fill = false),
            label = stringResource(Res.string.qa_session_label),
        )
        StandardButton(
            text = stringResource(Res.string.qa_resume_session),
            onClick = {
                qaManager.resumeSession(session.id)
                selectedFilter = 0
            },
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
        )
        StandardButton(
            text = stringResource(Res.string.qa_export_to_file),
            onClick = { exportQuestions(session.questions) },
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
        )
        StandardButton(
            text = stringResource(Res.string.qa_import_from_file),
            onClick = { importQuestions() },
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
        )
        StandardButton(
            text = stringResource(Res.string.qa_delete_session),
            onClick = { qaManager.deleteSession(session.id) },
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Critical,
        )
        StandardButton(
            text = stringResource(Res.string.qa_delete_all_history),
            onClick = { qaManager.clearHistory() },
            icon = painterResource(IconRes.drawable.ic_delete),
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Critical,
        )
    }
}

/** Saves [toExport] to a text file the operator picks, one question per line. */
private fun QATabScope.exportQuestions(toExport: List<Question>) {
    coroutineScope.launch {
        val path = FileChooser.platformInstance.save(
            location = null,
            suggestedName = "questions.txt",
            filters = listOf(FileNameExtensionFilter("Text files", "txt")),
            title = strExportTitle,
        ) ?: return@launch
        val export = toExport.joinToString("\n") { q ->
            val status = q.status.name.lowercase().replaceFirstChar { it.uppercase() }
            val time = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(q.timestamp))
            "[$time] [$status] ${encodeQuestionLine(q.text)}"
        }
        try {
            withContext(Dispatchers.IO) { path.toFile().writeText(export) }
        } catch (e: IOException) {
            CrashReporter.reportException(e, context = "QATab.exportQuestions")
        }
    }
}

/** Adds every question in a text file the operator picks, as [exportQuestions] wrote it. */
private fun QATabScope.importQuestions() {
    coroutineScope.launch {
        val path = FileChooser.platformInstance.chooseSingle(
            path = null,
            filters = listOf(FileNameExtensionFilter("Text files", "txt")),
            title = strImportTitle,
            selectDirectory = false,
        ) ?: return@launch
        val lines = try {
            withContext(Dispatchers.IO) { path.toFile().readLines() }
        } catch (e: IOException) {
            CrashReporter.reportException(e, context = "QATab.importQuestions")
            emptyList()
        }
        for (line in lines) {
            val text = decodeQuestionLine(line.replace(Regex("^\\[.*?\\]\\s*\\[.*?\\]\\s*"), "")).trim()
            if (text.isNotBlank()) qaManager.addQuestion(text)
        }
    }
}

/**
 * A question's text on one line of an export file: a line break becomes `\n` and a backslash
 * `\\`, so a question written over several lines comes back whole.
 */
internal fun encodeQuestionLine(text: String): String =
    text.replace("\\", "\\\\").replace("\r\n", "\n").replace("\n", "\\n")

/** The inverse of [encodeQuestionLine]. */
internal fun decodeQuestionLine(line: String): String =
    ESCAPE.replace(line) { if (it.groupValues[1] == "n") "\n" else "\\" }

private val ESCAPE = Regex("""\\([n\\])""")

/** The questions, each with the actions its state allows. */
@Composable
internal fun QATabScope.QuestionList(filteredQuestions: List<Question>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = spacing06, top = spacing06, end = spacing06, bottom = spacing08),
        verticalArrangement = Arrangement.spacedBy(rowPad(spacing02)),
    ) {
        items(filteredQuestions.distinctBy { it.id }, key = { it.id }) { question ->
            // What was on screen when the row was drawn: denying it, marking it done or deleting it
            // clears the manager's own copy before the handler asks whether it was the one showing.
            val wasDisplayed = displayedQuestion?.id == question.id
            val takeDownIfDisplayed = {
                if (wasDisplayed) {
                    output.setDisplayedQuestion(null)
                    // Clearing takes everything down, so it waits for Q&A to be what is on air.
                    if (output.slideContent.value == Presenting.QA) presenting(Presenting.NONE)
                }
            }
            QuestionRow(
                question = question,
                isDisplayed = wasDisplayed,
                isHistory = selectedFilter == FILTER_HISTORY,
                onApprove = { qaManager.approveQuestion(question.id) },
                onDeny = {
                    qaManager.denyQuestion(question.id)
                    takeDownIfDisplayed()
                },
                onMarkDone = {
                    qaManager.markDone(question.id)
                    takeDownIfDisplayed()
                },
                onEdit = { newText ->
                    qaManager.editQuestion(question.id, newText)
                    val updated = qaManager.findQuestion(question.id)
                    if (updated != null && wasDisplayed) {
                        output.setDisplayedQuestion(updated)
                    }
                },
                onDisplay = {
                    qaManager.displayQuestion(question.id)
                    val current = qaManager.findQuestion(question.id) ?: question
                    output.setDisplayedQuestion(current)
                    output.setShowQRCodeOnDisplay(false)
                    presenting(Presenting.QA)
                },
                onDelete = {
                    qaManager.deleteQuestion(question.id)
                    takeDownIfDisplayed()
                },
            )
        }
    }
}

/** Clear All, with the chance to export the questions first. */
@Composable
internal fun QATabScope.ClearAllDialog() {
    AlertDialog(
        onDismissRequest = { showClearConfirm = false },
        title = { Text(stringResource(Res.string.qa_clear_all_questions)) },
        text = { Text(stringResource(Res.string.qa_clear_all_confirm_message)) },
        confirmButton = {
            StandardButton(
                text = stringResource(Res.string.qa_clear),
                onClick = {
                    qaManager.clearAll()
                    output.setDisplayedQuestion(null)
                    output.setShowQRCodeOnDisplay(false)
                    presenting(Presenting.NONE)
                    showClearConfirm = false
                },
                hierarchy = ButtonHierarchy.Tertiary,
                intent = ButtonIntent.Critical,
            )
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing08)) {
                StandardButton(
                    text = stringResource(Res.string.qa_export_clear),
                    hierarchy = ButtonHierarchy.Tertiary,
                    onClick = {
                        // Close the confirm dialog before the save dialog opens and snapshot
                        // the questions so a concurrent clear cannot empty the export
                        showClearConfirm = false
                        val toExport = questions.toList()
                        coroutineScope.launch {
                            val path = FileChooser.platformInstance.save(
                                location = null,
                                suggestedName = "questions.txt",
                                filters = listOf(FileNameExtensionFilter("Text files", "txt")),
                                title = strExportTitle,
                            )
                            // Cancelling the save dialog aborts the clear — never delete unexported questions
                            if (path != null) {
                                try {
                                    withContext(Dispatchers.IO) {
                                        path.toFile().writeText(
                                            toExport.joinToString("\n") { q ->
                                                val time = SimpleDateFormat("HH:mm", Locale.getDefault())
                                                    .format(Date(q.timestamp))
                                                "[$time] [${q.status}] ${encodeQuestionLine(q.text)}"
                                            },
                                        )
                                    }
                                } catch (e: IOException) {
                                    CrashReporter.reportException(e, context = "QATab.exportAndClear")
                                    return@launch
                                }
                                qaManager.clearAll()
                                output.setDisplayedQuestion(null)
                                output.setShowQRCodeOnDisplay(false)
                                presenting(Presenting.NONE)
                            }
                        }
                    },
                )
                StandardButton(
                    text = stringResource(Res.string.cancel),
                    onClick = { showClearConfirm = false },
                    hierarchy = ButtonHierarchy.Tertiary,
                )
            }
        },
    )
}
