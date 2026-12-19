package org.churchpresenter.helper.ui

import org.churchpresenter.hosanna.composables.interaction.rowClick
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.churchpresenter.helper.HelperText
import org.churchpresenter.helper.suggest.HELPER_COMMANDS
import org.churchpresenter.helper.suggest.HelperCommand
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.helper_commands_intro
import org.churchpresenter.strings.generated.resources.helper_commands_wick_does
import org.churchpresenter.strings.generated.resources.helper_commands_you_type
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.DefaultAppShapes

private val TableShape = DefaultAppShapes.l
private const val EXAMPLE_WEIGHT = 0.52f
private const val DOES_WEIGHT = 0.48f
private const val ROW_HOVER_LIFT = 0.1f
private const val DIVIDER_ALPHA = 0.5f

/** "Help": everything Wick understands, by area — what to type beside what it does. Clicking a row asks it. */
@Composable
internal fun CommandsTable(ask: Ask) {
    Said(HelperText.Res(Res.string.helper_commands_intro))
    val colors = AppTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(TableShape)
            .background(lifted(CARD_LIFT), TableShape)
            .border(1.dp, colors.outlineVariant.copy(alpha = LINE_ALPHA), TableShape)
            .testTag("helper.commands"),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = spacing12, vertical = spacing08)) {
            HeaderCell(stringResource(Res.string.helper_commands_you_type), Modifier.weight(EXAMPLE_WEIGHT))
            HeaderCell(stringResource(Res.string.helper_commands_wick_does), Modifier.weight(DOES_WEIGHT))
        }
        HELPER_COMMANDS.forEach { section ->
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = DIVIDER_ALPHA))
            Text(
                stringResource(section.title),
                style = AppTheme.typography.captionStrong,
                fontWeight = FontWeight.SemiBold,
                color = colors.primary,
                modifier = Modifier.padding(start = spacing12, end = spacing12, top = spacing10, bottom = spacing04),
            )
            section.commands.forEach { CommandRow(it, ask) }
        }
    }
}

@Composable
private fun HeaderCell(text: String, modifier: Modifier) {
    Text(
        text,
        style = AppTheme.typography.captionSmall,
        fontWeight = FontWeight.SemiBold,
        color = AppTheme.colors.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
private fun CommandRow(command: HelperCommand, ask: Ask) {
    val example = stringResource(command.example)
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (hovered) lifted(ROW_HOVER_LIFT) else Color.Transparent)
            .hoverable(interaction)
            .rowClick(interactionSource = interaction, wash = false) { ask(example, command.request) }
            .padding(horizontal = spacing12, vertical = spacing06),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        Text(
            "“$example”",
            style = AppTheme.typography.caption,
            fontWeight = FontWeight.Medium,
            color = AppTheme.colors.onSurface,
            modifier = Modifier.weight(EXAMPLE_WEIGHT),
        )
        Text(
            stringResource(command.does),
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onSurfaceVariant,
            modifier = Modifier.weight(DOES_WEIGHT),
        )
    }
}
