package org.churchpresenter.media.viewmodel

import org.churchpresenter.settings.utils.Constants
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.io.path.createTempFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Audio/video transport state. The actual decoding lives in VLC; this holds what the UI shows and
 * what the player is told to do, so the interesting behaviour is the clamping (a seek past the end,
 * a volume above 1.0) and the `seekVersion` counter that tells the player a jump was requested
 * rather than merely reported.
 */
class MediaViewModelTest {

    private fun loaded(url: String = "/media/clip.mp4", type: String = Constants.MEDIA_TYPE_LOCAL) =
        MediaViewModel().also { it.loadMedia(url, type) }

    // ── Loading ─────────────────────────────────────────────────────────────────

    @Test
    fun `a new view model has nothing loaded`() {
        val vm = MediaViewModel()
        assertFalse(vm.isLoaded)
        assertFalse(vm.isPlaying)
        assertEquals("", vm.mediaUrl)
        assertEquals(0L, vm.currentPosition)
    }

    @Test
    fun `loading a file derives the title from its name`() {
        val vm = loaded("/media/Sunday Sermon.mp4")
        assertTrue(vm.isLoaded)
        assertEquals("Sunday Sermon.mp4", vm.mediaTitle, "a non-existent path falls back to the last segment")
        assertFalse(vm.isPlaying, "loading must not autoplay onto the output")
    }

    @Test
    fun `loading a network stream derives the title from the url`() {
        val vm = loaded("https://example.org/live/stream.m3u8", Constants.MEDIA_TYPE_URL)
        assertEquals("stream.m3u8", vm.mediaTitle)
        assertTrue(vm.isLoaded)
    }

    @Test
    fun `a loaded clip remembers what kind of source it came from`() {
        val stream = loaded("https://example.org/live/stream.m3u8", Constants.MEDIA_TYPE_URL)
        assertEquals(Constants.MEDIA_TYPE_URL, stream.mediaType)
        assertEquals(Constants.MEDIA_TYPE_LOCAL, MediaViewModel().mediaType, "a new view model starts on a local file")
    }

    @Test
    fun `loading a blank url leaves nothing loaded`() {
        val vm = loaded("")
        assertFalse(vm.isLoaded, "an empty url must not count as loaded media")
    }

    @Test
    fun `a schedule item keeps its own title rather than deriving one`() {
        val vm = MediaViewModel()
        vm.loadMediaFromSchedule("/media/clip.mp4", "Offering Video", Constants.MEDIA_TYPE_LOCAL)
        assertEquals("Offering Video", vm.mediaTitle, "the operator's chosen title must win")
    }

    @Test
    fun `an audio file is recognised by extension as well as by declared type`() {
        assertTrue(loaded("/media/track.mp3").isAudioFile, "extension alone should be enough")
        assertTrue(loaded("/media/anything", Constants.MEDIA_TYPE_AUDIO).isAudioFile)
        assertFalse(loaded("/media/clip.mp4").isAudioFile)
    }

    @Test
    fun `loading new media resets the previous playback state`() {
        val vm = loaded()
        vm.position.setDuration(60_000)
        vm.play()
        vm.position.seekTo(30_000)

        vm.loadMedia("/media/other.mp4", Constants.MEDIA_TYPE_LOCAL)
        assertFalse(vm.isPlaying, "the previous clip must not keep playing")
        assertEquals(0L, vm.currentPosition, "position must not carry across clips")
        assertEquals(0L, vm.duration)
    }

    @Test
    fun `unloading clears everything`() {
        val vm = loaded()
        vm.position.setDuration(60_000)
        vm.play()

        vm.unload()
        assertFalse(vm.isLoaded)
        assertFalse(vm.isPlaying)
        assertEquals("", vm.mediaUrl)
        assertEquals("", vm.mediaTitle)
        assertEquals(0L, vm.duration)
    }

    // ── Transport ───────────────────────────────────────────────────────────────

