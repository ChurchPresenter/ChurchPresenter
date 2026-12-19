package org.churchpresenter.signage.tab

import org.churchpresenter.hosanna.composables.field.TextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import org.churchpresenter.hosanna.composables.surface.AlertDialog
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import org.churchpresenter.strings.generated.resources.signage_message_band_title
import org.churchpresenter.strings.generated.resources.signage_message_block_touch
import org.churchpresenter.strings.generated.resources.signage_message_block_touch_hint
import org.churchpresenter.strings.generated.resources.signage_message_full_title
import org.churchpresenter.strings.generated.resources.signage_message_preview
import org.churchpresenter.strings.generated.resources.signage_message_subtitle
import org.churchpresenter.sharedui.composables.DropdownSettingsField
import org.churchpresenter.sharedui.composables.LabeledCheckbox
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.signage_message_active
import org.churchpresenter.strings.generated.resources.signage_message_active_until
import org.churchpresenter.strings.generated.resources.signage_message_band
import org.churchpresenter.strings.generated.resources.signage_message_clear
import org.churchpresenter.strings.generated.resources.signage_message_edit
import org.churchpresenter.strings.generated.resources.signage_message_for_hour
import org.churchpresenter.strings.generated.resources.signage_message_for_hours
import org.churchpresenter.strings.generated.resources.signage_message_for_minutes
import org.churchpresenter.strings.generated.resources.signage_message_full
import org.churchpresenter.strings.generated.resources.signage_message_length
import org.churchpresenter.strings.generated.resources.signage_message_screens
import org.churchpresenter.strings.generated.resources.signage_message_show
import org.churchpresenter.strings.generated.resources.signage_message_text
import org.churchpresenter.strings.generated.resources.signage_message_title
import org.churchpresenter.strings.generated.resources.signage_message_too_old
import org.churchpresenter.strings.generated.resources.signage_message_until_cleared
import org.churchpresenter.strings.generated.resources.signage_message_until_time
import org.jetbrains.compose.resources.stringResource
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12

/** How long a message stays: until cleared, a number of minutes, or (editing one) until it was due to end. */
private sealed interface MessageLength {
    data object UntilCleared : MessageLength

    data class Minutes(val minutes: Int) : MessageLength

    data class Keep(val untilMs: Long) : MessageLength
}

private val MINUTE_CHOICES = listOf(15, 30, 60, 120, 240)

/**
 * Writes a message for the screens: its words, a band across the top or the whole screen, how long it
 * stays, and which screens get it (all to start with). [current] is the one showing, to change.
 */
