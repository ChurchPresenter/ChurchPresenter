package org.churchpresenter.server

import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.plugins.websocket.WebSocketException
import org.churchpresenter.settings.utils.Constants
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.nio.channels.UnresolvedAddressException
import javax.net.ssl.SSLException
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * What a **follower** does with each message its primary sends over the link.
 *
 * This is the whole inbound contract for multi-room mirroring, and it is pure: a raw JSON string in,
 * a callback out. The socket that delivers those strings needs a live primary; the dispatch does not,
 * and it is where the behaviour lives.
 *
 * Two properties run through every case and both matter more than the happy path:
 *
 *  * **A malformed payload is dropped, not propagated.** These arrive from a primary that may be a
 *    different version, so an unknown type or a payload that will not decode has to leave the
 *    follower showing what it was showing. Firing a callback with junk would put junk on the wall of
 *    a room nobody is watching from.
 *  * **Every decoded message counts as liveness**, including ones this build cannot act on. The UI's
 *    "last update Xs ago" is what tells an operator the link is alive rather than frozen, so it must
 *    tick on anything that arrived intact.
 */
class InstanceLinkMessageTest {

    @BeforeTest
    fun setUp() {
        // InstanceLinkLogger resolves its path from user.home once per JVM and every branch logs.
        TestSingletons.latchToTestHome()
    }

    /** Records what the client handed back. */
    private class Recorder {
        val schedules = mutableListOf<List<ScheduleItemDto>>()
        val liveStates = mutableListOf<LiveStateDto>()
        val songSections = mutableListOf<Int>()
        val slides = mutableListOf<String>()
        var displayCleared = 0
        var bibleUpdated = 0
        var picturesUpdated = 0
        var backgroundsUpdated = 0
        var messagesReceived = 0
    }

    private fun clientWith(r: Recorder) = InstanceLinkClient(
        onStatusChanged = { },
        onScheduleUpdated = { r.schedules += it },
        onLiveStateUpdated = { r.liveStates += it },
        onDisplayCleared = { r.displayCleared++ },
        onSongSectionSelected = { r.songSections += it },
        onPresentationSlideChanged = { id, index, total, playing, live ->
            r.slides += "$id:$index:$total:$playing:$live"
        },
        onSongsUpdated = { },
        onMessageReceived = { r.messagesReceived++ },
        onBibleUpdated = { r.bibleUpdated++ },
        onPicturesUpdated = { r.picturesUpdated++ },
        onBackgroundsUpdated = { r.backgroundsUpdated++ },
    )

    private fun envelope(type: String, payload: String) =
        """{"type":"$type","payload":${quote(payload)}}"""

    private fun quote(s: String) = buildString {
        append('"')
        s.forEach {
            if (it == '"' || it == '\\') {
                append('\\')
                append(it)
            } else {
                append(it)
            }
        }
        append('"')
    }

    // ── Messages that carry a payload ───────────────────────────────────────────

    @Test
    fun `a schedule update hands over the items it carried`() {
        val r = Recorder()
        clientWith(r).handleMessage(
            envelope(Constants.WS_EVENT_SCHEDULE_UPDATED, """{"items":[],"total":0}"""),
        )

        assertEquals(1, r.schedules.size, "the follower must be told the schedule changed")
    }

    @Test
    fun `a live state change hands over the state`() {
        val r = Recorder()
        clientWith(r).handleMessage(
            envelope(Constants.WS_EVENT_LIVE_STATE_CHANGED, """{"contentType":"BIBLE"}"""),
        )

        assertEquals(1, r.liveStates.size)
        assertEquals("BIBLE", r.liveStates[0].contentType)
    }

    @Test
    fun `a song section selection is read as an index`() {
        val r = Recorder()
        clientWith(r).handleMessage(envelope(Constants.WS_EVENT_SONG_SECTION_SELECTED, "3"))

        assertEquals(listOf(3), r.songSections)
    }

    @Test
    fun `a presentation slide change carries id, position and playback state`() {
        val r = Recorder()
        clientWith(r).handleMessage(
            envelope(
                Constants.WS_EVENT_PRESENTATION_SLIDE_CHANGED,
                """{"id":"deck-1","index":4,"total":20,"isPlaying":true,"isLive":true}""",
            ),
        )

        assertEquals(listOf("deck-1:4:20:true:true"), r.slides)
    }

