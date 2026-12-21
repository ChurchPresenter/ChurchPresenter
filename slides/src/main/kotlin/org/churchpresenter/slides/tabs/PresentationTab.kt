package org.churchpresenter.slides.tabs

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.sharedui.composables.HIDDEN_TILE_ALPHA
import org.churchpresenter.sharedui.composables.HiddenBadge
import org.churchpresenter.sharedui.composables.LocalWentLive
import org.churchpresenter.sharedui.composables.SlideshowHideToggle
import org.churchpresenter.sharedui.composables.focusRescuePressHook
import org.churchpresenter.sharedui.composables.handleGoLiveKey
import org.churchpresenter.sharedui.composables.hoverLift
import org.churchpresenter.sharedui.composables.rememberFocusLostRescue
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.sharedui.models.ShortcutAction
import org.churchpresenter.sharedui.utils.LocalShortcuts
import org.churchpresenter.sharedui.utils.ShortcutMap
import org.churchpresenter.slides.PresentationSlidesLoaded
import org.churchpresenter.slides.SlidesOutput
import org.churchpresenter.slides.viewmodel.PresentationViewModel
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.clear
import org.churchpresenter.strings.generated.resources.media_vlc_required
import org.churchpresenter.strings.generated.resources.select_presentation_file
import org.churchpresenter.strings.generated.resources.slide_number
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.keyboardFocusRing
import org.churchpresenter.theme.spacing01
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import java.io.File
import java.awt.Window as AwtWindow
import org.churchpresenter.icons.generated.resources.Res as IconRes

internal const val PRESENTATION_MILLIS_PER_SECOND = 1000
internal const val PRESENTATION_MAX_AUTO_SCROLL_SECONDS = 30
internal const val PRESENTATION_MIN_TRANSITION_MS = 100
internal const val PRESENTATION_MAX_TRANSITION_MS = 2000

/**
 * Whether [event] means "go back a slide" in this tab.
 *
 * The tab's own previous binding *or* the global clicker binding: a clicker sends Page Up, which
 * `MainDesktop` also claims while a presentation is live, but only then — with the tab focused and
 * nothing presenting, this handler is the one that has to answer it.
 */
internal fun goesBack(shortcuts: ShortcutMap, event: KeyEvent): Boolean =
    shortcuts.matches(ShortcutAction.PRESENTATION_PREVIOUS, event) ||
        shortcuts.matches(ShortcutAction.CLICKER_PREVIOUS, event)

