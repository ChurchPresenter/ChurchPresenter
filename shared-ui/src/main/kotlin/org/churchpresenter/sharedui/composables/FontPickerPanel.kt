package org.churchpresenter.sharedui.composables

import org.churchpresenter.hosanna.composables.interaction.rowClick
import org.churchpresenter.hosanna.composables.field.SearchField as HosannaSearchField
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.font_category_display
import org.churchpresenter.strings.generated.resources.font_category_mono
import org.churchpresenter.strings.generated.resources.font_category_sans
import org.churchpresenter.strings.generated.resources.font_category_serif
import org.churchpresenter.strings.generated.resources.font_picker_clear_search
import org.churchpresenter.strings.generated.resources.font_picker_keys
import org.churchpresenter.strings.generated.resources.font_picker_search
import org.churchpresenter.strings.generated.resources.preview
import org.churchpresenter.strings.generated.resources.font_warning_no_cyrillic
import org.churchpresenter.strings.generated.resources.font_warning_no_hebrew
import org.churchpresenter.icons.generated.resources.ic_check
import org.churchpresenter.icons.generated.resources.ic_warning
import org.churchpresenter.sharedui.utils.FontCategory
import org.churchpresenter.sharedui.utils.FontFace
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10

/** The panel is a fixed slab: the names it lists are long and must not resize as they are filtered. */
internal val FONT_PANEL_WIDTH = 378.dp

/** One row of the menu, whether a heading or a family. */
internal sealed interface FontRow {
    data class Header(val kind: FontGroupKind, val count: Int) : FontRow
    data class Family(val face: FontFace) : FontRow
}

/** The search box, which is also where the arrow keys are read from. */
@Composable
internal fun FontSearchRow(
    query: String,
    onQueryChange: (String) -> Unit,
    focusRequester: FocusRequester,
) {
    HosannaSearchField(
        query = query,
        onQueryChange = onQueryChange,
        placeholder = stringResource(Res.string.font_picker_search),
        clearContentDescription = stringResource(Res.string.font_picker_clear_search),
        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
        compact = true,
    )
}

/** A group heading: what the rows under it have in common, and how many there are. */
@Composable
internal fun FontGroupHeader(header: FontRow.Header) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(
            start = spacing06, end = spacing06, top = spacing04, bottom = spacing04,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = groupLabel(header.kind).uppercase(),
            fontSize = AppTheme.typography.micro.fontSize,
            lineHeight = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.sp,
            color = groupColor(header.kind),
        )
        Spacer(Modifier.width(6.dp))
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(AppTheme.colors.outlineVariant),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = header.count.toString(),
            fontSize = AppTheme.typography.micro.fontSize,
            lineHeight = 10.sp,
            color = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.7f),
        )
    }
}

