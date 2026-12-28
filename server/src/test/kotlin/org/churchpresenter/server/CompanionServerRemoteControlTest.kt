package org.churchpresenter.server

import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.settings.utils.Constants
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The remote-control half of the companion API: the song catalogue, the schedule, and the two
 * gates in front of them.
 *
 * Everything here is reachable from any phone on the church wifi, so the two gates are the point.
 * The API key decides who may ask at all; the approval flow decides whether asking does anything —
 * `POST /api/schedule/add` does not add anything, it suspends until the operator presses Allow on
 * the desktop, and only then answers the phone. A regression that skips either gate is invisible
 * from the phone (its request works, which is what it wanted) and shows up as items appearing in
 * a service nobody agreed to.
 *
 * The instant actions are the deliberate exception: navigating within an already-live song, and
 * clearing the screen, fire immediately. Those are the operator's own remote in their own hand,
 * and an approval prompt per slide would make it useless.
 *
 * As in [CompanionServerQaTest] the server is started once for the class and its state reset per
 * test; `user.home` is left alone for the reason documented there.
 */
class CompanionServerRemoteControlTest : CompanionServerRemoteHarness() {

    // ── The API key gate ────────────────────────────────────────────────────────

    @Test
    fun `with no key configured the api is open to the local network`() {
        assertEquals(HttpStatusCode.OK, get(Constants.ENDPOINT_SONGS).status)
    }

    @Test
    fun `with a key configured a request without one is refused`() {
        server.updateApiKey(enabled = true, key = "s3cret")

        assertEquals(
            HttpStatusCode.Unauthorized,
            get(Constants.ENDPOINT_SONGS).status,
            "the key is the only thing between the schedule and everyone else on the church wifi",
        )
    }

    @Test
    fun `the key is accepted in a header or a query parameter`() {
        server.updateApiKey(enabled = true, key = "s3cret")

        assertEquals(HttpStatusCode.OK, get(Constants.ENDPOINT_SONGS, apiKey = "s3cret").status)
        assertEquals(
            HttpStatusCode.OK,
            get("${Constants.ENDPOINT_SONGS}?${Constants.QUERY_PARAM_API_KEY}=s3cret").status,
            "the query form is what a browser-source URL and a QR code can carry",
        )
    }

    @Test
    fun `a wrong key is refused`() {
        server.updateApiKey(enabled = true, key = "s3cret")

        assertEquals(HttpStatusCode.Unauthorized, get(Constants.ENDPOINT_SONGS, apiKey = "s3cre").status)
        assertEquals(HttpStatusCode.Unauthorized, get(Constants.ENDPOINT_SONGS, apiKey = "S3CRET").status)
        assertEquals(HttpStatusCode.Unauthorized, get(Constants.ENDPOINT_SONGS, apiKey = "").status)
    }

    @Test
    fun `a key that has been switched off stops being required`() {
        server.updateApiKey(enabled = true, key = "s3cret")
        assertEquals(HttpStatusCode.Unauthorized, get(Constants.ENDPOINT_SONGS).status)

        server.updateApiKey(enabled = false, key = "s3cret")

        assertEquals(
            HttpStatusCode.OK,
            get(Constants.ENDPOINT_SONGS).status,
            "the setting has to take effect without restarting the server mid-service",
        )
    }

    @Test
    fun `protection asked for without a key set does not lock everyone out`() {
        // The settings tab can be left with the switch on and the field empty.
        server.updateApiKey(enabled = true, key = "")

        assertEquals(HttpStatusCode.OK, get(Constants.ENDPOINT_SONGS).status)
    }

    @Test
    fun `the gate is on the schedule and the projector too, not only the catalogue`() {
        server.updateApiKey(enabled = true, key = "s3cret")

        assertEquals(HttpStatusCode.Unauthorized, get(Constants.ENDPOINT_SCHEDULE).status)
        assertEquals(
            HttpStatusCode.Unauthorized,
            post(Constants.ENDPOINT_SCHEDULE_ADD, """{"item":{"songNumber":1}}""").status,
        )
        assertEquals(
            HttpStatusCode.Unauthorized,
            post(Constants.ENDPOINT_PROJECT, """{"item":{"songNumber":1}}""").status,
        )
        assertEquals(HttpStatusCode.Unauthorized, post(Constants.ENDPOINT_CLEAR).status)
    }

