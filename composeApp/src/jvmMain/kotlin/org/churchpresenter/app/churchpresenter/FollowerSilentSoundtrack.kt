package org.churchpresenter.app.churchpresenter

import org.churchpresenter.slides.SoundtrackOutput

/**
 * [inner] that will not start playing while [following]: the music belongs in the primary's room,
 * and a follower opening the same folder must not play it a second time.
 */
internal class FollowerSilentSoundtrack(
    private val inner: SoundtrackOutput,
    private val following: () -> Boolean,
) : SoundtrackOutput by inner {
    override fun play(fadeMs: Int) {
        if (!following()) inner.play(fadeMs)
    }
}
