package org.churchpresenter.app.churchpresenter

import androidx.compose.runtime.Composable
import org.churchpresenter.settings.WallFeature

/**
 * Keeps the video wall features on while dev mode is. They are built but not approved (AGENT.md,
 * "Unfinished features stay behind dev mode"), and `WallFeature` is what every merge reads, so with
 * dev mode off a saved correction, free layout or test card does nothing.
 */
@Composable
internal fun AppRootState.WallFeatureEffect() {
    // Assigned while composing, not afterwards: the outputs composed below this read it in the same pass.
    // It is a plain flag with one writer, so repeating the write on a recomposition changes nothing.
    WallFeature.enabled = devMode
}