    @Test
    fun `play and pause only apply once media is loaded`() {
        val empty = MediaViewModel()
        empty.play()
        empty.togglePlayPause()
        assertFalse(empty.isPlaying, "there is nothing to play")

        val vm = loaded()
        vm.play()
        assertTrue(vm.isPlaying)
        vm.pause()
        assertFalse(vm.isPlaying)
        vm.togglePlayPause()
        assertTrue(vm.isPlaying)
    }

    @Test
    fun `stop rewinds to the start and requests a seek`() {
        val vm = loaded()
        vm.position.setDuration(60_000)
        vm.play()
        vm.position.seekTo(30_000)
        val version = vm.seekVersion

        vm.stop()
        assertFalse(vm.isPlaying)
        assertEquals(0L, vm.currentPosition)
        assertTrue(vm.seekVersion > version, "the player must be told to jump, not just the UI")
    }

    @Test
    fun `finishing stops playback and rewinds`() {
        val vm = loaded()
        vm.position.setDuration(60_000)
        vm.play()
        vm.position.seekTo(59_000)

        vm.markFinished()
        assertTrue(vm.mediaFinished)
        assertFalse(vm.isPlaying)
        assertEquals(0L, vm.currentPosition)

        vm.clearFinished()
        assertFalse(vm.mediaFinished)
    }

    // ── Seeking ─────────────────────────────────────────────────────────────────

    @Test
    fun `seeking forward stops at the end of the clip`() {
        val vm = loaded()
        vm.position.setDuration(10_000)
        vm.position.seekTo(9_000)
        vm.position.seekForward(10_000)
        assertEquals(10_000L, vm.currentPosition, "must not seek past the end")
    }

    @Test
    fun `seeking backward stops at zero`() {
        val vm = loaded()
        vm.position.setDuration(10_000)
        vm.position.seekTo(2_000)
        vm.position.seekBackward(10_000)
        assertEquals(0L, vm.currentPosition, "must not seek to a negative position")
    }

    @Test
    fun `seeking forward before the duration is known does nothing`() {
        // VLC reports duration asynchronously; until then there is no end to clamp against.
        val vm = loaded()
        vm.position.seekForward(5_000)
        assertEquals(0L, vm.currentPosition)
    }

    @Test
    fun `seekTo clamps into the clip`() {
        val vm = loaded()
        vm.position.setDuration(10_000)
        vm.position.seekTo(99_000)
        assertEquals(10_000L, vm.currentPosition)
        vm.position.seekTo(-5_000)
        assertEquals(0L, vm.currentPosition)
    }

    @Test
    fun `every seek bumps the version but a reported position does not`() {
        val vm = loaded()
        vm.position.setDuration(60_000)
        val start = vm.seekVersion

        vm.position.seekTo(1_000)
        vm.position.seekForward(1_000)
        vm.position.seekBackward(500)
        assertEquals(start + 3, vm.seekVersion)

        vm.position.setCurrentPosition(42_000)
        assertEquals(start + 3, vm.seekVersion, "a progress report must not be mistaken for a seek")
        assertEquals(42_000L, vm.currentPosition)
    }

    // ── Volume ──────────────────────────────────────────────────────────────────

    @Test
    fun `volume is clamped to the valid range`() {
        val vm = loaded()
        vm.audio.setVolume(2.5f)
        assertEquals(1f, vm.volume)
        vm.audio.setVolume(-1f)
        assertEquals(0f, vm.volume)
    }

    @Test
    fun `raising the volume while muted unmutes`() {
        val vm = loaded()
        vm.audio.toggleMute()
        assertTrue(vm.isMuted)

        vm.audio.setVolume(0.5f)
        assertFalse(vm.isMuted, "reaching for the slider means the operator wants to hear it")
        assertEquals(0.5f, vm.volume)
    }

    @Test
    fun `setting the volume to zero while muted stays muted`() {
        val vm = loaded()
        vm.audio.toggleMute()
        vm.audio.setVolume(0f)
        assertTrue(vm.isMuted)
    }

    @Test
    fun `muting silences the effective volume without losing the setting`() {
        val vm = loaded()
        vm.audio.setVolume(0.8f)
        assertEquals(0.8f, vm.effectiveVolume)

        vm.audio.toggleMute()
        assertEquals(0f, vm.effectiveVolume, "muted output is silent")
        assertEquals(0.8f, vm.volume, "the remembered level must survive the mute")

        vm.audio.toggleMute()
        assertEquals(0.8f, vm.effectiveVolume, "unmuting restores the previous level")
    }

