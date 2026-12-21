package org.churchpresenter.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.hosanna.composables.interaction.chipClick
import org.churchpresenter.hosanna.composables.interaction.rowClick
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.surface.VerticalDivider
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.presenter.BibleLottieStillFrame
import org.churchpresenter.presenter.backgroundBlurRadius
import org.churchpresenter.presenter.resolveAboveBand
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BackgroundConfig
import org.churchpresenter.settings.BackgroundSettings
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.composables.TvScreenBox
import org.churchpresenter.sharedui.composables.tvScreenBoxWidthFor
import org.churchpresenter.sharedui.presenter.BACKGROUND_REFERENCE_WIDTH
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.background_following_default
import org.churchpresenter.strings.generated.resources.background_follows_default
import org.churchpresenter.strings.generated.resources.background_scope_default_lower_third_meta
import org.churchpresenter.strings.generated.resources.background_scope_default_meta
import org.churchpresenter.strings.generated.resources.background_set_explicitly
import org.churchpresenter.strings.generated.resources.background_surfaces
import org.churchpresenter.strings.generated.resources.background_use_default
import org.churchpresenter.strings.generated.resources.display_lower_third
import org.churchpresenter.strings.generated.resources.full_screen
import org.churchpresenter.strings.generated.resources.song_background_sample_line
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing01
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing24
import org.jetbrains.compose.resources.stringResource
import java.io.File

@Composable
fun BackgroundSettingsTab(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    /** Where the Bible band generator saves; null hides its button and leaves the picker. */
    bibleLowerThirdsDir: File? = null,
) {
    val viewModel = remember { BackgroundSettingsViewModel() }
    var scope by remember { mutableStateOf(BackgroundScope.DEFAULT) }
    val backgrounds = settings.backgroundSettings
    // The band each surface's own content type draws, so the preview and the output agree. Bible
    // and Songs carry separate heights, which is why this is asked per surface rather than once.
    val bandFraction = settings.bandFractionFor(scope)
    // The shape of the screen this goes out on. The band is a percentage of that screen's height,
    // so a preview shaped like some other monitor moves the band and everything inside it. Which
    // output that is is the operator's call on a multi-output rig -- see PreviewOutputPicker below.
    val previewOutput = rememberPreviewOutput(settings, Constants.PREVIEW_TAB_BACKGROUND, scope.previewMode())
    val outputAspect = previewOutput.size.aspectRatio
    val onConfigChange: (BackgroundConfig) -> Unit = { config ->
        viewModel.updateBackground(scope, config, onSettingsChange)
    }

    Row(modifier = Modifier.fillMaxSize().background(AppTheme.colors.surfaceVariant)) {
        BackgroundScopeRail(
            backgrounds = backgrounds,
            selected = scope,
            bandFractionFor = settings::bandFractionFor,
            onSelect = { scope = it },
            modifier = Modifier.width(SCOPE_RAIL_WIDTH).fillMaxHeight(),
        )
        VerticalDivider(color = AppTheme.colors.outlineVariant)
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            BackgroundEditorHeader(
                scope = scope,
                config = backgrounds.configFor(scope),
                onConfigChange = onConfigChange,
            )
            HorizontalDivider(color = AppTheme.colors.outlineVariant)
            Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                BackgroundControlsColumn(
                    scope = scope,
                    settings = settings,
                    onConfigChange = onConfigChange,
                    onSettingsChange = onSettingsChange,
                    bibleLowerThirdsDir = bibleLowerThirdsDir,
                    modifier = Modifier.width(CONTROLS_WIDTH).fillMaxHeight(),
                )
                VerticalDivider(color = AppTheme.colors.outlineVariant)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(AppTheme.colors.surfaceVariant),
                ) {
                    PreviewOutputPicker(
                        settings = settings,
                        tabId = Constants.PREVIEW_TAB_BACKGROUND,
                        mode = scope.previewMode(),
                        onSettingsChange = onSettingsChange,
                        modifier = Modifier.padding(horizontal = spacing12, vertical = spacing04),
                    )
                    BackgroundStagePreview(
                        config = backgrounds.resolvedConfigFor(scope),
                        // Resolved separately: `resolvedConfigFor` walks the *band's* chain, and
                        // the wash has one of its own — a surface with a picture of its own is not
                        // inheriting a band, but its wash may still be coming from the Default.
                        aboveBand = resolveAboveBand(backgrounds, backgrounds.configFor(scope)).fill,
                        coverage = scope.coverage,
                        bandFraction = bandFraction,
                        stageAspect = outputAspect,
                        modifier = Modifier.fillMaxWidth().weight(1f).padding(spacing12),
                    )
                    HorizontalDivider(color = AppTheme.colors.outlineVariant)
                    QuickBackgroundsRail(settings = settings, onSettingsChange = onSettingsChange)
                }
            }
        }
    }
}

