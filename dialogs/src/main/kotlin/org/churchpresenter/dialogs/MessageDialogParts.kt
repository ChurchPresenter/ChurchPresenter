package org.churchpresenter.dialogs

import org.churchpresenter.hosanna.composables.interaction.chipClick
import org.churchpresenter.hosanna.composables.model.SegmentedButtonSize
import org.churchpresenter.hosanna.composables.model.SegmentedOption
import org.churchpresenter.hosanna.composables.button.SegmentedButton
import org.churchpresenter.hosanna.composables.field.TextField
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.message_duration
import org.churchpresenter.strings.generated.resources.message_duration_custom
import org.churchpresenter.strings.generated.resources.message_duration_hint
import org.churchpresenter.strings.generated.resources.message_insert_blank
import org.churchpresenter.strings.generated.resources.message_one_minute
import org.churchpresenter.strings.generated.resources.message_preview_empty
import org.churchpresenter.strings.generated.resources.message_seconds_short
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16

/** The blanks a message is most often written with, one click each to add to the text. */
@Composable
internal fun InsertBlank(onInsert: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing04)) {
        Text(
            stringResource(Res.string.message_insert_blank),
            fontSize = AppTheme.typography.captionSmall.fontSize,
            color = AppTheme.colors.onSurfaceVariant,
            modifier = Modifier.padding(end = spacing02),
        )
        COMMON_BLANKS.forEach { blank ->
            Text(
                blank,
                fontSize = AppTheme.typography.captionSmall.fontSize,
                fontWeight = FontWeight.Bold,
                fontFamily = AppTheme.typography.code.fontFamily,
                color = AppTheme.colors.primary,
                modifier = Modifier
                    .clip(AppTheme.shapes.s)
                    .background(AppTheme.colors.primary.copy(alpha = BLANK_FILL_ALPHA))
                    .chipClick(role = Role.Button) { onInsert(blank) }
                    .padding(horizontal = spacing08, vertical = spacing02)
                    .testTag(messageBlankTag(blank)),
            )
        }
    }
}

internal fun messageBlankTag(blank: String) = "message_blank_$blank"

/**
 * How long the message stays up: until cleared, one of the usual lengths, or Custom -- any number
 * of seconds, typed. A saved message whose length is none of the usual ones opens on Custom.
 */
@Composable
internal fun StaysUpFor(duration: String, onChange: (String) -> Unit) {
    var customPicked by remember { mutableStateOf(false) }
    val seconds = duration.toIntOrNull()
    val custom = customPicked || (seconds != null && seconds !in DURATION_PRESETS)
    Column(verticalArrangement = Arrangement.spacedBy(spacing08)) {
        val presets = DURATION_PRESETS.toList()
        val labels = presets.map { preset ->
            if (preset == SECONDS_PER_MINUTE) {
                stringResource(Res.string.message_one_minute)
            } else {
                stringResource(Res.string.message_seconds_short, preset)
            }
        }
        val options = listOf(stringResource(Res.string.message_duration_hint)) + labels +
            stringResource(Res.string.message_duration_custom)
        SegmentedButton(
            options = options.map { SegmentedOption(it) },
            selectedIndex = when {
                custom -> options.lastIndex
                seconds == null -> 0
                else -> presets.indexOf(seconds) + 1
            },
            onSelectionChange = { index ->
                customPicked = index == options.lastIndex
                if (!customPicked) onChange(presets.getOrNull(index - 1)?.toString().orEmpty())
            },
            modifier = Modifier.fillMaxWidth(),
            size = SegmentedButtonSize.Small,
            fillWidth = true,
        )
        if (custom) {
            TextField(
                value = duration,
                onValueChange = { typed -> onChange(typed.filter(Char::isDigit).take(DURATION_DIGITS)) },
                label = stringResource(Res.string.message_duration),
                placeholder = stringResource(Res.string.message_duration_hint),
                modifier = Modifier.fillMaxWidth().testTag(MESSAGE_DURATION_TAG),
            )
        }
    }
}

/** How the message will look over the output: [shown] on a dark band, and how long it stays up. */
@Composable
internal fun MessagePreview(shown: String, seconds: Int?) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(PREVIEW_ASPECT)
            .clip(AppTheme.shapes.m)
            .background(Brush.linearGradient(PREVIEW_BACKDROP)),
    ) {
        Text(
            seconds?.let { "$it s" } ?: stringResource(Res.string.message_duration_hint),
            fontSize = AppTheme.typography.overline.fontSize,
            fontWeight = FontWeight.Bold,
            color = AppTheme.colors.shine.copy(alpha = PREVIEW_NOTE_ALPHA),
            modifier = Modifier.align(Alignment.TopEnd).padding(top = spacing08, end = spacing10),
        )
        Text(
            shown.ifEmpty { stringResource(Res.string.message_preview_empty) },
            fontSize = AppTheme.typography.subtitle.fontSize,
            fontWeight = FontWeight.SemiBold,
            color = AppTheme.colors.shine,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = spacing16, end = spacing16, bottom = spacing12)
                .clip(AppTheme.shapes.m)
                .background(PREVIEW_BAND)
                .padding(horizontal = spacing12, vertical = spacing08),
        )
    }
}

internal val COMMON_BLANKS = listOf("{number}", "{name}", "{room}")
private const val BLANK_FILL_ALPHA = 0.14f
private const val SECONDS_PER_MINUTE = 60
private val DURATION_PRESETS = listOf(5, 10, 30, SECONDS_PER_MINUTE)
private const val PREVIEW_ASPECT = 16f / 6f
private const val PREVIEW_NOTE_ALPHA = 0.6f

// A made-up picture to preview a message over.
@Suppress("ThemeTokensOnly")
private val PREVIEW_BACKDROP = listOf(Color(0xFF2A1E3A), Color(0xFF1A2236), Color(0xFF33261A))

// The band that picture is shown with.
@Suppress("ThemeTokensOnly")
private val PREVIEW_BAND = Color(0xB80A0C10)