    @Test
    fun `a slide change without playback flags defaults them to false`() {
        val r = Recorder()
        clientWith(r).handleMessage(
            envelope(Constants.WS_EVENT_PRESENTATION_SLIDE_CHANGED, """{"id":"d","index":0,"total":3}"""),
        )

        // An older primary omits these; assuming "playing" would start a follower's auto-advance
        // against a deck the primary is holding still.
        assertEquals(listOf("d:0:3:false:false"), r.slides)
    }

    // ── Messages that are pure signals ──────────────────────────────────────────

    @Test
    fun `a payload that cannot be read reaches nobody`() {
        val r = Recorder()
        val songs = mutableListOf<Any>()
        val c = InstanceLinkClient(
            onStatusChanged = { },
            onScheduleUpdated = { r.schedules += it },
            onLiveStateUpdated = { r.liveStates += it },
            onDisplayCleared = { },
            onSongSectionSelected = { r.songSections += it },
            onPresentationSlideChanged = { id, _, _, _, _ -> r.slides += id },
            onSongsUpdated = { songs += it },
        )

        c.handleMessage(envelope(Constants.WS_EVENT_SCHEDULE_UPDATED, "not json"))
        c.handleMessage(envelope(Constants.WS_EVENT_SONGS_UPDATED, """{"song-book":"not a list"}"""))
        c.handleMessage(envelope(Constants.WS_EVENT_SONG_SECTION_SELECTED, "three"))
        c.handleMessage(envelope(Constants.WS_EVENT_COMMAND_ACK, """{"commandId":"nobody-asked","ok":true}"""))
        c.handleMessage(envelope(Constants.WS_EVENT_COMMAND_ACK, "not json"))
        c.handleMessage("this is not an envelope")

        assertTrue(r.schedules.isEmpty() && songs.isEmpty() && r.songSections.isEmpty())
    }

    @Test
    fun `a song catalog update hands the catalog over`() {
        val songs = mutableListOf<Any>()
        val c = InstanceLinkClient(
            onStatusChanged = { },
            onScheduleUpdated = { },
            onLiveStateUpdated = { },
            onDisplayCleared = { },
            onSongSectionSelected = { },
            onPresentationSlideChanged = { _, _, _, _, _ -> },
            onSongsUpdated = { songs += it },
        )
        c.handleMessage(envelope(Constants.WS_EVENT_SONGS_UPDATED, """{"song-book":[],"songBooks":0,"total":0}"""))
        assertEquals(1, songs.size)
    }

    @Test
    fun `a slide change missing its id, position or count is dropped`() {
        val r = Recorder()
        val c = clientWith(r)
        listOf(
            "not json",
            """{"index":1,"total":3}""",
            """{"id":"d","total":3}""",
            """{"id":"d","index":1}""",
        ).forEach { c.handleMessage(envelope(Constants.WS_EVENT_PRESENTATION_SLIDE_CHANGED, it)) }
        assertTrue(r.slides.isEmpty())
    }

    @Test
    fun `the signal-only messages each reach their own callback`() {
        val r = Recorder()
        val c = clientWith(r)
        c.handleMessage(envelope(Constants.WS_EVENT_DISPLAY_CLEARED, ""))
        c.handleMessage(envelope(Constants.WS_EVENT_BIBLE_UPDATED, ""))
        c.handleMessage(envelope(Constants.WS_EVENT_PICTURES_UPDATED, ""))
        c.handleMessage(envelope(Constants.WS_EVENT_BACKGROUNDS_UPDATED, ""))

        // Each is a cache-invalidation or blanking signal; crossing them would re-download the wrong
        // thing or blank a screen that should still be showing content.
        assertEquals(1, r.displayCleared)
        assertEquals(1, r.bibleUpdated)
        assertEquals(1, r.picturesUpdated)
        assertEquals(1, r.backgroundsUpdated)
    }

    // ── Malformed and unknown input ─────────────────────────────────────────────

    @Test
    fun `a message that is not valid JSON is dropped`() {
        val r = Recorder()
        clientWith(r).handleMessage("this is not json")

        assertTrue(r.schedules.isEmpty() && r.liveStates.isEmpty())
        assertEquals(0, r.messagesReceived, "an undecodable envelope is not a sign of life")
    }

