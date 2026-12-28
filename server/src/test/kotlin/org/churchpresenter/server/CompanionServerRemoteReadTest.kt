package org.churchpresenter.server

import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.readRawBytes
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.churchpresenter.bible.SpbFixture
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.settings.utils.Constants
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What a phone or a linked instance can read: scripture, pictures, the server itself, and files. */
class CompanionServerRemoteReadTest : CompanionServerRemoteHarness() {

    // ── What a phone can read: scripture ────────────────────────────────────────

    /** Loads the three-book fixture module into the server as the primary Bible. */

    @Test
    fun `scripture is unavailable rather than empty when no bible is loaded`() {
        // A phone must be able to tell "not set up yet" from "this translation has no books".
        // A loaded Bible cannot be taken back out of a running server, so this one case gets its
        // own instance instead of depending on which test in the class ran first.
        val fresh = CompanionServer(shutdownGraceMs = 0)
        try {
            fresh.start(port = testPort(39_660))
            val freshPort = runBlocking {
                withTimeoutOrNull(10_000) {
                    while (!fresh.isRunning.value || fresh.serverUrl.value.isBlank()) {
                        kotlinx.coroutines.delay(25)
                    }
                    fresh.serverUrl.value.substringAfterLast(':').toInt()
                }
            } ?: error("server did not start")

            val response = runBlocking {
                client.get("http://127.0.0.1:$freshPort${Constants.ENDPOINT_BIBLE}")
            }

            assertEquals(HttpStatusCode.ServiceUnavailable, response.status)
        } finally {
            runCatching { fresh.stop() }
        }
    }

