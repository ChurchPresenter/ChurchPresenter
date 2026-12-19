package org.churchpresenter.app.churchpresenter.dialogs

import org.churchpresenter.dialogs.DialogFrame
import org.churchpresenter.dialogs.DialogFrameSpec
import org.churchpresenter.dialogs.SHARE_STORY_DIALOG_HEIGHT
import org.churchpresenter.dialogs.SHARE_STORY_DIALOG_WIDTH
import org.churchpresenter.dialogs.appDialogFrame
import androidx.compose.foundation.Image
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import churchpresenter.composeapp.generated.resources.Res as AppRes
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.strings.generated.resources.Res
import churchpresenter.composeapp.generated.resources.cormorant_garamond_italic
import org.churchpresenter.icons.generated.resources.ic_check
import org.churchpresenter.icons.generated.resources.ic_mail
import org.churchpresenter.icons.generated.resources.share_story_screenshot_dark
import org.churchpresenter.icons.generated.resources.share_story_screenshot_light
import org.churchpresenter.strings.generated.resources.story_prompt_badge
import org.churchpresenter.strings.generated.resources.story_prompt_body_1
import org.churchpresenter.strings.generated.resources.story_prompt_body_2
import org.churchpresenter.strings.generated.resources.story_prompt_body_3
import org.churchpresenter.strings.generated.resources.story_prompt_body_4
import org.churchpresenter.strings.generated.resources.story_prompt_example_1
import org.churchpresenter.strings.generated.resources.story_prompt_example_2
import org.churchpresenter.strings.generated.resources.story_prompt_example_3
import org.churchpresenter.strings.generated.resources.story_prompt_heading
import org.churchpresenter.strings.generated.resources.story_prompt_later
import org.churchpresenter.strings.generated.resources.story_prompt_quote
import org.churchpresenter.strings.generated.resources.story_prompt_reassurance
import org.churchpresenter.strings.generated.resources.story_prompt_screenshot
import org.churchpresenter.strings.generated.resources.story_prompt_share
import org.churchpresenter.strings.generated.resources.story_prompt_window_title
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.theme.ProvideUiScale
import org.jetbrains.compose.resources.Font
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.sharedui.utils.rememberCenteredDialogState
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.churchpresenter.theme.spacing20
import org.churchpresenter.theme.spacing24
import org.churchpresenter.theme.spacing28

private val STORY_IMAGE_COLUMN_WIDTH = 250.dp
private const val STORY_MONITOR_NECK_FRACTION = 0.14f
private const val STORY_MONITOR_BASE_FRACTION = 0.42f
private const val STORY_GLOW_HEIGHT_FRACTION = 0.6f

@Immutable
private data class StoryPanelPalette(
    val top: Color,
    val bottom: Color,
    val glow: Color,
    val accent: Color,
    val quote: Color,
    val bezel: Color,
    val bezelBorder: Color,
    val standTop: Color,
    val standBottom: Color,
)

// An illustration of a screen, with its own colors.
@Suppress("ThemeTokensOnly")
private val DarkStoryPanel = StoryPanelPalette(
    top = Color(0xFF101820),
    bottom = Color(0xFF0B0D10),
    glow = Color(0x2E4ADE80),
    accent = Color(0xFF4ADE80),
    quote = Color(0xFFF1F3F5),
    bezel = Color(0xFF1B2028),
    bezelBorder = Color(0x1FFFFFFF),
    standTop = Color(0xFF2A3038),
    standBottom = Color(0xFF151920),
)

// An illustration of a screen, with its own colors.
@Suppress("ThemeTokensOnly")
private val LightStoryPanel = StoryPanelPalette(
    top = Color(0xFFF4F7FA),
    bottom = Color(0xFFE2E7ED),
    glow = Color(0x332E7D32),
    accent = Color(0xFF2E7D32),
    quote = Color(0xFF1B1F24),
    bezel = Color(0xFFCFD6DE),
    bezelBorder = Color(0x1F000000),
    standTop = Color(0xFFC3CBD5),
    standBottom = Color(0xFFA9B3BF),
)

@Composable
private fun storyPanelPalette(): StoryPanelPalette =
    if (AppTheme.colors.isDark) DarkStoryPanel else LightStoryPanel

@Composable
fun ShareYourStoryDialog(
    isVisible: Boolean,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
    /** The window it opens in -- see [DialogFrame]. */
    frame: DialogFrame = appDialogFrame,
) {
    if (!isVisible) return

    val mainWindowState = LocalMainWindowState.current

    frame(
        DialogFrameSpec(
            onClose = onDismiss,
            state = rememberCenteredDialogState(mainWindowState, SHARE_STORY_DIALOG_WIDTH, SHARE_STORY_DIALOG_HEIGHT),
            title = stringResource(Res.string.story_prompt_window_title),
            resizable = false,
        ),
    ) {
        ProvideUiScale {
            ShareYourStoryContent(onShare = onShare, onDismiss = onDismiss)
        }
    }
}

@Composable
internal fun ShareYourStoryContent(
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    Panel(modifier = Modifier.fillMaxSize(), color = AppTheme.colors.surface) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                StoryIllustrationColumn()
                StoryProseColumn(modifier = Modifier.weight(1f))
            }
            HorizontalDivider()
            StoryFooter(onShare = onShare, onDismiss = onDismiss)
        }
    }
}