/** A family: drawn in itself, with what it covers and what it is shaped like beside it. */
@Composable
internal fun FontFamilyRow(
    face: FontFace,
    selected: Boolean,
    highlighted: Boolean,
    onPick: () -> Unit,
    onHover: () -> Unit,
) {
    // The highlight follows the pointer as well as the arrow keys, so hovering a row previews it.
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    LaunchedEffect(hovered) { if (hovered) onHover() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
            .hoverable(interaction)
            .background(rowBackground(selected, highlighted), AppTheme.shapes.chip)
            .rowClick(
                interactionSource = remember { MutableInteractionSource() },
                wash = false,
                onClick = onPick,
            )
            .padding(horizontal = spacing06),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(12.dp), contentAlignment = Alignment.Center) {
            if (selected) {
                Icon(
                    painter = painterResource(IconRes.drawable.ic_check),
                    contentDescription = null,
                    modifier = Modifier.size(10.dp),
                    tint = AppTheme.colors.primary,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = face.name,
            style = AppTheme.typography.caption.copy(
                fontSize = AppTheme.typography.label.fontSize,
                fontFamily = LocalFontPreviewFace.current(face.name),
            ),
            color = if (selected || highlighted) {
                AppTheme.colors.onSurface
            } else {
                AppTheme.colors.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = categoryLabel(face.category),
            fontSize = AppTheme.typography.micro.fontSize,
            lineHeight = 10.sp,
            color = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.7f),
            maxLines = 1,
            // Wide enough for the translated terms: "Bezszeryfowa", "Моноширинный", "Schreefloos"
            // all run past what the English "Sans" needs.
            modifier = Modifier.width(66.dp),
        )
    }
}

@Composable
private fun rowBackground(selected: Boolean, highlighted: Boolean): Color = when {
    highlighted -> AppTheme.colors.surfaceVariant
    selected -> AppTheme.colors.surfaceVariant.copy(alpha = 0.5f)
    else -> Color.Transparent
}

@Composable
internal fun categoryLabel(category: FontCategory): String = when (category) {
    FontCategory.SANS -> stringResource(Res.string.font_category_sans)
    FontCategory.SERIF -> stringResource(Res.string.font_category_serif)
    FontCategory.MONO -> stringResource(Res.string.font_category_mono)
    FontCategory.DISPLAY -> stringResource(Res.string.font_category_display)
}

/**
 * What the highlighted family looks like on the screen the room sees.
 *
 * Black with white text on purpose: the projector shows that regardless of the operator's theme, so
 * a preview in the app's own colours would be a preview of the wrong thing. The [lines] are Genesis
 * 1:1 out of the translations actually loaded — the point of the preview is the operator's own text
 * in their own scripts, which is also what catches a family that cannot draw them.
 */
@Composable
internal fun FontPreviewPane(face: FontFace, measured: Boolean, lines: List<String>) {
    val family = LocalFontPreviewFace.current(face.name)
    val missing = remember(face, lines, measured) {
        if (!measured) emptyList() else lines.flatMap { missingScripts(it, face) }.distinct()
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(AppTheme.colors.surfaceContainerLow)
            .padding(horizontal = spacing10, vertical = spacing08),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(Res.string.preview).uppercase(),
                fontSize = AppTheme.typography.micro.fontSize,
                lineHeight = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
                color = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.7f),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = face.name,
                fontSize = AppTheme.typography.overline.fontSize,
                lineHeight = 11.sp,
                fontFamily = family,
                color = AppTheme.colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(6.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(AppTheme.colors.projector, AppTheme.shapes.chip)
                .border(1.dp, AppTheme.colors.outlineVariant, AppTheme.shapes.chip)
                .padding(horizontal = spacing10, vertical = spacing08),
            verticalArrangement = Arrangement.spacedBy(spacing04),
        ) {
            lines.forEach { line ->
                // A line the family cannot draw is shown in the fallback it would actually be drawn
                // in, dimmed, rather than hidden — seeing the substitution is the whole point.
                val drawable = measured && missingScripts(line, face).isEmpty()
                Text(
                    text = line,
                    fontSize = AppTheme.typography.title.fontSize,
                    lineHeight = 19.sp,
                    fontFamily = if (drawable || !measured) family else null,
                    color = AppTheme.colors.shine.let {
                        if (drawable || !measured) it else it.copy(alpha = 0.45f)
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        missing.forEach { script ->
            Spacer(Modifier.height(7.dp))
            FontScriptWarning(face.name, script)
        }
    }
}

@Composable
private fun FontScriptWarning(name: String, script: PreviewScript) {
    val semantic = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(semantic.warningContainer, AppTheme.shapes.chip)
            .border(1.dp, semantic.warning.copy(alpha = 0.4f), AppTheme.shapes.chip)
            .padding(horizontal = spacing08, vertical = spacing06),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            painter = painterResource(IconRes.drawable.ic_warning),
            contentDescription = null,
            modifier = Modifier.size(12.dp),
            tint = semantic.warning,
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = when (script) {
                PreviewScript.CYRILLIC -> stringResource(Res.string.font_warning_no_cyrillic, name)
                PreviewScript.HEBREW -> stringResource(Res.string.font_warning_no_hebrew, name)
            },
            fontSize = AppTheme.typography.overline.fontSize,
            lineHeight = 15.sp,
            color = semantic.onWarningContainer,
        )
    }
}

/** The keys the panel answers to, spelled out where a first-time user will look for them. */
@Composable
internal fun FontPickerFooter(note: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AppTheme.colors.surfaceContainerLow)
            .padding(horizontal = spacing10, vertical = spacing08),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = note,
            fontSize = AppTheme.typography.micro.fontSize,
            lineHeight = 11.sp,
            color = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.7f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = stringResource(Res.string.font_picker_keys),
            fontSize = AppTheme.typography.micro.fontSize,
            lineHeight = 11.sp,
            color = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.55f),
            maxLines = 1,
        )
    }
}