// ── The surface rail ─────────────────────────────────────────────────────────────────────────

/**
 * Every surface the tab can edit, grouped the way an operator thinks of them: the two the others
 * fall through to, then the content types that fall through.
 */
@Composable
private fun BackgroundScopeRail(
    backgrounds: BackgroundSettings,
    selected: BackgroundScope,
    bandFractionFor: (BackgroundScope) -> Float,
    onSelect: (BackgroundScope) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.background(AppTheme.colors.surfaceContainer)) {
        Box(
            modifier = Modifier.fillMaxWidth().height(SECTION_HEADER_HEIGHT).padding(horizontal = spacing10),
            contentAlignment = Alignment.CenterStart,
        ) {
            PanelCaption(stringResource(Res.string.background_surfaces))
        }
        HorizontalDivider(color = AppTheme.colors.outlineVariant)
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(spacing08),
            verticalArrangement = Arrangement.spacedBy(spacing08),
        ) {
            BackgroundScopeGroup.entries.forEach { group ->
                Column(verticalArrangement = Arrangement.spacedBy(spacing02)) {
                    PanelCaption(
                        text = stringResource(backgroundGroupLabel(group)),
                        modifier = Modifier.padding(start = spacing02, bottom = spacing02),
                    )
                    BackgroundScope.entries.filter { it.group == group }.forEach { scope ->
                        BackgroundScopeRow(
                            scope = scope,
                            backgrounds = backgrounds,
                            selected = scope == selected,
                            bandFraction = bandFractionFor(scope),
                            onClick = { onSelect(scope) },
                        )
                    }
                }
            }
        }
    }
}

/** One surface: what it projects, what it is called, and whether it was set here or inherited. */
@Composable
private fun BackgroundScopeRow(
    scope: BackgroundScope,
    backgrounds: BackgroundSettings,
    selected: Boolean,
    bandFraction: Float,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppTheme.shapes.row)
            .background(
                if (selected) {
                    AppTheme.colors.primary.copy(alpha = SELECTED_TINT_ALPHA)
                } else {
                    Color.Transparent
                },
            )
            .border(
                1.dp,
                if (selected) AppTheme.colors.primary else AppTheme.colors.outlineVariant,
                AppTheme.shapes.row,
            )
            .rowClick(onClick = onClick)
            .padding(horizontal = spacing08, vertical = spacing06),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        Box(
            modifier = Modifier
                .size(width = SCOPE_CHIP_WIDTH, height = SCOPE_CHIP_HEIGHT)
                .clip(AppTheme.shapes.swatch)
                // Black under the fill, so the part of the screen this surface does not paint
                // reads as unpainted output rather than as the rail showing through.
                .background(AppTheme.colors.projector)
                .border(1.dp, AppTheme.colors.outlineVariant, AppTheme.shapes.swatch),
        ) {
            BackgroundCoverageFill(
                config = backgrounds.resolvedConfigFor(scope),
                aboveBand = resolveAboveBand(backgrounds, backgrounds.configFor(scope)).fill,
                coverage = scope.coverage,
                bandFraction = bandFraction,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing01)) {
            Text(
                text = stringResource(backgroundScopeName(scope)),
                style = AppTheme.typography.caption,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = AppTheme.colors.onSurface,
            )
            Text(
                text = backgroundScopeMeta(scope, backgrounds),
                fontSize = AppTheme.typography.overline.fontSize,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
        if (backgrounds.isSetExplicitly(scope)) {
            Box(
                Modifier.size(5.dp).clip(CircleShape).background(AppTheme.colors.tertiary),
            )
        }
    }
}