    @Test
    fun `an unknown message type is ignored but still counts as liveness`() {
        val r = Recorder()
        clientWith(r).handleMessage(envelope("something_from_a_newer_version", "{}"))

        assertEquals(0, r.displayCleared)
        // It arrived and decoded, so the link is demonstrably alive even though this build cannot
        // act on it. Not counting it would show a working link as frozen.
        assertEquals(1, r.messagesReceived)
    }

    @Test
    fun `a schedule update whose payload will not decode changes nothing`() {
        val r = Recorder()
        clientWith(r).handleMessage(envelope(Constants.WS_EVENT_SCHEDULE_UPDATED, "not-a-schedule"))

        // Better to keep showing the previous schedule than to replace it with nothing.
        assertTrue(r.schedules.isEmpty())
        assertEquals(1, r.messagesReceived, "the envelope still decoded")
    }

    @Test
    fun `a live state whose payload will not decode leaves the output alone`() {
        val r = Recorder()
        clientWith(r).handleMessage(envelope(Constants.WS_EVENT_LIVE_STATE_CHANGED, "{"))

        assertTrue(r.liveStates.isEmpty())
    }

    @Test
    fun `a song section that is not a number is ignored`() {
        val r = Recorder()
        clientWith(r).handleMessage(envelope(Constants.WS_EVENT_SONG_SECTION_SELECTED, "verse two"))

        assertTrue(r.songSections.isEmpty())
    }

    @Test
    fun `a slide change missing its id or position is ignored`() {
        val r = Recorder()
        val c = clientWith(r)
        c.handleMessage(envelope(Constants.WS_EVENT_PRESENTATION_SLIDE_CHANGED, """{"index":1,"total":2}"""))
        c.handleMessage(envelope(Constants.WS_EVENT_PRESENTATION_SLIDE_CHANGED, """{"id":"d","total":2}"""))
        c.handleMessage(envelope(Constants.WS_EVENT_PRESENTATION_SLIDE_CHANGED, """{"id":"d","index":1}"""))

        // All three fields are required to point at a slide; guessing any of them shows the wrong one.
        assertTrue(r.slides.isEmpty())
        assertEquals(3, r.messagesReceived, "they decoded, they were just unusable")
    }

    // ── Connection failure classification ───────────────────────────────────────

    @Test
    fun `each connection failure is classified for the operator`() {
        val c = clientWith(Recorder())

        // The follower shows this to whoever is setting the link up, and each one points at a
        // different fix: the port, the hostname, the network, or the certificate.
        assertEquals("refused", ConnectFailures.classifyConnectFailure(ConnectException("no")))
        assertEquals("dns", ConnectFailures.classifyConnectFailure(UnknownHostException("no")))
        assertEquals("timeout", ConnectFailures.classifyConnectFailure(SocketTimeoutException("no")))
        assertEquals("tls", ConnectFailures.classifyConnectFailure(SSLException("no")))
    }

    @Test
    fun `a connect failure report carries the port but not the peer's address`() {
        val c = clientWith(Recorder())

        // The message ktor actually produces, from a report in the field.
        val redacted = ConnectFailures.redactedConnectFailure(
            "Connect timeout has expired [url=ws://192.168.1.100:8765/ws, connect_timeout=5000 ms]",
        )

        assertEquals(
            "Connect timeout has expired [url=ws://<peer>:8765/ws, connect_timeout=5000 ms]",
            redacted,
            "the address of a church's own machine is not ours to keep, and nothing scrubs a report " +
                "for private addresses — but the port is a real misconfiguration worth seeing",
        )
    }

    @Test
    fun `redacting a connect failure leaves the diagnosis intact`() {
        val c = clientWith(Recorder())

        assertEquals("No route to host", ConnectFailures.redactedConnectFailure("No route to host"))
    }

    @Test
    fun `a failure with no message is described by its class`() {
        // ktor CIO's UnresolvedAddressException carries no message. It used to arrive as "none",
        // which said nothing about which failure it was (CHURCH-PRESENTER-DESKTOP-DM).
        assertEquals(
            "UnresolvedAddressException",
            ConnectFailures.describeConnectFailure(UnresolvedAddressException()),
        )
        assertEquals(
            "failed [url=ws://<peer>:8765/ws]",
            ConnectFailures.describeConnectFailure(IOException("failed [url=ws://10.0.0.5:8765/ws]")),
            "a message, when there is one, is still redacted",
        )
    }

