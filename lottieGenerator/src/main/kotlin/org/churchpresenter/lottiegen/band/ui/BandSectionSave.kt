package org.churchpresenter.lottiegen.band.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.lottiegen.band.BibleLottieGenViewModel
import org.churchpresenter.lottiegen.ui.Strings
import org.churchpresenter.lottiegen.ui.Tokens
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08

/** The Save pane: the file name, what is about to be written, and the button that writes it. */
@Composable
internal fun SaveSection(viewModel: BibleLottieGenViewModel) {
    val cfg = viewModel.config
    TextField(
        value = viewModel.fileName,
        onValueChange = viewModel::updateFileName,
        label = Strings.bandFileName,
    )
    Column(verticalArrangement = Arrangement.spacedBy(spacing04)) {
        SummaryRow(
            Strings.bandSummaryTemplate,
            Strings.bandEnumLabel("style", cfg.bandStyle.name) + " · " + Strings.bandTemplateColors(cfg.roles().size),
        )
        SummaryRow(
            Strings.bandSummaryMotion,
            Strings.bandEnumLabel("entrance", cfg.entrance.name) + " · " +
                Strings.bandEnumLabel("text", cfg.textAnimation.name),
        )
        SummaryRow(
            Strings.bandSummaryDuration,
            "%.1f".format(viewModel.timeline.totalSeconds) + Strings.bandUnitSeconds,
        )
        SummaryRow(Strings.bandSummaryLayout, Strings.bandEnumLabel("layout", cfg.layout.name))
        SummaryRow(
            Strings.bandSummaryType,
            "${cfg.previewFontFamily} · ${cfg.previewTextSizePx}/${cfg.previewReferenceSizePx}${Strings.bandUnitPx}",
        )
    }
    StandardButton(
        if (viewModel.isSaved) Strings.bandSaved else Strings.bandSave,
        onClick = { viewModel.save() },
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        Strings.bandSaveHint,
        fontSize = AppTheme.typography.overline.fontSize,
        color = Tokens.HintText,
    )
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(spacing08)) {
        Text(
            label,
            fontSize = AppTheme.typography.overline.fontSize,
            color = Tokens.HintText,
            maxLines = 1,
            modifier = Modifier.width(74.dp),
        )
        Text(
            value,
            fontSize = AppTheme.typography.captionSmall.fontSize,
            color = Tokens.OutlineText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
