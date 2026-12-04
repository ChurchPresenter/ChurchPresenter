package org.churchpresenter.bibletab

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.icon.Icon
import androidx.compose.material3.MaterialTheme
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import org.churchpresenter.bibleengine.version.VERSION_LABEL_SEPARATOR
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.icons.generated.resources.ic_storage_bible
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bible_cross_references_dismiss_hint
import org.churchpresenter.strings.generated.resources.bible_stt_detected_version_title
import org.churchpresenter.strings.generated.resources.bible_stt_detected_version_tooltip
import org.churchpresenter.strings.generated.resources.close
import org.churchpresenter.theme.AppShape
import org.churchpresenter.theme.keyboardFocusRing
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.json.JSONObject
import org.churchpresenter.icons.generated.resources.Res as IconRes

private val VERSION_POPOVER_WIDTH = 240.dp
private const val FIRST_ROW_TINT = 0.14f

/** One version the engine named, with its estimated percentage when the engine gave one. */
internal data class VersionGuess(val name: String, val share: Int?)

/**
 * The engine's version names under [nameKey] as one label, each followed by its percentage from
 * [sharesKey] when there is one for every name: `KJV 55% / UKJV 18%`. Null when it named none.
 */
internal fun versionLabel(message: JSONObject, nameKey: String, sharesKey: String): String? {
    if (message.isNull(nameKey)) return null
    val label = message.optString(nameKey).takeIf { it.isNotEmpty() } ?: return null
    val names = label.split(VERSION_LABEL_SEPARATOR)
    val shares = message.optJSONArray(sharesKey)
    if (shares == null || shares.length() != names.size) return label
    return names.mapIndexed { i, name -> "$name ${shares.optInt(i)}%" }.joinToString(VERSION_LABEL_SEPARATOR)
}

/** [versionLabel]'s label taken apart again, in the order given. */
internal fun versionGuesses(label: String): List<VersionGuess> = label.split(VERSION_LABEL_SEPARATOR).map { part ->
    val share = SHARE_SUFFIX.find(part)
    if (share == null) VersionGuess(part, null)
    else VersionGuess(part.removeRange(share.range), share.groupValues[1].toInt())
}

private val SHARE_SUFFIX = Regex(" (\\d{1,3})%$")

/**
 * The translation being read: the most likely one, with "+N" when there are others it cannot yet be
 * told apart from. Clicking it opens them all, most likely first.
 */
@Composable
internal fun DetectedVersion(label: String) {
    val versions = versionGuesses(label)
    val others = versions.size - 1
    var open by remember { mutableStateOf(false) }
    Spacer(Modifier.width(6.dp))
    Box {
        val shape = AppShape(6.dp)
        Text(
            text = versions.first().name + if (others > 0) " +$others" else "",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier
                .keyboardFocusRing(shape)
                .clip(shape)
                .clickable(role = Role.Button) { open = !open }
                .padding(horizontal = 4.dp),
        )
        if (open) {
            Popup(
                popupPositionProvider = remember { CrossRefPopoverPosition },
                onDismissRequest = { open = false },
                properties = PopupProperties(focusable = true),
                onKeyEvent = { event ->
                    val escape = event.type == KeyEventType.KeyDown && event.key == Key.Escape
                    if (escape) open = false
                    escape
                },
            ) {
                DetectedVersionPopover(versions, onClose = { open = false })
            }
        }
    }
}

/** The card the cross-reference popover uses: a titled header, the ranked rows, a short note. */
@Composable
private fun DetectedVersionPopover(versions: List<VersionGuess>, onClose: () -> Unit) {
    // Takes the keyboard as it opens, so Escape reaches the popup without a click inside it first.
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Panel(
        modifier = Modifier.focusRequester(focus).focusable(),
        shape = AppShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 16.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.width(VERSION_POPOVER_WIDTH)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(
                    painter = painterResource(IconRes.drawable.ic_storage_bible),
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(Res.string.bible_stt_detected_version_title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                CrossRefActionButton(
                    painter = painterResource(IconRes.drawable.ic_close),
                    tooltipText = stringResource(Res.string.close),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = onClose,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(modifier = Modifier.padding(4.dp)) {
                versions.forEachIndexed { index, version -> DetectedVersionRow(index + 1, version) }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
                listOf(
                    Res.string.bible_stt_detected_version_tooltip,
                    Res.string.bible_cross_references_dismiss_hint,
                ).forEach { line ->
                    Text(
                        text = stringResource(line),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DetectedVersionRow(rank: Int, version: VersionGuess) {
    val first = rank == 1
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(
                if (first) MaterialTheme.colorScheme.primary.copy(alpha = FIRST_ROW_TINT) else Color.Transparent,
                AppShape(6.dp),
            )
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Text(
            text = rank.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = version.name,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = if (first) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        version.share?.let {
            Text(
                text = if (it < 1) "<1%" else "$it%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
