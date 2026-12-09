package org.churchpresenter.app.churchpresenter

import androidx.compose.runtime.Composable
import org.churchpresenter.settings.BracketMarkupFeature

/** Keeps bracketed words italic on the outputs while Settings -> Bible asks for it. */
@Composable
internal fun AppRootState.BracketMarkupEffect() {
    // Assigned while composing, as WallFeatureEffect is: the outputs composed below read it in the same pass.
    BracketMarkupFeature.italic = appSettings.bibleSettings.italicBrackets
}
