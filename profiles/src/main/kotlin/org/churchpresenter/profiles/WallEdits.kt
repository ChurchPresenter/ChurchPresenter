package org.churchpresenter.profiles

import org.churchpresenter.settings.MergeArrangement
import org.churchpresenter.settings.OutputMerge
import org.churchpresenter.settings.TileCorrection

/** [this] with [output]'s correction replaced by what [change] makes of it. */
internal fun OutputMerge.withCorrection(output: String, change: (TileCorrection) -> TileCorrection): OutputMerge =
    copy(tiles = tiles.map { if (it.output == output) it.copy(correction = change(it.correction)) else it })

/** [this] with every tile's correction replaced by what [change] makes of it. */
internal fun OutputMerge.withEveryCorrection(change: (TileCorrection) -> TileCorrection): OutputMerge =
    copy(tiles = tiles.map { it.copy(correction = change(it.correction)) })

/** The tiles saved as an arrangement called [name], replacing one of that name. Blank names are ignored. */
internal fun OutputMerge.savedAs(name: String): OutputMerge {
    val clean = name.trim()
    if (clean.isEmpty()) return this
    val saved = MergeArrangement(clean, tiles)
    val kept = arrangements.filterNot { it.name == clean }
    return copy(arrangements = kept + saved, activeArrangement = clean)
}

/**
 * The arrangement called [name] made the live one: its tiles replace the current ones, as a cut. The
 * outgoing layout is written back to its own arrangement first, so editing one never loses it.
 */
internal fun OutputMerge.cutTo(name: String): OutputMerge {
    val target = arrangements.firstOrNull { it.name == name } ?: return this
    val outgoing = activeArrangement
    val updated = arrangements.map { if (it.name == outgoing && it.name != name) it.copy(tiles = tiles) else it }
    return copy(tiles = target.tiles, arrangements = updated, activeArrangement = name)
}

/** [this] without the arrangement called [name]; the live tiles stay as they are. */
internal fun OutputMerge.withoutArrangement(name: String): OutputMerge =
    copy(
        arrangements = arrangements.filterNot { it.name == name },
        activeArrangement = activeArrangement.takeUnless { it == name },
    )
