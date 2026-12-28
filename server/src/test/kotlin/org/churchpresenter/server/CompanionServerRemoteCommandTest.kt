package org.churchpresenter.server

import io.ktor.client.request.header
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.settings.utils.Constants
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What a phone sends over the socket: commands, their answers, and a blocked device's refusal. */
class CompanionServerRemoteCommandTest : CompanionServerRemoteHarness() {

    @Test
    fun `a command sent over the socket reaches the app`() {
        val selected = CompletableDeferred<SelectBibleVerseRequest>()
        collecting(server.onSelectBibleVerse) { selected.complete(it) }

        sendOverWebSocket(
            command(
                Constants.WS_CMD_SELECT_BIBLE_VERSE,
                """{"bookName":"John","chapter":3,"verseNumber":16,"verseText":"For God so loved…"}""",
            ),
        )

        val request = assertNotNull(runBlocking { withTimeoutOrNull(2_000) { selected.await() } })
        assertEquals("John", request.bookName)
        assertEquals(16, request.verseNumber)
    }

    @Test
    fun `a command carrying an id is acknowledged`() {
        // A linked instance drives the primary over this channel and waits on the ack; without one
        // the follower reports the command as failed and retries it.
        collecting(server.onClear) { }

        val ack = sendOverWebSocket(command(Constants.WS_CMD_CLEAR, commandId = "cmd-1")).ackFor("cmd-1")

        assertEquals(true, assertNotNull(ack).ok)
    }

    @Test
    fun `Take over the socket is acknowledged and reaches the app`() {
        val taken = CompletableDeferred<Unit>()
        collecting(server.onTake) { taken.complete(Unit) }

        val ack = sendOverWebSocket(command(Constants.WS_CMD_TAKE, commandId = "cmd-take")).ackFor("cmd-take")

        assertEquals(true, assertNotNull(ack).ok)
        assertNotNull(runBlocking { withTimeoutOrNull(2_000) { taken.await() } })
    }

    @Test
    fun `a clear over the socket naming a layer clears only that layer`() {
        val layer = CompletableDeferred<String>()
        val clearedAll = CompletableDeferred<Unit>()
        collecting(server.onClearLayer) { layer.complete(it) }
        collecting(server.onClear) { clearedAll.complete(Unit) }

        val ack = sendOverWebSocket(
            command(Constants.WS_CMD_CLEAR, """{"layer":"captions"}""", commandId = "cmd-layer"),
        ).ackFor("cmd-layer")

        assertEquals(true, assertNotNull(ack).ok)
        assertEquals("captions", runBlocking { withTimeoutOrNull(2_000) { layer.await() } })
        assertFalse(clearedAll.isCompleted, "a layer clear must not take the slide down with it")
    }

    @Test
    fun `a command sent without an id is answered with silence rather than an ack`() {
        // The mobile app has never sent one; adding an unsolicited ack frame would change the wire
        // format underneath it.
        collecting(server.onClear) { }

        val replies = sendOverWebSocket(command(Constants.WS_CMD_CLEAR))

        assertTrue(
            replies.none { Constants.WS_EVENT_COMMAND_ACK in it },
            "an ack nobody asked for would reach every existing phone: $replies",
        )
    }

    @Test
    fun `a command this build does not know is refused by name`() {
        val ack = sendOverWebSocket(command("teleport_the_lectern", commandId = "cmd-2")).ackFor("cmd-2")

        assertEquals(false, assertNotNull(ack).ok)
        assertEquals(
            "unknown_command",
            ack.reason,
            "a follower on a newer build has to be able to tell an unsupported command from a failed one",
        )
    }

    @Test
    fun `an approval-bound command is acknowledged as pending, not as done`() {
        // The operator may take minutes. The ack says "queued"; the outcome follows separately.
        collecting(server.onAddToSchedule) { it.decision.complete(true) }

        val ack = sendOverWebSocket(
            command(Constants.WS_CMD_ADD_TO_SCHEDULE, """{"item":{"songNumber":42}}""", commandId = "cmd-3"),
        ).ackFor("cmd-3")

        assertEquals(true, assertNotNull(ack).ok)
        assertEquals("pending_approval", ack.reason, "reporting it as applied would let a follower drift")
    }

