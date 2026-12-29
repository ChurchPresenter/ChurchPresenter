package org.churchpresenter.liveoutput.preview

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.liveoutput.OutputBackgroundLayer
import org.churchpresenter.liveoutput.OutputLayers
import org.churchpresenter.liveoutput.OutputSurface
import org.churchpresenter.liveoutput.OutputSurfaceKind
import org.churchpresenter.liveoutput.OverlayModes
import org.churchpresenter.liveoutput.PresenterManager
import org.churchpresenter.liveoutput.ScreenHold
import org.churchpresenter.liveoutput.StageMonitorScreen
import org.churchpresenter.liveoutput.drawsOverContent
import org.churchpresenter.liveoutput.unlockedModeFor
import org.churchpresenter.media.viewmodel.LocalMediaViewModel
import org.churchpresenter.presenter.LocalBandOutgoing
import org.churchpresenter.presenter.LocalBandSongLineIndex
import org.churchpresenter.presenter.LocalLottieBandClock
import org.churchpresenter.presenter.LocalTitleSlideClock
import org.churchpresenter.presenter.LowerThirdLayout
import org.churchpresenter.presenter.showsContentFor
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.ScreenAssignment
import org.churchpresenter.settings.offersTranspose
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.composables.mode
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.sharedui.utils.OutputSize
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.fill_badge
import org.churchpresenter.strings.generated.resources.live_preview_nothing
import org.churchpresenter.strings.generated.resources.lock_screen_to_tab
import org.churchpresenter.strings.generated.resources.screen_blank_badge
import org.churchpresenter.strings.generated.resources.screen_held_badge
import org.churchpresenter.strings.generated.resources.screen_locked_badge
import org.churchpresenter.strings.generated.resources.unlock_screen
import org.churchpresenter.stt.STTManager
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.web.offscreen.OffscreenWebView
import org.jetbrains.compose.resources.stringResource

