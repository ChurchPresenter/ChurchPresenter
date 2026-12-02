package org.churchpresenter.app.churchpresenter.remote

/** What a show-control step changes about the media in the Media tab. */
sealed interface MediaChange {
    /** The volume, 0 to 100. */
    data class Volume(val percent: Int) : MediaChange

    /** Mutes, unmutes, or -- null -- the other way. */
    data class Mute(val on: Boolean?) : MediaChange

    /** Shows the subtitles, hides them, or -- null -- the other way. */
    data class Subtitles(val on: Boolean?) : MediaChange

    /** Loops, stops looping, or -- null -- the other way. */
    data class Loop(val on: Boolean?) : MediaChange

    /** To [seconds] in, or -- [relative] -- that many on, or back when negative. */
    data class Seek(val seconds: Double, val relative: Boolean) : MediaChange
}
