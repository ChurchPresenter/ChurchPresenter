package org.churchpresenter.qa

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import org.churchpresenter.core.models.qa.Question
import org.churchpresenter.core.models.qa.QuestionStatus
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.delete_saved_string
import org.churchpresenter.strings.generated.resources.go_live
import org.churchpresenter.strings.generated.resources.qa_approve
import org.churchpresenter.strings.generated.resources.qa_back_to_incoming
import org.churchpresenter.strings.generated.resources.qa_confirm_delete_prompt
import org.churchpresenter.strings.generated.resources.qa_confirm_go_live
import org.churchpresenter.strings.generated.resources.qa_confirm_go_live_prompt
import org.churchpresenter.strings.generated.resources.qa_deny
import org.churchpresenter.strings.generated.resources.qa_done_clear
import org.churchpresenter.strings.generated.resources.qa_mark_done
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.jetbrains.compose.resources.stringResource

/** Approve, deny, done and Go Live, as fit a question that is pending, approved, done or denied. */
@Composable
internal fun StatusActions(
    question: Question,
    isDisplayed: Boolean,
    state: QuestionRowState,
    actions: QuestionActions,
) = with(actions) {
    val strApprove = stringResource(Res.string.qa_approve)
    val strDeny = stringResource(Res.string.qa_deny)
    when (question.status) {
        QuestionStatus.PENDING -> {
            ApproveButton(strApprove, onApprove)
            DenyButton(strDeny, onDeny)
        }
        QuestionStatus.APPROVED -> {
            if (!isDisplayed) QAGoLiveButton(stringResource(Res.string.go_live), onDisplay)
            val strDone = stringResource(if (isDisplayed) Res.string.qa_done_clear else Res.string.qa_mark_done)
            QAIconButton(tooltip = strDone, icon = Icons.Default.Done, onClick = onMarkDone)
            DenyButton(strDeny, onDeny)
        }
        QuestionStatus.DONE -> {
            val strBack = stringResource(Res.string.qa_back_to_incoming)
            QAIconButton(
                tooltip = strBack,
                icon = Icons.Default.Refresh,
                onClick = onApprove,
                intent = ButtonIntent.Warning,
            )
            ConfirmGoLive(state, actions, AppTheme.colors.secondary, dimmed = false)
        }
        QuestionStatus.DENIED -> {
            ApproveButton(strApprove, onApprove)
            ConfirmGoLive(state, actions, AppTheme.colors.tertiary, dimmed = true)
        }
    }
}

@Composable
private fun ApproveButton(tooltip: String, onApprove: () -> Unit) {
    QAIconButton(tooltip = tooltip, icon = Icons.Default.Check, onClick = onApprove, intent = ButtonIntent.Success)
}

@Composable
private fun DenyButton(tooltip: String, onDeny: () -> Unit) {
    QAIconButton(tooltip = tooltip, icon = Icons.Default.Close, onClick = onDeny, intent = ButtonIntent.Critical)
}

/** Go Live for a question already retired, which approves it first, behind a confirmation. */
@Composable
private fun ConfirmGoLive(
    state: QuestionRowState,
    actions: QuestionActions,
    promptColor: Color,
    dimmed: Boolean,
) = with(state) {
    val strGoLive = stringResource(Res.string.go_live)
    if (!confirmGoLive) {
        QAGoLiveButton(strGoLive, { confirmGoLive = true }, dimmed = dimmed)
        return@with
    }
    val strCancel = stringResource(Res.string.cancel)
    Text(
        stringResource(Res.string.qa_confirm_go_live_prompt),
        style = AppTheme.typography.captionSmall,
        color = promptColor,
        modifier = Modifier.padding(end = spacing04),
    )
    QAGoLiveButton(stringResource(Res.string.qa_confirm_go_live), {
        confirmGoLive = false
        actions.onApprove()
        actions.onDisplay()
    })
    QAIconButton(tooltip = strCancel, icon = Icons.Default.Close, onClick = { confirmGoLive = false })
}

/** Delete, behind a confirmation. */
@Composable
internal fun DeleteControl(state: QuestionRowState, onDelete: () -> Unit) = with(state) {
    val strCancel = stringResource(Res.string.cancel)
    val strDelete = stringResource(Res.string.delete_saved_string)
    if (!confirmDelete) {
        QAIconButton(tooltip = strDelete, icon = Icons.Default.Delete, onClick = { confirmDelete = true })
        return@with
    }
    Text(
        stringResource(Res.string.qa_confirm_delete_prompt),
        style = AppTheme.typography.captionSmall,
        color = AppTheme.colors.error,
        modifier = Modifier.padding(end = spacing04),
    )
    QAIconButton(
        tooltip = strDelete,
        icon = Icons.Default.Delete,
        onClick = {
            confirmDelete = false
            onDelete()
        },
        intent = ButtonIntent.Critical,
    )
    QAIconButton(tooltip = strCancel, icon = Icons.Default.Close, onClick = { confirmDelete = false })
}

/** Go Live for one question; [dimmed] for one that was denied, which is offered less loudly. */
@Composable
private fun QAGoLiveButton(name: String, onClick: () -> Unit, dimmed: Boolean = false) {
    Tooltip(text = name) {
        IconButton(
            icon = Icons.Default.Tv,
            contentDescription = name,
            onClick = onClick,
            hierarchy = if (dimmed) ButtonHierarchy.Secondary else ButtonHierarchy.Primary,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun QAIconButton(
    tooltip: String,
    icon: ImageVector,
    onClick: () -> Unit,
    intent: ButtonIntent = ButtonIntent.Neutral,
) {
    Tooltip(text = tooltip) {
        IconButton(
            icon = icon,
            contentDescription = tooltip,
            onClick = onClick,
            size = IconButtonSize.Medium,
            hierarchy = ButtonHierarchy.Tertiary,
            intent = intent,
        )
    }
}