    // ── Looping ─────────────────────────────────────────────────────────────────

    private fun playing(): MediaViewModel = loaded().also {
        it.position.setDuration(60_000)
        it.play()
    }

    @Test
    fun `looping is off until it is armed`() {
        val vm = playing()
        assertFalse(vm.isLooping)
        vm.markFinished()
        assertTrue(vm.mediaFinished, "without looping the end of the file clears the output")
    }

    @Test
    fun `a loop restarts the clip instead of finishing it`() {
        val vm = playing()
        vm.looping.toggleLooping()
        val restarts = vm.loopRestartVersion
        vm.position.seekTo(59_000)

        vm.markFinished()
        assertFalse(vm.mediaFinished, "a loop must not clear the output")
        assertTrue(vm.isPlaying, "the clip keeps playing across a loop")
        assertEquals(0L, vm.currentPosition)
        assertTrue(vm.loopRestartVersion > restarts, "the player must be told to start over")
        assertEquals(1, vm.loopsPlayed)
    }

    @Test
    fun `a loop count of zero repeats forever`() {
        val vm = playing()
        vm.looping.toggleLooping()
        vm.looping.setLoopCount(0)
        repeat(20) { vm.markFinished() }
        assertFalse(vm.mediaFinished, "zero means forever, not zero repeats")
        assertTrue(vm.isPlaying)
    }

    @Test
    fun `a finite loop count plays that many repeats and then finishes`() {
        val vm = playing()
        vm.looping.toggleLooping()
        vm.looping.setLoopCount(2)

        vm.markFinished()
        assertEquals(1, vm.loopsPlayed)
        assertFalse(vm.mediaFinished)

        vm.markFinished()
        assertEquals(2, vm.loopsPlayed)
        assertFalse(vm.mediaFinished, "the second repeat is still owed")

        vm.markFinished()
        assertTrue(vm.mediaFinished, "three plays in total, then the output clears")
        assertFalse(vm.isPlaying)
        assertEquals(0, vm.loopsPlayed, "the tally resets for the next play")
    }

    // One decoder reports the end of a file and the rest mirror it -- SoftwareVideoPlayer's
    // `reportsPlaybackEnd` is what enforces that -- so a repeat cannot be spent twice over by
    // two players seeing the same end. Within one play the tally below is the guard.
    @Test
    fun `the same end of file reported twice only clears the output once`() {
        val vm = playing()
        vm.position.seekTo(59_000)
        val version = vm.seekVersion

        vm.markFinished()
        val afterFirst = vm.seekVersion
        assertTrue(afterFirst > version, "the first end rewinds the player")

        vm.markFinished()
        assertEquals(afterFirst, vm.seekVersion, "a repeat of the same end is not another end")
    }

    @Test
    fun `playing again after the file finished is not taken for a repeated event`() {
        val vm = playing()
        vm.markFinished()
        assertTrue(vm.mediaFinished)
        vm.clearFinished()

        vm.play()
        vm.markFinished()
        assertTrue(vm.mediaFinished, "the second play ends on its own account")
    }

    @Test
    fun `disarming looping lets the next end finish the media`() {
        val vm = playing()
        vm.looping.toggleLooping()
        vm.markFinished()
        assertFalse(vm.mediaFinished)

        vm.looping.toggleLooping()
        assertFalse(vm.isLooping)
        vm.markFinished()
        assertTrue(vm.mediaFinished)
    }

    @Test
    fun `arming looping again starts the tally over`() {
        val vm = playing()
        vm.looping.toggleLooping()
        vm.looping.setLoopCount(5)
        vm.markFinished()
        assertEquals(1, vm.loopsPlayed)

        vm.looping.toggleLooping()
        vm.looping.toggleLooping()
        assertEquals(0, vm.loopsPlayed, "re-arming must not carry the old tally over")
    }

