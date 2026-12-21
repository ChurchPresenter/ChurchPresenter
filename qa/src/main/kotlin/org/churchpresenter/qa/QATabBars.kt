package org.churchpresenter.qa

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.qa.Question
import org.churchpresenter.core.models.qa.QuestionStatus
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.IconToggleButton
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.icons.generated.resources.ic_delete
import org.churchpresenter.icons.generated.resources.ic_play
import org.churchpresenter.icons.generated.resources.ic_stop
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.qa_add
import org.churchpresenter.strings.generated.resources.qa_add_question_hint
import org.churchpresenter.strings.generated.resources.qa_all
import org.churchpresenter.strings.generated.resources.qa_approved
import org.churchpresenter.strings.generated.resources.qa_clear_all_questions
import org.churchpresenter.strings.generated.resources.qa_clear_question_text
import org.churchpresenter.strings.generated.resources.qa_denied
import org.churchpresenter.strings.generated.resources.qa_displaying
import org.churchpresenter.strings.generated.resources.qa_done
import org.churchpresenter.strings.generated.resources.qa_filter_label
import org.churchpresenter.strings.generated.resources.qa_finished
import org.churchpresenter.strings.generated.resources.qa_hide_qr
import org.churchpresenter.strings.generated.resources.qa_history
import org.churchpresenter.strings.generated.resources.qa_incoming
import org.churchpresenter.strings.generated.resources.qa_incoming_approved
import org.churchpresenter.strings.generated.resources.qa_new_session
import org.churchpresenter.strings.generated.resources.qa_server_not_running
import org.churchpresenter.strings.generated.resources.qa_show_qr
import org.churchpresenter.strings.generated.resources.qa_sort_label
import org.churchpresenter.strings.generated.resources.qa_sort_least_votes
import org.churchpresenter.strings.generated.resources.qa_sort_most_votes
import org.churchpresenter.strings.generated.resources.qa_sort_newest
import org.churchpresenter.strings.generated.resources.qa_sort_oldest
import org.churchpresenter.strings.generated.resources.qa_stop_session
import org.churchpresenter.strings.generated.resources.qa_voting_disabled
import org.churchpresenter.strings.generated.resources.qa_voting_enabled
import org.churchpresenter.strings.generated.resources.tooltip_clear_display
import org.churchpresenter.strings.generated.resources.tooltip_qa_remote
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

/** Session, counts, the display and voting toggles and Clear All, above the questions. */
@Composable
internal fun QATabScope.TopBar() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(
            start = spacing12,
            top = spacing10,
            end = spacing12,
            bottom = spacing04,
        ),
        horizontalArrangement = Arrangement.spacedBy(spacing08),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The session controls take the leftover width, so the trailing badges and
        // buttons keep their intrinsic size instead of being squeezed to one glyph.
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(spacing08),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SessionButtons(this@TopBar)
        }

        val pendingCount = questions.count { it.status == QuestionStatus.PENDING }
        val doneCount = questions.count { it.status == QuestionStatus.DONE }
        val deniedCount = questions.count { it.status == QuestionStatus.DENIED }
        StatBadge(stringResource(Res.string.qa_incoming), pendingCount, AppTheme.colors.tertiary)
        Spacer(Modifier.width(8.dp))
        StatBadge(
            stringResource(Res.string.qa_finished),
            doneCount + deniedCount,
            AppTheme.colors.secondary,
        )

        Spacer(Modifier.width(16.dp))
        DisplayButtons()

        // Clear all questions; with none to clear, the toggles end at the edge, over History.
        if (questions.isNotEmpty()) ClearAllButton()
    }
}

