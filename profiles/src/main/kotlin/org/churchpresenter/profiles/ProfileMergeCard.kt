package org.churchpresenter.profiles

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.churchpresenter.canvas.deckLinkModeSize
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.selection.CheckboxControl
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.settings.MergeKind
import org.churchpresenter.settings.MergeMember
import org.churchpresenter.settings.MergeProblem
import org.churchpresenter.settings.MergeTile
import org.churchpresenter.settings.OutputMerge
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.ProjectionSettings
import org.churchpresenter.settings.WallFeature
import org.churchpresenter.settings.mergeMember
import org.churchpresenter.settings.resolveMerge
import org.churchpresenter.settings.sideBySide
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.profile_merge_caption
import org.churchpresenter.strings.generated.resources.profile_merge_mac_note
import org.churchpresenter.strings.generated.resources.profile_merge_mixed
import org.churchpresenter.strings.generated.resources.profile_merge_not_following
import org.churchpresenter.strings.generated.resources.profile_merge_not_rectangle
import org.churchpresenter.strings.generated.resources.profile_merge_other_kind
import org.churchpresenter.strings.generated.resources.profile_merge_result
import org.churchpresenter.strings.generated.resources.profile_merge_snap
import org.churchpresenter.strings.generated.resources.profile_merge_sub
import org.churchpresenter.strings.generated.resources.profile_merge_switch
import org.churchpresenter.strings.generated.resources.profile_merge_tiled_note
import org.churchpresenter.strings.generated.resources.profile_merge_too_few
import org.churchpresenter.strings.generated.resources.profile_merge_unavailable
import org.churchpresenter.theme.AppTheme
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private val MAP_HEIGHT = 120.dp

/** The widest the map is drawn, as a multiple of its height; a wider wall is drawn smaller. */
private const val MAP_MAX_RATIO = 4f
private const val POSITION_LIMIT = 30_000

/** The merged picture's drawing, for a test to drag its tiles. */
internal const val MERGE_MAP_TAG = "merge-map"

/** The stored output key of an Outputs-page tile -- `screen:0`, `ndi:1`. */
internal val OutputTile.key: String
    get() = Constants.previewOutputKey(
        when (kind) {
            OutputKind.SCREEN -> Constants.PREVIEW_OUTPUT_SCREEN
            OutputKind.NDI -> Constants.PREVIEW_OUTPUT_NDI
            OutputKind.OMT -> Constants.PREVIEW_OUTPUT_OMT
            OutputKind.BROWSER_SOURCE -> Constants.PREVIEW_OUTPUT_BROWSER_SOURCE
        },
        index,
    )

/**
 * The outputs following [profile] that could take part in its merge: of [kind] when the merge has
 * one, otherwise of whichever kind [profile] has the most outputs of.
 */
internal fun mergeCandidates(
    profile: OutputProfile,
    proj: ProjectionSettings,
    tiles: List<OutputTile>,
    deckLinkSize: (Int) -> Pair<Int, Int>? = { null },
): List<MergeMember> {
    val mine = tiles.filter { it.profileId == profile.id }.mapNotNull { proj.mergeMember(it.key, deckLinkSize) }
    // A free layout takes outputs of every kind; see OutputMerge.relaxed.
    if (WallFeature.enabled && profile.merge?.relaxed == true) return mine
    val merged = profile.merge?.tiles?.firstOrNull()?.let { t -> mine.firstOrNull { it.output == t.output }?.kind }
    val kind = merged ?: mine.groupBy { it.kind }.maxByOrNull { it.value.size }?.key ?: return emptyList()
    return mine.filter { it.kind == kind }
}

/** [profile]'s merge switched on: every candidate, side by side in list order. */
internal fun startedMerge(candidates: List<MergeMember>): OutputMerge {
    val widths = candidates.associate { it.output to it.width }
    return OutputMerge(sideBySide(candidates.map { MergeTile(it.output) }) { widths[it] })
}

