package org.churchpresenter.media.utils

import org.junit.jupiter.api.Assumptions.assumeTrue
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * What a row's length is worked out from when nobody has typed one: ffmpeg's own report for a
 * clip, and arithmetic for a slideshow.
 */
class MediaDurationTest {

    private val dir: File = Files.createTempDirectory("cp-media-duration").toFile()

    @AfterTest
    fun cleanUp() {
        dir.deleteRecursively()
    }

    private fun newFile(name: String) = File(dir, name).apply { createNewFile() }

    private val isWindows = System.getProperty("os.name").lowercase().contains("win")

    private val report = """
        Input #0, mov,mp4,m4a,3gp,3g2,mj2, from '/clips/welcome.mp4':
          Metadata:
            major_brand     : isom
          Duration: 00:01:23.45, start: 0.000000, bitrate: 2044 kb/s
          Stream #0:0(und): Video: h264 (avc1 / 0x31637661), yuv420p, 1920x1080
    """.trimIndent()

    @Test
    fun `reads the duration ffmpeg prints`() {
        assertEquals(84, parseFfmpegDuration(report), "1:23.45 occupies 1:24 of a service")
    }

    @Test
    fun `a whole number of seconds is not rounded up`() {
        assertEquals(83, parseFfmpegDuration("  Duration: 00:01:23.00, start: 0.0"))
    }

    @Test
    fun `hours count`() {
        assertEquals(3723, parseFfmpegDuration("  Duration: 01:02:03.00, bitrate: 1 kb/s"))
    }

    @Test
    fun `a stream has no duration to report`() {
        assertNull(parseFfmpegDuration("  Duration: N/A, start: 0.000000, bitrate: N/A"))
        assertNull(parseFfmpegDuration("rtsp://camera.local: Invalid data found"))
    }

    @Test
    fun `nothing at all is not a duration of zero`() {
        assertNull(parseFfmpegDuration(""))
    }

    @Test
    fun `a slideshow is its count times its interval`() {
        assertEquals(100, slideshowSeconds(20, 5f), "20 pictures at 5s")
        assertEquals(45, slideshowSeconds(30, 1.5f))
    }

    @Test
    fun `an empty folder or a nonsense interval has no length`() {
        assertNull(slideshowSeconds(0, 5f))
        assertNull(slideshowSeconds(20, 0f))
        assertNull(slideshowSeconds(20, -1f))
    }

    @Test
    fun `a slideshow always takes some time`() {
        assertEquals(1, slideshowSeconds(1, 0.4f), "never zero -- that would claim it is instant")
    }

    // ── Asking ffmpeg ───────────────────────────────────────────────────────────

    @Test
    fun `a file that is not there has no duration`() {
        assertNull(mediaDurationSeconds(File(dir, "missing.mp4").path, ffmpeg = "ffmpeg"))
        assertNull(mediaDurationSeconds(dir.path, ffmpeg = "ffmpeg"), "a folder is not a clip")
    }

    @Test
    fun `an ffmpeg that cannot be run is not an error, just no duration`() {
        val clip = newFile("clip.mp4")
        assertNull(mediaDurationSeconds(clip.path, ffmpeg = File(dir, "no-such-ffmpeg").path))
    }

    @Test
    fun `reads what the probe prints`() {
        assumeTrue(!isWindows, "needs a shell script to stand in for ffmpeg")
        val clip = newFile("clip.mp4")
        val probe = newFile("ffmpeg").apply {
            writeText(
                "#!/bin/sh\necho 'Input #0, mov, from clip.mp4:'\necho '  Duration: 00:00:04.50, start: 0.0'\nexit 1\n",
            )
            setExecutable(true)
        }

        assertEquals(5, mediaDurationSeconds(clip.path, ffmpeg = probe.path), "4.5s occupies 5s")
    }

    private fun probed(streams: String): MediaProbe {
        assumeTrue(!isWindows, "needs a shell script to stand in for ffmpeg")
        val probe = newFile("ffmpeg").apply {
            writeText("#!/bin/sh\necho '  Duration: 00:00:04.00, start: 0.0'\n$streams\nexit 1\n")
            setExecutable(true)
        }
        return probeMedia(newFile("clip.mp4").path, ffmpeg = probe.path)
    }

    private val video = "echo '  Stream #0:0(und): Video: h264'"

    @Test
    fun `a probe tells whether a clip has sound`() {
        assertEquals(MediaProbe(4, hasSound = true), probed("$video\necho '  Stream #0:1(und): Audio: aac'"))
        assertEquals(MediaProbe(4, hasSound = false), probed(video))
    }

    @Test
    fun `a probe that lists no streams cannot tell`() {
        assertEquals(MediaProbe(4, hasSound = null), probed("true"))
        assertEquals(MediaProbe(), probeMedia(File(dir, "missing.mp4").path, ffmpeg = "ffmpeg"))
    }
}