    @Test
    fun `changing the loop count starts the tally over`() {
        val vm = playing()
        vm.looping.toggleLooping()
        vm.looping.setLoopCount(5)
        vm.markFinished()
        assertEquals(1, vm.loopsPlayed)

        vm.looping.setLoopCount(2)
        assertEquals(0, vm.loopsPlayed, "a new count counts from this play, not the last one")
    }

    @Test
    fun `a negative loop count is treated as forever`() {
        val vm = MediaViewModel()
        vm.looping.setLoopCount(-3)
        assertEquals(0, vm.loopCount)
    }

    @Test
    fun `stopping clears the repeats already played`() {
        val vm = playing()
        vm.looping.toggleLooping()
        vm.looping.setLoopCount(3)
        vm.markFinished()
        assertEquals(1, vm.loopsPlayed)

        vm.stop()
        assertEquals(0, vm.loopsPlayed)
        assertTrue(vm.isLooping, "stopping is not disarming")
    }

    @Test
    fun `loading other media clears the repeats but keeps the loop armed`() {
        val vm = playing()
        vm.looping.toggleLooping()
        vm.looping.setLoopCount(3)
        vm.markFinished()

        vm.loadMedia("/media/next.mp4", Constants.MEDIA_TYPE_LOCAL)
        assertEquals(0, vm.loopsPlayed)
        assertTrue(vm.isLooping, "the operator armed the loop, not the file")
        assertEquals(3, vm.loopCount)
    }

    @Test
    fun `unloading clears the repeats already played`() {
        val vm = playing()
        vm.looping.toggleLooping()
        vm.markFinished()

        vm.unload()
        assertEquals(0, vm.loopsPlayed)
    }

    // ── Time formatting ─────────────────────────────────────────────────────────

    @Test
    fun `times under an hour omit the hour field`() {
        val vm = MediaViewModel()
        assertEquals("0:00", formatMediaTime(0))
        assertEquals("0:05", formatMediaTime(5_000))
        assertEquals("1:05", formatMediaTime(65_000))
        assertEquals("59:59", formatMediaTime(3_599_000))
    }

    @Test
    fun `times of an hour or more include it, zero-padded`() {
        val vm = MediaViewModel()
        assertEquals("1:00:00", formatMediaTime(3_600_000))
        assertEquals("1:02:03", formatMediaTime(3_723_000))
        assertEquals("10:00:00", formatMediaTime(36_000_000))
    }

    @Test
    fun `sub-second remainders are truncated, not rounded up`() {
        val vm = MediaViewModel()
        assertEquals("0:01", formatMediaTime(1_999), "1.999s is still in its first second")
    }

    // ── A cue's play request ────────────────────────────────────────────────────

    @Test
    fun `a request for a clip not yet loaded waits for it`() {
        val vm = MediaViewModel()
        vm.cue.requestPlayback(plays = 1, url = "/media/clip.mp4")
        assertFalse(vm.isPlaying, "nothing to play yet")

        vm.loadMediaFromSchedule("/media/clip.mp4", "Clip", Constants.MEDIA_TYPE_LOCAL)

        assertTrue(vm.isPlaying)
        assertFalse(vm.isLooping, "once is once")
        assertEquals(0, vm.loopCount)
    }

    @Test
    fun `a request for one clip does not start another`() {
        val vm = loaded("/media/last-week.mp4")
        vm.cue.requestPlayback(plays = 1, url = "/media/this-week.mp4")
        assertFalse(vm.isPlaying, "last week's clip was loaded, not the one asked for")

        vm.loadMediaFromSchedule("/media/this-week.mp4", "Clip", Constants.MEDIA_TYPE_LOCAL)

        assertTrue(vm.isPlaying)
    }

    @Test
    fun `a request on a loaded clip plays it at once and tells the app`() {
        val started = mutableListOf<Pair<String, String>>()
        val vm = loaded("/media/clip.mp4")
        vm.onCuePlaybackStarted = { url, type -> started.add(url to type) }

        vm.cue.requestPlayback(plays = 3, url = "/media/clip.mp4")

        assertTrue(vm.isPlaying)
        assertTrue(vm.isLooping)
        assertEquals(2, vm.loopCount, "three plays is the first plus two repeats")
        assertEquals(listOf("/media/clip.mp4" to Constants.MEDIA_TYPE_LOCAL), started)
    }

