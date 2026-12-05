package org.churchpresenter.web.tabs

import org.churchpresenter.strings.generated.resources.remove
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.interaction.iconClick
import org.churchpresenter.hosanna.composables.interaction.chipClick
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
import org.churchpresenter.hosanna.composables.surface.Panel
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
import androidx.compose.ui.text.style.TextOverflow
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
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import org.churchpresenter.icons.generated.resources.ic_cast
import org.churchpresenter.strings.generated.resources.web_go_live
import org.churchpresenter.strings.generated.resources.web_focus_first_input
import org.churchpresenter.strings.generated.resources.web_live_badge
import org.churchpresenter.strings.generated.resources.web_type_to_page_placeholder
import org.churchpresenter.strings.generated.resources.web_url_hint
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.settings.profileFor
import org.churchpresenter.settings.ProjectionSettings
import org.churchpresenter.sharedui.composables.TooltipIconButton
import org.churchpresenter.sharedui.composables.ActionIconButton
import org.churchpresenter.sharedui.composables.AddToScheduleButton
import org.churchpresenter.sharedui.composables.GoLiveButton
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.sharedui.composables.searchBarCard
import org.churchpresenter.theme.AppTheme

/** The top card: the toolbar, the bookmarks, and while live, the live bar and typing to the page. */
@Composable
internal fun WebTabScope.WebToolbarCard() {
    Column(
        modifier = Modifier.fillMaxWidth().searchBarCard(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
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
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavButtons()
                urlBar()
                actionButtons()
            }
        } else {
            // Two rows: nav + actions on top, URL bar below
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NavButtons()
                    Spacer(Modifier.weight(1f))
                    actionButtons()
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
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
    // Star bookmark toggle
    ActionIconButton(
        onClick = { toggleBookmark() },
        enabled = hasAddress,
        tooltipText = stringResource(if (isBookmarked) Res.string.web_bookmark_remove else Res.string.web_bookmark_add),
        icon = if (isBookmarked) Icons.Filled.Star else Icons.Outlined.StarBorder,
        containerColor = if (isBookmarked) {
            AppTheme.colors.tertiaryContainer
        } else {
            AppTheme.colors.surfaceVariant
        },
        contentColor = if (isBookmarked) {
            AppTheme.colors.onTertiaryContainer
        } else {
            AppTheme.colors.onSurfaceVariant
        }
    )

    // Add to Schedule
    if (onAddToSchedule != null) {
        AddToScheduleButton(
            onClick = { addToSchedule() },
            enabled = urlInput.isNotBlank(),
            tooltipText = stringResource(Res.string.tooltip_add_to_schedule),
            modifier = Modifier.guideTarget(GuideTargets.WEB_ADD_TO_SCHEDULE),
        )
    }

    // Go Live
    val goLiveEnabled = urlInput.isNotBlank() && hasSecondaryDisplay && hasWebCapableOutput
    GoLiveButton(
        onClick = { goLive() },
        enabled = goLiveEnabled,
        tooltipText = stringResource(Res.string.web_go_live),
        modifier = Modifier.guideTarget(GuideTargets.WEB_GO_LIVE),
        showsShortcut = true,
    )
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
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        bookmarks.forEach { bookmark ->
            Panel(
                shape = AppTheme.shapes.tag,
                color = if (liveUrl == bookmark.url) AppTheme.colors.primaryContainer
                else AppTheme.colors.surface,
                modifier = Modifier.chipClick { openBookmark(bookmark) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = bookmark.title.ifBlank { bookmark.url },
                        style = AppTheme.typography.captionSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 160.dp)
                    )
                    Icon(
                        painter = painterResource(IconRes.drawable.ic_close),
                        contentDescription = stringResource(Res.string.remove),
                        tint = AppTheme.colors.onSurface.copy(alpha = 0.5f),
                        modifier = Modifier.iconClick { removeBookmark(bookmark) }.size(10.dp)
                    )
                }
            }
        }
    }
}

/** The live badge, the page on screen, and the mirror/interactive toggle. */
@Composable
private fun WebTabScope.WebLiveBadgeRow() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Panel(
            shape = AppTheme.shapes.tag,
            color = AppTheme.colors.error
        ) {
            Text(
                text = stringResource(Res.string.web_live_badge),
                style = AppTheme.typography.captionSmall,
                color = AppTheme.colors.onError,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        Text(
            text = if (pageTitle.isNotBlank()) pageTitle else liveUrl,
            style = AppTheme.typography.captionSmall,
            color = AppTheme.colors.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        // Toggle between screenshot mirror and interactive preview
        Panel(
            shape = AppTheme.shapes.tag,
            color = if (useInteractivePreview) AppTheme.colors.tertiaryContainer
                    else AppTheme.colors.surfaceVariant,
            modifier = Modifier.chipClick { toggleInteractivePreview() }
        ) {
            Text(
                text = stringResource(
                    if (useInteractivePreview) Res.string.interactive_mode else Res.string.mirror_mode,
                ),
                style = AppTheme.typography.captionSmall,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun WebTabScope.WebTypeToPage() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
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
        TooltipIconButton(
            painter = painterResource(IconRes.drawable.ic_cast),
            text = stringResource(Res.string.web_focus_first_input),
            onClick = { focusFirstInput() }
        )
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
