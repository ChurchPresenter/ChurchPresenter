package org.churchpresenter.bibletab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_warning
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bible_row_warning_detail
import org.churchpresenter.strings.generated.resources.bible_row_warning_fix
import org.churchpresenter.strings.generated.resources.bible_row_warning_hide
import org.churchpresenter.strings.generated.resources.bible_row_warning_hide_verses
import org.churchpresenter.strings.generated.resources.bible_row_warning_more
import org.churchpresenter.strings.generated.resources.bible_row_warning_never
import org.churchpresenter.strings.generated.resources.bible_row_warning_show
import org.churchpresenter.strings.generated.resources.bible_row_warning_title
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing01
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

/**
 * Tells the operator a translation is missing verses because of damaged ids in its file.
 *
 * A warning, not an error: the Bible opened and works, so the loss would otherwise go unseen until
 * someone looks for the verse. It is information only — **Show verses** lists which verses are
 * affected, [onHide] hides it until the app restarts and [onNeverRemind] for good.
 */
@Composable
internal fun BibleRowWarningBanner(
    warnings: List<BibleRowWarning>,
    onHide: () -> Unit,
    onNeverRemind: () -> Unit,
    modifier: Modifier = Modifier,
    /** Opens the Bible editor on a damaged Bible; null leaves the button out. */
    onFix: ((BibleRowWarning) -> Unit)? = null,
) {
    var showVerses by remember { mutableStateOf(false) }
    Panel(
        modifier = modifier,
        color = AppTheme.colors.tertiaryContainer,
        contentColor = AppTheme.colors.onTertiaryContainer,
        shape = AppTheme.shapes.control,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing12, vertical = spacing08),
            horizontalArrangement = Arrangement.spacedBy(spacing08),
        ) {
            Icon(
                painter = painterResource(IconRes.drawable.ic_warning),
                contentDescription = null,
                modifier = Modifier.size(18.dp).padding(top = spacing01),
            )
            Column(verticalArrangement = Arrangement.spacedBy(spacing04)) {
                Text(
                    text = stringResource(Res.string.bible_row_warning_title),
                    style = AppTheme.typography.bodyBold,
                )
                warnings.forEach { warning -> WarningDetail(warning, showVerses, onFix) }
                Row(horizontalArrangement = Arrangement.spacedBy(spacing08)) {
                    StandardButton(
                        text = stringResource(
                            if (showVerses) {
                                Res.string.bible_row_warning_hide_verses
                            } else {
                                Res.string.bible_row_warning_show
                            },
                        ),
                        onClick = { showVerses = !showVerses },
                        hierarchy = ButtonHierarchy.Tertiary,
                    )
                    StandardButton(
                        text = stringResource(Res.string.bible_row_warning_hide),
                        onClick = onHide,
                        hierarchy = ButtonHierarchy.Tertiary,
                    )
                    StandardButton(
                        text = stringResource(Res.string.bible_row_warning_never),
                        onClick = onNeverRemind,
                        hierarchy = ButtonHierarchy.Tertiary,
                    )
                }
            }
        }
    }
}

@Composable
private fun WarningDetail(warning: BibleRowWarning, showVerses: Boolean, onFix: ((BibleRowWarning) -> Unit)?) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing02)) {
        Row(horizontalArrangement = Arrangement.spacedBy(spacing08), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(Res.string.bible_row_warning_detail, warning.fileName, warning.report.total),
                style = AppTheme.typography.caption,
            )
            if (onFix != null) {
                StandardButton(
                    text = stringResource(Res.string.bible_row_warning_fix),
                    onClick = { onFix(warning) },
                    hierarchy = ButtonHierarchy.Secondary,
                )
            }
        }
        if (showVerses) {
            val more = warning.moreCount
            val tail = if (more > 0) ", " + stringResource(Res.string.bible_row_warning_more, more) else ""
            Text(
                text = warning.verses.joinToString(", ") + tail,
                style = AppTheme.typography.caption,
            )
        }
    }
}