/** Start or stop the session -- or, with no server, why neither is possible. */
@Composable
private fun RowScope.SessionButtons(tab: QATabScope) = with(tab) {
    if (!isServerRunning) {
        Text(
            stringResource(Res.string.qa_server_not_running),
            style = AppTheme.typography.caption,
            color = AppTheme.colors.error,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    } else if (sessionActive) {
        StandardButton(
            text = stringResource(Res.string.qa_stop_session),
            onClick = {
                qaManager.stopSession()
                output.setDisplayedQuestion(null)
                output.setShowQRCodeOnDisplay(false)
                presenting(Presenting.NONE)
            },
            icon = painterResource(IconRes.drawable.ic_stop),
            intent = ButtonIntent.Critical,
        )
        RunningSessionChip(sessionName, Modifier.weight(1f, fill = false))
    } else {
        StandardButton(
            text = stringResource(Res.string.qa_new_session),
            onClick = { showNewSessionDialog = true },
            icon = painterResource(IconRes.drawable.ic_play),
        )
        if (sessions.isNotEmpty()) ResumeMenu(tab)
    }
}

/** Remote access, the join QR code on screen, and voting on or off. */
@Composable
private fun QATabScope.DisplayButtons() {
    val remoteName = stringResource(Res.string.tooltip_qa_remote)
    Tooltip(text = remoteName) {
        IconButton(
            icon = Icons.Default.SettingsRemote,
            // Written out, not remoteName: Wick's catalog reads a tagged control's label from its own call.
            contentDescription = stringResource(Res.string.tooltip_qa_remote),
            onClick = { showRemoteDialog = true },
            modifier = Modifier.guideTarget(GuideTargets.QA_REMOTE),
        )
    }

    val qrName = stringResource(if (showQROnDisplay) Res.string.qa_hide_qr else Res.string.qa_show_qr)
    Tooltip(text = qrName) {
        IconToggleButton(
            icon = rememberVectorPainter(Icons.Default.Tv),
            contentDescription = qrName,
            checked = showQROnDisplay,
            onCheckedChange = { toggleJoinInfoOnScreen() },
            enabled = !(showQROnDisplay && isQALocked),
        )
    }

    val votingName = stringResource(
        if (qaSettings.votingEnabled) Res.string.qa_voting_enabled else Res.string.qa_voting_disabled,
    )
    Tooltip(text = votingName) {
        IconToggleButton(
            icon = rememberVectorPainter(Icons.Default.HowToVote),
            contentDescription = votingName,
            checked = qaSettings.votingEnabled,
            onCheckedChange = {
                onSettingsChange { s ->
                    s.copy(qaSettings = s.qaSettings.copy(votingEnabled = !s.qaSettings.votingEnabled))
                }
            },
        )
    }
}

@Composable
private fun QATabScope.ClearAllButton() {
    StandardButton(
        text = stringResource(Res.string.qa_clear_all_questions),
        onClick = { showClearConfirm = true },
        icon = painterResource(IconRes.drawable.ic_delete),
        hierarchy = ButtonHierarchy.Secondary,
        intent = ButtonIntent.Critical,
    )
}

/** Which questions are listed and in what order, and the way into the history. */
@Composable
internal fun QATabScope.FilterBar() {
    val pendingCount = questions.count { it.status == QuestionStatus.PENDING }
    val approvedCount = questions.count { it.status == QuestionStatus.APPROVED }
    val incomingApprovedCount = questions.count {
        it.status == QuestionStatus.PENDING || it.status == QuestionStatus.APPROVED
    }
    val doneCount = questions.count { it.status == QuestionStatus.DONE }
    val deniedCount = questions.count { it.status == QuestionStatus.DENIED }
    val historyCount = sessions.size
    val allCount = questions.size

    // Filter options: 0=All, 1=Incoming(pending only), 2=Approved, 3=Incoming+Approved, 4=Done, 5=Denied
    // History is separate (selectedFilter = FILTER_HISTORY)
    val filterLabels = listOf(
        stringResource(Res.string.qa_all),
        stringResource(Res.string.qa_incoming),
        stringResource(Res.string.qa_approved),
        stringResource(Res.string.qa_incoming_approved),
        stringResource(Res.string.qa_done),
        stringResource(Res.string.qa_denied),
    )
    val filterCounts = listOf(allCount, pendingCount, approvedCount, incomingApprovedCount, doneCount, deniedCount)

    val sortLabels = listOf(
        stringResource(Res.string.qa_sort_newest),
        stringResource(Res.string.qa_sort_oldest),
        stringResource(Res.string.qa_sort_most_votes),
        stringResource(Res.string.qa_sort_least_votes),
    )
    val filterItemsWithCount = filterLabels.mapIndexed { i, label -> "$label (${filterCounts[i]})" }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing12, vertical = spacing04),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        Dropdown(
            entries = filterItemsWithCount.map { MenuEntry.Item(key = it, label = it) },
            selectedKey = if (selectedFilter < FILTER_HISTORY) {
                filterItemsWithCount[selectedFilter]
            } else {
                filterItemsWithCount[0]
            },
            onSelect = { sel -> selectedFilter = filterItemsWithCount.indexOf(sel).coerceAtLeast(0) },
            modifier = Modifier.width(170.dp),
            label = stringResource(Res.string.qa_filter_label),
        )

        Dropdown(
            entries = sortLabels.map { MenuEntry.Item(key = it, label = it) },
            selectedKey = sortLabels[sortMode],
            onSelect = { sel -> sortMode = sortLabels.indexOf(sel).coerceAtLeast(0) },
            modifier = Modifier.width(150.dp),
            label = stringResource(Res.string.qa_sort_label),
        )

        Spacer(Modifier.weight(1f))

        // History button: a toggle, so the way out of the history is the way in
        val historyOpen = selectedFilter == FILTER_HISTORY
        StandardButton(
            text = "${stringResource(Res.string.qa_history)} ($historyCount)",
            onClick = { selectedFilter = if (historyOpen) 0 else FILTER_HISTORY },
            icon = if (historyOpen) painterResource(IconRes.drawable.ic_close) else null,
            hierarchy = if (historyOpen) ButtonHierarchy.Primary else ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
        )
    }
}