    @Test
    fun `an address that does not resolve is a setup mistake and is not reported`() {
        // CHURCH-PRESENTER-DESKTOP-DM: a Host field holding "host:port" or a whole URL made the
        // client ask for ws://192.168.0.112:8765:8765/ws, which ktor cannot resolve.
        val kind = ConnectFailures.classifyConnectFailure(UnresolvedAddressException())

        assertEquals("bad_address", kind)
        assertFalse(ConnectFailures.shouldReportConnectFailure(kind, consecutiveFailures = 1))
        assertFalse(ConnectFailures.shouldReportConnectFailure(kind, consecutiveFailures = 10))
    }

    @Test
    fun `a port where something else answers is not a primary and is not reported`() {
        val kind = ConnectFailures.classifyConnectFailure(
            WebSocketException("Handshake exception, expected status code 101 but was 404"),
        )

        assertEquals("not_primary", kind)
        assertEquals(
            "not_primary",
            ConnectFailures.classifyConnectFailure(
                WebSocketException("Handshake exception, expected status code 101 but was 200"),
            ),
            "any status but 101 means the upgrade was refused",
        )
        assertFalse(ConnectFailures.shouldReportConnectFailure(kind, consecutiveFailures = 1))
    }

    @Test
    fun `a websocket failure that is not a refused upgrade is still reported`() {
        val kind = ConnectFailures.classifyConnectFailure(WebSocketException("something else"))

        assertEquals("other", kind)
        assertTrue(ConnectFailures.shouldReportConnectFailure(kind, consecutiveFailures = 1))
    }

    @Test
    fun `a secure peer is redacted the same way`() {
        val c = clientWith(Recorder())

        assertEquals(
            "failed [url=wss://<peer>:443/ws]",
            ConnectFailures.redactedConnectFailure("failed [url=wss://studio.example.org:443/ws]"),
            "a hostname names the church as surely as its address does",
        )
    }

    @Test
    fun `a ping timeout is classified and kept quiet like a refused connection`() {
        val c = clientWith(Recorder())

        // ktor's own pinger raises this when the primary misses the keepalive window. That is what
        // the heartbeat exists to notice: the link drops, the backoff reconnects, the operator sees
        // the status change. Five churches filed it as a defect because "other" reports the first
        // time it ever happens.
        val kind = ConnectFailures.classifyConnectFailure(IOException("Ping timeout"))

        assertEquals("ping_timeout", kind)
        assertFalse(
            ConnectFailures.shouldReportConnectFailure(kind, consecutiveFailures = 1),
            "one dropped keepalive on a hall's wifi is not worth an issue",
        )
        assertFalse(
            ConnectFailures.shouldReportConnectFailure(kind, consecutiveFailures = 10),
            "a primary that has gone away is not a defect however long it stays gone",
        )
    }

    @Test
    fun `a connect timeout is kept quiet like a refused connection`() {
        val c = clientWith(Recorder())

        // One stored address produced 767 reports from three churches in seventeen days, every one
        // of them a first failure: a follower left pointing at a machine that is switched off times
        // out on every attempt, and `consecutiveFailures` restarts with the loop. Whether an absent
        // primary refuses a connection or never answers it is a property of the network between the
        // two machines, not of anything the operator did — so the two belong in the same bucket.
        val kind = ConnectFailures.classifyConnectFailure(
            ConnectTimeoutException("Connect timeout has expired [url=ws://host:8765/ws]"),
        )

        assertEquals("timeout", kind)
        assertFalse(
            ConnectFailures.shouldReportConnectFailure(kind, consecutiveFailures = 1),
            "a primary that is simply switched off is not a defect to file",
        )
        assertFalse(
            ConnectFailures.shouldReportConnectFailure(kind, consecutiveFailures = 10),
            "a primary that is switched off is not a defect however long it stays off",
        )
    }

    @Test
    fun `an IOException that is not a ping timeout is still reported the first time`() {
        val c = clientWith(Recorder())
        val kind = ConnectFailures.classifyConnectFailure(IOException("broken pipe"))

        assertEquals("other", kind)
        assertTrue(ConnectFailures.shouldReportConnectFailure(kind, consecutiveFailures = 1))
    }