/**
 * Profiles → Outputs: the outputs following this profile merged into one picture -- a video wall
 * of two TVs, or two NDI feeds each carrying half of it. Only outputs of one kind can be merged; a
 * real display's place in the picture is its place on the desktop, anything else is placed here.
 */
@Composable
internal fun ProfileMergeCard(
    profile: OutputProfile,
    proj: ProjectionSettings,
    tiles: List<OutputTile>,
    onMergeChange: (OutputMerge?) -> Unit,
    onMac: Boolean = isMacOs(System.getProperty("os.name").orEmpty()),
    deckLinkSize: (Int) -> Pair<Int, Int>? = ::deckLinkModeSize,
) {
    val candidates = mergeCandidates(profile, proj, tiles, deckLinkSize)
    val merge = profile.merge
    val labels = tiles.associate { it.key to it.label }
    SettingsGroup(caption = stringResource(Res.string.profile_merge_caption), key = "merge") {
        SettingsSwitchRow(
            label = Res.string.profile_merge_switch,
            sub = stringResource(
                if (candidates.size >= 2 || merge != null) {
                    Res.string.profile_merge_sub
                } else {
                    Res.string.profile_merge_unavailable
                },
            ),
            checked = merge != null,
            onCheckedChange = { on ->
                if (!on) onMergeChange(null) else if (candidates.size >= 2) onMergeChange(startedMerge(candidates))
            },
        )
        if (merge == null) return@SettingsGroup
        // An output that was deleted, or handed to another profile, leaves the merge: it can no
        // longer be ticked off here, and a merge naming it would never draw.
        val stale = merge.tiles.filter { t -> candidates.none { it.output == t.output } }
        if (stale.isNotEmpty()) {
            LaunchedEffect(stale) { onMergeChange(merge.copy(tiles = merge.tiles - stale.toSet())) }
        }
        val (resolved, problem) = proj.resolveMerge(profile, deckLinkSize)
        val kind = candidates.firstOrNull()?.kind
        val placeable = candidates.any { it.kind != MergeKind.REAL_DISPLAY }
        val sizes = candidates.associate { it.output to (it.width to it.height) }
        val latestMerge by rememberUpdatedState(merge)
        SettingsWideRow {
            MergeMap(merge, sizes, labels, draggable = placeable) { output, x, y ->
                onMergeChange(latestMerge.moved(output, x, y))
            }
            MergeStatus(resolved?.let { it.width to it.height }, problem)
            val note = when {
                kind == MergeKind.REAL_DISPLAY && onMac -> Res.string.profile_merge_mac_note
                placeable -> Res.string.profile_merge_tiled_note
                else -> null
            }
            if (note != null) {
                Text(
                    stringResource(note),
                    fontSize = AppTheme.typography.captionSmall.fontSize,
                    color = profilesPalette().faintText,
                )
            }
        }
        candidates.forEach { member ->
            val tile = merge.tiles.firstOrNull { it.output == member.output }
            SettingsRow(
                label = labels[member.output] ?: member.output,
                sub = "${member.width}×${member.height}",
                leading = {
                    val name = labels[member.output] ?: member.output
                    CheckboxControl(
                        checked = tile != null,
                        onCheckedChange = { on ->
                            onMergeChange(merge.including(member, on, sizes, candidates.map { it.output }))
                        },
                        modifier = Modifier.semantics { contentDescription = name },
                    )
                },
            ) {
                if (tile != null && member.kind != MergeKind.REAL_DISPLAY) {
                    RowNumberField(
                        value = tile.x,
                        onValueChange = { onMergeChange(merge.moved(member.output, it, tile.y)) },
                        range = -POSITION_LIMIT..POSITION_LIMIT,
                        caption = "X",
                    )
                    RowNumberField(
                        value = tile.y,
                        onValueChange = { onMergeChange(merge.moved(member.output, tile.x, it)) },
                        range = -POSITION_LIMIT..POSITION_LIMIT,
                        caption = "Y",
                    )
                }
            }
        }
        val others = tiles.filter { t -> t.profileId == profile.id && candidates.none { it.output == t.key } }
        others.forEach { other ->
            SettingsRow(label = other.label, sub = stringResource(Res.string.profile_merge_other_kind)) {}
        }
        if (placeable) {
            SettingsWideRow {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    StandardButton(
                        text = stringResource(Res.string.profile_merge_snap),
                        onClick = {
                            onMergeChange(OutputMerge(sideBySide(merge.tiles) { sizes[it]?.first }))
                        },
                        hierarchy = ButtonHierarchy.Secondary,
                        intent = ButtonIntent.Neutral,
                    )
                }
            }
        }
    }
    if (merge != null && WallFeature.enabled) MergeWall(merge, candidates, labels, onMergeChange)
}