    // ── The song catalogue ──────────────────────────────────────────────────────

    @Test
    fun `the catalogue groups songs by songbook and counts them`() {
        server.updateSongs(
            listOf(
                song("1", "Amazing Grace", "Hymnal"),
                song("2", "How Great Thou Art", "Hymnal"),
                song("1", "Shout to the Lord", "Songs of Praise"),
            ),
        )

        val catalog = get(Constants.ENDPOINT_SONGS).obj()

        assertEquals("3", catalog.str("total"), "the phone shows this before it downloads anything")
        assertEquals("2", catalog.str("songBooks"))
        assertEquals(
            listOf("Hymnal", "Songs of Praise"),
            catalog.getValue("song-book").jsonArray.map { it.jsonObject.str("book-name") },
        )
    }

    @Test
    fun `the catalogue can be narrowed to one songbook`() {
        server.updateSongs(listOf(song("1", "Amazing Grace", "Hymnal"), song("1", "Shout", "Songs of Praise")))

        val filtered = get("${Constants.ENDPOINT_SONGS}?${Constants.QUERY_PARAM_SONGBOOK}=Hymnal").obj()

        assertEquals("1", filtered.str("songBooks"))
        assertEquals("1", filtered.str("total"))
    }

    @Test
    fun `a songbook nobody has returns an empty catalogue rather than everything`() {
        server.updateSongs(listOf(song("1", "Amazing Grace", "Hymnal")))

        val filtered = get("${Constants.ENDPOINT_SONGS}?${Constants.QUERY_PARAM_SONGBOOK}=Not+A+Book").obj()

        assertEquals("0", filtered.str("total"), "silently ignoring the filter would look like the wrong songbook")
    }

    @Test
    fun `an empty library is a valid answer`() {
        val catalog = get(Constants.ENDPOINT_SONGS).obj()

        assertEquals("0", catalog.str("total"))
        assertTrue(catalog.getValue("song-book").jsonArray.isEmpty())
    }

    // ── One song ────────────────────────────────────────────────────────────────

    @Test
    fun `a song is fetched by its number, with its lyrics`() {
        server.updateSongs(listOf(song("42", "Amazing Grace")))

        val detail = get("${Constants.ENDPOINT_SONGS}/42").obj()

        assertEquals("Amazing Grace", detail.str("title"))
        assertEquals("Newton", detail.str("author"))
        assertTrue(detail.getValue("sections").jsonArray.isNotEmpty(), "a song with no lyrics cannot be sung from")
    }

    @Test
    fun `a number shared by two songbooks is disambiguated by name`() {
        server.updateSongs(
            listOf(song("1", "Amazing Grace", "Hymnal"), song("1", "Shout to the Lord", "Songs of Praise")),
        )

        assertEquals(
            "Shout to the Lord",
            get("${Constants.ENDPOINT_SONGS}/1?${Constants.QUERY_PARAM_SONGBOOK}=Songs+of+Praise").obj().str("title"),
            "without this the phone can only ever reach whichever songbook loaded first",
        )
    }

    @Test
    fun `a song can be fetched by title when it has no number`() {
        server.updateSongs(listOf(song("", "Untitled Worship Song")))

        assertEquals(
            "Untitled Worship Song",
            get("${Constants.ENDPOINT_SONGS}/_?title=Untitled+Worship+Song").obj().str("title"),
            "'_' stands in for the empty number so the path still has a segment",
        )
    }

    @Test
    fun `a song can be fetched by its position in the library`() {
        server.updateSongs(listOf(song("1", "First"), song("2", "Second")))

        assertEquals("Second", get("${Constants.ENDPOINT_SONGS}/anything?id=1").obj().str("title"))
    }

    @Test
    fun `a song that is not in the library is a not-found`() {
        server.updateSongs(listOf(song("1", "Amazing Grace")))

        assertEquals(HttpStatusCode.NotFound, get("${Constants.ENDPOINT_SONGS}/999").status)
        assertEquals(HttpStatusCode.NotFound, get("${Constants.ENDPOINT_SONGS}/1?songbook=Wrong+Book").status)
    }