    @Test
    fun `an unrecognised failure is classified rather than dropped`() {
        val c = clientWith(Recorder())

        assertEquals("other", ConnectFailures.classifyConnectFailure(IllegalStateException("something else")))
    }

    @Test
    fun `a ktor connect timeout is a timeout and not a refusal`() {
        val c = clientWith(Recorder())

        // ConnectTimeoutException extends java.net.ConnectException, so an `is ConnectException`
        // arm placed first swallows it and every timed-out connect is filed as "refused" — the
        // bucket that means the operator has not started the primary yet. The two point at
        // different fixes, so the order of the arms is the behaviour here.
        assertEquals(
            "timeout",
            ConnectFailures.classifyConnectFailure(
                ConnectTimeoutException("Connect timeout has expired [url=ws://host:8763/ws]"),
            ),
        )
    }

    @Test
    fun `a benign run is never reported, however long it lasts`() {
        val c = clientWith(Recorder())

        // CHURCH-PRESENTER-DESKTOP-DM: reporting a benign run once, at its 10th failure, still filed
        // on every launch, because the count starts again with the connect loop — a follower whose
        // primary simply was not running reported "connection failed" each time the app started.
        // The Log.warn breadcrumb and the Instance Link log keep every failure.
        for (kind in listOf("refused", "dns", "ping_timeout", "timeout", "bad_address", "not_primary")) {
            val reported = (1..5_000).filter { n -> ConnectFailures.shouldReportConnectFailure(kind, n) }
            assertEquals(emptyList(), reported, kind)
        }
    }

    @Test
    fun `a failure that suggests a regression keeps reporting while it lasts`() {
        val c = clientWith(Recorder())

        val reported = (1..1_000).filter { n -> ConnectFailures.shouldReportConnectFailure("tls", n) }
        assertEquals(listOf(1, 10, 20, 30, 40, 50, 60, 70, 80, 90, 100), reported.take(11))
        assertEquals(1_000, reported.last())
    }

    @Test
    fun `a failure that suggests a regression reports the first time`() {
        val c = clientWith(Recorder())

        // `timeout` used to be in this list and is not any more: a certificate that will not verify
        // or an unrecognised exception says something is broken, where a connect that never answers
        // says only that the machine at the other end is off. See the timeout test above.
        for (kind in listOf("tls", "other")) {
            assertTrue(ConnectFailures.shouldReportConnectFailure(kind, consecutiveFailures = 1), kind)
        }
    }

    @Test
    fun `the report cadence widens instead of reporting every 10th failure forever`() {
        val c = clientWith(Recorder())

        // CHURCH-PRESENTER-DESKTOP-68: a permanently unreachable peer (wrong IP, powered off)
        // reached 780 consecutive "timeout" failures and 78 Sentry warnings under the old flat
        // modulo-10 cadence. The interval must widen a decade at a time instead.
        assertEquals(10, ConnectFailures.reportIntervalFor(consecutiveFailures = 1))
        assertEquals(10, ConnectFailures.reportIntervalFor(consecutiveFailures = 99))
        assertEquals(100, ConnectFailures.reportIntervalFor(consecutiveFailures = 100))
        assertEquals(100, ConnectFailures.reportIntervalFor(consecutiveFailures = 999))
        assertEquals(1000, ConnectFailures.reportIntervalFor(consecutiveFailures = 1000))
        assertEquals(
            100,
            ConnectFailures.reportIntervalFor(consecutiveFailures = 780),
            "780 is the reported issue's own streak length",
        )
    }

    @Test
    fun `a long non-benign streak reports far less than once per 10 attempts`() {
        val c = clientWith(Recorder())

        // Counting every report a certificate failure would generate from 1 through 780 consecutive
        // failures: a flat every-10th cadence reports 78 times; the widening one must report
        // noticeably fewer times over the same run while still surfacing periodically.
        val reportsUnderNewCadence = (1..780).count { n -> ConnectFailures.shouldReportConnectFailure("tls", n) }
        assertTrue(
            reportsUnderNewCadence < 30,
            "expected the widened cadence to report well under the old flat rate of 78, got $reportsUnderNewCadence",
        )
        assertTrue(reportsUnderNewCadence > 0, "a permanently dead peer must still surface periodically")
    }
}