/** The video wall editor under the merge card, for the members [candidates] that are in [merge]. */
@Composable
private fun MergeWall(
    merge: OutputMerge,
    candidates: List<MergeMember>,
    labels: Map<String, String>,
    onMergeChange: (OutputMerge?) -> Unit,
) {
    val infos = merge.tiles.mapNotNull { t ->
        candidates.firstOrNull { it.output == t.output }
            ?.let { WallTileInfo(t.output, labels[t.output] ?: t.output, it.width, it.height) }
    }
    WallCard(
        merge = merge,
        tiles = infos,
        kind = candidates.firstOrNull()?.kind,
        onDetect = { onMergeChange(merge.copy(tiles = startedMerge(candidates).tiles)) },
        onChange = onMergeChange,
    )
}

/** The merged picture's size, or why it cannot be drawn, in the error colour. */
@Composable
private fun MergeStatus(size: Pair<Int, Int>?, problem: MergeProblem?) {
    Text(
        text = when (problem) {
            null -> size?.let { (w, h) -> stringResource(Res.string.profile_merge_result, w, h) }.orEmpty()
            MergeProblem.TOO_FEW -> stringResource(Res.string.profile_merge_too_few)
            MergeProblem.MIXED_KINDS -> stringResource(Res.string.profile_merge_mixed)
            MergeProblem.NOT_FOLLOWING -> stringResource(Res.string.profile_merge_not_following)
            MergeProblem.NOT_A_RECTANGLE -> stringResource(Res.string.profile_merge_not_rectangle)
        },
        fontSize = AppTheme.typography.caption.fontSize,
        fontWeight = if (problem == null) FontWeight.SemiBold else FontWeight.Normal,
        color = if (problem == null) AppTheme.colors.onSurface else AppTheme.colors.error,
    )
}

/** [this] with [output]'s tile at [x], [y]. */
internal fun OutputMerge.moved(output: String, x: Int, y: Int): OutputMerge =
    copy(tiles = tiles.map { if (it.output == output) it.copy(x = x, y = y) else it })

/**
 * [this] with [member] taken out, or put back.
 *
 * Put back where it belongs when [order] (every output's key, in the list's order) is given: listed
 * among the others in that order, and placed where it sits when they are laid side by side in it --
 * its own slot, if nothing else is there now. Otherwise, or when that space is taken, it goes to the
 * right of everything else.
 */
internal fun OutputMerge.including(
    member: MergeMember,
    on: Boolean,
    sizes: Map<String, Pair<Int, Int>>,
    order: List<String> = emptyList(),
): OutputMerge {
    if (!on) return copy(tiles = tiles.filterNot { it.output == member.output })
    if (tiles.any { it.output == member.output }) return this
    val rank = order.indexOf(member.output)
    val (w, h) = sizes[member.output] ?: (member.width to member.height)
    val slotX = if (rank < 0) null else order.take(rank).sumOf { sizes[it]?.first ?: 0 }
    val free = slotX != null && tiles.none { t ->
        val (tw, th) = sizes[t.output] ?: return@none false
        slotX < t.x + tw && t.x < slotX + w && 0 < t.y + th && t.y < h
    }
    val x = if (free && slotX != null) slotX else tiles.maxOfOrNull { it.x + (sizes[it.output]?.first ?: 0) } ?: 0
    val added = MergeTile(member.output, x, 0)
    if (rank < 0) return copy(tiles = tiles + added)
    val at = tiles.indexOfFirst { order.indexOf(it.output) > rank }.let { if (it < 0) tiles.size else it }
    return copy(tiles = tiles.take(at) + added + tiles.drop(at))
}