    // ── Navigating a live song ──────────────────────────────────────────────────

    @Test
    fun `selecting a section of the live song fires without asking`() {
        // This is the operator's own remote: a prompt per slide would make it unusable.
        val selected = CompletableDeferred<SelectSongSectionRequest>()
        collecting(server.onSelectSongSection) { selected.complete(it) }

        val response = post("${Constants.ENDPOINT_SONGS}/42/select?section=2")

        assertEquals(HttpStatusCode.OK, response.status)
        val request = assertNotNull(runBlocking { withTimeoutOrNull(2_000) { selected.await() } })
        assertEquals(2, request.section)
    }

    @Test
    fun `the section can be sent in the body instead of the query`() {
        val selected = CompletableDeferred<SelectSongSectionRequest>()
        collecting(server.onSelectSongSection) { selected.complete(it) }

        post("${Constants.ENDPOINT_SONGS}/42/select", """{"number":"42","section":3}""")

        assertEquals(3, assertNotNull(runBlocking { withTimeoutOrNull(2_000) { selected.await() } }).section)
    }

    /**
     * Documents a KNOWN GAP: the endpoint's own doc comment offers `{"section": 2}` as the body
     * form, but that body cannot be decoded — `SelectSongSectionRequest.number` has no default, so
     * the parse fails, the section reads as absent, and the request is rejected as a bad one.
     *
     * A client following the documentation gets a 400 with no hint that the missing field is one
     * the URL already carries. The fix is a default on `number` (it is overwritten from the path
     * segment anyway); this expectation then becomes an OK.
     */
    @Test
    fun `the documented body form without a number is rejected -- known gap`() {
        assertEquals(
            HttpStatusCode.BadRequest,
            post("${Constants.ENDPOINT_SONGS}/42/select", """{"section":2}""").status,
            "current behaviour: the documented body is refused unless it repeats the song number",
        )
    }

    @Test
    fun `a selection with no section is refused`() {
        assertEquals(HttpStatusCode.BadRequest, post("${Constants.ENDPOINT_SONGS}/42/select").status)
        assertEquals(HttpStatusCode.BadRequest, post("${Constants.ENDPOINT_SONGS}/42/select?section=-1").status)
        assertEquals(HttpStatusCode.BadRequest, post("${Constants.ENDPOINT_SONGS}/42/select?section=abc").status)
    }

    @Test
    fun `clearing the screen fires without asking`() {
        val cleared = CompletableDeferred<Unit>()
        collecting(server.onClear) { cleared.complete(Unit) }

        val response = post(Constants.ENDPOINT_CLEAR)

        assertEquals(HttpStatusCode.OK, response.status)
        assertNotNull(
            runBlocking { withTimeoutOrNull(2_000) { cleared.await() } },
            "clearing is the panic button — it cannot wait behind a dialog",
        )
    }

    @Test
    fun `Take is asked for without approval`() {
        val taken = CompletableDeferred<Unit>()
        collecting(server.onTake) { taken.complete(Unit) }

        val response = post(Constants.ENDPOINT_TAKE)

        assertEquals(HttpStatusCode.OK, response.status)
        assertNotNull(runBlocking { withTimeoutOrNull(2_000) { taken.await() } })
    }

    @Test
    fun `clearing one layer names that layer and leaves the rest up`() {
        val layer = CompletableDeferred<String>()
        val clearedAll = CompletableDeferred<Unit>()
        collecting(server.onClearLayer) { layer.complete(it) }
        collecting(server.onClear) { clearedAll.complete(Unit) }

        val response = post("${Constants.ENDPOINT_CLEAR}?layer=lowerthird")

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("lowerthird", runBlocking { withTimeoutOrNull(2_000) { layer.await() } })
        // The layer branch launches only its own emission, so with it in hand nothing else is pending.
        assertFalse(clearedAll.isCompleted, "a layer clear must not take the slide down with it")
    }

    // ── The schedule ────────────────────────────────────────────────────────────

