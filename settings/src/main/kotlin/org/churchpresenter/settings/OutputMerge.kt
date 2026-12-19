package org.churchpresenter.settings

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.churchpresenter.settings.utils.Constants

/**
 * Several outputs showing one picture between them -- two TVs side by side as one 3840x1080 wall,
 * or two NDI feeds each carrying half of it. Set up per profile (see [OutputProfile.merge]) over the
 * outputs that follow it.
 *
 * Real displays are drawn as one window across all of them; every other kind draws the whole
 * picture in each member and shows only that member's own rectangle of it.
 */

/**
 * One output's place in a merged picture: [output] is its `previewOutputKey` -- `screen:0`, `ndi:1`
 * -- and [x], [y] where its top-left corner sits in the picture. Its size is its own resolution, so
 * it is not stored. A real display's position is its place on the desktop and these are ignored.
 */
@Serializable
data class MergeTile(
    val output: String,
    val x: Int = 0,
    val y: Int = 0,
    /** Turn, overlap, warp, mask and colour; see `WallCorrection.kt`. Does nothing by default. */
    val correction: TileCorrection = TileCorrection(),
)

/** A saved arrangement of a wall -- which tiles, where, corrected how -- to cut to as a whole. */
@Serializable
data class MergeArrangement(val name: String, val tiles: List<MergeTile> = emptyList())

/**
 * A profile's merged picture: which of its outputs take part, and where each sits.
 *
 * [relaxed] frees the layout from the strict rules a plain merge keeps -- a tiling of one rectangle
 * of one kind of output -- so a wall may have gaps, an L shape, or real displays beside NDI feeds.
 * [testPattern] replaces the picture with a calibration card; [arrangements] are the other layouts
 * the operator can cut to, and [activeArrangement] the one whose tiles are in [tiles] now, if any.
 */
@Serializable
data class OutputMerge(
    val tiles: List<MergeTile> = emptyList(),
    val relaxed: Boolean = false,
    /** Never saved: a test card left on from last session would show in the middle of a service. */
    @Transient val testPattern: TestPattern = TestPattern.OFF,
    val arrangements: List<MergeArrangement> = emptyList(),
    val activeArrangement: String? = null,
)

/** What an output is, as far as merging goes. Only outputs of one kind may be merged together. */
enum class MergeKind { REAL_DISPLAY, DEV_WINDOW, DECKLINK, NDI, OMT, BROWSER_SOURCE }

/** Why a profile's merge cannot be drawn as it stands. */
enum class MergeProblem {
    /** Fewer than two outputs: nothing to merge. */
    TOO_FEW,

    /** Outputs of different kinds -- their frames are produced on different clocks. */
    MIXED_KINDS,

    /** An output in the merge is gone, or no longer follows this profile. */
    NOT_FOLLOWING,

    /** Real displays that do not tile one rectangle on the desktop. */
    NOT_A_RECTANGLE,
}

/** One output as a merge member: what kind it is and the rectangle of the picture it shows. */
data class MergeMember(val output: String, val kind: MergeKind, val width: Int, val height: Int)

/**
 * A profile's merged picture, ready to draw: its size and, for each member by output key, the
 * rectangle of the picture it shows. [host] is the first member -- the one whose live mode the whole
 * picture follows, and for real displays the one whose window spans them all.
 */
data class ResolvedMerge(
    val profileId: String,
    val kind: MergeKind,
    val width: Int,
    val height: Int,
    val tiles: Map<String, DisplayRect>,
    /** Where the picture sits on the desktop -- real displays only, whose window covers it. */
    val desktop: DisplayRect? = null,
    /** Where each tile draws, in its output's own pixels -- on the desktop window for a real display. */
    val dests: Map<String, DisplayRect> = tiles,
    /** What each tile draws with, by output key; see [TileDraw]. Empty when the merge is plain. */
    val draws: Map<String, TileDraw> = emptyMap(),
    val testPattern: TestPattern = TestPattern.OFF,
    /** The real display whose window covers the wall's displays; null when it has none. */
    val windowHost: String? = null,
) {
    val host: String get() = tiles.keys.first()

    /** Whether any tile needs the corrected path: a correction, or a test card on the wall. */
    val corrected: Boolean get() = testPattern != TestPattern.OFF || draws.values.any { !it.correction.isIdentity }

    /** The tiles a real-display window covers: the ones whose output is a real display. */
    val desktopMembers: List<String>
        get() = if (desktop == null) emptyList() else draws.filterValues { it.real }.keys.toList()
}