/** The forward counterpart of [goesBack]. */
internal fun goesForward(shortcuts: ShortcutMap, event: KeyEvent): Boolean =
    shortcuts.matches(ShortcutAction.PRESENTATION_NEXT, event) ||
        shortcuts.matches(ShortcutAction.CLICKER_NEXT, event)

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun PresentationTab(
    modifier: Modifier = Modifier,
    /** The hosting AWT window — the focus-lost rescue banner uses it to force window focus
     *  back when AWT's focus tracking wedges (window active per macOS, but windowGainedFocus
     *  never delivered). */
    hostWindow: AwtWindow? = null,
    appSettings: AppSettings,
    onAddToSchedule: ((filePath: String, fileName: String, slideCount: Int, fileType: String) -> Unit)? = null,
    /** Save preset, to the left of Add to Schedule: the same file, kept for the Calendar Manager. */
    onSavePreset: ((filePath: String, fileName: String, slideCount: Int, fileType: String) -> Unit)? = null,
    /** Instance Link Controller mode — non-null only when connected and controlling. Every go-live
     *  (including slide navigation) sends via PROJECT rather than the narrower SELECT_SLIDE: the
     *  primary only has slide bytes cached for a presentation it has itself loaded/added to its own
     *  schedule, so a Controller has no reliable way to target an already-live presentation by id. */
    onInstanceLinkSendProject: ((ScheduleItem) -> Unit)? = null,
    /** Instance Link Controller mode — advance/retreat whatever the primary currently has live, no
     *  id needed. Non-null only when connected and controlling. */
    onInstanceLinkSendNextSlide: (() -> Unit)? = null,
    onInstanceLinkSendPreviousSlide: (() -> Unit)? = null,
    /** Fetches one slide's raw JPEG bytes from the Instance Link primary by presentation id + index —
     *  non-null only while connected. Used when a mirrored schedule item's filePath doesn't resolve
     *  on this machine (e.g. a network drive mounted differently, or not mounted at all, here). */
    instanceLinkFetchPresentationSlideBytes: (suspend (id: String, index: Int) -> ByteArray?)? = null,
    selectedPresentationItem: ScheduleItem.PresentationItem? = null,
    /**
     * Bumped by the caller on every schedule click, so clicking the *same* item twice re-runs the
     * effect below. Keyed on the item alone, an unchanged item is an unchanged key and the second
     * click does nothing.
     */
    selectedPresentationItemVersion: Int = 0,
    presenterManager: SlidesOutput? = null,
    onSlidesLoaded: PresentationSlidesLoaded? = null,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit = {},
    viewModel: PresentationViewModel = remember { PresentationViewModel(appSettings) },
    /**
     * The phone-remote dialog, drawn while the tab's remote button has it open. The dialog belongs to
     * the app -- it reaches the server, the tunnel and the API key -- so the tab only decides when it
     * shows and hands it the way to close.
     */
    remoteDialog: @Composable (onDismiss: () -> Unit) -> Unit = {},
    presentationFrozen: Boolean = false,
    onFreezeToggle: () -> Unit = {},
    onClearPresentation: () -> Unit = {},
    /**
     * Whether VLC is usable, which decides only whether the missing-VLC banner is offered for a deck
     * containing video.
     *
     * A parameter rather than a read of the global in `VideoPlayer.kt`, which caches its answer in a
     * process-wide field — otherwise the banner's presence would depend on whether the machine running
     * the tests has VLC installed. Same seam `WebTab` uses for `cefInitialized`. VLC lives in the app,
     * so the app passes the real check; the default is "available", which shows no banner.
     */
    vlcAvailable: Boolean = true,
    /**
     * Which *reason* the banner gives, for the same reason [vlcAvailable] is a parameter.
     *
     * These were left reading the process-wide fields when [vlcAvailable] was hoisted, so the
     * banner's presence was deterministic while its wording was not: `isVlcArchMismatch` and
     * `isVlcLoadFailed` both derive from the global `isVlcAvailable`, so the detail line said
     * "install VLC" on a machine that has it and "failed to load" on one that does not. A test
     * pinning the text passed locally and failed on CI. `MediaTab` already took all three.
     */
    vlcArchMismatch: Boolean = false,
    vlcLoadFailed: Boolean = false,
) {
    val scope = rememberCoroutineScope()
    val showRemoteDialogState = remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    // Focus-lost rescue (banner + window-focus watch + AWT heal) — the full, hands-on
    // verified machinery lives in composables/FocusLostRescue.kt; shared with Bible/Songs.
    val focusRescue = rememberFocusLostRescue(
        hostWindow = hostWindow,
        focusRequester = focusRequester,
        active = viewModel.slideFiles.isNotEmpty(),
    )
    val shortcuts = LocalShortcuts.current
    val wentLive = LocalWentLive.current
    val presentationFileDialogTitle = stringResource(Res.string.select_presentation_file)
    // Remembered, keyed on everything it holds: a new scope on every recomposition would hand the
    // pieces new lambdas each time, and a click handler keyed on its lambda would restart.
    val tab = remember(
        appSettings, onAddToSchedule, onSavePreset, onInstanceLinkSendProject, onInstanceLinkSendNextSlide,
        onInstanceLinkSendPreviousSlide, instanceLinkFetchPresentationSlideBytes, selectedPresentationItem,
        selectedPresentationItemVersion, presenterManager, onSlidesLoaded, onSettingsChange,
        presentationFrozen, onFreezeToggle, onClearPresentation, vlcAvailable, vlcArchMismatch, vlcLoadFailed, scope,
        focusRequester, focusRescue, shortcuts, wentLive, presentationFileDialogTitle, showRemoteDialogState,
    ) {
        PresentationTabScope(
            appSettings = appSettings,
            onAddToSchedule = onAddToSchedule,
            onSavePreset = onSavePreset,
            onInstanceLinkSendProject = onInstanceLinkSendProject,
            onInstanceLinkSendNextSlide = onInstanceLinkSendNextSlide,
            onInstanceLinkSendPreviousSlide = onInstanceLinkSendPreviousSlide,
            instanceLinkFetchPresentationSlideBytes = instanceLinkFetchPresentationSlideBytes,
            selectedPresentationItem = selectedPresentationItem,
            selectedPresentationItemVersion = selectedPresentationItemVersion,
            presenterManager = presenterManager,
            onSlidesLoaded = onSlidesLoaded,
            onSettingsChange = onSettingsChange,
            presentationFrozen = presentationFrozen,
            onFreezeToggle = onFreezeToggle,
            onClearPresentation = onClearPresentation,
            vlcAvailable = vlcAvailable,
            vlcArchMismatch = vlcArchMismatch,
            vlcLoadFailed = vlcLoadFailed,
            scope = scope,
            focusRequester = focusRequester,
            focusRescue = focusRescue,
            shortcuts = shortcuts,
            wentLive = wentLive,
            presentationFileDialogTitle = presentationFileDialogTitle,
            showRemoteDialogState = showRemoteDialogState,
        )
    }
    with(tab) {
        PresentationLoadEffects(viewModel)
        PresentationLiveEffects(viewModel)
        // The Go Live key acts only while the tab root itself has the keyboard.
        var rootFocused by remember { mutableStateOf(false) }
        // Not for the slide already on air: going live again would restart its builds.
        val onAir = presenterManager?.takeIf { it.isLive(Presenting.PRESENTATION) }?.slideOnAir
        val canGoLive = presenterManager != null && viewModel.slideFiles.isNotEmpty() &&
            onAir != (viewModel.selectedPresentation?.name to viewModel.selectedSlideIndex)
        Column(
            modifier = modifier
                .fillMaxSize()
                .testTag("presentation_root")
                .focusRequester(focusRequester)
                .onFocusChanged {
                    focusRescue.onFocusChanged(it.hasFocus)
                    rootFocused = it.isFocused
                }
                .focusRescuePressHook(focusRescue)
                // The whole tab takes the arrow keys; Tab landing on it is shown by a ring just inside it.
                .keyboardFocusRing(RectangleShape, inset = true)
                .focusable()
                .onKeyEvent { keyEvent ->
                    shortcuts.handleGoLiveKey(keyEvent, rootFocused, canGoLive) {
                        presenterManager?.let { goLive(viewModel, it) }
                    } || handleKey(viewModel, keyEvent)
                },
        ) {
            PresentationTopBar(viewModel)
            PresentationBody(viewModel)
        }

        if (showRemoteDialog) {
            remoteDialog { showRemoteDialog = false }
        }
    }
}

