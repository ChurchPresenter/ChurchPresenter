package org.churchpresenter.app.churchpresenter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import org.churchpresenter.sharedui.models.Presenting

/*
 * The picture slideshow's audio (#1175), as the app runs it: silent on an Instance Link follower,
 * on the operator's audio output, and faded out when something else takes the screen.
 */

/**
 * What going on air ends the slideshow's music: slide content of its own. An overlay over the
 * pictures -- a lower third, a scrolling announcement, a message, a prop, captions -- does not.
 */
internal val SOUNDTRACK_STOPPERS: Set<Presenting> = setOf(
    Presenting.BIBLE,
    Presenting.LYRICS,
    Presenting.PRESENTATION,
    Presenting.MEDIA,
    Presenting.WEBSITE,
    Presenting.CANVAS,
    Presenting.QA,
    Presenting.DICTIONARY,
    Presenting.DRAWING,
)

/**
 * Whether the move from [before] to [after] on air fades the music out: other slide content went
 * live, or the pictures came off (Clear, or replaced by anything).
 */
internal fun soundtrackShouldFade(before: Set<Presenting>, after: Set<Presenting>): Boolean =
    (after - before).any { it in SOUNDTRACK_STOPPERS } ||
        (Presenting.PICTURES in before && Presenting.PICTURES !in after)

/** Sends the music to the operator's audio output, and fades it when the screen moves on. */
@Composable
internal fun MainDesktopScope.SoundtrackEffects() {
    val deviceId = appSettings.projectionSettings.audioOutputDeviceId
    LaunchedEffect(deviceId) { soundtrackPlayer.setOutputDevice(deviceId) }
    LaunchedEffect(presenterManager) {
        var before = presenterManager.liveContent.value
        snapshotFlow { presenterManager.liveContent.value }.collect { after ->
            if (soundtrackShouldFade(before, after)) picturesViewModel.fadeOutAudio()
            before = after
        }
    }
}
