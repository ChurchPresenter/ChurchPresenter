package org.churchpresenter.calendar.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.calendar.generated.resources.Res
import org.churchpresenter.calendar.generated.resources.calendar_fix_locate_file
import org.churchpresenter.calendar.generated.resources.calendar_fix_locate_folder
import org.churchpresenter.calendar.generated.resources.calendar_fix_pick_again
import org.churchpresenter.calendar.generated.resources.calendar_problem_book_missing
import org.churchpresenter.calendar.generated.resources.calendar_problem_chapter
import org.churchpresenter.calendar.generated.resources.calendar_problem_missing_audio
import org.churchpresenter.calendar.generated.resources.calendar_problem_missing_file
import org.churchpresenter.calendar.generated.resources.calendar_problem_missing_folder
import org.churchpresenter.calendar.generated.resources.calendar_problem_song_missing
import org.churchpresenter.calendar.generated.resources.calendar_problem_verse
import org.churchpresenter.calendar.model.PreflightProblem
import org.churchpresenter.calendar.model.ProblemFix
import org.churchpresenter.calendar.model.fix
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.icons.generated.resources.ic_warning
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

/** What a [PreflightProblem] says to the planner -- the hint on the row's warning mark. */
@Composable
internal fun problemText(problem: PreflightProblem): String = stringResource(
    when (problem) {
        PreflightProblem.MISSING_FILE -> Res.string.calendar_problem_missing_file
        PreflightProblem.MISSING_FOLDER -> Res.string.calendar_problem_missing_folder
        PreflightProblem.MISSING_AUDIO -> Res.string.calendar_problem_missing_audio
        PreflightProblem.SONG_NOT_IN_LIBRARY -> Res.string.calendar_problem_song_missing
        PreflightProblem.BOOK_NOT_IN_BIBLE -> Res.string.calendar_problem_book_missing
        PreflightProblem.CHAPTER_OUT_OF_RANGE -> Res.string.calendar_problem_chapter
        PreflightProblem.VERSE_OUT_OF_RANGE -> Res.string.calendar_problem_verse
    },
)

/** What is wrong and what a click does about it -- `File not found — click to find the file`. */
@Composable
internal fun problemHint(problem: PreflightProblem, fixable: Boolean): String {
    val what = problemText(problem)
    if (!fixable) return what
    val how = stringResource(
        when (problem.fix) {
            ProblemFix.LOCATE_FILE -> Res.string.calendar_fix_locate_file
            ProblemFix.LOCATE_FOLDER -> Res.string.calendar_fix_locate_folder
            ProblemFix.PICK_AGAIN -> Res.string.calendar_fix_pick_again
        },
    )
    return "$what — $how"
}

/**
 * The warning beside a row that will not go on screen on the day: what is wrong as its hint, and
 * the fix as its click -- a file dialog for a moved file, the picker for a song or a verse. With
 * no [onFix] it only explains.
 */
@Composable
internal fun ProblemMark(problem: PreflightProblem, onFix: (() -> Unit)? = null) {
    val hint = problemHint(problem, fixable = onFix != null)
    Tooltip(hint) {
        if (onFix != null) {
            IconButton(
                icon = painterResource(IconRes.drawable.ic_warning),
                contentDescription = hint,
                onClick = onFix,
                size = IconButtonSize.Small,
                hierarchy = ButtonHierarchy.Tertiary,
                intent = ButtonIntent.Critical,
            )
        } else {
            Icon(
                Icons.Filled.Warning,
                contentDescription = hint,
                tint = AppTheme.colors.error,
                modifier = Modifier.size(16.dp).padding(spacing02),
            )
        }
    }
}