    @Test
    fun `the schedule endpoint shows what the desktop pushed`() {
        server.updateSchedule(
            listOf(
                ScheduleItem.SongItem(id = "1", songNumber = 42, title = "Amazing Grace", songbook = "Hymnal"),
                ScheduleItem.BibleVerseItem(
                    id = "2",
                    bookName = "John",
                    chapter = 3,
                    verseNumber = 16,
                    verseText = "…",
                ),
            ),
        )

        val response = get(Constants.ENDPOINT_SCHEDULE).obj()
        val schedule = response.getValue("items").jsonArray

        assertEquals("2", response.str("total"))
        assertEquals(2, schedule.size)
        assertEquals(listOf("song", "bible"), schedule.map { it.jsonObject.str("type") })
        assertEquals(
            listOf("42 - Amazing Grace", "John 3:16"),
            schedule.map { it.jsonObject.str("displayText") },
            "the phone shows the same row labels the operator sees",
        )
    }

    @Test
    fun `an item added from a phone waits for the operator`() {
        val asked = playOperator(allow = true)

        val response = post(Constants.ENDPOINT_SCHEDULE_ADD, """{"item":{"songNumber":42,"title":"Amazing Grace"}}""")

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("true", response.obj().str("ok"))
        val item = assertIs<ScheduleItem.SongItem>(asked.single())
        assertEquals(42, item.songNumber, "the desktop prompt has to name what is being added")
    }

    @Test
    fun `an operator who refuses sends the phone a refusal`() {
        playOperator(allow = false)

        val response = post(Constants.ENDPOINT_SCHEDULE_ADD, """{"item":{"songNumber":42}}""")

        assertEquals(HttpStatusCode.Forbidden, response.status)
        assertEquals("denied", response.obj().str("reason"), "the phone has to say why, not just fail")
    }

    @Test
    fun `nothing recognisable in the body is refused before anyone is asked`() {
        val asked = playOperator(allow = true)

        assertEquals(
            HttpStatusCode.BadRequest,
            post(Constants.ENDPOINT_SCHEDULE_ADD, """{"item":{"displayText":"nothing"}}""").status,
        )
        assertEquals(HttpStatusCode.BadRequest, post(Constants.ENDPOINT_SCHEDULE_ADD, "not json").status)
        assertTrue(asked.isEmpty(), "a junk request must not raise a dialog in front of the operator mid-service")
    }

    @Test
    fun `a passage added from a phone is approved as one batch`() {
        val asked = playOperator(allow = true)

        val response = post(
            Constants.ENDPOINT_SCHEDULE_ADD_BATCH,
            """{"items":[
                {"bookName":"John","chapter":3,"verseNumber":16},
                {"bookName":"John","chapter":3,"verseNumber":17},
                {"bookName":"John","chapter":3,"verseNumber":18}
            ]}""",
        )

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("3", response.obj().str("added"))
        assertEquals(
            listOf("John 3:16", "John 3:17", "John 3:18"),
            asked.map { it.displayText },
            "three prompts for one passage would be unusable; one prompt covers the group",
        )
    }

    @Test
    fun `a refused batch adds nothing at all`() {
        playOperator(allow = false)

        val response = post(
            Constants.ENDPOINT_SCHEDULE_ADD_BATCH,
            """{"items":[{"bookName":"John","chapter":3,"verseNumber":16}]}""",
        )

        assertEquals(HttpStatusCode.Forbidden, response.status)
    }

    @Test
    fun `a batch with nothing recognisable in it is refused`() {
        val asked = playOperator(allow = true)

        assertEquals(HttpStatusCode.BadRequest, post(Constants.ENDPOINT_SCHEDULE_ADD_BATCH, """{"items":[]}""").status)
        assertEquals(
            HttpStatusCode.BadRequest,
            post(Constants.ENDPOINT_SCHEDULE_ADD_BATCH, """{"items":[{"displayText":"nothing"}]}""").status,
        )
        assertTrue(asked.isEmpty())
    }

    @Test
    fun `going live from a phone waits for the operator too`() {
        val asked = playOperator(allow = true)

        val response = post(Constants.ENDPOINT_PROJECT, """{"item":{"bookName":"John","chapter":3,"verseNumber":16}}""")

        assertEquals(HttpStatusCode.OK, response.status)
        assertIs<ScheduleItem.BibleVerseItem>(
            asked.single(),
            "projecting puts it straight on the wall — this is the last request that should skip the prompt",
        )
    }