/** A stage monitor output's preview: its confidence layout, scaled into the tile. */
@Composable
internal fun PreviewStageMonitor(
    presenterManager: PresenterManager,
    profile: OutputProfile,
    outputSettings: AppSettings,
    outputSize: OutputSize,
    effectiveMode: Presenting,
    transposeSteps: Int,
) {
    val slideContent by presenterManager.slideContent
    val displayedVerses by presenterManager.displayedVerses
    val nextVerses by presenterManager.nextVerses
    val displayedLyricSection by presenterManager.displayedLyricSection
    val songPosition by presenterManager.displayedSongPosition
    val displayedImagePath by presenterManager.displayedImagePath
    val displayedSlide by presenterManager.displayedSlide
    val displayedAnnouncementText by presenterManager.displayedAnnouncementText
    val activeScene by presenterManager.activeScene
    val displayedQuestion by presenterManager.displayedQuestion
    val displayedDictionaryEntry by presenterManager.displayedDictionaryEntry
    val presenterNotes by presenterManager.presenterNotes
    ScaledPresenterContent(output = outputSize) {
        StageMonitorScreen(
            sm = outputSettings.stageMonitorSettings,
            slideContent = slideContent,
            showChords = profile.showChords,
            transposeSteps = transposeSteps,
            announcementActive = effectiveMode == Presenting.ANNOUNCEMENTS ||
                presenterManager.isLive(Presenting.ANNOUNCEMENTS),
            currentLyricSection = displayedLyricSection,
            allLyricSections = songPosition.allSections,
            songDisplaySectionIndex = songPosition.sectionIndex,
            displayedVerses = displayedVerses,
            nextVerses = nextVerses,
            announcementText = displayedAnnouncementText,
            displayedImagePath = displayedImagePath,
            displayedSlide = displayedSlide,
            presenterNotes = presenterNotes,
            activeScene = activeScene,
            displayedQuestion = displayedQuestion,
            qaSettings = outputSettings.qaSettings,
            displayedDictionaryEntry = displayedDictionaryEntry,
            dictionarySettings = outputSettings.dictionarySettings,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** What the tile draws for [mode], inside the output's crossfade and lower-third layout. */
@Composable
internal fun PreviewMode(
    mode: Presenting,
    presenterManager: PresenterManager,
    profile: OutputProfile,
    outputSettings: AppSettings,
    showsBackground: Boolean,
    primaryRole: String,
    qaUrl: String,
    sttManager: STTManager?,
) {
    OutputLayers(
        mode = mode,
        surface = OutputSurface(
            kind = OutputSurfaceKind.PREVIEW,
            profile = profile,
            appSettings = outputSettings,
            presenterManager = presenterManager,
            outputRole = primaryRole,
            showBg = showsBackground,
            mediaViewModel = LocalMediaViewModel.current,
            sttManager = sttManager,
            qrCodeUrl = qaUrl,
            backgroundBelow = true,
        ),
    )
}

/**
 * A website on the tile: the off-screen page's own frames while one is open, or else the snapshot the
 * windowed browser takes every 150 ms. A second windowed browser can't be scaled or clipped by
 * Compose, so this mirrors the output's instead.
 */
@Composable
internal fun PreviewWebsiteMirror(presenterManager: PresenterManager, profile: OutputProfile) {
    // The tile's own layout's page, as its screen draws it; the other while that one is still opening.
    val page = presenterManager.offscreenPageFor(profile.webPageView.isMobile(presenterManager.webMobile.value))
        ?: presenterManager.offscreenPage.value
    val snapshot = presenterManager.webSnapshot.value
    if (page != null) {
        OffscreenWebView(page, Modifier.fillMaxSize(), small = true)
    } else if (snapshot != null) {
        Image(
            bitmap = snapshot,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds,
        )
    } else {
        Box(
            modifier = Modifier.fillMaxSize().background(Color(PREVIEW_BACKGROUND)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (presenterManager.websiteUrl.value.isBlank()) {
                    stringResource(Res.string.live_preview_nothing)
                } else {
                    presenterManager.websiteUrl.value
                },
                color = AppTheme.colors.shine.copy(alpha = 0.5f),
                fontSize = AppTheme.typography.captionSmall.fontSize,
                maxLines = 2,
            )
        }
    }
}

/**
 * The corner control of an output's tile: the hold menu when the tile has one, otherwise the toggle
 * that locks the output to [effectiveMode] or, when it is [lockedMode]d, lets it go.
 */
@Composable
private fun BoxScope.LockControl(
    lockedMode: Presenting?,
    effectiveMode: Presenting,
    onToggleLock: (Presenting?) -> Unit,
    holdMenu: ScreenHoldMenu?,
) {
    if (holdMenu != null) {
        ScreenHoldMenuButton(
            menu = holdMenu,
            lockedMode = lockedMode,
            effectiveMode = effectiveMode,
            onToggleLock = onToggleLock,
            modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp),
        )
        return
    }
    IconButton(
        icon = if (lockedMode != null) Icons.Filled.Lock else Icons.Filled.LockOpen,
        contentDescription = if (lockedMode != null) {
            stringResource(Res.string.unlock_screen)
        } else {
            stringResource(Res.string.lock_screen_to_tab)
        },
        onClick = { onToggleLock(if (lockedMode != null) null else effectiveMode) },
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(2.dp),
        size = IconButtonSize.Compact,
        hierarchy = ButtonHierarchy.Tertiary,
    )
}

/**
 * The badges over a preview: FILL with a key output, LOCKED and the lock toggle, the transpose,
 * the output's [label] when shown, and the equalizer while media is [mediaAudible].
 */
@Composable
internal fun BoxScope.PreviewBadges(
    screenIndex: Int,
    rawAssignment: ScreenAssignment,
    profile: OutputProfile,
    effectiveMode: Presenting,
    locks: Map<Int, Presenting>,
    onToggleLock: (Presenting?) -> Unit,
    transposeSteps: Int,
    onTranspose: ((Int?) -> Unit)?,
    label: String?,
    mediaAudible: Boolean,
    /** Whether the tile is an output's, which can be locked; Preview's is none. */
    lockable: Boolean = true,
    /** Room left at the bottom edge for the profile pill, which the bottom-left badges stack above. */
    bottomInset: Dp = 0.dp,
    /** The hold menu that stands in for the lock toggle on a screen, while the feature shows. */
    holdMenu: ScreenHoldMenu? = null,
) {
    // FILL badge when key output is configured
    if (rawAssignment.hasKeyOutput) {
        Text(
            text = stringResource(Res.string.fill_badge),
            color = AppTheme.colors.shine,
            fontSize = AppTheme.typography.micro.fontSize,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp + bottomInset)
                .background(Color(LIVE_BADGE_COLOR), AppTheme.shapes.badge)
                .padding(horizontal = 5.dp, vertical = 2.dp),
        )
    }

    // LOCKED badge + lock toggle — not applicable to Stage Monitor screens, which route
    // their own content dynamically and are never locked to a single tab.
    val lockedMode = locks[screenIndex]
    if (lockable && profile.displayMode != Constants.DISPLAY_MODE_STAGE_MONITOR) {
        val badge = when (holdMenu?.hold) {
            ScreenHold.HOLD -> Res.string.screen_held_badge
            ScreenHold.BLANK -> Res.string.screen_blank_badge
            null -> if (lockedMode != null) Res.string.screen_locked_badge else null
        }
        if (badge != null) {
            Text(
                text = stringResource(badge),
                color = AppTheme.colors.shine,
                fontSize = AppTheme.typography.micro.fontSize,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 4.dp, bottom = bottomInset + if (rawAssignment.hasKeyOutput) 24.dp else 4.dp)
                    .background(Color(LOCK_BADGE_COLOR), AppTheme.shapes.badge)
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            )
        }

        LockControl(lockedMode, effectiveMode, onToggleLock, holdMenu)
    }

    // The musicians' transpose, on an output whose profile offers it. A Stage Monitor has no
    // lock toggle, so it takes that corner. The same offset the output's page buttons move.
    if (profile.offersTranspose() && onTranspose != null) {
        TransposeOverlay(
            steps = transposeSteps,
            onStep = onTranspose,
            modifier = Modifier.align(Alignment.BottomEnd).padding(3.dp),
        )
    }

    // Screen/output label
    if (label != null) {
        Text(
            text = label,
            color = AppTheme.colors.shine.copy(alpha = 0.6f),
            fontSize = AppTheme.typography.micro.fontSize,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .background(AppTheme.colors.projector.copy(alpha = 0.5f), AppTheme.shapes.badge)
                .padding(horizontal = 5.dp, vertical = 2.dp),
        )
    }

    // Animated audio indicator — only when presenting and media is playing
    if (effectiveMode != Presenting.NONE && mediaAudible) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 6.dp)
                .background(AppTheme.colors.projector.copy(alpha = 0.6f), AppTheme.shapes.tag)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            AnimatedEqualizer()
        }
    }
}

