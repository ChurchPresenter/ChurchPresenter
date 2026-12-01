package org.churchpresenter.server

import kotlinx.serialization.Serializable
import org.churchpresenter.core.models.schedule.ScheduleItem

/** Where a row stands in the service. */
enum class ScheduleViewState { UPCOMING, LIVE, DONE }

/** A Schedule row as the app hands it over for the schedule view page. */
data class ScheduleViewEntry(
    val item: ScheduleItem,
    val time: String?,
    val timeEstimated: Boolean,
    val state: ScheduleViewState,
)

/**
 * A row as the schedule view page receives it. Anyone on the network can read it, so it carries
 * only what the Schedule's own list shows: no ids, text, notes, file paths or addresses.
 */
@Serializable
internal data class ScheduleViewRow(
    val kind: String,
    val title: String,
    val time: String = "",
    val timeEstimated: Boolean = false,
    val state: String,
    val textColor: String = "",
    val backgroundColor: String = "",
)

@Serializable
internal data class ScheduleViewResponse(val items: List<ScheduleViewRow>)

/** Publishes [entries] to the schedule view page. */
fun CompanionServer.updateScheduleView(entries: List<ScheduleViewEntry>) {
    scheduleViewRows = entries.map(::scheduleViewRow)
}

internal fun scheduleViewRow(entry: ScheduleViewEntry): ScheduleViewRow {
    val item = entry.item
    val label = item as? ScheduleItem.LabelItem
    return ScheduleViewRow(
        kind = scheduleViewKind(item),
        title = scheduleViewTitle(item),
        time = entry.time.orEmpty(),
        timeEstimated = entry.timeEstimated,
        state = entry.state.name.lowercase(),
        textColor = label?.let { cssColor(it.textColor) }.orEmpty(),
        backgroundColor = label?.let { cssColor(it.backgroundColor) }.orEmpty(),
    )
}

private fun scheduleViewKind(item: ScheduleItem): String = when (item) {
    is ScheduleItem.SongItem -> "song"
    is ScheduleItem.BibleVerseItem -> "bible"
    is ScheduleItem.LabelItem -> "section"
    is ScheduleItem.PictureItem -> "pictures"
    is ScheduleItem.PresentationItem -> "presentation"
    is ScheduleItem.MediaItem -> "media"
    is ScheduleItem.LowerThirdItem -> "lower third"
    is ScheduleItem.AnnouncementItem -> "announcement"
    is ScheduleItem.WebsiteItem -> "website"
    is ScheduleItem.SceneItem -> "scene"
    is ScheduleItem.DictionaryItem -> "dictionary"
    is ScheduleItem.CueItem -> "cue"
    is ScheduleItem.MinistryItem -> "ministry"
}

/**
 * The row's title with anything that says where a file or page lives taken out. A row made by a
 * remote client, or never given a name, can be titled by its whole path or address.
 */
private fun scheduleViewTitle(item: ScheduleItem): String = when (item) {
    is ScheduleItem.WebsiteItem ->
        if (item.title == item.url || looksLikeAddress(item.title)) "" else item.displayText
    is ScheduleItem.PictureItem, is ScheduleItem.PresentationItem, is ScheduleItem.MediaItem ->
        withoutPath(item.displayText)
    // A cue with no label is titled by its action; its payload is never sent.
    is ScheduleItem.CueItem -> item.label.ifBlank { item.action }
    else -> item.displayText
}

private val ADDRESS = Regex("""^\s*([a-zA-Z][a-zA-Z0-9+.-]*://|www\.)""")
private val PATH_START = Regex("""^\s*(/|~[/\\]|[a-zA-Z]:[/\\]|\\\\)""")

private fun looksLikeAddress(text: String): Boolean = ADDRESS.containsMatchIn(text)

/** [text] when it is a name; a path's last part, and nothing for an address. */
private fun withoutPath(text: String): String = when {
    looksLikeAddress(text) -> ""
    PATH_START.containsMatchIn(text) -> text.substringAfterLast('/').substringAfterLast('\\')
    else -> text
}

private val HEX_COLOR = Regex("#([0-9a-fA-F]{6}|[0-9a-fA-F]{8})")
private const val ARGB_LENGTH = 9
private const val ALPHA_END = 3

/** [value] as CSS reads it -- the app puts alpha first, CSS last -- or nothing if it is no colour. */
internal fun cssColor(value: String): String = when {
    value == "transparent" -> value
    !HEX_COLOR.matches(value) -> ""
    value.length == ARGB_LENGTH -> "#" + value.substring(ALPHA_END) + value.substring(1, ALPHA_END)
    else -> value
}
