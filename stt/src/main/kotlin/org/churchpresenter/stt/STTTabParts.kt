package org.churchpresenter.stt

import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import org.churchpresenter.settings.STTTabView
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextStyle
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.clear
import org.churchpresenter.strings.generated.resources.stt_connect
import org.churchpresenter.strings.generated.resources.stt_disconnect
import org.churchpresenter.strings.generated.resources.stt_go_live
import org.churchpresenter.strings.generated.resources.stt_live_preview
import org.churchpresenter.strings.generated.resources.stt_server_url
import org.churchpresenter.strings.generated.resources.stt_status_connecting
import org.churchpresenter.strings.generated.resources.stt_status_unreachable
import org.churchpresenter.strings.generated.resources.stt_status_reconnecting
import org.churchpresenter.strings.generated.resources.obs_mode_stt
import org.churchpresenter.strings.generated.resources.stt_translation_label
import org.churchpresenter.strings.generated.resources.tooltip_stt_settings
import org.churchpresenter.sharedui.composables.GoLiveButton
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.core.models.stt.STTSegment
import org.churchpresenter.core.models.stt.HighlightedWord
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing01
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08

private const val IN_PROGRESS_ALPHA = 0.6f

/** The server address, the status dot, Connect or Disconnect, the settings and Go Live. */
@Composable
internal fun ConnectionBar(
    sttManager: STTManager,
    /** What the address field holds; the tab keeps it, so its empty state connects to it too. */
    urlInput: String,
    onUrlInputChange: (String) -> Unit,
    isLive: Boolean,
    onConnect: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onGoLive: () -> Unit,
) {
    val connected by sttManager.connected
    val connecting by sttManager.connecting
    val reconnecting by sttManager.reconnecting

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing06)
    ) {
        TextField(
            value = urlInput,
            onValueChange = onUrlInputChange,
            label = stringResource(Res.string.stt_server_url),
            modifier = Modifier.weight(1f),
            clearContentDescription = stringResource(Res.string.clear),
            enabled = !connected && !connecting,
        )

        // Status indicator
        Box(
            modifier = Modifier.size(12.dp).clip(CircleShape).background(
                when {
                    connected -> AppTheme.colors.success
                    connecting || reconnecting -> AppTheme.colors.warning
                    else -> AppTheme.colors.error
                }
            )
        )

        if (connected) {
            BarButton(
                icon = Icons.Default.Stop,
                name = stringResource(Res.string.stt_disconnect),
                onClick = { sttManager.disconnect() },
                hierarchy = ButtonHierarchy.Primary,
                intent = ButtonIntent.Critical,
            )
        } else {
            BarButton(
                icon = Icons.Default.PlayArrow,
                name = stringResource(Res.string.stt_connect),
                onClick = { onConnect(urlInput) },
                enabled = !connecting && urlInput.isNotBlank(),
                hierarchy = ButtonHierarchy.Primary,
                intent = ButtonIntent.Success,
            )
        }

        BarButton(
            icon = Icons.Default.Tune,
            name = stringResource(Res.string.tooltip_stt_settings),
            onClick = onOpenSettings,
            intent = ButtonIntent.Neutral,
        )

        GoLiveButton(
            onClick = onGoLive,
            enabled = connected && !isLive,
            tooltipText = stringResource(Res.string.stt_go_live),
            showsShortcut = true,
        )
    }
}

/** One of the bar's icon buttons, named by its tooltip. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BarButton(
    icon: ImageVector,
    name: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    hierarchy: ButtonHierarchy = ButtonHierarchy.Secondary,
    intent: ButtonIntent = ButtonIntent.Default,
) {
    Tooltip(text = name) {
        IconButton(
            icon = icon,
            contentDescription = name,
            onClick = onClick,
            enabled = enabled,
            hierarchy = hierarchy,
            intent = intent,
        )
    }
}

/**
 * Names the transient/problem states the colour dot can't distinguish (connecting / unreachable /
 * reconnecting). The plain idle "not connected" case is already explained in the live-preview area
 * below, so it's left out here.
 */
@Composable
internal fun ConnectionStatus(sttManager: STTManager) {
    val connectError by sttManager.connectError
    val connStatus: String = when {
        sttManager.reconnecting.value -> stringResource(Res.string.stt_status_reconnecting)
        connectError -> stringResource(Res.string.stt_status_unreachable)
        sttManager.connecting.value -> stringResource(Res.string.stt_status_connecting)
        else -> return
    }
    Text(
        text = connStatus,
        style = AppTheme.typography.captionSmall,
        color = if (connectError) AppTheme.colors.error else AppTheme.colors.onSurfaceVariant
    )
}