/** The rail's second line: where the surface gets its background from, in the operator's words. */
@Composable
private fun backgroundScopeMeta(scope: BackgroundScope, backgrounds: BackgroundSettings): String {
    val own = backgrounds.configFor(scope).backgroundType
    return when {
        scope == BackgroundScope.DEFAULT -> stringResource(Res.string.background_scope_default_meta)
        scope == BackgroundScope.DEFAULT_LOWER_THIRD && own == scope.inheritType ->
            stringResource(Res.string.background_follows_default)
        scope == BackgroundScope.DEFAULT_LOWER_THIRD ->
            stringResource(Res.string.background_scope_default_lower_third_meta)
        own == scope.inheritType -> stringResource(Res.string.background_follows_default)
        else -> stringResource(backgroundTypeLabel(own))
    }
}

// ── The editor header ────────────────────────────────────────────────────────────────────────

/** Which surface is open, and the one button that takes it back to inheriting. */
@Composable
private fun BackgroundEditorHeader(
    scope: BackgroundScope,
    config: BackgroundConfig,
    onConfigChange: (BackgroundConfig) -> Unit,
) {
    val inheritType = scope.inheritType
    val inheriting = inheritType != null && config.backgroundType == inheritType
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(EDITOR_HEADER_HEIGHT)
            .background(AppTheme.colors.surfaceContainer)
            .padding(horizontal = spacing12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing10),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing01)) {
            Text(
                text = backgroundScopeTitle(scope),
                style = AppTheme.typography.subtitleBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = AppTheme.colors.onSurface,
            )
            Text(
                text = if (inheriting) {
                    stringResource(Res.string.background_follows_default)
                } else {
                    stringResource(Res.string.background_set_explicitly)
                },
                fontSize = AppTheme.typography.overline.fontSize,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
        if (inheritType != null) {
            InheritToggleButton(
                inheriting = inheriting,
                onClick = {
                    onConfigChange(
                        config.copy(
                            backgroundType =
                            if (inheriting) Constants.BACKGROUND_COLOR else inheritType,
                            gradientEnabled = false,
                        ),
                    )
                },
            )
        }
    }
}

/** "Use Default" while the surface has its own look; "Following Default" once it does not. */
@Composable
private fun InheritToggleButton(inheriting: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(27.dp)
            .clip(AppTheme.shapes.control)
            .background(
                if (inheriting) {
                    AppTheme.colors.primary.copy(alpha = SELECTED_TINT_ALPHA)
                } else {
                    Color.Transparent
                },
            )
            .border(
                1.dp,
                if (inheriting) {
                    AppTheme.colors.primary
                } else {
                    AppTheme.colors.outlineVariant
                },
                AppTheme.shapes.control,
            )
            .chipClick(onClick = onClick)
            .padding(horizontal = spacing10),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (inheriting) {
                stringResource(Res.string.background_following_default)
            } else {
                stringResource(Res.string.background_use_default)
            },
            style = AppTheme.typography.captionSmallBold,
            maxLines = 1,
            color = if (inheriting) {
                AppTheme.colors.primary
            } else {
                AppTheme.colors.onSurfaceVariant
            },
        )
    }
}

// ── The stage preview ────────────────────────────────────────────────────────────────────────

