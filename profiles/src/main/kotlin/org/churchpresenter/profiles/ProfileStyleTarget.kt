package org.churchpresenter.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.interaction.chipClick
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.profile_only_target
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.jetbrains.compose.resources.stringResource

/** "Only KJV ×" beside a value this translation has of its own: clicking gives it back to All. */
@Composable
internal fun TargetChip(paths: List<String>) {
    val target = LocalStyleTarget.current ?: return
    val own = target.ownFields(paths)
    if (own.isEmpty()) return
    Row(
        modifier = Modifier
            .height(22.dp)
            .clip(AppTheme.shapes.full)
            .background(AppTheme.colors.targetContainer)
            .chipClick { target.onClear(own) }
            .padding(start = spacing08, end = spacing06)
            .testTag(TARGET_CHIP_TAG),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing02),
    ) {
        Text(
            stringResource(Res.string.profile_only_target, target.label),
            fontSize = AppTheme.typography.captionSmall.fontSize,
            fontWeight = FontWeight.Medium,
            color = AppTheme.colors.onTargetContainer,
            maxLines = 1,
        )
        Icon(
            Icons.Filled.Close,
            contentDescription = null,
            tint = AppTheme.colors.onTargetContainer,
            modifier = Modifier.size(12.dp),
        )
    }
}

/** Test handle for the "Only KJV ×" chip. */
internal const val TARGET_CHIP_TAG = "profile_only_target"