/**
 * One tile as it is drawn: its [correction], whether its output is a real [real] display, and the
 * overlaps with the tile after it ([trailingX] on its right, [trailingY] below) the layout worked out.
 */
data class TileDraw(
    val correction: TileCorrection,
    val real: Boolean,
    val trailingX: EdgeBlend = EdgeBlend(),
    val trailingY: EdgeBlend = EdgeBlend(),
)

/** Which list an output key names, and its index in it -- `ndi:1` -> ("ndi", 1). */
fun parseOutputKey(key: String): Pair<String, Int>? {
    val kind = key.substringBefore(':', "")
    val index = key.substringAfter(':', "").toIntOrNull() ?: return null
    return if (kind.isEmpty() || index < 0) null else kind to index
}

/** The assignment an output key names, or null when there is no such output. */
fun ProjectionSettings.assignmentFor(key: String): ScreenAssignment? {
    val (kind, index) = parseOutputKey(key) ?: return null
    val list = when (kind) {
        Constants.PREVIEW_OUTPUT_SCREEN -> screenAssignments
        Constants.PREVIEW_OUTPUT_NDI -> ndiOutputs
        Constants.PREVIEW_OUTPUT_OMT -> omtOutputs
        Constants.PREVIEW_OUTPUT_BROWSER_SOURCE -> browserSourceOutputs
        else -> return null
    }
    return list.getOrNull(index)
}

/**
 * [key] as a merge member: its kind and its own size. A screen slot is a real display when it has
 * one, a DeckLink device when it names one -- sized by [deckLinkSize], which only the app can ask --
 * and otherwise the dev window standing in for a display.
 */
fun ProjectionSettings.mergeMember(key: String, deckLinkSize: (Int) -> Pair<Int, Int>? = { null }): MergeMember? {
    val (kind, _) = parseOutputKey(key) ?: return null
    val a = assignmentFor(key) ?: return null
    return when (kind) {
        Constants.PREVIEW_OUTPUT_NDI -> MergeMember(key, MergeKind.NDI, a.ndiWidth, a.ndiHeight)
        Constants.PREVIEW_OUTPUT_OMT -> MergeMember(key, MergeKind.OMT, a.omtWidth, a.omtHeight)
        Constants.PREVIEW_OUTPUT_BROWSER_SOURCE ->
            MergeMember(key, MergeKind.BROWSER_SOURCE, a.browserSourceWidth, a.browserSourceHeight)
        else -> when {
            a.targetType == Constants.TARGET_TYPE_DECKLINK -> {
                val (w, h) = deckLinkSize(a.targetDisplay) ?: (DEFAULT_WIDTH to DEFAULT_HEIGHT)
                MergeMember(key, MergeKind.DECKLINK, w, h)
            }
            // A monitor marked unused is never part of a picture: the merge reads as not following.
            isScreenUnused(a.targetScreenKey) -> return null
            a.targetDisplay >= 0 && a.targetBoundsW > 0 && a.targetBoundsH > 0 ->
                MergeMember(key, MergeKind.REAL_DISPLAY, a.targetBoundsW, a.targetBoundsH)
            else -> MergeMember(key, MergeKind.DEV_WINDOW, a.devWindowWidth, a.devWindowHeight)
        }
    }.takeIf { it.width > 0 && it.height > 0 }
}

private const val DEFAULT_WIDTH = 1920
private const val DEFAULT_HEIGHT = 1080

/**
 * [profile]'s merge worked out against the outputs as they are now: the picture, or why it cannot
 * be drawn. Null picture and null problem together mean the profile merges nothing.
 */