/**
 * The output, as this surface will draw it: the resolved background faded, blurred and dimmed the
 * way the presenter does it, with the lower-third band drawn in when that is what is being edited.
 *
 * The blur radius is stored against a 1920-wide output, so it is scaled to whatever width the
 * preview ends up with — exactly what the presenters do with the same number.
 */
@Composable
private fun BackgroundStagePreview(
    config: BackgroundConfig,
    /** The wash over the area above the band, already resolved; null where nothing is drawn. */
    aboveBand: Color?,
    coverage: BackgroundCoverage,
    bandFraction: Float,
    stageAspect: Float,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        // Sized here rather than with an aspect-ratio modifier: the set has to fit the column in
        // both directions at once, and stop growing once it is big enough to read. The height goes
        // through tvScreenBoxWidthFor because the bezel and the stand are 28dp of height that is
        // not screen -- counting them as screen made the box short and put the band, which is a
        // percentage of the screen's height, somewhere the projector will not put it.
        val width = minOf(maxWidth, STAGE_MAX_WIDTH, tvScreenBoxWidthFor(maxHeight, stageAspect))
        // How much smaller this stage is than the 1920-wide output every stored size is measured
        // against. The blur goes through the presenters' own helper so there is one definition of
        // it; the sample line below is scaled by the same factor.
        val stageScale = width.value / BACKGROUND_REFERENCE_WIDTH
        TvScreenBox(
            modifier = Modifier.width(width),
            screenAspectRatio = stageAspect,
            bezelColor = AppTheme.colors.surfaceContainerHigh,
            screenColor = AppTheme.colors.projector,
        ) {
            BackgroundCoverageFill(
                config = config,
                aboveBand = aboveBand,
                coverage = coverage,
                bandFraction = bandFraction,
                // Clipped to TvScreenBox's own screen corner radius. Without it a picture's square
                // corners poke past the rounded border, and a blurred one — overscanned 8% the way
                // the presenter overscans it — spills out over the bezel entirely.
                modifier = Modifier.fillMaxSize().clip(AppTheme.shapes.tag),
                blurRadius = backgroundBlurRadius(config.blur, width),
            )
            if (config.backgroundType != Constants.BACKGROUND_LOTTIE) {
                Text(
                    text = stringResource(Res.string.song_background_sample_line),
                    // Sized off the output's own default rather than a theme style: a line set in
                    // bodyMedium is the dialog's idea of body text, which on a band a tenth of the
                    // screen tall comes out several times the size the output draws it at.
                    fontSize = (
                        if (coverage == BackgroundCoverage.FULL_SCREEN) {
                            SAMPLE_FULL_SCREEN_SIZE
                        } else {
                            SAMPLE_LOWER_THIRD_SIZE
                        }
                        ) * stageScale,
                    fontWeight = FontWeight.SemiBold,
                    color = AppTheme.colors.shine,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        // Every lower-third surface puts its text in the band it paints, the default
                        // lower third included.
                        .align(
                            if (coverage == BackgroundCoverage.FULL_SCREEN) {
                                Alignment.Center
                            } else {
                                Alignment.BottomCenter
                            },
                        )
                        .padding(horizontal = spacing24, vertical = spacing12),
                )
            }
            Text(
                text = stringResource(
                    if (coverage == BackgroundCoverage.FULL_SCREEN) {
                        Res.string.full_screen
                    } else {
                        Res.string.display_lower_third
                    },
                ).uppercase(),
                style = AppTheme.typography.microBold,
                color = AppTheme.colors.shine.copy(alpha = STAGE_BADGE_ALPHA),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(spacing06)
                    .clip(AppTheme.shapes.swatch)
                    .background(AppTheme.colors.projector.copy(alpha = STAGE_BADGE_SCRIM_ALPHA))
                    .padding(horizontal = spacing06, vertical = spacing02),
            )
        }
    }
}