    @Test
    fun `a refused projection leaves the screen alone`() {
        playOperator(allow = false)

        assertEquals(
            HttpStatusCode.Forbidden,
            post(Constants.ENDPOINT_PROJECT, """{"item":{"bookName":"John","chapter":3,"verseNumber":16}}""").status,
        )
    }

    @Test
    fun `an unanswered request is left waiting rather than allowed`() {
        // The operator is asked and never answers: the prompt reaching the desktop is the signal
        // that the server got as far as asking, and it must still be holding the request then.
        val asked = CompletableDeferred<Unit>()
        collecting(server.onAddToSchedule) { asked.complete(Unit) }
        val scope = operatorScope!!
        val request = scope.async {
            client.post(url(Constants.ENDPOINT_SCHEDULE_ADD)) { setBody("""{"item":{"songNumber":42}}""") }
        }
        runBlocking { withTimeoutOrNull(5_000) { asked.await() } } ?: error("the operator was never asked")

        assertTrue(
            request.isActive,
            "answering while the dialog is still open would add it behind the operator's back",
        )
        request.cancel()
    }

    // ── The presentation remote ─────────────────────────────────────────────────

    /**
     * The presentation remote is a web page a speaker opens on their own phone to advance their own
     * slides. It is deliberately NOT behind the API key — the speaker is not a companion device and
     * has no key — so it has a gate of its own: a switch the operator turns on, an optional
     * password, and a one-time approval prompt when a device first authenticates. Every one of
     * those is the only thing standing between a visitor on the church wifi and the sermon slides.
     */
    private fun remotePost(path: String, password: String? = null): HttpResponse = runBlocking {
        client.post(url("/api/presentation-remote/$path")) {
            password?.let { header(Constants.HEADER_PRESENTATION_PASSWORD, it) }
        }
    }

    @Test
    fun `the remote is refused entirely while it is switched off`() {
        server.presentationRemoteEnabled = false

        listOf("next", "previous", "goto/3", "freeze", "play-pause", "loop", "go-live").forEach { action ->
            assertEquals(
                HttpStatusCode.Forbidden,
                remotePost(action).status,
                "'$action' worked with the remote switched off",
            )
        }
    }

    @Test
    fun `the remote needs the password once it has one`() {
        server.presentationRemoteEnabled = true
        server.presentationRemotePassword = "sermon"

        assertEquals(HttpStatusCode.Unauthorized, remotePost("next").status)
        assertEquals(HttpStatusCode.Unauthorized, remotePost("next", password = "wrong").status)
        assertEquals(HttpStatusCode.OK, remotePost("next", password = "sermon").status)
    }

    @Test
    fun `the password may also travel in the url the speaker was given`() {
        server.presentationRemoteEnabled = true
        server.presentationRemotePassword = "sermon"

        val response = runBlocking { client.post(url("/api/presentation-remote/next?password=sermon")) }

        assertEquals(HttpStatusCode.OK, response.status, "the speaker is sent a link, not asked to type a header")
    }

    @Test
    fun `an enabled remote with no password set is open by design`() {
        server.presentationRemoteEnabled = true
        server.presentationRemotePassword = ""

        assertEquals(HttpStatusCode.OK, remotePost("next").status)
    }

    @Test
    fun `the status of the remote is readable without authenticating`() {
        // The page has to be able to say "ask the operator to switch this on" before it can do
        // anything else.
        server.presentationRemoteEnabled = false

        val status = get("/api/presentation-remote/status").obj()

        assertEquals("false", status.str("enabled"))
    }

    @Test
    fun `the status says whether a password will be needed`() {
        server.presentationRemoteEnabled = true
        server.presentationRemotePassword = "sermon"

        assertEquals(
            "true",
            get("/api/presentation-remote/status").obj().str("passwordRequired"),
            "the page shows its password field based on this",
        )
    }

    @Test
    fun `the status reports where in the deck the presentation is`() {
        server.presentationRemoteEnabled = true
        server.broadcastSlideChange(id = "deck-1", index = 4, total = 12, isPlaying = true)

        val status = get("/api/presentation-remote/status").obj()

        assertEquals("deck-1", status.str("id"))
        assertEquals("4", status.str("index"), "the speaker's phone shows 'slide 5 of 12' from this")
        assertEquals("12", status.str("total"))
        assertEquals("true", status.str("isPlaying"))
    }

