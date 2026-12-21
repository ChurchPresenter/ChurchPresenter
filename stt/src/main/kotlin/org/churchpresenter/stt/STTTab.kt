package org.churchpresenter.stt

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import org.churchpresenter.core.models.stt.HighlightedWord
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.sharedui.composables.bibleListCard
import org.churchpresenter.sharedui.composables.goLiveKeyTarget
import org.churchpresenter.sharedui.composables.searchBarCard
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.sharedui.utils.Utils
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12

@Composable
fun STTTab(
    modifier: Modifier = Modifier,
    sttManager: STTManager,
    /** Whether captions are on air; the tab shows itself live while they are. */
    captionsLive: State<Boolean>,
    presenting: (Presenting) -> Unit,
    appSettings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    /** The caption settings dialog, drawn by the app, which owns it; [onDismiss] closes it. */
    settingsDialog: @Composable (onDismiss: () -> Unit) -> Unit = {},
) {
    // The server and the tab's own view are the install's; the outputs' captions are their profiles'.
    val sttSettings = appSettings.sttSettings
    var showSettingsDialog by remember { mutableStateOf(false) }
    var urlInput by remember(sttSettings.serverUrl) { mutableStateOf(sttSettings.serverUrl.ifEmpty { "http://" }) }
    // What was typed, with a scheme, saved as the server and connected to.
    val connect: (String) -> Unit = { typed ->
        val url = connectUrl(typed)
        urlInput = url
        onSettingsChange { s -> s.copy(sttSettings = s.sttSettings.copy(serverUrl = url)) }
        sttManager.connect(url)
    }

    val goLive = { presenting(Presenting.STT) }
    // Go Live on a key, under the same condition as the button: connected, and captions not up yet.
    val canGoLive = sttManager.connected.value && !captionsLive.value
    Column(modifier = modifier.fillMaxSize().goLiveKeyTarget(enabled = canGoLive, onGoLive = goLive)) {
        // Connection controls on the top card.
        Column(
            modifier = Modifier.fillMaxWidth().searchBarCard(),
            verticalArrangement = Arrangement.spacedBy(spacing08),
        ) {
            ConnectionBar(
                sttManager = sttManager,
                urlInput = urlInput,
                onUrlInputChange = { urlInput = it },
                isLive = captionsLive.value,
                onConnect = connect,
                onOpenSettings = { showSettingsDialog = true },
                onGoLive = goLive,
            )
            ConnectionStatus(sttManager)
        }
        // The live transcript on its own card.
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth()
                .padding(start = spacing04, end = spacing04, bottom = spacing04)
                .bibleListCard()
                .padding(spacing12),
            verticalArrangement = Arrangement.spacedBy(spacing08),
        ) {
            LivePreview(sttManager, sttSettings.tab, urlInput, connect)
        }
    }

    if (showSettingsDialog) {
        settingsDialog { showSettingsDialog = false }
    }
}

/** What Connect connects to: what was typed, with `http://` put in front when no scheme was given. */
internal fun connectUrl(typed: String): String =
    if (typed.isNotBlank() && !typed.startsWith("http://") && !typed.startsWith("https://")) {
        "http://$typed"
    } else {
        typed
    }

internal fun applyHighlighting(
    text: String,
    highlightedWords: List<HighlightedWord>,
    enabled: Boolean,
    baseColor: Color,
): AnnotatedString {
    if (!enabled || highlightedWords.isEmpty()) {
        return buildAnnotatedString {
            withStyle(SpanStyle(color = baseColor)) { append(text) }
        }
    }
    // Build per-character color array then construct contiguous runs (no overlapping spans)
    val colors = Array(text.length) { baseColor }
    highlightedWords.forEach { paintWord(it, text, colors) }
    return buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            val color = colors[i]
            val start = i
            while (i < text.length && colors[i] == color) i++
            withStyle(SpanStyle(color = color)) { append(text.substring(start, i)) }
        }
    }
}

/** Paints every whole-word match of [hw] into [colors]; a pattern that won't compile is skipped. */
private fun paintWord(hw: HighlightedWord, text: String, colors: Array<Color>) {
    if (hw.word.isBlank()) return
    try {
        val highlightColor = Utils.parseHexColor(hw.color)
        val wb = "(?<![\\p{L}\\p{N}])"
        val we = "(?![\\p{L}\\p{N}])"
        val rawPattern = if (hw.isRegex) "$wb(?:${hw.word})$we" else "$wb${Regex.escape(hw.word)}$we"
        var flags = java.util.regex.Pattern.UNICODE_CHARACTER_CLASS
        if (!hw.caseSensitive) {
            flags = flags or java.util.regex.Pattern.CASE_INSENSITIVE or java.util.regex.Pattern.UNICODE_CASE
        }
        java.util.regex.Pattern.compile(rawPattern, flags).toRegex().findAll(text).forEach { match ->
            for (j in match.range) colors[j] = highlightColor
        }
    } catch (_: Exception) {}
}
