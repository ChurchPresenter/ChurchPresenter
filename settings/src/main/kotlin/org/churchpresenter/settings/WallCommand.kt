package org.churchpresenter.settings

import kotlinx.serialization.Serializable

/**
 * What a remote client asks of a wall: a [testPattern] by name (`OFF` clears it), cutting to the
 * [arrangement] of that name, and blanking ([blank]) or restoring the 1-based [tile].
 * Any of them may be left out. Applied to every profile that has a merge.
 */
@Serializable
data class WallCommand(
    val testPattern: String? = null,
    val arrangement: String? = null,
    val tile: Int? = null,
    val blank: Boolean? = null,
)

/**
 * [this] with [command] applied to each profile's merge. A pattern or arrangement name that matches
 * nothing is ignored, as is a tile past the last one; the rest of the command still applies.
 */
fun ProjectionSettings.withWallCommand(command: WallCommand): ProjectionSettings {
    val pattern = command.testPattern?.let { name ->
        TestPattern.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
    return copy(
        outputProfiles = outputProfiles.map { profile ->
            val merge = profile.merge ?: return@map profile
            var next = merge
            if (pattern != null) next = next.copy(testPattern = pattern)
            command.arrangement?.let { name ->
                next.arrangements.firstOrNull { it.name.equals(name, ignoreCase = true) }?.let { a ->
                    val outgoing = next.activeArrangement
                    val live = next.tiles
                    val kept = next.arrangements.map {
                        if (it.name == outgoing && it.name != a.name) it.copy(tiles = live) else it
                    }
                    next = next.copy(tiles = a.tiles, arrangements = kept, activeArrangement = a.name)
                }
            }
            val blank = command.blank
            val index = command.tile?.minus(1)
            if (blank != null && index != null && index in next.tiles.indices) {
                next = next.copy(
                    tiles = next.tiles.mapIndexed { i, t ->
                        if (i == index) t.copy(correction = t.correction.copy(blank = blank)) else t
                    },
                )
            }
            profile.copy(merge = next)
        },
    )
}

/** [this] with [command] applied to every profile's merge. */
fun AppSettings.withWallCommand(command: WallCommand): AppSettings =
    copy(projectionSettings = projectionSettings.withWallCommand(command))