fun ProjectionSettings.resolveMerge(
    profile: OutputProfile,
    deckLinkSize: (Int) -> Pair<Int, Int>? = { null },
): Pair<ResolvedMerge?, MergeProblem?> {
    val saved = profile.merge ?: return null to null
    // Behind dev mode: a saved correction, free layout or test card does nothing while it is off.
    val merge = if (WallFeature.enabled) {
        saved
    } else {
        saved.copy(
            tiles = saved.tiles.map { it.copy(correction = TileCorrection()) },
            relaxed = false,
            testPattern = TestPattern.OFF,
        )
    }
    val tiles = merge.tiles.distinctBy { it.output }
    val members = tiles.map { tile ->
        mergeMember(tile.output, deckLinkSize)?.takeIf { assignmentFor(tile.output)?.activeProfileId == profile.id }
    }
    val placed = if (members.any { it == null }) null else placedRects(tiles, members.filterNotNull())
    val problem = mergeProblem(tiles.size, members, placed, merge.relaxed)
    if (problem != null || placed == null) return null to problem
    val found = members.filterNotNull()
    val layout = layoutPicture(
        tiles.indices.map { LayoutTile(tiles[it].output, found[it].kind, placed[it], tiles[it].correction) },
    )
    val kind = found.first().kind
    val real = tiles.indices.filter { found[it].kind == MergeKind.REAL_DISPLAY }
    val desktop = if (real.isEmpty()) null else unionOf(real.map { placed[it] })
    val dests = tiles.indices.associate { i ->
        val own = found[i]
        tiles[i].output to if (own.kind == MergeKind.REAL_DISPLAY && desktop != null) {
            placed[i].shifted(-desktop.x, -desktop.y)
        } else {
            DisplayRect(0, 0, own.width, own.height)
        }
    }
    val draws = tiles.indices.associate { i ->
        val (right, below) = layout.trailing[tiles[i].output] ?: (EdgeBlend() to EdgeBlend())
        tiles[i].output to TileDraw(tiles[i].correction, found[i].kind == MergeKind.REAL_DISPLAY, right, below)
    }
    val windowHost = real.firstOrNull()?.let { tiles[it].output }
    return ResolvedMerge(
        profile.id, kind, layout.width, layout.height, layout.sources,
        desktop = desktop.takeIf { real.isNotEmpty() },
        dests = dests, draws = draws, testPattern = merge.testPattern, windowHost = windowHost,
    ) to null
}

/**
 * Where each tile sits: a real display where the desktop has it, anything else where the merge
 * placed it, at its own size.
 */
private fun ProjectionSettings.placedRects(tiles: List<MergeTile>, members: List<MergeMember>): List<DisplayRect> =
    tiles.zip(members).map { (tile, m) ->
        val a = assignmentFor(tile.output)
        if (m.kind == MergeKind.REAL_DISPLAY && a != null) {
            DisplayRect(a.targetBoundsX, a.targetBoundsY, a.targetBoundsW, a.targetBoundsH)
        } else {
            DisplayRect(tile.x, tile.y, m.width, m.height)
        }
    }

/**
 * Why [members] -- null where an output is gone or follows another profile -- cannot be drawn. A
 * [relaxed] merge keeps only the two reasons that leave nothing to draw.
 */
private fun mergeProblem(
    tileCount: Int,
    members: List<MergeMember?>,
    placed: List<DisplayRect>?,
    relaxed: Boolean,
): MergeProblem? {
    val kinds = members.filterNotNull().map { it.kind }.distinct()
    return when {
        tileCount < 2 -> MergeProblem.TOO_FEW
        placed == null -> MergeProblem.NOT_FOLLOWING
        relaxed -> null
        kinds.size > 1 -> MergeProblem.MIXED_KINDS
        kinds.single() == MergeKind.REAL_DISPLAY && spanProblem(placed) != null -> MergeProblem.NOT_A_RECTANGLE
        else -> null
    }
}

/** Every profile's merge that can be drawn, by the output keys taking part in each. */
fun ProjectionSettings.resolvedMerges(deckLinkSize: (Int) -> Pair<Int, Int>? = { null }): Map<String, ResolvedMerge> =
    buildMap {
        outputProfiles.forEach { profile ->
            val merge = resolveMerge(profile, deckLinkSize).first ?: return@forEach
            merge.tiles.keys.forEach { put(it, merge) }
        }
    }

/**
 * The profile whose merged picture the output [key] is part of -- the one it follows, when that
 * profile's merge names it -- or null. What the Projection tab says instead of offering a choice.
 */
fun List<OutputProfile>.mergingProfileOf(key: String, activeProfileId: String?): OutputProfile? =
    firstOrNull { it.id == activeProfileId }?.takeIf { p -> p.merge?.tiles?.any { it.output == key } == true }

/**
 * [tiles] laid out left to right in the order given, each starting where the one before it ends --
 * the merge editor's **Snap side by side**. Sizes come from [sizeOf]; a tile it cannot size keeps
 * its place.
 */
fun sideBySide(tiles: List<MergeTile>, sizeOf: (String) -> Int?): List<MergeTile> {
    var x = 0
    return tiles.map { tile ->
        val width = sizeOf(tile.output) ?: return@map tile
        tile.copy(x = x, y = 0).also { x += width }
    }
}