@Composable
private fun StoryIllustrationColumn() {
    val palette = storyPanelPalette()
    Box(
        modifier = Modifier
            .width(STORY_IMAGE_COLUMN_WIDTH)
            .fillMaxHeight()
            .background(Brush.verticalGradient(listOf(palette.top, palette.bottom)))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(STORY_GLOW_HEIGHT_FRACTION)
                .background(Brush.radialGradient(listOf(palette.glow, Color.Transparent)))
        )
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = spacing16, vertical = spacing20),
            verticalArrangement = Arrangement.Center,
        ) {
            StoryMonitor(palette)

            Spacer(modifier = Modifier.height(22.dp))

            Box(
                modifier = Modifier
                    .width(30.dp)
                    .height(2.dp)
                    .background(palette.accent, AppTheme.shapes.mark)
            )

            Spacer(modifier = Modifier.height(12.dp))

            val quoteFont = FontFamily(Font(AppRes.font.cormorant_garamond_italic))
            Text(
                text = stringResource(Res.string.story_prompt_quote),
                fontFamily = quoteFont,
                fontStyle = FontStyle.Italic,
                fontSize = AppTheme.typography.headline.fontSize,
                lineHeight = 25.sp,
                color = palette.quote,
            )
        }
    }
}

@Composable
private fun StoryMonitor(palette: StoryPanelPalette) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(18.dp, AppTheme.shapes.card)
                .background(palette.bezel, AppTheme.shapes.card)
                .border(1.dp, palette.bezelBorder, AppTheme.shapes.card)
                .padding(spacing04)
        ) {
            val screenshot = if (AppTheme.colors.isDark) {
                IconRes.drawable.share_story_screenshot_dark
            } else {
                IconRes.drawable.share_story_screenshot_light
            }
            Image(
                painter = painterResource(screenshot),
                contentDescription = stringResource(Res.string.story_prompt_screenshot),
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth().clip(AppTheme.shapes.chip),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth(STORY_MONITOR_NECK_FRACTION)
                .height(11.dp)
                .background(Brush.verticalGradient(listOf(palette.standTop, palette.standBottom)))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(STORY_MONITOR_BASE_FRACTION)
                .height(5.dp)
                .background(palette.standTop, AppTheme.shapes.badge)
        )
    }
}

@Composable
private fun StoryProseColumn(modifier: Modifier = Modifier) {
    val scroll = rememberScrollState()
    Box(modifier = modifier.fillMaxHeight()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(start = spacing24, end = spacing28, top = spacing20, bottom = spacing20),
        ) {
            StoryBadge()

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(Res.string.story_prompt_heading),
                style = AppTheme.typography.headline,
                fontWeight = FontWeight.Bold,
                color = AppTheme.colors.onSurface,
            )

            Spacer(modifier = Modifier.height(12.dp))

            StoryParagraph(stringResource(Res.string.story_prompt_body_1))
            Spacer(modifier = Modifier.height(10.dp))
            StoryParagraph(stringResource(Res.string.story_prompt_body_2))

            Spacer(modifier = Modifier.height(12.dp))

            StoryExamples()

            Spacer(modifier = Modifier.height(12.dp))

            StoryParagraph(stringResource(Res.string.story_prompt_body_3))
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(Res.string.story_prompt_body_4),
                style = AppTheme.typography.body,
                fontWeight = FontWeight.Medium,
                color = AppTheme.colors.onSurface,
            )
        }
        if (scroll.maxValue > 0 && scroll.maxValue != Int.MAX_VALUE) {
            VerticalScrollbar(
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = spacing06),
                adapter = rememberScrollbarAdapter(scroll),
            )
        }
    }
}

@Composable
private fun StoryBadge() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(AppTheme.shapes.full)
            .background(AppTheme.colors.successContainer)
            .padding(horizontal = spacing12, vertical = spacing04),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(AppTheme.colors.success, AppTheme.shapes.full)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(Res.string.story_prompt_badge).uppercase(),
            style = AppTheme.typography.captionSmall,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.9.sp,
            color = AppTheme.colors.onSuccessContainer,
        )
    }
}

@Composable
private fun StoryExamples() {
    val examples = listOf(
        stringResource(Res.string.story_prompt_example_1),
        stringResource(Res.string.story_prompt_example_2),
        stringResource(Res.string.story_prompt_example_3),
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing08),
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppTheme.shapes.card)
            .background(AppTheme.colors.surfaceVariant)
            .padding(horizontal = spacing12, vertical = spacing10),
    ) {
        examples.forEach { example ->
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    painter = painterResource(IconRes.drawable.ic_check),
                    contentDescription = null,
                    tint = AppTheme.colors.success,
                    modifier = Modifier.size(14.dp).padding(top = spacing02),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = example,
                    style = AppTheme.typography.caption,
                    color = AppTheme.colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StoryParagraph(text: String) {
    Text(
        text = text,
        style = AppTheme.typography.body,
        color = AppTheme.colors.onSurfaceVariant,
    )
}

@Composable
private fun StoryFooter(onShare: () -> Unit, onDismiss: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(AppTheme.colors.surfaceVariant)
            .padding(horizontal = spacing24, vertical = spacing12),
    ) {
        StandardButton(
            text = stringResource(Res.string.story_prompt_share),
            onClick = onShare,
            intent = ButtonIntent.Success,
            icon = painterResource(IconRes.drawable.ic_mail),
        )

        Spacer(modifier = Modifier.width(10.dp))

        StandardButton(
            text = stringResource(Res.string.story_prompt_later),
            onClick = onDismiss,
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
        )

        Spacer(modifier = Modifier.weight(1f))

        Text(
            text = stringResource(Res.string.story_prompt_reassurance),
            style = AppTheme.typography.captionSmall,
            color = AppTheme.colors.onSurfaceVariant,
            textAlign = TextAlign.End,
        )
    }
}
