package org.churchpresenter.web.tabs

import org.churchpresenter.strings.generated.resources.remove
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.sharedui.guide.GuideTargets
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.icons.generated.resources.ic_web
import org.churchpresenter.strings.generated.resources.interactive_mode
import org.churchpresenter.strings.generated.resources.mirror_mode
import org.churchpresenter.strings.generated.resources.web_bookmark_add
import org.churchpresenter.strings.generated.resources.web_bookmark_remove
import org.churchpresenter.strings.generated.resources.tooltip_add_to_schedule
import org.churchpresenter.strings.generated.resources.web_clear_typed_text
import org.churchpresenter.strings.generated.resources.web_clear_url
import androidx.compose.material.icons.Icons
import org.churchpresenter.icons.generated.resources.ic_cast
import org.churchpresenter.strings.generated.resources.web_go_live
import org.churchpresenter.strings.generated.resources.web_focus_first_input
import org.churchpresenter.strings.generated.resources.web_live_badge
import org.churchpresenter.strings.generated.resources.web_type_to_page_placeholder
import org.churchpresenter.strings.generated.resources.web_url_hint
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.settings.profileFor
import org.churchpresenter.settings.ProjectionSettings
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.sharedui.composables.searchBarCard
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.hosanna.composables.chip.FilterChip
import org.churchpresenter.hosanna.composables.chip.InputChip
import org.churchpresenter.hosanna.composables.chip.Tag
import org.churchpresenter.hosanna.composables.model.ChipColor
import org.churchpresenter.hosanna.composables.model.ChipSize
import androidx.compose.material.icons.filled.Tv
import org.churchpresenter.hosanna.composables.button.IconToggleButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.icons.generated.resources.ic_playlist_add
import org.churchpresenter.icons.generated.resources.ic_star
import org.churchpresenter.icons.generated.resources.ic_star_filled
import org.churchpresenter.sharedui.models.ShortcutAction
import org.churchpresenter.sharedui.utils.LocalShortcuts
import org.churchpresenter.sharedui.utils.label

/** The top card: the toolbar, the bookmarks, and while live, the live bar and typing to the page. */
@Composable
internal fun WebTabScope.WebToolbarCard() {
    Column(
        modifier = Modifier.fillMaxWidth().searchBarCard(),
        verticalArrangement = Arrangement.spacedBy(spacing04),
    ) {
        WebToolbar()

        // ── Horizontal bookmarks bar ───────────────────────────────────────
        if (bookmarks.isNotEmpty()) {
            WebBookmarksBar()
        }

        // ── Live badge + preview mode toggle ──────────────────────────────
        if (isLive) {
            WebLiveBadgeRow()

                // ── "Type to page" input for the live mirror ──
                // Only useful in mirror mode — interactive mode already accepts native typing.
                if (!useInteractivePreview) {
                WebTypeToPage()
            }
        }
    }
}

/** Navigation, the address and the actions: one row when there is room, two when there is not. */
@Composable
private fun WebTabScope.WebToolbar() {
    // ── Toolbar: nav + URL + actions (1 or 2 rows based on width) ──
    // Approximate width consumed by nav buttons + zoom + desktop toggle + action buttons
    val navButtonsWidth = 440.dp   // 4 icon buttons + zoom controls + desktop toggle
    val actionButtonsWidth = 320.dp // bookmark + Add to Schedule + Go Live
    val minUrlWidth = 200.dp

    // Shared composables for URL bar and action buttons
    val urlBar: @Composable RowScope.() -> Unit = {
        WebUrlBar(Modifier.weight(1f).widthIn(min = minUrlWidth).guideTarget(GuideTargets.WEB_URL))
    }
    val actionButtons: @Composable RowScope.() -> Unit = { WebActionButtons(hasSecondaryDisplay, hasWebCapableOutput) }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val singleRow = maxWidth >= navButtonsWidth + minUrlWidth + actionButtonsWidth

        if (singleRow) {
            // Everything on one line
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing06),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavButtons()
                urlBar()
                actionButtons()
            }
        } else {
            // Two rows: nav + actions on top, URL bar below
            Column(verticalArrangement = Arrangement.spacedBy(spacing04)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing06),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NavButtons()
                    Spacer(Modifier.weight(1f))
                    actionButtons()
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing04),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    urlBar()
                }
            }
        }
    }
}

@Composable
private fun WebTabScope.WebUrlBar(modifier: Modifier) {
    TextField(
        value = urlInput,
        onValueChange = { urlInput = it },
        modifier = modifier.onKeyEvent { event ->
            val submit = event.type == KeyEventType.KeyUp && event.key == Key.Enter
            if (submit) submitUrl()
            submit
        },
        leadingIcon = painterResource(IconRes.drawable.ic_web),
        placeholder = stringResource(Res.string.web_url_hint),
        trailing = {
            if (urlInput.isNotEmpty() && urlInput != "https://") {
                IconButton(
                    icon = painterResource(IconRes.drawable.ic_close),
                    contentDescription = stringResource(Res.string.web_clear_url),
                    onClick = { urlInput = "" },
                    size = IconButtonSize.Compact,
                    hierarchy = ButtonHierarchy.Tertiary,
                )
            }
        },
    )
}