/** The operator's own question, typed in and added to the list. */
@Composable
internal fun QATabScope.AddQuestionField() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing16, vertical = spacing04),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        TextField(
            value = addQuestionText,
            onValueChange = { addQuestionText = it },
            modifier = Modifier.weight(1f),
            placeholder = stringResource(Res.string.qa_add_question_hint),
            trailing = {
                if (addQuestionText.isNotEmpty()) {
                    IconButton(
                        icon = painterResource(IconRes.drawable.ic_close),
                        contentDescription = stringResource(Res.string.qa_clear_question_text),
                        onClick = { addQuestionText = "" },
                        size = IconButtonSize.Compact,
                        hierarchy = ButtonHierarchy.Tertiary,
                    )
                }
            },
        )
        StandardButton(
            text = stringResource(Res.string.qa_add),
            onClick = {
                qaManager.addQuestion(addQuestionText)
                addQuestionText = ""
            },
            enabled = addQuestionText.isNotBlank(),
        )
    }
}

/** What is on screen now, and the button that takes it down. */
@Composable
internal fun QATabScope.DisplayingBar(displayedQuestion: Question) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AppTheme.colors.inverseSurface.copy(alpha = 0.12f))
            .padding(horizontal = spacing16, vertical = spacing08),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(Res.string.qa_displaying, displayedQuestion.text.take(DISPLAY_PREVIEW_CHARS)),
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        StandardButton(
            text = stringResource(Res.string.tooltip_clear_display),
            onClick = {
                qaManager.clearDisplay()
                output.setDisplayedQuestion(null)
                output.setShowQRCodeOnDisplay(false)
                presenting(Presenting.NONE)
            },
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
        )
    }
}

@Composable
private fun StatBadge(label: String, count: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = count.toString(), style = AppTheme.typography.headlineBold, color = color)
        Text(
            text = label,
            style = AppTheme.typography.captionSmall,
            color = AppTheme.colors.onSurfaceVariant,
        )
    }
}

/** Puts the join QR code on screen, or takes it down; held while the Q&A output is locked. */
internal fun QATabScope.toggleJoinInfoOnScreen() {
    if (showQROnDisplay && isQALocked) return
    qaManager.toggleQRCodeDisplay()
    output.setShowQRCodeOnDisplay(qaManager.showQRCodeOnDisplay)
    if (qaManager.showQRCodeOnDisplay) {
        output.setDisplayedQuestion(null)
        presenting(Presenting.QA)
    } else if (qaManager.displayedQuestion == null) {
        presenting(Presenting.NONE)
    }
}
