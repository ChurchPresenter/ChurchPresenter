package org.churchpresenter.app.churchpresenter

import org.churchpresenter.app.churchpresenter.remote.MediaChange
import org.churchpresenter.media.viewmodel.MediaViewModel
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.sharedui.models.Presenting

/**
 * Loads [item] into the player and plays it on the output -- the Media tab's Go Live, without the
 * tab. Loading it again, the same file included, starts it from the top.
 */
internal fun AppRootState.showMedia(item: ScheduleItem.MediaItem) {
    mediaViewModel.loadMedia(item.mediaUrl, item.mediaType)
    presenterManager.setCurrentMedia(item.mediaUrl, item.mediaType)
    presenterManager.setPresentingMode(Presenting.MEDIA)
    presenterManager.setShowPresenterWindow(true)
    mediaViewModel.play()
}

/** Makes [change] to the media in the Media tab, as its own controls do. */
internal fun AppRootState.changeMedia(change: MediaChange) {
    val media = mediaViewModel
    when (change) {
        is MediaChange.Volume -> media.audio.setVolume(change.percent / PERCENT)
        is MediaChange.Mute -> if (change.on == null || change.on != media.isMuted) media.audio.toggleMute()
        is MediaChange.Subtitles ->
            if (change.on ?: !media.subtitlesVisible) showSubtitles(media) else media.subtitles.turnSubtitlesOff()
        is MediaChange.Loop -> media.looping.setLooping(change.on ?: !media.isLooping)
        is MediaChange.Seek -> {
            val ms = (change.seconds * MILLIS_PER_SECOND).toLong()
            when {
                !change.relative -> media.position.seekTo(ms.coerceAtLeast(0))
                ms >= 0 -> media.position.seekForward(ms)
                else -> media.position.seekBackward(-ms)
            }
        }
    }
}

/** Shows the subtitles there are: every loaded file, or else the clip's first own track. */
private fun showSubtitles(media: MediaViewModel) {
    val files = media.sidecarSubtitles
    if (files.isNotEmpty()) {
        files.indices.forEach { media.subtitles.setSidecarEnabled(it, true) }
    } else {
        media.subtitleTracks.firstOrNull()?.let { media.subtitles.selectSubtitleTrack(it.id) }
    }
}

private const val PERCENT = 100f
private const val MILLIS_PER_SECOND = 1000