/**
 * A background drawn over exactly the part of the output its surface paints, with the rest of the
 * screen left dark and a hairline showing where the lower-third band starts.
 *
 * Every lower-third background *is* the band — the default one included, since the output draws
 * that one over the band and nothing above it either. Filling the whole screen for a lower third
 * would show the operator a look the output never produces, which is what the four coverage badges
 * on the old cards were for.
 */
@Composable
private fun BackgroundCoverageFill(
    config: BackgroundConfig,
    aboveBand: Color?,
    coverage: BackgroundCoverage,
    bandFraction: Float,
    modifier: Modifier = Modifier,
    blurRadius: Dp = 0.dp,
) {
    val bandWeight = when (coverage) {
        BackgroundCoverage.FULL_SCREEN -> 1f
        BackgroundCoverage.BAND -> bandFraction
    }
    Column(modifier) {
        // A weight must be above zero: a band of the whole screen has nothing above it, and a band
        // of none has nothing to draw.
        if (coverage == BackgroundCoverage.BAND && bandFraction < 1f) {
            // Not empty any more when the surface washes the area above its band: the operator has
            // to be able to see that choice here, since it is the one part of a lower third the
            // band below it cannot show.
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f - bandFraction)
                    .then(if (aboveBand != null) Modifier.background(aboveBand) else Modifier),
            )
        }
        if (bandWeight <= 0f) return@Column
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(bandWeight)
                // Clipped for the same reason the presenter clips its band: a blurred fill is
                // overscanned, and without this it spills above the band line.
                .clipToBounds(),
        ) {
            if (config.backgroundType == Constants.BACKGROUND_LOTTIE) {
                // The template carries its own sample text, so it stands in for the fill and the
                // sample line both.
                BibleLottieStillFrame(config.backgroundLottie, Modifier.fillMaxSize())
            } else {
                BackgroundConfigFill(config, Modifier.fillMaxSize(), blurRadius)
                if (config.dim > 0) {
                    Box(Modifier.fillMaxSize().background(AppTheme.colors.projector.copy(alpha = config.dim / PERCENT)))
                }
            }
            // Drawn over the fill rather than between the two boxes: a divider in the layout would
            // take a device-independent pixel out of the weights, and the band would come out
            // fractionally short of the percentage the presenters draw it at.
            if (coverage == BackgroundCoverage.BAND) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(AppTheme.colors.outlineVariant),
                )
            }
        }
    }
}

// ── Labels ───────────────────────────────────────────────────────────────────────────────────

private val SCOPE_RAIL_WIDTH = 232.dp
private val CONTROLS_WIDTH = 336.dp
private val SECTION_HEADER_HEIGHT = 30.dp
private val EDITOR_HEADER_HEIGHT = 46.dp
private val SCOPE_CHIP_WIDTH = 32.dp
private val SCOPE_CHIP_HEIGHT = 20.dp

/** How strongly a selected row or an engaged toggle is washed with the theme's primary. */
private const val SELECTED_TINT_ALPHA = 0.14f

/** The width past which the TV stops growing; its shape comes from the presenter screen. */
private val STAGE_MAX_WIDTH = 620.dp

/**
 * The sample line's size at full output width, from `SongSettings.lyricsFontSize` and
 * `lyricsLowerThirdFontSize` — the sizes a song is actually drawn at, scaled down with the stage.
 */

// Sample text sized as an output draws it, not as the app does.
@Suppress("ThemeTokensOnly")
private val SAMPLE_FULL_SCREEN_SIZE = 70.sp

// Sample text sized as an output draws it, not as the app does.
@Suppress("ThemeTokensOnly")
private val SAMPLE_LOWER_THIRD_SIZE = 28.sp

private const val STAGE_BADGE_ALPHA = 0.9f
private const val STAGE_BADGE_SCRIM_ALPHA = 0.55f

/** A percentage as a fraction. */
private const val PERCENT = 100f

// ── Pickers and ATEM uploads ──────────────────────────────────────────────