    @Test
    fun `zero plays loops until something else goes live`() {
        val vm = loaded("/media/clip.mp4")

        vm.cue.requestPlayback(plays = 0, url = "/media/clip.mp4")

        assertTrue(vm.isLooping)
        assertEquals(0, vm.loopCount, "no count means for ever")
    }

    @Test
    fun `a request is spent once carried out`() {
        val vm = loaded("/media/clip.mp4")
        vm.cue.requestPlayback(plays = 1, url = "/media/clip.mp4")
        vm.pause()

        vm.loadMediaFromSchedule("/media/clip.mp4", "Clip", Constants.MEDIA_TYPE_LOCAL)

        assertFalse(vm.isPlaying, "reloading the same clip by hand must not replay the cue")
    }

    // ── Subtitles ───────────────────────────────────────────────────────────────

    private val english = SubtitleTrack(id = 3, name = "English")
    private val spanish = SubtitleTrack(id = 4, name = "Spanish")

    @Test
    fun `nothing is chosen before the player has listed the tracks`() {
        val vm = loaded()
        assertEquals("", vm.subtitleUrl)
        assertTrue(vm.subtitleTracks.isEmpty())
        assertEquals(MediaViewModel.SUBTITLES_UNDECIDED, vm.selectedSubtitleTrack)
    }

    @Test
    fun `embedded tracks start hidden`() {
        val vm = loaded()

        vm.subtitles.setSubtitleTracks(listOf(english, spanish))

        assertEquals(listOf(english, spanish), vm.subtitleTracks)
        assertEquals(MediaViewModel.SUBTITLES_OFF, vm.selectedSubtitleTrack)
    }

    /** A track VLC carries inside the clip shows, and lights the Subtitles key, with no file loaded. */
    @Test
    fun `picking an embedded track shows subtitles`() {
        val vm = loaded()
        vm.subtitles.setSubtitleTracks(listOf(english, spanish))
        assertFalse(vm.subtitlesVisible)

        vm.subtitles.selectSubtitleTrack(english.id)

        assertTrue(vm.subtitlesVisible)
        assertFalse(vm.subtitles.appDrawsSubtitles, "VLC draws an embedded track, not the app")
    }

    @Test
    fun `a subtitle file the operator chose is shown once VLC lists it`() {
        val vm = loaded()
        vm.subtitles.setSubtitleFile("/media/en.srt")

        vm.subtitles.setSubtitleTracks(listOf(english, spanish))

        assertEquals("/media/en.srt", vm.subtitleUrl)
        assertEquals(spanish.id, vm.selectedSubtitleTrack, "the file is the last track VLC adds")
    }

    @Test
    fun `a file whose track never appears leaves subtitles off`() {
        val vm = loaded()
        vm.subtitles.setSubtitleFile("/media/broken.srt")

        vm.subtitles.setSubtitleTracks(emptyList())

        assertEquals(MediaViewModel.SUBTITLES_OFF, vm.selectedSubtitleTrack)
    }

    @Test
    fun `a track the operator picked survives the list being reported again`() {
        val vm = loaded()
        vm.subtitles.setSubtitleTracks(listOf(english, spanish))
        vm.subtitles.selectSubtitleTrack(english.id)

        vm.subtitles.setSubtitleTracks(listOf(english, spanish))

        assertEquals(english.id, vm.selectedSubtitleTrack)
    }

    @Test
    fun `turning subtitles off survives the list being reported again`() {
        val vm = loaded()
        vm.subtitles.setSubtitleFile("/media/en.srt")
        vm.subtitles.setSubtitleTracks(listOf(english))
        vm.subtitles.selectSubtitleTrack(MediaViewModel.SUBTITLES_OFF)

        vm.subtitles.setSubtitleTracks(listOf(english))

        assertEquals(MediaViewModel.SUBTITLES_OFF, vm.selectedSubtitleTrack)
    }

