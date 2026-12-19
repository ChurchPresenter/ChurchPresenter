package org.churchpresenter.core.models.songs

import org.churchpresenter.core.models.camera.CameraDeviceRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * A song's own background, through the `.song` header both ways.
 *
 * The background travels with the song file, so a key the writer emits and the reader ignores means
 * a church's chosen background quietly reverts the next time the song is opened.
 */
class SongBackgroundFormatTest {

    private val parser = SongFileParser()

    private fun parse(header: String): SongItem? = parser.parseSongContent(
        """
        ---
        $header
        ---

        [Primary]
        title: Amazing Grace

        Amazing grace how sweet the sound
        """.trimIndent(),
    )

    // ── Reading ─────────────────────────────────────────────────────────────────

    @Test
    fun `a song with no background keys inherits`() {
        val song = parse("author: John Newton")

        assertFalse(song!!.background.isCustom)
        assertFalse(song.lowerThirdBackground.isCustom)
        assertEquals(SongBackgroundType.INHERIT, song.background.type)
    }

    @Test
    fun `a colour background is read with its dim and blur`() {
        val song = parse(
            """
            background: color
            background-color: #0d1b2a
            background-dim: 45
            background-blur: 6
            """.trimIndent(),
        )

        assertEquals(SongBackgroundType.COLOR, song!!.background.type)
        assertEquals("#0d1b2a", song.background.color)
        assertEquals(45, song.background.dim)
        assertEquals(6, song.background.blur)
    }

    @Test
    fun `a gradient carries both ends`() {
        val song = parse(
            """
            background: gradient
            background-color: #3b1408
            background-color-end: #7a2c10
            """.trimIndent(),
        )

        assertEquals(SongBackgroundType.GRADIENT, song!!.background.type)
        assertEquals("#3b1408", song.background.color)
        assertEquals("#7a2c10", song.background.colorEnd)
    }

    @Test
    fun `an image path survives the colon in a Windows drive letter`() {
        val song = parse(
            """
            background: image
            background-image: C:\backgrounds\dawn.jpg
            """.trimIndent(),
        )

        assertEquals(SongBackgroundType.IMAGE, song!!.background.type)
        assertEquals("""C:\backgrounds\dawn.jpg""", song.background.image)
        assertEquals("""C:\backgrounds\dawn.jpg""", song.background.mediaPath)
    }

    @Test
    fun `a video names its own path`() {
        val song = parse(
            """
            background: video
            background-video: /media/loop.mp4
            """.trimIndent(),
        )

        assertEquals(SongBackgroundType.VIDEO, song!!.background.type)
        assertEquals("/media/loop.mp4", song.background.mediaPath)
    }

    @Test
    fun `the lower third keeps its own background`() {
        val song = parse(
            """
            background: color
            background-color: #000000
            lower-third-background: color
            lower-third-background-color: #2a1130
            lower-third-background-dim: 30
            """.trimIndent(),
        )

        assertEquals("#000000", song!!.background.color)
        assertEquals("#2a1130", song.lowerThirdBackground.color)
        assertEquals(30, song.lowerThirdBackground.dim)
        assertEquals(0, song.background.dim)
    }

    @Test
    fun `a type this build does not know is read as inheriting`() {
        val song = parse(
            """
            background: hologram
            background-color: #ff0000
            """.trimIndent(),
        )

        assertFalse(song!!.background.isCustom)
    }

    @Test
    fun `dim and blur are clamped to their ranges`() {
        val song = parse(
            """
            background: color
            background-dim: 400
            background-blur: 900
            """.trimIndent(),
        )

        assertEquals(100, song!!.background.dim)
        assertEquals(SONG_BACKGROUND_MAX_BLUR, song.background.blur)
    }

    @Test
    fun `a non-numeric dim falls back to none rather than failing the parse`() {
        val song = parse(
            """
            background: color
            background-dim: quite a lot
            """.trimIndent(),
        )

        assertEquals(0, song!!.background.dim)
    }

    @Test
    fun `a blank colour falls back to black`() {
        val song = parse(
            """
            background: color
            background-color:
            """.trimIndent(),
        )

        assertEquals("#000000", song!!.background.color)
    }

    // ── Writing ─────────────────────────────────────────────────────────────────

    private fun written(song: SongItem): String {
        val file = kotlin.io.path.createTempDirectory("song-bg").resolve("song.song")
        parser.writeSongFile(song, file.toString())
        return file.toFile().readText()
    }

    private fun blank() = SongItem(number = "1", title = "Amazing Grace", lyrics = listOf("Amazing grace"))

    @Test
    fun `a song that inherits writes no background keys at all`() {
        val text = written(blank())

        assertFalse(text.contains("background"))
    }