/** Dismissible warning shown when the loaded deck has embedded video but VLC isn't installed —
 *  the slide itself already degrades gracefully to a static poster (see EmbeddedVideoDecoder),
 *  this only explains why to the operator. Resets per deck load via the caller's `remember` key. */
@Composable
internal fun VlcMissingBanner(detail: String, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Panel(
        modifier = modifier.fillMaxWidth().padding(horizontal = spacing16, vertical = spacing08),
        color = AppTheme.colors.tertiaryContainer,
        contentColor = AppTheme.colors.onTertiaryContainer,
        shape = AppTheme.shapes.m,
    ) {
        Row(
            modifier = Modifier.padding(start = spacing16, end = spacing04, top = spacing10, bottom = spacing10),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing12),
        ) {
            Icon(Icons.Default.Warning, contentDescription = null)
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(Res.string.media_vlc_required), style = AppTheme.typography.subtitle)
                Text(detail, style = AppTheme.typography.caption)
            }
            IconButton(
                icon = painterResource(IconRes.drawable.ic_close),
                contentDescription = stringResource(Res.string.clear),
                onClick = onDismiss,
                hierarchy = ButtonHierarchy.Tertiary,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SlideThumbnail(
    slide: ImageBitmap?,
    slideNumber: Int,
    buildCount: Int = 0,
    isSelected: Boolean,
    isHidden: Boolean = false,
    onToggleHidden: () -> Unit = {},
    onClick: () -> Unit,
    onDoubleClick: () -> Unit = {},
) {
    val borderColor = if (isSelected) AppTheme.colors.secondary else AppTheme.colors.outlineVariant
    Column(
        modifier = Modifier
            .hoverLift(AppTheme.shapes.control)
            .clip(AppTheme.shapes.control)
            .border(2.dp, borderColor, AppTheme.shapes.control)
            .combinedClickable(onClick = onClick, onDoubleClick = onDoubleClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .background(AppTheme.colors.projector),
            contentAlignment = Alignment.Center,
        ) {
            if (slide != null) {
                Image(
                    bitmap = slide,
                    contentDescription = stringResource(Res.string.slide_number, slideNumber),
                    modifier = Modifier.fillMaxSize().alpha(if (isHidden) HIDDEN_TILE_ALPHA else 1f),
                    contentScale = ContentScale.Fit,
                )
            }
            if (isHidden) HiddenBadge(Modifier.align(Alignment.TopStart).padding(spacing06))
            // Build-step badge: the slide animates in N click steps.
            if (buildCount > 0) {
                Text(
                    text = buildCount.toString(),
                    style = AppTheme.typography.captionSmall,
                    color = AppTheme.colors.onPrimary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(spacing04)
                        .background(AppTheme.colors.primary.copy(alpha = 0.85f), AppTheme.shapes.tag)
                        .padding(horizontal = spacing04, vertical = spacing01),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(AppTheme.colors.surfaceVariant)
                .padding(start = spacing10, end = spacing04, top = spacing02, bottom = spacing02),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                modifier = Modifier.weight(1f),
                text = stringResource(Res.string.slide_number, slideNumber),
                style = AppTheme.typography.captionSmall.copy(
                    fontSize = AppTheme.typography.captionSmall.fontSize,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = if (isSelected) {
                    AppTheme.colors.onSurface
                } else {
                    AppTheme.colors.onSurface.copy(alpha = 0.62f)
                },
                maxLines = 1,
            )
            SlideshowHideToggle(hidden = isHidden, position = slideNumber - 1, onToggle = onToggleHidden)
        }
    }
}

/** The open deck as the schedule row that identifies it -- the same shape Add to Schedule and Save Preset build. */
internal fun presentationRow(file: File, slideCount: Int): ScheduleItem.PresentationItem =
    ScheduleItem.PresentationItem(
        id = java.util.UUID.randomUUID().toString(),
        filePath = file.absolutePath,
        fileName = file.nameWithoutExtension,
        slideCount = slideCount,
        fileType = file.extension.lowercase(),
    )
