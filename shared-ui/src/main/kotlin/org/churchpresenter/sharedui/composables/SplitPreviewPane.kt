package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlin.math.roundToInt
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.live_preview_nothing
import org.churchpresenter.strings.generated.resources.live_preview_title
import org.churchpresenter.strings.generated.resources.split_preview_empty
import org.churchpresenter.strings.generated.resources.split_preview_hint
import org.churchpresenter.strings.generated.resources.split_preview_title
import org.churchpresenter.theme.AppShape
import org.jetbrains.compose.resources.stringResource

/** How wide the split view's Preview and Live column is by default. */
val SPLIT_PREVIEW_WIDTH: Dp = 320.dp

private const val SCREEN_ASPECT = 16f / 9f

/**
 * The split view's right-hand column for a tab of pictures, slides or media: what is selected, shown
 * on the operator's screen only, above what is on the output, in the theme's live colour.
 *
 * [preview] and [live] draw inside a 16:9 black frame, as the output would; a null [live] is
 * "Nothing is live". The names under each say which item it is.
 */
@Composable
fun SplitPreviewPane(
    previewName: String?,
    liveName: String?,
    modifier: Modifier = Modifier,
    /** How wide the column is -- see [ResizableSplitColumn]. */
    width: Dp = SPLIT_PREVIEW_WIDTH,
    preview: (@Composable BoxScope.() -> Unit)?,
    live: (@Composable BoxScope.() -> Unit)?,
) {
    Column(
        modifier = modifier.width(width).fillMaxHeight().padding(end = 4.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.fillMaxWidth().bibleListCard().padding(bottom = 10.dp)) {
            PreviewHeader()
            ScreenFrame(preview, stringResource(Res.string.split_preview_empty))
            Caption(previewName ?: "", stringResource(Res.string.split_preview_hint))
        }
        Column(Modifier.fillMaxWidth().liveColumnCard().padding(bottom = 10.dp)) {
            LiveColumnHeader(stringResource(Res.string.live_preview_title))
            ScreenFrame(live, stringResource(Res.string.live_preview_nothing))
            Caption(liveName ?: "", "")
        }
    }
}

@Composable
private fun PreviewHeader() {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(8.dp).background(accent, CircleShape))
        Text(
            stringResource(Res.string.split_preview_title).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = accent,
        )
    }
}

@Composable
private fun ScreenFrame(content: (@Composable BoxScope.() -> Unit)?, empty: String) {
    Box(
        modifier = Modifier
            .padding(horizontal = 10.dp)
            .fillMaxWidth()
            .aspectRatio(SCREEN_ASPECT)
            .clip(AppShape(6.dp))
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        if (content != null) {
            content()
        } else {
            Text(
                empty,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = EMPTY_TEXT_ALPHA),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(12.dp),
            )
        }
    }
}

@Composable
private fun Caption(name: String, hint: String) {
    Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp)) {
        if (name.isNotEmpty()) {
            Text(
                name,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (hint.isNotEmpty()) {
            Text(
                hint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private const val EMPTY_TEXT_ALPHA = 0.6f

/** How narrow and how wide a split view's Preview and Live column may be dragged, in dp. */
private const val SPLIT_MIN_DP = 200f
private const val SPLIT_MAX_DP = 700f

/**
 * A split view's right-hand column with a grip on its left edge: dragged left it widens, right it
 * narrows. The width is followed while dragging and handed to [onSave] once, when the grip is let
 * go, so a tab can keep it in its settings. [content] draws the column at the width it is given.
 */
@Composable
fun ResizableSplitColumn(savedWidthDp: Int, onSave: (Int) -> Unit, content: @Composable (width: Dp) -> Unit) {
    var widthDp by remember(savedWidthDp) { mutableFloatStateOf(savedWidthDp.toFloat()) }
    val density = LocalDensity.current
    DragHandle(
        modifier = Modifier.testTag(SPLIT_COLUMN_RESIZE_TAG),
        onDragEnd = { onSave(widthDp.roundToInt()) },
    ) { deltaPx ->
        widthDp = (widthDp - deltaPx / density.density).coerceIn(SPLIT_MIN_DP, SPLIT_MAX_DP)
    }
    content(widthDp.dp)
}

/** Test handle for a split column's resizing edge. */
const val SPLIT_COLUMN_RESIZE_TAG = "split_column_resize"