/** Bookmark, Add to Schedule and Go Live. */
@Composable
private fun WebTabScope.WebActionButtons(hasSecondaryDisplay: Boolean, hasWebCapableOutput: Boolean) {
    val bookmarkName =
        stringResource(if (isBookmarked) Res.string.web_bookmark_remove else Res.string.web_bookmark_add)
    Tooltip(text = bookmarkName) {
        IconToggleButton(
            icon = painterResource(if (isBookmarked) IconRes.drawable.ic_star_filled else IconRes.drawable.ic_star),
            contentDescription = bookmarkName,
            checked = isBookmarked,
            onCheckedChange = { toggleBookmark() },
            enabled = hasAddress,
        )
    }

    if (onAddToSchedule != null) {
        val addName = stringResource(Res.string.tooltip_add_to_schedule)
        Tooltip(text = addName) {
            IconButton(
                icon = painterResource(IconRes.drawable.ic_playlist_add),
                contentDescription = stringResource(Res.string.tooltip_add_to_schedule),
                onClick = { addToSchedule() },
                modifier = Modifier.guideTarget(GuideTargets.WEB_ADD_TO_SCHEDULE),
                enabled = urlInput.isNotBlank(),
                hierarchy = ButtonHierarchy.Primary,
                intent = ButtonIntent.Neutral,
            )
        }
    }

    val goLiveName = stringResource(Res.string.web_go_live)
    val goLiveKey = LocalShortcuts.current.label(ShortcutAction.GO_LIVE).ifEmpty { null }
    Tooltip(text = goLiveName, shortcut = goLiveKey) {
        IconButton(
            icon = Icons.Default.Tv,
            contentDescription = stringResource(Res.string.web_go_live),
            onClick = { goLive() },
            modifier = Modifier.guideTarget(GuideTargets.WEB_GO_LIVE),
            enabled = urlInput.isNotBlank() && hasSecondaryDisplay && hasWebCapableOutput,
            hierarchy = ButtonHierarchy.Primary,
        )
    }
}

@Composable
private fun WebTabScope.WebBookmarksBar() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .background(
                AppTheme.colors.surfaceVariant.copy(alpha = 0.3f),
                AppTheme.shapes.tag,
            )
            .padding(horizontal = spacing04, vertical = spacing02),
        horizontalArrangement = Arrangement.spacedBy(spacing04),
        verticalAlignment = Alignment.CenterVertically
    ) {
        bookmarks.forEach { bookmark ->
            InputChip(
                label = bookmarkLabel(bookmark.title.ifBlank { bookmark.url }),
                onRemove = { removeBookmark(bookmark) },
                removeContentDescription = stringResource(Res.string.remove),
                onClick = { openBookmark(bookmark) },
                size = ChipSize.Small,
                selected = liveUrl == bookmark.url,
            )
        }
    }
}

/** A bookmark's name cut to fit a chip, which does not shorten its own label. */
internal fun bookmarkLabel(name: String): String =
    if (name.length <= BOOKMARK_LABEL_MAX) name else name.take(BOOKMARK_LABEL_MAX - 1).trimEnd() + "\u2026"

private const val BOOKMARK_LABEL_MAX = 28

/** The live badge, the page on screen, and the mirror/interactive toggle. */
@Composable
private fun WebTabScope.WebLiveBadgeRow() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing06),
    ) {
        Tag(text = stringResource(Res.string.web_live_badge), color = ChipColor.Live)
        Text(
            text = if (pageTitle.isNotBlank()) pageTitle else liveUrl,
            style = AppTheme.typography.captionSmall,
            color = AppTheme.colors.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        // Toggle between screenshot mirror and interactive preview
        FilterChip(
            label = stringResource(
                if (useInteractivePreview) Res.string.interactive_mode else Res.string.mirror_mode,
            ),
            selected = useInteractivePreview,
            onSelectedChange = { toggleInteractivePreview() },
            size = ChipSize.Small,
        )
    }
}

@Composable
private fun WebTabScope.WebTypeToPage() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing06)
    ) {
        TextField(
            value = typeBuffer,
            onValueChange = { typeToPage(it) },
            modifier = Modifier.weight(1f).onKeyEvent { event ->
                val submit = event.type == KeyEventType.KeyDown && event.key == Key.Enter
                if (submit) submitTypeToPage()
                submit
            },
            placeholder = stringResource(Res.string.web_type_to_page_placeholder),
            trailing = {
                if (typeBuffer.isNotEmpty()) {
                    IconButton(
                        icon = painterResource(IconRes.drawable.ic_close),
                        contentDescription = stringResource(Res.string.web_clear_typed_text),
                        onClick = { typeBuffer = "" },
                        size = IconButtonSize.Compact,
                        hierarchy = ButtonHierarchy.Tertiary,
                    )
                }
            },
        )
        WebIconButton(IconRes.drawable.ic_cast, stringResource(Res.string.web_focus_first_input)) {
            focusFirstInput()
        }
    }
}

/**
 * Whether a website can go live anywhere: on at least one regular (not DeckLink) output, assigned to
 * a display, whose profile shows websites -- or on an enabled Browser Source, NDI or OMT output
 * whose profile does, which needs no display. With [devOutputWindows] the outputs are windows on
 * the operator's own screen, so no display assignment is needed.
 */
internal fun hasWebCapableOutput(proj: ProjectionSettings, devOutputWindows: Boolean = false): Boolean =
    proj.screenAssignments.any {
        it.targetType != Constants.TARGET_TYPE_DECKLINK && (devOutputWindows || it.targetDisplay >= 0) &&
            proj.profileFor(it)?.look?.slide?.web == true
    } || hasVirtualWebOutput(proj)

/** Whether an enabled Browser Source, NDI or OMT output follows a profile that shows websites. */
internal fun hasVirtualWebOutput(proj: ProjectionSettings): Boolean =
    proj.browserSourceOutputs.any { it.browserSourceEnabled && proj.profileFor(it)?.look?.slide?.web == true } ||
        proj.ndiOutputs.any { it.ndiEnabled && proj.profileFor(it)?.look?.slide?.web == true } ||
        proj.omtOutputs.any { it.omtEnabled && proj.profileFor(it)?.look?.slide?.web == true }
