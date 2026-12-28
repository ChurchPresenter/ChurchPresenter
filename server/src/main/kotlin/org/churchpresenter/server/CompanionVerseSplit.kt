package org.churchpresenter.server

import org.churchpresenter.settings.utils.Constants

/** Tells connected clients how long verses are split: [words] a page, or 0 when they are shown whole. */
fun CompanionServer.updateWordsPerVersePage(words: Int) {
    if (_wordsPerVersePage.value == words) return
    _wordsPerVersePage.value = words
    broadcast(verseSplitMessage())
}

internal fun CompanionServer.verseSplitMessage() = WebSocketMessage(
    type = Constants.WS_EVENT_VERSE_SPLIT_CHANGED,
    payload = json.encodeToString(VerseSplitDto.serializer(), VerseSplitDto(_wordsPerVersePage.value)),
)
