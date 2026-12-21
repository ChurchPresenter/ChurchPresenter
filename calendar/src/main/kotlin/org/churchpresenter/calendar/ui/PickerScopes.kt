package org.churchpresenter.calendar.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import org.churchpresenter.calendar.generated.resources.Res
import org.churchpresenter.calendar.generated.resources.calendar_pick_all_books
import org.churchpresenter.calendar.generated.resources.calendar_preset_kind_all
import org.churchpresenter.calendar.generated.resources.calendar_preset_kind_announcements
import org.churchpresenter.calendar.generated.resources.calendar_preset_kind_lower_thirds
import org.churchpresenter.calendar.generated.resources.calendar_preset_kind_media
import org.churchpresenter.calendar.generated.resources.calendar_preset_kind_other
import org.churchpresenter.calendar.generated.resources.calendar_preset_kind_presentations
import org.churchpresenter.calendar.generated.resources.calendar_preset_kind_scenes
import org.churchpresenter.calendar.generated.resources.calendar_preset_kind_slides
import org.churchpresenter.calendar.generated.resources.calendar_preset_kind_timers
import org.churchpresenter.calendar.model.ItemPreset
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.hosanna.composables.chip.FilterChip
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.theme.spacing04
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PickChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(label = label, selected = selected, onSelectedChange = { onClick() })
}

/** The kinds a preset can be, for narrowing the Presets tab -- one per content type it can hold. */
internal enum class PresetKind { SLIDES, PRESENTATIONS, MEDIA, TIMERS, ANNOUNCEMENTS, SCENES, LOWER_THIRDS, OTHER }

internal fun presetKindOf(item: ScheduleItem): PresetKind = when (item) {
    is ScheduleItem.PictureItem -> PresetKind.SLIDES
    is ScheduleItem.PresentationItem -> PresetKind.PRESENTATIONS
    is ScheduleItem.MediaItem -> PresetKind.MEDIA
    is ScheduleItem.AnnouncementItem -> if (item.isTimer) PresetKind.TIMERS else PresetKind.ANNOUNCEMENTS
    is ScheduleItem.SceneItem -> PresetKind.SCENES
    is ScheduleItem.LowerThirdItem -> PresetKind.LOWER_THIRDS
    else -> PresetKind.OTHER
}

@Composable
private fun presetKindLabel(kind: PresetKind): String = stringResource(
    when (kind) {
        PresetKind.SLIDES -> Res.string.calendar_preset_kind_slides
        PresetKind.PRESENTATIONS -> Res.string.calendar_preset_kind_presentations
        PresetKind.MEDIA -> Res.string.calendar_preset_kind_media
        PresetKind.TIMERS -> Res.string.calendar_preset_kind_timers
        PresetKind.ANNOUNCEMENTS -> Res.string.calendar_preset_kind_announcements
        PresetKind.SCENES -> Res.string.calendar_preset_kind_scenes
        PresetKind.LOWER_THIRDS -> Res.string.calendar_preset_kind_lower_thirds
        PresetKind.OTHER -> Res.string.calendar_preset_kind_other
    },
)

/**
 * The preset kind chips: `All` and one per kind that has a preset, each with its count. Only the
 * kinds present -- a row of eight chips for a library of three slideshows says nothing.
 */
@Composable
internal fun PresetKindScope(presets: List<ItemPreset>, selected: PresetKind?, onSelect: (PresetKind?) -> Unit) {
    val counts = remember(presets) { presets.groupingBy { presetKindOf(it.item) }.eachCount() }
    Row(horizontalArrangement = Arrangement.spacedBy(spacing04)) {
        PickChip(
            label = stringResource(Res.string.calendar_preset_kind_all) + "  " + presets.size,
            selected = selected == null,
        ) { onSelect(null) }
        PresetKind.entries.forEach { kind ->
            val count = counts[kind] ?: return@forEach
            PickChip(label = presetKindLabel(kind) + "  " + count, selected = selected == kind) {
                onSelect(if (selected == kind) null else kind)
            }
        }
    }
}

/** The song-book scope selector — a library of thousands is unusable without it. */
@Composable
internal fun SongBookScope(songs: List<SongItem>, selected: String?, onSelect: (String?) -> Unit) {
    val counts by remember(songs) {
        derivedStateOf { songs.groupingBy { it.songbook }.eachCount().toList().sortedBy { it.first } }
    }
    val entries = listOf(
        MenuEntry.Item(
            ALL_BOOKS_KEY,
            stringResource(Res.string.calendar_pick_all_books),
            count = songs.size.toString(),
        ),
    ) + counts.map { (name, number) ->
        MenuEntry.Item(BOOK_KEY_PREFIX + name, name, count = number.toString())
    } + listOfNotNull(
        // A book chosen before the library lost it stays named, with nothing in it.
        selected?.takeIf { name -> counts.none { it.first == name } }
            ?.let { MenuEntry.Item(BOOK_KEY_PREFIX + it, it, count = "0") },
    )
    Dropdown(
        entries = entries,
        selectedKey = selected?.let { BOOK_KEY_PREFIX + it } ?: ALL_BOOKS_KEY,
        onSelect = { key -> onSelect(if (key == ALL_BOOKS_KEY) null else key.removePrefix(BOOK_KEY_PREFIX)) },
        modifier = Modifier.fillMaxWidth(),
    )
}

private const val ALL_BOOKS_KEY = "all"

/** A song book's key: prefixed, so a book named like the key above is still that book. */
private const val BOOK_KEY_PREFIX = "book:"