    @Test
    fun `the bible catalogue lists the books of the loaded translation`() {
        val dir = loadBible("KJV")
        try {
            val catalog = get(Constants.ENDPOINT_BIBLE).obj()

            assertEquals("KJV", catalog.str("translation"), "the phone labels every verse with this")
            assertEquals(
                listOf("Genesis", "Psalms", "John"),
                catalog.getValue("books").jsonArray.map { it.jsonObject.str("book-name") },
                "in the module's own order, which is not alphabetical and not by id",
            )
            assertEquals("3", catalog.str("book-total"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `the catalogue can be narrowed to one book`() {
        val dir = loadBible()
        try {
            val filtered = get("${Constants.ENDPOINT_BIBLE}?${Constants.QUERY_PARAM_BOOK}=John").obj()

            assertEquals("1", filtered.str("book-total"))
            assertEquals(
                "John",
                filtered.getValue("books").jsonArray.single().jsonObject.str("book-name"),
            )
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `a book name is matched however it is capitalised`() {
        val dir = loadBible()
        try {
            // The phone sends back whatever the user typed into its search box.
            assertEquals(
                "1",
                get("${Constants.ENDPOINT_BIBLE}?${Constants.QUERY_PARAM_BOOK}=john").obj().str("book-total"),
            )
            assertEquals(
                "1",
                get("${Constants.ENDPOINT_BIBLE}?${Constants.QUERY_PARAM_BOOK}=JOHN").obj().str("book-total"),
            )
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `a book that is not in this translation comes back empty`() {
        val dir = loadBible()
        try {
            val filtered = get("${Constants.ENDPOINT_BIBLE}?${Constants.QUERY_PARAM_BOOK}=Habakkuk").obj()

            assertEquals(
                "0",
                filtered.str("book-total"),
                "falling back to the whole bible would look like the wrong book was opened",
            )
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `a chapter is fetched with its verse text`() {
        val dir = loadBible()
        try {
            val chapter = get(
                "${Constants.ENDPOINT_BIBLE}?${Constants.QUERY_PARAM_BOOK}=43&${Constants.QUERY_PARAM_CHAPTER}=3",
            ).obj()

            assertEquals("John", chapter.str("book-name"), "asked for by id, answered with the name to show")
            assertEquals("3", chapter.str("chapter"))
            assertEquals("2", chapter.str("verse-total"))
            assertEquals(
                listOf("For God so loved the world.", "For God sent not his Son to condemn the world."),
                chapter.getValue("verses").jsonArray.map { it.jsonObject.str("text") },
                "the text is what goes on the wall — a catalogue without it is only an index",
            )
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `verses come back numbered as the translation numbers them`() {
        val dir = loadBible()
        try {
            val chapter = get(
                "${Constants.ENDPOINT_BIBLE}?${Constants.QUERY_PARAM_BOOK}=43&${Constants.QUERY_PARAM_CHAPTER}=3",
            ).obj()

            assertEquals(
                listOf("16", "17"),
                chapter.getValue("verses").jsonArray.map { it.jsonObject.str("verse") },
                "John 3 starts at 16 in the fixture — renumbering from 1 would misquote every reference",
            )
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `a chapter that is not in the book is a not-found`() {
        val dir = loadBible()
        try {
            assertEquals(
                HttpStatusCode.NotFound,
                get(
                    "${Constants.ENDPOINT_BIBLE}?${Constants.QUERY_PARAM_BOOK}=43&${Constants.QUERY_PARAM_CHAPTER}=99",
                ).status,
            )
        } finally {
            dir.deleteRecursively()
        }
    }

    // ── What a phone can read: pictures ─────────────────────────────────────────

    /** Registers a folder of real image files with the server, as the pictures tab does. */

    @Test
    fun `a picture folder lists its images with somewhere to fetch each one`() {
        val dir = loadPictures("first.jpg", "second.jpg", "third.png")
        try {
            val folder = get("${Constants.ENDPOINT_PICTURES}/folder-1").obj()

            assertEquals("Baptism", folder.str("folder-name"))
            assertEquals("3", folder.str("image-total"))
            val images = folder.getValue("images").jsonArray
            assertEquals(listOf("first.jpg", "second.jpg", "third.png"), images.map { it.jsonObject.str("file-name") })
            assertEquals(
                "${Constants.ENDPOINT_PICTURES}/folder-1/images/0",
                images.first().jsonObject.str("thumbnail-url"),
                "the phone follows this url as-is; building it itself would duplicate the scheme",
            )
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `an image is served as an image`() {
        val dir = loadPictures("first.jpg", "second.png")
        try {
            val jpeg = get("${Constants.ENDPOINT_PICTURES}/folder-1/images/0")
            val png = get("${Constants.ENDPOINT_PICTURES}/folder-1/images/1")

            assertEquals(HttpStatusCode.OK, jpeg.status)
            assertEquals("image/jpeg", jpeg.headers[io.ktor.http.HttpHeaders.ContentType]?.substringBefore(';'))
            assertEquals(
                "image/png",
                png.headers[io.ktor.http.HttpHeaders.ContentType]?.substringBefore(';'),
                "a png served as a jpeg fails to decode on some phones rather than falling back",
            )
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `a folder nobody registered is a not-found`() {
        assertEquals(HttpStatusCode.NotFound, get("${Constants.ENDPOINT_PICTURES}/no-such-folder").status)
        assertEquals(HttpStatusCode.NotFound, get("${Constants.ENDPOINT_PICTURES}/no-such-folder/images/0").status)
    }

    @Test
    fun `an image index past the end of the folder is a not-found`() {
        val dir = loadPictures("only.jpg")
        try {
            assertEquals(HttpStatusCode.NotFound, get("${Constants.ENDPOINT_PICTURES}/folder-1/images/1").status)
            assertEquals(HttpStatusCode.NotFound, get("${Constants.ENDPOINT_PICTURES}/folder-1/images/-1").status)
            assertEquals(HttpStatusCode.BadRequest, get("${Constants.ENDPOINT_PICTURES}/folder-1/images/abc").status)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `an image deleted from disk since the folder was registered is a not-found`() {
        // The folder is scanned once; a file can be moved or renamed between then and the request.
        val dir = loadPictures("first.jpg")
        try {
            File(dir, "first.jpg").delete()

            assertEquals(
                HttpStatusCode.NotFound,
                get("${Constants.ENDPOINT_PICTURES}/folder-1/images/0").status,
                "the phone shows a broken tile; a 500 would look like the server had fallen over",
            )
        } finally {
            dir.deleteRecursively()
        }
    }

    // ── What a phone can read: the server itself ────────────────────────────────

    @Test
    fun `the info endpoint names the port the phone reached it on`() {
        val info = get(Constants.ENDPOINT_INFO).obj()

        assertEquals(port.toString(), info.str("port"), "a phone that found the app by discovery confirms it here")
    }

    @Test
    fun `the status endpoint describes what this instance is holding`() {
        val dir = loadBible("KJV")
        try {
            server.updateSongs(listOf(song("1", "Amazing Grace", "Hymnal"), song("1", "Shout", "Songs of Praise")))

            val status = get(Constants.ENDPOINT_STATUS)
            val body = status.obj()

            assertEquals(listOf("KJV"), body.getValue("bibles").jsonArray.map { it.jsonPrimitive.content })
            assertEquals(
                listOf("Hymnal", "Songs of Praise"),
                body.getValue("songbooks").jsonArray.map { it.jsonPrimitive.content },
                "the phone offers these as filters before it downloads any songs",
            )
            assertTrue(
                status.headers[Constants.HEADER_SERVER_VERSION]?.isNotBlank() == true,
                "the version header is how a companion decides which commands this build understands",
            )
        } finally {
            dir.deleteRecursively()
        }
    }

    // ── Files a linked instance downloads ───────────────────────────────────────

    @Test
    fun `a local media file in the schedule can be streamed`() {
        // How a follower instance plays the primary's video without a copy of the file.
        val dir = Files.createTempDirectory("cp-server-media").toFile()
        try {
            val clip = File(dir, "clip.mp4").also { it.writeBytes(ByteArray(4_096) { i -> (i % 251).toByte() }) }
            server.updateSchedule(
                listOf(
                    ScheduleItem.MediaItem(
                        id = "media-1",
                        mediaUrl = clip.absolutePath,
                        mediaTitle = "Baptism video",
                        mediaType = "local",
                    ),
                ),
            )

            val response = get("${Constants.ENDPOINT_MEDIA_STREAM}/media-1")

            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals(4_096, runBlocking { response.readRawBytes().size })
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `a media stream can be seeked into rather than downloaded whole`() {
        val dir = Files.createTempDirectory("cp-server-media").toFile()
        try {
            val clip = File(dir, "clip.mp4").also { it.writeBytes(ByteArray(4_096) { i -> (i % 251).toByte() }) }
            server.updateSchedule(
                listOf(
                    ScheduleItem.MediaItem(
                        id = "media-1",
                        mediaUrl = clip.absolutePath,
                        mediaTitle = "Baptism video",
                        mediaType = "local",
                    ),
                ),
            )

            val response = runBlocking {
                client.get(url("${Constants.ENDPOINT_MEDIA_STREAM}/media-1")) {
                    header(io.ktor.http.HttpHeaders.Range, "bytes=1024-2047")
                }
            }

            assertEquals(
                HttpStatusCode.PartialContent,
                response.status,
                "without range support a follower has to download the whole clip before it can seek",
            )
            assertEquals(1_024, runBlocking { response.readRawBytes().size })
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `a media item that is not in the schedule is a not-found`() {
        assertEquals(HttpStatusCode.NotFound, get("${Constants.ENDPOINT_MEDIA_STREAM}/no-such-item").status)
    }

    @Test
    fun `a streamed media item is not offered once its file has gone`() {
        val dir = Files.createTempDirectory("cp-server-media").toFile()
        try {
            val clip = File(dir, "clip.mp4").also { it.writeBytes(ByteArray(16)) }
            server.updateSchedule(
                listOf(
                    ScheduleItem.MediaItem(
                        id = "media-1",
                        mediaUrl = clip.absolutePath,
                        mediaTitle = "Clip",
                        mediaType = "local",
                    ),
                ),
            )
            clip.delete()

            assertEquals(HttpStatusCode.NotFound, get("${Constants.ENDPOINT_MEDIA_STREAM}/media-1").status)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `a streamed item is only offered for files, not for links`() {
        // A YouTube URL is not ours to serve; the follower opens it itself.
        server.updateSchedule(
            listOf(
                ScheduleItem.MediaItem(
                    id = "media-1",
                    mediaUrl = "https://youtube.com/watch?v=x",
                    mediaTitle = "Clip",
                    mediaType = "youtube",
                ),
            ),
        )

        assertEquals(HttpStatusCode.NotFound, get("${Constants.ENDPOINT_MEDIA_STREAM}/media-1").status)
    }

    @Test
    fun `the bible file is offered for download once one is loaded`() {
        val dir = Files.createTempDirectory("cp-server-biblefile").toFile()
        try {
            val file = SpbFixture.spbFile(dir)
            server.updateBible(SpbFixture.loadedBible(dir), "KJV", filePath = file.absolutePath)

            val response = get(Constants.ENDPOINT_BIBLE_FILE)

            assertEquals(HttpStatusCode.OK, response.status)
            assertTrue(
                "##Title:" in response.text(),
                "a follower loads these bytes through the same parser the desktop uses",
            )
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `no bible file is offered when the path is unknown`() {
        val dir = Files.createTempDirectory("cp-server-biblefile").toFile()
        try {
            // Loaded from memory with no file behind it — the follower must be told, not fed an
            // empty file it would then cache as a bible.
            server.updateBible(SpbFixture.loadedBible(dir), "KJV")

            assertEquals(HttpStatusCode.NotFound, get(Constants.ENDPOINT_BIBLE_FILE).status)
        } finally {
            dir.deleteRecursively()
        }
    }
}