/** Whether this output shows anything: its own mode's content, or an overlay up over the slide. */
internal fun previewShowsSomething(
    presenterManager: PresenterManager,
    effectiveMode: Presenting,
    profile: OutputProfile,
): Boolean =
    (effectiveMode != Presenting.NONE && showsContentFor(effectiveMode, profile)) ||
        (
            effectiveMode == presenterManager.unlockedModeFor(profile) &&
                (
                    presenterManager.overlays.value.any {
                        profile.drawsOverContent(it) && showsContentFor(it, profile)
                    } ||
                        listOf(Presenting.MESSAGE, Presenting.PROPS).any {
                            presenterManager.isLive(it) && showsContentFor(it, profile)
                        }
                    )
            )

/**
 * The tile's slide crossfading between modes, and the overlays up over it, each inside the output's
 * lower-third layout.
 */
@Composable
internal fun PreviewModeLayers(
    presenterManager: PresenterManager,
    effectiveMode: Presenting,
    showsContent: Boolean,
    profile: OutputProfile,
    outputSettings: AppSettings,
    showsBackground: Boolean,
    primaryRole: String,
    qaUrl: String,
    sttManager: STTManager?,
    /** Off for a web page, whose snapshot is drawn under the overlays instead of a slide. */
    drawsSlide: Boolean = true,
) {
    // The clock stays wrapped: unwrapping it here would recompose the tile on every band frame.
    val bandSongLineIndex by presenterManager.bandSongLineIndex
    val bandOutgoing by presenterManager.bandOutgoing
    val modeContent: @Composable (Presenting) -> Unit = { mode ->
        CompositionLocalProvider(
            LocalLottieBandClock provides presenterManager.lottieBandClock,
            LocalTitleSlideClock provides presenterManager.titleSlideClock,
            LocalBandSongLineIndex provides bandSongLineIndex,
            LocalBandOutgoing provides bandOutgoing,
        ) {
            LowerThirdLayout(mode, profile, outputSettings, showsBackground) {
                PreviewMode(
                    mode,
                    presenterManager,
                    profile,
                    outputSettings,
                    showsBackground,
                    primaryRole,
                    qaUrl,
                    sttManager,
                )
            }
        }
    }
    if (drawsSlide) {
        OutputBackgroundLayer(
            mode = effectiveMode,
            surface = OutputSurface(
                kind = OutputSurfaceKind.PREVIEW,
                profile = profile,
                appSettings = outputSettings,
                presenterManager = presenterManager,
                outputRole = primaryRole,
                showBg = showsBackground,
            ),
            modeChangeMs = previewCrossfadeMs(outputSettings),
        )
    }
    if (drawsSlide && effectiveMode != Presenting.NONE && showsContent) {
        Crossfade(
            targetState = effectiveMode,
            animationSpec = tween(previewCrossfadeMs(outputSettings)),
        ) { mode -> modeContent(mode) }
    }
    OverlayModes(presenterManager, profile, effectiveMode) { mode ->
        if (showsContentFor(mode, profile)) modeContent(mode)
    }
}

private const val PREVIEW_BACKGROUND = 0xFF121212

private const val LIVE_BADGE_COLOR = 0xFF2196F3

internal const val LOCK_BADGE_COLOR = 0xFFFFC107
