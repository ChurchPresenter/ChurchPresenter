package org.churchpresenter.signage.tab

import androidx.compose.runtime.Composable
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.signage_not_encrypted
import org.churchpresenter.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * Says a connected screen is still on the plain link, which anyone on the network can read and pose
 * on. Its player is from before the encrypted one; updating it moves it over by itself.
 */
@Composable
internal fun NotEncryptedLine(row: ScreenRowState) {
    if (row.link == null || row.screen.secure) return
    Text(
        stringResource(Res.string.signage_not_encrypted),
        style = AppTheme.typography.caption,
        color = AppTheme.colors.error,
    )
}