/**
 * The transcript and its translation as they arrive, read the tab's own way ([STTTabView]): which of
 * them, how many lines, the text still being spoken, highlighting, size, and side by side or one
 * under the other. Each output picks its own captions in its profile, so the tab follows none of them.
 */
@Composable
internal fun LivePreview(sttManager: STTManager, view: STTTabView, urlInput: String, onConnect: (String) -> Unit) {
    val connected by sttManager.connected
    val inProgressText by sttManager.inProgressText
    val inProgressTranslation by sttManager.inProgressTranslation

    Text(
        stringResource(Res.string.stt_live_preview),
        style = AppTheme.typography.subtitle,
        fontWeight = FontWeight.Bold,
        color = AppTheme.colors.onSurface
    )

    val maxSeg = view.maxSegments
    val displaySegments = sttManager.segments.let { if (maxSeg > 0) it.takeLast(maxSeg) else it }
    val displayTranslation = sttManager.translationSegments.let { if (maxSeg > 0) it.takeLast(maxSeg) else it }

    val showTranscription = view.shows != STTTabView.SHOWS_TRANSLATION
    val showTranslation = view.shows != STTTabView.SHOWS_TRANSCRIPTION
    val hasContent = (showTranscription && (displaySegments.isNotEmpty() || inProgressText.isNotBlank())) ||
        (showTranslation && (displayTranslation.isNotEmpty() || inProgressTranslation.isNotBlank()))

    when {
        !connected -> STTNotConnected(sttManager, urlInput, onConnect)
        !hasContent -> STTListening()
        else -> {
            val highlighting = Highlighting(
                words = sttManager.highlightedWords,
                enabled = view.wordHighlighting && sttManager.wordHighlightingEnabled.value,
            )
            val style = AppTheme.typography.body.copy(fontSize = view.fontSize.sp)
            val transcription: @Composable (Modifier) -> Unit = { modifier ->
                TranscriptColumn(
                    title = stringResource(Res.string.obs_mode_stt),
                    color = AppTheme.colors.onSurface,
                    segments = displaySegments,
                    inProgress = inProgressText.takeIf { view.showInProgress }.orEmpty(),
                    highlighting = highlighting,
                    style = style,
                    modifier = modifier,
                )
            }
            val translation: @Composable (Modifier) -> Unit = { modifier ->
                TranscriptColumn(
                    title = stringResource(Res.string.stt_translation_label),
                    color = AppTheme.colors.primary,
                    segments = displayTranslation,
                    inProgress = inProgressTranslation.takeIf { view.showTranslationInProgress }.orEmpty(),
                    highlighting = highlighting,
                    style = style,
                    modifier = modifier,
                )
            }
            if (view.layout == STTTabView.LAYOUT_STACKED) {
                Column(Modifier.fillMaxSize().padding(
                    top = spacing04,
                ), verticalArrangement = Arrangement.spacedBy(spacing08)) {
                    if (showTranscription) transcription(Modifier.weight(1f).fillMaxWidth())
                    if (showTranslation) translation(Modifier.weight(1f).fillMaxWidth())
                }
            } else {
                Row(Modifier.fillMaxSize().padding(top = spacing04)) {
                    if (showTranscription) transcription(Modifier.weight(1f).fillMaxHeight())
                    if (showTranslation) translation(Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

/** The words to highlight, and whether highlighting is on at all. */
internal class Highlighting(val words: List<HighlightedWord>, val enabled: Boolean)

/** One language's column: its title, the finished segments, then what is still being said. */
@Composable
private fun TranscriptColumn(
    title: String,
    color: Color,
    segments: List<STTSegment>,
    inProgress: String,
    highlighting: Highlighting,
    style: TextStyle,
    modifier: Modifier,
) {
    val scrollState = rememberScrollState()
    LaunchedEffect(segments.size, inProgress) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }
    Box(modifier = modifier) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(scrollState).padding(spacing04)) {
            Text(
                title,
                style = AppTheme.typography.captionSmall,
                fontWeight = FontWeight.Bold,
                color = color,
            )
            Spacer(Modifier.height(4.dp))
            segments.forEach { segment ->
                Text(
                    text = applyHighlighting(segment.text, highlighting.words, highlighting.enabled, color),
                    style = style,
                    modifier = Modifier.padding(vertical = spacing01)
                )
            }
            if (inProgress.isNotBlank()) {
                Text(
                    text = inProgress,
                    style = style,
                    color = color.copy(alpha = IN_PROGRESS_ALPHA),
                    modifier = Modifier.padding(vertical = spacing01)
                )
            }
        }
        VerticalScrollbar(
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            adapter = rememberScrollbarAdapter(scrollState)
        )
    }
}