/**
 * The merged picture drawn to scale, each tile labelled. Where tiles are placed by hand
 * ([draggable]), a tile is dragged to move it; [onMove] gets its new corner in output pixels.
 */
@Composable
private fun MergeMap(
    merge: OutputMerge,
    sizes: Map<String, Pair<Int, Int>>,
    labels: Map<String, String>,
    draggable: Boolean,
    onMove: (output: String, x: Int, y: Int) -> Unit,
) {
    val rects = merge.tiles.mapNotNull { t -> sizes[t.output]?.let { (w, h) -> t to (w to h) } }
    if (rects.isEmpty()) return
    val minX = rects.minOf { it.first.x }
    val minY = rects.minOf { it.first.y }
    val spanW = rects.maxOf { it.first.x + it.second.first } - minX
    val spanH = rects.maxOf { it.first.y + it.second.second } - minY
    val fill = AppTheme.colors.primary.copy(alpha = 0.25f)
    val line = AppTheme.colors.primary
    val latest by rememberUpdatedState(merge)
    val textColor = AppTheme.colors.onSurface
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val ratio = spanW.toFloat() / spanH.coerceAtLeast(1)
        // Shaped like the picture, so the labels sit right under it; no wider than MAP_HEIGHT and
        // MAP_MAX_RATIO allow, and narrower when the column is.
        Canvas(
            Modifier
                .widthIn(max = MAP_HEIGHT * ratio.coerceAtMost(MAP_MAX_RATIO))
                .fillMaxWidth()
                .aspectRatio(ratio)
                .testTag(MERGE_MAP_TAG)
                .pointerInput(draggable, spanW, spanH) {
                    if (!draggable) return@pointerInput
                    val scale = minOf(size.width / spanW.toFloat(), size.height / spanH.toFloat())
                    var dragging: String? = null
                    detectDragGestures(
                        onDragStart = { at ->
                            dragging = latest.tiles.lastOrNull { t ->
                                val (w, h) = sizes[t.output] ?: return@lastOrNull false
                                val left = (t.x - minX) * scale
                                val top = (t.y - minY) * scale
                                at.x in left..(left + w * scale) && at.y in top..(top + h * scale)
                            }?.output
                        },
                        onDragEnd = { dragging = null },
                    ) { change, amount ->
                        val output = dragging ?: return@detectDragGestures
                        change.consume()
                        val tile = latest.tiles.firstOrNull { it.output == output } ?: return@detectDragGestures
                        val dx = (amount.x / scale).roundToInt()
                        val dy = (amount.y / scale).roundToInt()
                        onMove(output, tile.x + dx, tile.y + dy)
                    }
                },
        ) {
            val scale = minOf(size.width / spanW, size.height / spanH)
            rects.forEach { (tile, wh) ->
                val topLeft = Offset((tile.x - minX) * scale, (tile.y - minY) * scale)
                val box = Size(wh.first * scale, wh.second * scale)
                drawRect(fill, topLeft, box)
                drawRect(line, topLeft, box, style = Stroke(width = 1.dp.toPx()))
            }
        }
        // Labels in order under the map; the map itself stays a plain drawing.
        Text(
            text = rects.joinToString("  ·  ") { (t, _) -> labels[t.output] ?: t.output },
            fontSize = AppTheme.typography.captionSmall.fontSize,
            color = textColor,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
