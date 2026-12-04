package org.churchpresenter.liveoutput.preview

import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.button.IconButton
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.icons.generated.resources.ic_add
import org.churchpresenter.icons.generated.resources.ic_remove
import org.churchpresenter.strings.generated.resources.preview_transpose
import org.churchpresenter.strings.generated.resources.song_transpose_down
import org.churchpresenter.strings.generated.resources.song_transpose_up
import org.churchpresenter.theme.AppShape
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.AppTheme

/**
 * A Browser Source tile's musician transpose, drawn over its live preview: a step down, the
 * current offset, and a step up. Pressing the offset puts the chords back in the key they are
 * written in. [onStep] takes a step of ±1, or null to reset.
 *
 * It moves the same offset the output's page buttons do, so the operator and the band's tablets
 * always see one value.
 */
@Composable
internal fun TransposeOverlay(steps: Int, onStep: (Int?) -> Unit, modifier: Modifier = Modifier) {
    val ink = AppTheme.colors.shine
    Row(
        modifier = modifier
            .background(AppTheme.colors.projector.copy(alpha = 0.6f), AppShape(4.dp))
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        IconButton(
            icon = painterResource(IconRes.drawable.ic_remove),
            contentDescription = stringResource(Res.string.song_transpose_down),
            onClick = { onStep(-1) },
            size = IconButtonSize.Compact,
            hierarchy = ButtonHierarchy.Tertiary,
        )
        Text(
            text = stringResource(Res.string.preview_transpose, if (steps > 0) "+$steps" else "$steps"),
            color = if (steps == 0) ink.copy(alpha = 0.6f) else ink,
            fontSize = AppTheme.typography.micro.fontSize,
            modifier = Modifier
                .clickable(enabled = steps != 0) { onStep(null) }
                .padding(horizontal = 3.dp, vertical = 2.dp),
        )
        IconButton(
            icon = painterResource(IconRes.drawable.ic_add),
            contentDescription = stringResource(Res.string.song_transpose_up),
            onClick = { onStep(1) },
            size = IconButtonSize.Compact,
            hierarchy = ButtonHierarchy.Tertiary,
        )
    }
}