    @Test
    fun `a first connection asks the operator to approve the device`() {
        server.presentationRemoteEnabled = true
        val prompts = mutableListOf<PendingConnectionRequest>()
        collecting(server.onPresentationRemoteConnect) {
            prompts.add(it)
            it.decision.complete(true)
        }

        val response = runBlocking {
            client.post(url("/api/presentation-remote/auth")) { header(Constants.HEADER_DEVICE_ID, "speaker-phone") }
        }

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("speaker-phone", prompts.single().clientId, "the prompt names the device asking")
    }

    @Test
    fun `a device the operator refuses is turned away`() {
        server.presentationRemoteEnabled = true
        collecting(server.onPresentationRemoteConnect) { it.decision.complete(false) }

        assertEquals(HttpStatusCode.Forbidden, remotePost("auth").status)
    }

    @Test
    fun `advancing a slide moves one forward and stops at the end of the deck`() {
        server.presentationRemoteEnabled = true
        server.broadcastSlideChange(id = "deck-1", index = 4, total = 12, isPlaying = false)
        val goto = CompletableDeferred<Int>()
        collecting(server.onPresentationGoto) { goto.complete(it) }

        remotePost("next")

        assertEquals(5, runBlocking { withTimeoutOrNull(2_000) { goto.await() } })
    }

    @Test
    fun `the last slide does not advance past the end`() {
        server.presentationRemoteEnabled = true
        server.broadcastSlideChange(id = "deck-1", index = 11, total = 12, isPlaying = false)
        val goto = CompletableDeferred<Int>()
        collecting(server.onPresentationGoto) { goto.complete(it) }

        remotePost("next")

        assertEquals(
            11,
            runBlocking { withTimeoutOrNull(2_000) { goto.await() } },
            "running off the end mid-sermon would blank the screen",
        )
    }

    @Test
    fun `the first slide does not go back past the start`() {
        server.presentationRemoteEnabled = true
        server.broadcastSlideChange(id = "deck-1", index = 0, total = 12, isPlaying = false)
        val goto = CompletableDeferred<Int>()
        collecting(server.onPresentationGoto) { goto.complete(it) }

        remotePost("previous")

        assertEquals(0, runBlocking { withTimeoutOrNull(2_000) { goto.await() } })
    }

    @Test
    fun `jumping to a slide outside the deck lands on the nearest one`() {
        server.presentationRemoteEnabled = true
        server.broadcastSlideChange(id = "deck-1", index = 0, total = 12, isPlaying = false)
        val jumps = CopyOnWriteArrayList<Int>()
        collecting(server.onPresentationGoto) { jumps.add(it) }

        remotePost("goto/99")
        remotePost("goto/0")

        assertEquals(
            listOf(11, 0),
            runBlocking {
                withTimeoutOrNull<List<Int>>(2_000) {
                    while (jumps.size < 2) delay(10)
                    jumps.toList()
                }
            },
            "a stale phone asking for a slide the deck no longer has must not crash the deck",
        )
    }

    @Test
    fun `a jump to something that is not a slide number is refused`() {
        server.presentationRemoteEnabled = true

        assertEquals(HttpStatusCode.BadRequest, remotePost("goto/not-a-number").status)
    }

    @Test
    fun `the remote's own buttons reach the app`() {
        server.presentationRemoteEnabled = true
        // Thread-safe: these four collectors append from Dispatchers.IO at the same time.
        val fired = CopyOnWriteArrayList<String>()
        collecting(server.onPresentationFreezeToggle) { fired.add("freeze") }
        collecting(server.onPresentationPlayPause) { fired.add("play-pause") }
        collecting(server.onPresentationLoopToggle) { fired.add("loop") }
        collecting(server.onPresentationGoLive) { fired.add("go-live") }

        listOf("freeze", "play-pause", "loop", "go-live").forEach { remotePost(it) }

        assertEquals(
            setOf("freeze", "play-pause", "loop", "go-live"),
            runBlocking {
                withTimeoutOrNull(2_000) {
                    while (fired.size < 4) delay(10)
                    fired.toSet()
                }
            },
        )
    }
}