    @Test
    fun `a background alone is enough to open a header`() {
        val text = written(blank().copy(background = SongBackground(type = SongBackgroundType.COLOR)))

        assertTrue(text.startsWith("---"))
        assertTrue(text.contains("background: color"))
    }

    @Test
    fun `only the keys the chosen type uses are written`() {
        val text = written(
            blank().copy(
                background = SongBackground(
                    type = SongBackgroundType.IMAGE,
                    image = "/pics/dawn.jpg",
                    video = "/never/written.mp4",
                    color = "#123456",
                ),
            ),
        )

        assertTrue(text.contains("background-image: /pics/dawn.jpg"))
        assertFalse(text.contains("background-video"))
        assertFalse(text.contains("background-color"))
    }

    @Test
    fun `dim and blur are only written when they are set`() {
        val text = written(blank().copy(background = SongBackground(type = SongBackgroundType.COLOR)))

        assertFalse(text.contains("background-dim"))
        assertFalse(text.contains("background-blur"))
    }

    /**
     * Opacity was in [SongBackground] but in neither [songBackgroundKeys] nor
     * [songBackgroundFields], so a song's background opacity silently reverted to full on every
     * reload. It is written like dim and blur — only when it is set to something.
     */
    @Test
    fun `a full opacity is not written, and anything less is`() {
        val full = written(blank().copy(background = SongBackground(type = SongBackgroundType.COLOR)))
        val faded = written(
            blank().copy(background = SongBackground(type = SongBackgroundType.COLOR, opacity = 55)),
        )

        assertFalse(full.contains("background-opacity"))
        assertTrue(faded.contains("background-opacity: 55"))
    }

    @Test
    fun `an opacity out of range is clamped, and a non-numeric one falls back to full`() {
        val over = songBackgroundFrom(
            mapOf("background" to "color", "background-opacity" to "180"),
            SONG_BACKGROUND_PREFIX,
        )
        val junk = songBackgroundFrom(
            mapOf("background" to "color", "background-opacity" to "half"),
            SONG_BACKGROUND_PREFIX,
        )

        assertEquals(SONG_BACKGROUND_FULL_OPACITY, over.opacity)
        assertEquals(SONG_BACKGROUND_FULL_OPACITY, junk.opacity)
    }

    // ── A camera ────────────────────────────────────────────────────────────────

    @Test
    fun `a camera records its device and reads it back whole`() {
        val camera = SongBackground(
            type = SongBackgroundType.CAMERA,
            camera = CameraDeviceRef(
                devicePath = "decklink://1",
                deviceName = "DeckLink Mini Recorder",
                videoFormat = "1920x1080@30",
                videoConnection = 4,
                isDeckLink = true,
                deckLinkIndex = 1,
            ),
        )

        val reread = parser.parseSongContent(written(blank().copy(background = camera)))

        assertEquals(camera, reread?.background)
    }

    /**
     * A device path holds colons, slashes and sometimes an `=`; the header splits on the first
     * colon only, so the rest of the value has to survive intact.
     */
    @Test
    fun `a device path full of punctuation survives the round trip`() {
        val camera = SongBackground(
            type = SongBackgroundType.CAMERA,
            camera = CameraDeviceRef(devicePath = "dshow://:dshow-vdev=Logitech HD", deviceName = "Logitech HD"),
        )

        val reread = parser.parseSongContent(written(blank().copy(background = camera)))

        assertEquals("dshow://:dshow-vdev=Logitech HD", reread?.background?.camera?.devicePath)
    }

    @Test
    fun `a camera writes no colour, picture or clip`() {
        val text = written(
            blank().copy(
                background = SongBackground(
                    type = SongBackgroundType.CAMERA,
                    camera = CameraDeviceRef(devicePath = "avfoundation://0", deviceName = "FaceTime HD"),
                    image = "/never/written.jpg",
                    video = "/never/written.mp4",
                ),
            ),
        )

        assertTrue(text.contains("background-camera-device-path: avfoundation://0"))
        assertFalse(text.contains("background-image"))
        assertFalse(text.contains("background-video"))
        assertFalse(text.contains("background-color"))
    }

    /**
     * The optional device fields are written only when they are set, and every one of them reads
     * back at its own default — which is what keeps the capture key identical across a save and a
     * reload, and so keeps one device to one capture.
     */
    @Test
    fun `an ordinary camera writes only its path and name`() {
        val camera = SongBackground(
            type = SongBackgroundType.CAMERA,
            camera = CameraDeviceRef(devicePath = "avfoundation://0", deviceName = "FaceTime HD"),
        )

        val text = written(blank().copy(background = camera))

        assertFalse(text.contains("background-camera-format"))
        assertFalse(text.contains("background-camera-connection"))
        assertFalse(text.contains("background-camera-decklink"))
        assertEquals(camera, parser.parseSongContent(text)?.background)
    }