    @Test
    fun `a chosen track that has gone from the list falls back to off`() {
        val vm = loaded()
        vm.subtitles.setSubtitleTracks(listOf(english, spanish))
        vm.subtitles.selectSubtitleTrack(spanish.id)

        vm.subtitles.setSubtitleTracks(listOf(english))

        assertEquals(MediaViewModel.SUBTITLES_OFF, vm.selectedSubtitleTrack)
    }

    @Test
    fun `choosing another subtitle file forgets the old tracks and the old choice`() {
        val vm = loaded()
        vm.subtitles.setSubtitleFile("/media/en.srt")
        vm.subtitles.setSubtitleTracks(listOf(english))

        vm.subtitles.setSubtitleFile("/media/es.srt")

        assertEquals("/media/es.srt", vm.subtitleUrl)
        assertTrue(vm.subtitleTracks.isEmpty())
        assertEquals(MediaViewModel.SUBTITLES_UNDECIDED, vm.selectedSubtitleTrack)
    }

    @Test
    fun `loading other media drops the subtitle file`() {
        val vm = loaded()
        vm.subtitles.setSubtitleFile("/media/en.srt")
        vm.subtitles.setSubtitleTracks(listOf(english))

        vm.loadMedia("/media/other.mp4", Constants.MEDIA_TYPE_LOCAL)

        assertEquals("", vm.subtitleUrl)
        assertTrue(vm.subtitleTracks.isEmpty())
        assertEquals(MediaViewModel.SUBTITLES_UNDECIDED, vm.selectedSubtitleTrack)
    }

    @Test
    fun `a schedule item brings its subtitle file with it`() {
        val vm = MediaViewModel()

        vm.loadMediaFromSchedule("/media/clip.mp4", "Clip", Constants.MEDIA_TYPE_LOCAL, "/media/en.srt")

        assertEquals("/media/en.srt", vm.subtitleUrl)
    }

    @Test
    fun `a schedule item without one clears the previous subtitle file`() {
        val vm = loaded()
        vm.subtitles.setSubtitleFile("/media/en.srt")

        vm.loadMediaFromSchedule("/media/clip.mp4", "Clip", Constants.MEDIA_TYPE_LOCAL)

        assertEquals("", vm.subtitleUrl)
    }

    @Test
    fun `unloading clears the subtitles`() {
        val vm = loaded()
        vm.subtitles.setSubtitleFile("/media/en.srt")
        vm.subtitles.setSubtitleTracks(listOf(english))

        vm.unload()

        assertEquals("", vm.subtitleUrl)
        assertTrue(vm.subtitleTracks.isEmpty())
        assertEquals(MediaViewModel.SUBTITLES_UNDECIDED, vm.selectedSubtitleTrack)
    }

    // ── App-rendered cues (SRT/WebVTT) ───────────────────────────────────────────

    private fun srtFile(): String {
        val file = createTempFile(suffix = ".srt").toFile()
        file.writeText("1\n00:00:01,000 --> 00:00:04,000\nHello there\n")
        file.deleteOnExit()
        return file.absolutePath
    }

    @Test
    fun `an srt file is parsed into cues the app renders itself`() {
        val vm = loaded()

        vm.subtitles.setSubtitleFile(srtFile())

        assertEquals(
            listOf(1_000L to 4_000L),
            vm.sidecarSubtitles.single().cues.map { it.startMs to it.endMs },
        )
        assertTrue(vm.appDrawsSubtitles)
    }

    @Test
    fun `an unparsed subtitle format leaves no app-rendered cues`() {
        val vm = loaded()

        vm.subtitles.setSubtitleFile("/media/en.ass")

        assertTrue(vm.sidecarSubtitles.isEmpty(), "VLC renders this format directly; the app draws nothing")
        assertEquals("/media/en.ass", vm.subtitleUrl, "and VLC is handed the file instead")
    }

    @Test
    fun `clearing the subtitle file clears its cues too`() {
        val vm = loaded()
        vm.subtitles.setSubtitleFile(srtFile())

        vm.subtitles.setSubtitleFile("")

        assertTrue(vm.sidecarSubtitles.isEmpty())
    }

