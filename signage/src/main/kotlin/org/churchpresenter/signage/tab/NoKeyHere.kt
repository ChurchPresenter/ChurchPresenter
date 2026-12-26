package org.churchpresenter.signage.tab

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.signage_smugmug_no_key_here
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.keyboardFocusRing
import org.jetbrains.compose.resources.stringResource

private const val NO_KEY_WASH = 0.12f

/** This computer picks no photos for want of a key; pressing it opens the slideshow, where the key goes. */
@Composable
internal fun NoKeyHere(onAddKey: () -> Unit) {
    val shape = AppTheme.shapes.s
    Row(
        modifier = Modifier.padding(top = 4.dp)
            .keyboardFocusRing(shape)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onAddKey)
            .background(AppTheme.colors.warning.copy(alpha = NO_KEY_WASH))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            Icons.Filled.Warning,
            contentDescription = null,
            tint = AppTheme.colors.warning,
            modifier = Modifier.size(14.dp),
        )
        Text(
            stringResource(Res.string.signage_smugmug_no_key_here),
            style = AppTheme.typography.captionSmall,
            color = AppTheme.colors.warning,
        )
    }
}