    @Test
    fun `an approved command answers the phone as well`() {
        val asked = mutableListOf<ScheduleItem>()
        collecting(server.onAddToSchedule) {
            asked.add(it.item)
            it.decision.complete(true)
        }

        val replies = sendOverWebSocket(
            command(Constants.WS_CMD_ADD_TO_SCHEDULE, """{"item":{"songNumber":42,"title":"Amazing Grace"}}"""),
        )

        assertTrue(replies.any { """"ok":true""" in it }, "the mobile app watches for this reply: $replies")
        assertIs<ScheduleItem.SongItem>(asked.single())
    }

    @Test
    fun `a refused command tells the phone it was refused`() {
        collecting(server.onAddToSchedule) { it.decision.complete(false) }

        val replies = sendOverWebSocket(command(Constants.WS_CMD_ADD_TO_SCHEDULE, """{"item":{"songNumber":42}}"""))

        assertTrue(replies.any { """"reason":"denied"""" in it }, "$replies")
    }

    @Test
    fun `a batch with nothing recognisable in it is refused rather than queued`() {
        val ack = sendOverWebSocket(
            command(
                Constants.WS_CMD_ADD_BATCH_TO_SCHEDULE,
                """{"items":[{"displayText":"nothing"}]}""",
                commandId = "cmd-4",
            ),
        ).ackFor("cmd-4")

        assertEquals(false, assertNotNull(ack).ok)
        assertEquals("invalid_payload", ack.reason, "queueing an empty batch would raise a dialog over nothing")
    }

    @Test
    fun `a batch reaches the operator as one prompt carrying every item`() {
        // "Add the whole set" from a phone. It is one approval for the lot, not one per item — the
        // operator would otherwise face six dialogs while the service is running.
        val asked = playOperator()

        val ack = sendOverWebSocket(
            command(
                Constants.WS_CMD_ADD_BATCH_TO_SCHEDULE,
                """{"items":[{"songNumber":42,"title":"Amazing Grace"},""" +
                    """{"bookName":"John","chapter":3,"verseNumber":16},""" +
                    """{"url":"https://example.org"}]}""",
                commandId = "cmd-batch",
            ),
        ).ackFor("cmd-batch")

        assertEquals(3, asked.size, "every item in the batch has to reach the prompt: $asked")
        assertIs<ScheduleItem.SongItem>(asked[0])
        assertIs<ScheduleItem.BibleVerseItem>(asked[1])
        assertEquals(true, assertNotNull(ack).ok)
        assertEquals(
            "pending_approval",
            ack.reason,
            "the ack goes back before the operator has answered, so it cannot claim the items landed",
        )
    }

    @Test
    fun `an approved batch tells the phone it went through`() {
        playOperator(allow = true)

        val replies = sendOverWebSocket(
            command(Constants.WS_CMD_ADD_BATCH_TO_SCHEDULE, """{"items":[{"songNumber":42}]}"""),
        )

        assertTrue(replies.any { """"ok":true""" in it }, "the mobile app watches for this reply: $replies")
    }

    @Test
    fun `a refused batch tells the phone it was refused`() {
        // Without this the phone cannot tell refusal from a lost connection, and the volunteer
        // presses Add again.
        collecting(server.onAddBatchToSchedule) { it.decision.complete(false) }

        val replies = sendOverWebSocket(
            command(Constants.WS_CMD_ADD_BATCH_TO_SCHEDULE, """{"items":[{"songNumber":42}]}"""),
        )

        assertTrue(replies.any { """"reason":"denied"""" in it }, "$replies")
    }

    @Test
    fun `entries the desktop cannot place are dropped and the rest of the batch still goes`() {
        // A newer phone can send an item type this desktop has no mapping for. Dropping the batch
        // wholesale would lose five good items to one unknown one; dropping only what cannot be
        // placed is the behaviour, and the operator sees what survived rather than a silent refusal.
        val asked = playOperator()

        sendOverWebSocket(
            command(
                Constants.WS_CMD_ADD_BATCH_TO_SCHEDULE,
                """{"items":[{"displayText":"something this build has never heard of"},""" +
                    """{"songNumber":7,"title":"Be Thou My Vision"}]}""",
            ),
        )

        assertEquals(1, asked.size, "the unplaceable entry should be dropped, not the batch: $asked")
        assertEquals(7, assertIs<ScheduleItem.SongItem>(asked.single()).songNumber)
    }

    @Test
    fun `removing a schedule item asks the operator, naming the row`() {
        server.updateSchedule(
            listOf(ScheduleItem.SongItem(id = "row-1", songNumber = 42, title = "Amazing Grace", songbook = "Hymnal")),
        )
        val asked = CompletableDeferred<PendingRemoveRequest>()
        collecting(server.onRemoveFromSchedule) {
            asked.complete(it)
            it.decision.complete(true)
        }

        sendOverWebSocket(command(Constants.WS_CMD_REMOVE_FROM_SCHEDULE, """{"id":"row-1"}"""))

        val request = assertNotNull(runBlocking { withTimeoutOrNull(2_000) { asked.await() } })
        assertEquals("row-1", request.id)
        assertEquals(
            "42 - Amazing Grace",
            request.label,
            "the prompt has to say which row is about to go, not just its id",
        )
    }

    @Test
    fun `removing a row that is no longer there still names something`() {
        val asked = CompletableDeferred<PendingRemoveRequest>()
        collecting(server.onRemoveFromSchedule) {
            asked.complete(it)
            it.decision.complete(false)
        }

        sendOverWebSocket(command(Constants.WS_CMD_REMOVE_FROM_SCHEDULE, """{"id":"already-gone"}"""))

        assertEquals(
            "already-gone",
            assertNotNull(runBlocking { withTimeoutOrNull(2_000) { asked.await() } }).label,
            "a blank prompt is worse than an ugly one",
        )
    }

    @Test
    fun `the instant navigation commands fire without approval`() {
        // Four collectors on Dispatchers.IO appending concurrently: a plain ArrayList loses an
        // element outright under that, and the socket's quiet window is not a signal that the
        // handlers have run — it only says the server stopped writing back.
        val fired = CopyOnWriteArrayList<String>()
        collecting(server.onNextSlide) { fired.add("next_slide") }
        collecting(server.onPreviousSlide) { fired.add("previous_slide") }
        collecting(server.onNextPicture) { fired.add("next_picture") }
        collecting(server.onPreviousPicture) { fired.add("previous_picture") }

        sendOverWebSocket(
            command(Constants.WS_CMD_NEXT_SLIDE),
            command(Constants.WS_CMD_PREVIOUS_SLIDE),
            command(Constants.WS_CMD_NEXT_PICTURE),
            command(Constants.WS_CMD_PREVIOUS_PICTURE),
        )

        assertEquals(
            setOf("next_slide", "previous_slide", "next_picture", "previous_picture"),
            runBlocking {
                withTimeoutOrNull(2_000) {
                    while (fired.size < 4) delay(10)
                    fired.toSet()
                }
            },
            "these are the buttons under the operator's thumb during a service",
        )
    }

    @Test
    fun `the media transport commands carry their values`() {
        val seekTo = CompletableDeferred<Long>()
        val volume = CompletableDeferred<Float>()
        collecting(server.onMediaSeekTo) { seekTo.complete(it) }
        collecting(server.onMediaSetVolume) { volume.complete(it) }

        sendOverWebSocket(
            command(Constants.WS_CMD_MEDIA_SEEK_TO, "125000"),
            command(Constants.WS_CMD_MEDIA_SET_VOLUME, "0.35"),
        )

        assertEquals(125_000L, runBlocking { withTimeoutOrNull(2_000) { seekTo.await() } })
        assertEquals(0.35f, runBlocking { withTimeoutOrNull(2_000) { volume.await() } })
    }

    @Test
    fun `a malformed frame does not take the session down`() {
        val cleared = CompletableDeferred<Unit>()
        collecting(server.onClear) { cleared.complete(Unit) }

        val replies = sendOverWebSocket(
            "this is not a message at all",
            command(Constants.WS_CMD_SELECT_BIBLE_VERSE, "{ not json"),
            command(Constants.WS_CMD_CLEAR, commandId = "cmd-5"),
        )

        assertNotNull(
            runBlocking { withTimeoutOrNull(2_000) { cleared.await() } },
            "one bad frame from one phone must not cost the operator the whole channel",
        )
        assertEquals(true, assertNotNull(replies.ackFor("cmd-5")).ok)
    }

    // ── Blocking a device ───────────────────────────────────────────────────────
    //
    // Blocking used to reach only the approval-gated requests. Everything instant — a verse, a
    // picture, a slide, Clear — went straight through, and the blocked device still received the
    // whole live feed. "Blocked" has to mean blocked, or the button is decoration.

    @Test
    fun `a blocked device is refused the socket outright`() {
        server.updateSongs(listOf(song("42", "Amazing Grace")))
        server.blockedClientIds = setOf("phone-9")

        val received = sendAsDevice("phone-9")

        assertTrue(
            received.none { Constants.WS_EVENT_SONGS_UPDATED in it },
            "a blocked device must not be handed the live feed either: $received",
        )
        assertTrue(received.any { "Blocked" in it }, "it should be told why: $received")
    }

    @Test
    fun `a blocked device's instant command never reaches the app`() {
        val cleared = CompletableDeferred<Unit>()
        collecting(server.onClear) { cleared.complete(Unit) }
        server.blockedClientIds = setOf("phone-9")

        val received = sendAsDevice("phone-9", command(Constants.WS_CMD_CLEAR, commandId = "cmd-blocked"))

        // The refusal frame is the positive signal that the handler returned before reading any
        // command at all, so nothing can still be in flight behind this assertion.
        assertTrue(received.any { "Blocked" in it }, "expected the refusal frame: $received")
        assertFalse(
            cleared.isCompleted,
            "Clear is instant and ungated by approval — blocking is the only thing standing in front of it",
        )
    }

    @Test
    fun `blocking a device that is already connected refuses its next command by name`() {
        // The handshake check cannot see a decision the operator makes mid-session, so the command
        // path re-checks. Until it did, blocking someone only took effect on their next reconnect.
        val cleared = CompletableDeferred<Unit>()
        collecting(server.onClear) { cleared.complete(Unit) }

        val ack = sendAsDevice(
            "phone-9",
            command(Constants.WS_CMD_CLEAR, commandId = "cmd-mid"),
            beforeSend = { server.blockedClientIds = setOf("phone-9") },
        ).ackFor("cmd-mid")

        // The ack is the positive signal: the refusal branch sends it and then skips the dispatch
        // outright, so once it is in hand no emission can still be pending behind it.
        assertEquals(false, assertNotNull(ack).ok)
        assertEquals("blocked", ack.reason)
        assertFalse(
            cleared.isCompleted,
            "refusing it in the ack while still acting on it would be worse than not refusing at all",
        )
    }

    @Test
    fun `a device that is not blocked is unaffected`() {
        val cleared = CompletableDeferred<Unit>()
        collecting(server.onClear) { cleared.complete(Unit) }
        server.blockedClientIds = setOf("some-other-phone")

        val ack = sendAsDevice("phone-9", command(Constants.WS_CMD_CLEAR, commandId = "cmd-ok")).ackFor("cmd-ok")

        assertEquals(true, assertNotNull(ack).ok)
        assertNotNull(runBlocking { withTimeoutOrNull(2_000) { cleared.await() } })
    }

    @Test
    fun `an anonymous client is not blocked by a blank entry in the list`() {
        // A device id is optional on this socket. A blank one identifies nobody, so it can never be
        // the id the operator blocked — and treating it as a match would lock out every client that
        // does not send the header.
        val cleared = CompletableDeferred<Unit>()
        collecting(server.onClear) { cleared.complete(Unit) }
        server.blockedClientIds = setOf("")

        val ack = sendAsDevice("", command(Constants.WS_CMD_CLEAR, commandId = "cmd-anon")).ackFor("cmd-anon")

        assertEquals(true, assertNotNull(ack).ok)
        assertNotNull(runBlocking { withTimeoutOrNull(2_000) { cleared.await() } })
    }

    // ── What the operator's toast says an instant action did ────────────────────

    private fun instantActionFrom(vararg frames: String): CompanionServer.RemoteInstantAction {
        val seen = CompletableDeferred<CompanionServer.RemoteInstantAction>()
        collecting(server.onInstantAction) { seen.complete(it) }
        sendOverWebSocket(*frames)
        return assertNotNull(runBlocking { withTimeoutOrNull(2_000) { seen.await() } })
    }

    @Test
    fun `a picture from a registered folder is named by that folder`() {
        val dir = java.nio.file.Files.createTempDirectory("cp-instant-pictures").toFile()
        try {
            val images = listOf("a.jpg", "b.jpg").map { java.io.File(dir, it).apply { writeBytes(ByteArray(4)) } }
            server.updatePictures("folder-1", "Easter Slides", dir.absolutePath, images)

            val action = instantActionFrom(
                command(Constants.WS_CMD_SELECT_PICTURE, """{"folder-id":"folder-1","index":1}"""),
            )

            assertEquals(RemoteLabel.Text("Easter Slides"), action.title)
            assertEquals(RemoteLabel.Image(1), action.detail)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `a picture from a folder the desktop has never heard of falls back to its id`() {
        val action = instantActionFrom(
            command(Constants.WS_CMD_SELECT_PICTURE, """{"folder-id":"unknown-folder","index":0}"""),
        )

        assertEquals(
            RemoteLabel.Text("unknown-folder"),
            action.title,
            "an id reads badly but tells the operator more than a blank",
        )
    }

    @Test
    fun `a picture chosen by name is described by that name rather than an index`() {
        val action = instantActionFrom(
            command(
                Constants.WS_CMD_SELECT_PICTURE,
                """{"folder-id":"unknown-folder","index":4,"file-name":"sunrise.jpg"}""",
            ),
        )

        assertEquals(RemoteLabel.Text("sunrise.jpg"), action.detail)
    }

    @Test
    fun `a slide from a presentation the desktop has never heard of falls back to its id`() {
        val action = instantActionFrom(
            command(Constants.WS_CMD_SELECT_SLIDE, """{"id":"unknown-deck","index":2}"""),
        )

        assertEquals(RemoteLabel.Text("unknown-deck"), action.title)
        assertEquals(RemoteLabel.Slide(3), action.detail, "the operator counts slides from one")
    }

    @Test
    fun `a single verse is described by its own number`() {
        val action = instantActionFrom(
            command(
                Constants.WS_CMD_SELECT_BIBLE_VERSE,
                """{"bookName":"John","chapter":3,"verseNumber":16,"verseText":"For God so loved the world"}""",
            ),
        )

        assertEquals(RemoteLabel.Text("John 3:16"), action.title)
        assertTrue((action.detail as RemoteLabel.Text).value.startsWith("For God so loved"))
    }

    @Test
    fun `a passage is described by its range rather than its first verse`() {
        val action = instantActionFrom(
            command(
                Constants.WS_CMD_SELECT_BIBLE_VERSE,
                """{"bookName":"John","chapter":3,"verseNumber":16,"verseRange":"16-17","verseText":"…"}""",
            ),
        )

        assertEquals(RemoteLabel.Text("John 3:16-17"), action.title)
    }

    @Test
    fun `a song section is described by its number and section`() {
        val action = instantActionFrom(
            command(Constants.WS_CMD_SELECT_SONG_SECTION, """{"number":"42","section":2}"""),
        )

        assertEquals(RemoteLabel.Song("42"), action.title)
        assertEquals(RemoteLabel.Section(2), action.detail)
    }

    @Test
    fun `clearing the screen is reported as a clear rather than a presentation`() {
        val action = instantActionFrom(command(Constants.WS_CMD_CLEAR))

        assertEquals("clear", action.actionType)
    }

    // ── Holding scripture from a phone ──────────────────────────────────────────

    private fun bibleHoldFrom(payload: String): Boolean {
        val held = CompletableDeferred<Boolean>()
        collecting(server.onBibleHold) { held.complete(it) }
        sendOverWebSocket(command(Constants.WS_CMD_BIBLE_HOLD, payload))
        return assertNotNull(runBlocking { withTimeoutOrNull(2_000) { held.await() } })
    }

    @Test
    fun `a hold is taken from the payload`() {
        assertEquals(false, bibleHoldFrom("""{"hold":false}"""))
        assertEquals(true, bibleHoldFrom("""{"hold":true}"""))
    }

    @Test
    fun `a hold payload that is not json at all is taken as a hold`() {
        // Holding is the safe reading: the screen keeps what it has rather than jumping.
        assertEquals(true, bibleHoldFrom("not json"))
    }

    @Test
    fun `a hold payload with no flag in it is taken as a hold`() {
        assertEquals(true, bibleHoldFrom("""{"something":"else"}"""))
    }
}