    @Test
    fun `the active cue follows the current playback position`() {
        val vm = loaded()
        vm.subtitles.setSubtitleFile(srtFile())

        vm.position.setCurrentPosition(2_000L) // inside the cue's 1_000..4_000 window
        assertEquals(listOf("Hello there"), vm.subtitles.activeSubtitleCues(ANY_OUTPUT).map { it.text })

        vm.position.setCurrentPosition(0L) // before the cue starts
        assertTrue(vm.subtitles.activeSubtitleCues(ANY_OUTPUT).isEmpty())
    }

    @Test
    fun `turning subtitles off stops the app drawing its own file`() {
        val vm = loaded()
        vm.subtitles.setSubtitleFile(srtFile())
        vm.position.setCurrentPosition(2_000L)
        assertTrue(vm.subtitlesVisible)

        vm.subtitles.turnSubtitlesOff()

        assertTrue(vm.subtitles.activeSubtitleCues(ANY_OUTPUT).isEmpty(), "Off has to reach the app-drawn path too")
        assertFalse(vm.subtitlesVisible)
    }

    @Test
    fun `a subtitle file switched off darkens the Subtitles key, and switched back on lights it`() {
        val vm = loaded()
        vm.subtitles.setSubtitleFile(srtFile())

        vm.subtitles.setSidecarEnabled(0, false)
        assertFalse(vm.subtitlesVisible, "a file loaded but off shows nothing")
        assertTrue(vm.subtitles.appDrawsSubtitles, "still loaded, so VLC must still draw none of its own")

        vm.subtitles.setSidecarEnabled(0, true)
        assertTrue(vm.subtitlesVisible)
    }

    // ── Several files at once, and which output each goes to ─────────────────────

    @Test
    fun `a second file is added rather than replacing the first`() {
        val vm = loaded()
        vm.subtitles.addSubtitleFile(srtFile())
        vm.subtitles.addSubtitleFile(srtFile())

        assertEquals(2, vm.sidecarSubtitles.size)
    }

    @Test
    fun `the same file is not loaded twice`() {
        val vm = loaded()
        val path = srtFile()

        vm.subtitles.addSubtitleFile(path)
        vm.subtitles.addSubtitleFile(path)

        assertEquals(1, vm.sidecarSubtitles.size, "the sibling scan and a hand pick can name the same file")
    }

    @Test
    fun `an unrouted track is drawn on every output`() {
        val vm = loaded()
        vm.subtitles.setSubtitleFile(srtFile())
        vm.position.setCurrentPosition(2_000L)

        assertEquals(1, vm.subtitles.activeSubtitleCues("sanctuary").size)
        assertEquals(1, vm.subtitles.activeSubtitleCues("lobby").size)
    }

    @Test
    fun `a routed track is drawn only on the outputs it names`() {
        val vm = loaded()
        vm.subtitles.addSubtitleFile(srtFile())
        vm.subtitles.setSidecarOutputs(0, setOf("sanctuary"))
        vm.position.setCurrentPosition(2_000L)

        assertEquals(1, vm.subtitles.activeSubtitleCues("sanctuary").size)
        assertTrue(vm.subtitles.activeSubtitleCues("lobby").isEmpty())
    }

    @Test
    fun `two tracks routed to one output stack in load order`() {
        val vm = loaded()
        val first = srtFile()
        val second = createTempFile(suffix = ".srt").toFile().apply {
            writeText("1\n00:00:01,000 --> 00:00:04,000\nHola\n")
            deleteOnExit()
        }.absolutePath
        vm.subtitles.addSubtitleFile(first)
        vm.subtitles.addSubtitleFile(second)
        vm.subtitles.setSidecarOutputs(0, setOf("sanctuary"))
        vm.subtitles.setSidecarOutputs(1, setOf("sanctuary"))
        vm.position.setCurrentPosition(2_000L)

        // Bilingual: one output drawing both, in the order they were loaded.
        assertEquals(listOf("Hello there", "Hola"), vm.subtitles.activeSubtitleCues("sanctuary").map { it.text })
    }