@Composable
internal fun ScreenMessageDialog(
    current: SignageMessage?,
    screens: List<MessageTarget>,
    onShow: (SignageMessage) -> Unit,
    onDismiss: () -> Unit,
    nowMs: () -> Long = System::currentTimeMillis,
    zone: ZoneId = ZoneId.systemDefault(),
) {
    var text by remember { mutableStateOf(current?.text.orEmpty()) }
    var fullScreen by remember { mutableStateOf(current?.fullScreen == true) }
    var blockTouch by remember { mutableStateOf(current?.blockTouch == true) }
    val keep = current?.untilMs?.takeIf { it > nowMs() }?.let { MessageLength.Keep(it) }
    var length by remember { mutableStateOf<MessageLength>(keep ?: MessageLength.UntilCleared) }
    val picked = remember {
        mutableStateListOf<String>().apply {
            addAll(screens.filter { current?.reaches(it.id) ?: true }.map { it.id })
        }
    }
    val lengths = listOfNotNull(keep, MessageLength.UntilCleared) + MINUTE_CHOICES.map { MessageLength.Minutes(it) }
    val labels = lengths.map { lengthLabel(it, zone) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            SignageDialogTitle(
                stringResource(Res.string.signage_message_title),
                stringResource(Res.string.signage_message_subtitle),
                tint = with(AppTheme.colors) { KindTint(primary.copy(alpha = ACCENT_WASH), primary) },
                icon = Icons.Filled.Campaign,
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(spacing12),
                modifier = Modifier.width(DIALOG_WIDTH).verticalScroll(rememberScrollState()),
            ) {
                TextField(
                    value = text,
                    onValueChange = { text = it },
                    label = stringResource(Res.string.signage_message_text),
                    modifier = Modifier.fillMaxWidth().testTag(MESSAGE_TEXT_TAG),
                )
                MessageStyle(
                    text = text,
                    fullScreen = fullScreen,
                    onFullScreen = { fullScreen = it },
                    blockTouch = blockTouch,
                    onBlockTouch = { blockTouch = it },
                )
                DropdownSettingsField(
                    value = labels[lengths.indexOf(length).coerceAtLeast(0)],
                    options = labels,
                    onValueChange = { label -> length = lengths[labels.indexOf(label)] },
                    label = stringResource(Res.string.signage_message_length),
                    width = LENGTH_WIDTH,
                )
                Column {
                    FieldCaption(stringResource(Res.string.signage_message_screens))
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .border(1.dp, AppTheme.colors.outlineVariant, AppTheme.shapes.l)
                            .padding(horizontal = spacing08, vertical = spacing04),
                    ) {
                        screens.forEach { screen ->
                            LabeledCheckbox(
                                checked = screen.id in picked,
                                onCheckedChange = { on -> if (on) picked += screen.id else picked -= screen.id },
                                label = screen.name,
                                supporting = stringResource(Res.string.signage_message_too_old)
                                    .takeIf { !screen.canShow },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            StandardButton(
                text = stringResource(Res.string.signage_message_show),
                onClick = {
                    val untilMs = when (val chosen = length) {
                        MessageLength.UntilCleared -> null
                        is MessageLength.Minutes -> nowMs() + chosen.minutes * MS_PER_MINUTE
                        is MessageLength.Keep -> chosen.untilMs
                    }
                    // Every screen ticked means every screen, so one paired later gets it too.
                    val ids = picked.toList().takeIf { it.size < screens.size }
                    val blocks = blockTouch && !fullScreen
                    onShow(SignageMessage(text.trim(), fullScreen, untilMs, ids, blockTouch = blocks))
                    onDismiss()
                },
                enabled = text.isNotBlank() && picked.isNotEmpty(),
            )
        },
        dismissButton = { CancelButton(onDismiss) },
    )
}

/**
 * A band or the whole screen, side by side with how it will look; under a band, whether it stops people
 * using a touch page.
 */
@Composable
private fun MessageStyle(
    text: String,
    fullScreen: Boolean,
    onFullScreen: (Boolean) -> Unit,
    blockTouch: Boolean,
    onBlockTouch: (Boolean) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(spacing12), modifier = Modifier.height(IntrinsicSize.Min)) {
        Column(
            modifier = Modifier.weight(1f).selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(spacing08),
        ) {
            ChoiceTile(
                selected = !fullScreen,
                onClick = { onFullScreen(false) },
                title = stringResource(Res.string.signage_message_band_title),
                description = stringResource(Res.string.signage_message_band),
                modifier = Modifier.fillMaxWidth(),
            )
            ChoiceTile(
                selected = fullScreen,
                onClick = { onFullScreen(true) },
                title = stringResource(Res.string.signage_message_full_title),
                description = stringResource(Res.string.signage_message_full),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        MessagePreview(text, fullScreen)
    }
    if (!fullScreen) {
        InfoSwitch(
            title = stringResource(Res.string.signage_message_block_touch),
            info = stringResource(Res.string.signage_message_block_touch_hint),
            checked = blockTouch,
            onChange = onBlockTouch,
        )
    }
}

/**
 * A small TV showing how the message will look: a blue band across the top of a picture, or
 * the whole screen dark with the words in the middle. The TV is dark in either theme.
 */
@Composable
private fun MessagePreview(text: String, fullScreen: Boolean) {
    val shape = AppTheme.shapes.m
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing06)) {
        Box(
            modifier = Modifier.size(width = PREVIEW_WIDTH, height = PREVIEW_HEIGHT)
                .border(3.dp, AppTheme.colors.screen, shape)
                .clip(shape)
                .background(Brush.linearGradient(listOf(TvArt.TV_TOP, TvArt.TV_BOTTOM))),
        ) {
            if (fullScreen) {
                Box(Modifier.fillMaxSize().background(TvArt.TV_FULL), contentAlignment = Alignment.Center) {
                    Text(
                        text,
                        color = AppTheme.colors.shine,
                        fontSize = AppTheme.typography.label.fontSize,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(spacing12),
                    )
                }
            } else {
                Text(
                    text,
                    color = AppTheme.colors.shine,
                    fontSize = AppTheme.typography.micro.fontSize,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().background(TvArt.TV_BAND).padding(horizontal = spacing08,
                        vertical = spacing04),
                )
            }
        }
        Text(
            stringResource(Res.string.signage_message_preview),
            style = AppTheme.typography.captionSmall,
            color = AppTheme.colors.outline,
        )
    }
}

/**
 * The message showing now, over the screen cards: its words, where and until when, with Change and
 * Clear. Nothing once it has run out.
 */
@Composable
internal fun ActiveMessageCard(
    message: SignageMessage,
    screens: List<MessageTarget>,
    onEdit: () -> Unit,
    onClear: () -> Unit,
    nowMs: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
) {
    if (!message.showsAt(nowMs)) return
    val reached = screens.count { message.reaches(it.id) && it.canShow }
    val where = stringResource(Res.string.signage_message_active, reached, screens.size)
    val until = message.untilMs?.let { stringResource(Res.string.signage_message_active_until, timeOf(it, zone)) }
    TintedBanner(
        icon = Icons.Filled.Campaign,
        color = AppTheme.colors.primary,
        title = {
            Text(
                message.text,
                style = AppTheme.typography.body,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        hint = listOfNotNull(where, until).joinToString(" · "),
    ) {
        StandardButton(
            text = stringResource(Res.string.signage_message_edit),
            onClick = onEdit,
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
        )
        StandardButton(
            text = stringResource(Res.string.signage_message_clear),
            onClick = onClear,
            hierarchy = ButtonHierarchy.Tertiary,
        )
    }
}

@Composable
private fun lengthLabel(length: MessageLength, zone: ZoneId): String = when (length) {
    MessageLength.UntilCleared -> stringResource(Res.string.signage_message_until_cleared)
    is MessageLength.Keep -> stringResource(Res.string.signage_message_until_time, timeOf(length.untilMs, zone))
    is MessageLength.Minutes -> when {
        length.minutes < MINUTES_PER_HOUR -> stringResource(Res.string.signage_message_for_minutes, length.minutes)
        length.minutes == MINUTES_PER_HOUR -> stringResource(Res.string.signage_message_for_hour)
        else -> stringResource(Res.string.signage_message_for_hours, length.minutes / MINUTES_PER_HOUR)
    }
}

private fun timeOf(ms: Long, zone: ZoneId): String =
    DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withZone(zone).format(Instant.ofEpochMilli(ms))

internal const val MESSAGE_TEXT_TAG = "signage-message-text"
private const val MS_PER_MINUTE = 60_000L
private const val MINUTES_PER_HOUR = 60
private val DIALOG_WIDTH = 440.dp
private val LENGTH_WIDTH: Dp = 220.dp

private const val ACCENT_WASH = 0.14f
private val PREVIEW_WIDTH = 196.dp
private val PREVIEW_HEIGHT = 110.dp

// A picture of a TV: its bezel and a dim picture, the same in either theme.
// A drawing of the player on its TV: the same in every theme.
@Suppress("ThemeTokensOnly")
private object TvArt {
    val TV_TOP = Color(0xFF3A6AA0)
    val TV_BOTTOM = Color(0xFF141D33)
    val TV_FULL = Color(0xFF0E1013)
    val TV_BAND = Color(0xFF2F6FD0)
}