    @Test
    fun `a camera has no media path but is still an override`() {
        val camera = SongBackground(
            type = SongBackgroundType.CAMERA,
            camera = CameraDeviceRef(devicePath = "avfoundation://0"),
        )

        assertEquals("", camera.mediaPath, "mediaPath is a file, and a camera has none")
        assertTrue(camera.isCustom)
    }

    @Test
    fun `every field of both backgrounds survives the round trip`() {
        val original = blank().copy(
            author = "John Newton",
            background = SongBackground(
                type = SongBackgroundType.GRADIENT,
                color = "#131a3a",
                colorEnd = "#3a2352",
                dim = 25,
                blur = 3,
                opacity = 70,
            ),
            lowerThirdBackground = SongBackground(
                type = SongBackgroundType.VIDEO,
                video = "/media/loop.mp4",
                dim = 65,
                blur = 12,
                opacity = 40,
            ),
        )

        val reread = parser.parseSongContent(written(original))

        assertEquals(original.background, reread?.background)
        assertEquals(original.lowerThirdBackground, reread?.lowerThirdBackground)
    }

    @Test
    fun `a video background writes its clip and a colour writes its colour`() {
        val video = written(
            blank().copy(background = SongBackground(type = SongBackgroundType.VIDEO, video = "/media/loop.mp4")),
        )
        val colour = written(
            blank().copy(background = SongBackground(type = SongBackgroundType.COLOR, color = "#0d1b2a")),
        )

        assertTrue(video.contains("background-video: /media/loop.mp4"))
        assertTrue(colour.contains("background-color: #0d1b2a"))
    }

    @Test
    fun `mediaPath is empty for the types that have no file`() {
        assertEquals("", SongBackground(type = SongBackgroundType.COLOR).mediaPath)
        assertEquals("", SongBackground(type = SongBackgroundType.GRADIENT).mediaPath)
        assertEquals("", SongBackground().mediaPath)
    }

    @Test
    fun `withBackgroundsOf carries both of a song's backgrounds onto a section`() {
        val song = blank().copy(
            background = SongBackground(type = SongBackgroundType.COLOR, color = "#0d1b2a"),
            lowerThirdBackground = SongBackground(type = SongBackgroundType.COLOR, color = "#2a1130"),
        )

        val section = LyricSection(title = "Amazing Grace").withBackgroundsOf(song)

        assertEquals("#0d1b2a", section.background.color)
        assertEquals("#2a1130", section.lowerThirdBackground.color)
    }

    /**
     * A section that states its own background keeps it. This used to be overwritten, which made
     * `LyricSection.background` transport for the song's value rather than storage for the
     * section's, and a per-section background impossible to express at all (issue #441).
     */
    @Test
    fun `withBackgroundsOf leaves a section that has one of its own`() {
        val song = blank().copy(background = SongBackground(type = SongBackgroundType.COLOR, color = "#0d1b2a"))
        val own = SongBackground(type = SongBackgroundType.COLOR, color = "#2a1130")

        val section = LyricSection(title = "Amazing Grace", background = own).withBackgroundsOf(song)

        assertEquals("#2a1130", section.background.color, "the section's own is the more specific")
        assertEquals(
            song.lowerThirdBackground,
            section.lowerThirdBackground,
            "the band, which the section said nothing about, still follows the song",
        )
    }

    // ── The per-section directive ───────────────────────────────────────────────

    @Test
    fun `the header and a section directive are written in one vocabulary`() {
        val background = SongBackground(
            type = SongBackgroundType.GRADIENT,
            color = "#131a3a",
            colorEnd = "#3a2352",
            dim = 25,
            blur = 3,
            opacity = 80,
        )

        val fields = songBackgroundFields(background, SONG_BACKGROUND_PREFIX)

        // The same pairs the header writes `key: value`, which a section writes `[key: value]`.
        assertEquals(
            listOf(
                "background" to "gradient",
                "background-color" to "#131a3a",
                "background-color-end" to "#3a2352",
                "background-dim" to "25",
                "background-blur" to "3",
                "background-opacity" to "80",
            ),
            fields,
        )
        assertEquals(background, songBackgroundFrom(fields.toMap(), SONG_BACKGROUND_PREFIX))
    }

    @Test
    fun `an inheriting background records nothing at all`() {
        assertTrue(songBackgroundFields(SongBackground(), SONG_BACKGROUND_PREFIX).isEmpty())
    }

    @Test
    fun `a section directive survives the file round trip`() {
        // It rides in the lyrics, which are written verbatim — but "for free" is worth proving,
        // because the writer trims blank lines around them and a marker line must not be one.
        val song = blank().copy(
            lyrics = listOf("{Chorus}", "[background: color]", "[background-color: #2a1130]", "a line"),
        )

        val reread = parser.parseSongContent(written(song))

        assertEquals(song.lyrics, reread?.lyrics)
    }
}