    @Test
    fun `a track that is switched off is drawn nowhere`() {
        val vm = loaded()
        vm.subtitles.setSubtitleFile(srtFile())
        vm.position.setCurrentPosition(2_000L)

        vm.subtitles.setSidecarEnabled(0, false)

        assertTrue(vm.subtitles.activeSubtitleCues(ANY_OUTPUT).isEmpty())
    }

    // ── Subtitles sitting beside the video ───────────────────────────────────────

    @Test
    fun `a subtitle named after the video is picked up with it`() {
        val folder = createTempDirectory().toFile().apply { deleteOnExit() }
        val video = File(folder, "sermon.mp4").apply {
            writeText("x")
            deleteOnExit()
        }
        File(folder, "sermon.srt").apply {
            writeText(CUE_TEXT)
            deleteOnExit()
        }
        val vm = MediaViewModel { url, apply -> apply(readSiblingSubtitles(url)) }

        vm.loadMedia(video.absolutePath, Constants.MEDIA_TYPE_LOCAL)

        assertEquals(listOf("sermon.srt"), vm.sidecarSubtitles.map { it.name })
    }

    @Test
    fun `language-suffixed subtitles are picked up in name order`() {
        val folder = createTempDirectory().toFile().apply { deleteOnExit() }
        val video = File(folder, "sermon.mp4").apply {
            writeText("x")
            deleteOnExit()
        }
        File(folder, "sermon.es.srt").apply {
            writeText(CUE_TEXT)
            deleteOnExit()
        }
        File(folder, "sermon.en.srt").apply {
            writeText(CUE_TEXT)
            deleteOnExit()
        }
        val vm = MediaViewModel { url, apply -> apply(readSiblingSubtitles(url)) }

        vm.loadMedia(video.absolutePath, Constants.MEDIA_TYPE_LOCAL)

        assertEquals(listOf("sermon.en.srt", "sermon.es.srt"), vm.sidecarSubtitles.map { it.name })
    }

    @Test
    fun `subtitles found for a clip already replaced are dropped`() {
        val folder = createTempDirectory().toFile().apply { deleteOnExit() }
        val video = File(folder, "sermon.mp4").apply {
            writeText("x")
            deleteOnExit()
        }
        File(folder, "sermon.srt").apply {
            writeText(CUE_TEXT)
            deleteOnExit()
        }
        val pending = mutableListOf<() -> Unit>()
        val vm = MediaViewModel { url, apply -> pending += { apply(readSiblingSubtitles(url)) } }

        vm.loadMedia(video.absolutePath, Constants.MEDIA_TYPE_LOCAL)
        vm.loadMedia(File(folder, "other.mp4").absolutePath, Constants.MEDIA_TYPE_LOCAL)
        pending.forEach { it() }

        assertEquals(emptyList(), vm.sidecarSubtitles.map { it.name })
    }

    @Test
    fun `a subtitle for a different video is left alone`() {
        val folder = createTempDirectory().toFile().apply { deleteOnExit() }
        val video = File(folder, "sermon.mp4").apply {
            writeText("x")
            deleteOnExit()
        }
        File(folder, "announcements.srt").apply {
            writeText(CUE_TEXT)
            deleteOnExit()
        }
        // Two dotted parts past the stem is somebody else's naming scheme, not a language tag.
        File(folder, "sermon.en.draft.srt").apply {
            writeText(CUE_TEXT)
            deleteOnExit()
        }
        val vm = MediaViewModel()

        vm.loadMedia(video.absolutePath, Constants.MEDIA_TYPE_LOCAL)

        assertTrue(vm.sidecarSubtitles.isEmpty())
    }

    @Test
    fun `a stream has no folder to scan and loads without one`() {
        val vm = MediaViewModel()

        vm.loadMedia("http://example.test/live.m3u8", Constants.MEDIA_TYPE_LOCAL)

        assertTrue(vm.sidecarSubtitles.isEmpty())
    }

    private companion object {
        /** Routing is off in most of these, and an unrouted track shows on whatever is asked. */
        const val ANY_OUTPUT = "default"
        const val CUE_TEXT = "1\n00:00:01,000 --> 00:00:04,000\nHello there\n"
    }
}
