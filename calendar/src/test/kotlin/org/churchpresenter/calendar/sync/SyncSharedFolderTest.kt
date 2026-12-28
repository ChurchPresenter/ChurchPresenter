package org.churchpresenter.calendar.sync

import org.churchpresenter.calendar.CalendarStore
import org.churchpresenter.calendar.model.CalendarDocument
import org.churchpresenter.calendar.model.PlannedService
import org.churchpresenter.core.models.songs.SongItem
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.LocalDate
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Two computers keeping one calendar folder, each syncing it to an instance of its own. */
class SyncSharedFolderTest {

    private val folder: File = Files.createTempDirectory("calendar-shared").toFile()
    private val envelope = Envelope(ByteArray(Envelope.KEY_BYTES) { 4 })
    private val today = LocalDate.of(2026, 9, 20)
    private var clock = Instant.parse("2026-09-20T12:00:00Z")
    private val songs = listOf(
        SongItem(number = "1", title = "Shout", songbook = "Songs of Praise"),
        SongItem(number = "7", title = "Never Sung", songbook = "Hymnal"),
    )

    /** One of the computers, as a fresh start of the app would build it on every round. */
    private inner class Computer(private val instanceId: String) {
        val relay = FakeRelay(instanceId).also { it.desktopToken = TOKEN }
        private var cursor = 0L
        private val client = RelayClient("https://relay.example", instanceId, "install-$instanceId", relay)
        private val sealing = Sealing(envelope, instanceId)

        fun round() {
            val coordinator = SyncCoordinator(
                store = CalendarStore(folder),
                presetStore = null,
                client = client,
                sealing = sealing,
                installId = "install-$instanceId",
                songs = { songs },
                today = { today },
                now = { clock },
                pushed = PushedStateStore(folder),
            )
            cursor = coordinator.sync(TOKEN, cursor).cursor
            val catalog = CatalogSyncStore(folder)
            CatalogSync(catalog, client, sealing, { songs }, { null }, { today }, { clock }).push(TOKEN)
        }

        fun writes() = relay.calls.count { it.startsWith("PUT ") }
    }

    @AfterTest
    fun cleanUp() {
        folder.deleteRecursively()
    }

    @Test
    fun `two computers sharing a folder each push once, not on every round`() {
        CalendarStore(folder).save(CalendarDocument(services = listOf(service())))
        val office = Computer("office")
        val sanctuary = Computer("sanctuary")

        repeat(ROUNDS) {
            office.round()
            sanctuary.round()
            clock = clock.plusSeconds(ROUND_SECONDS)
        }

        // The calendar and the two songbooks, once each.
        assertEquals(WRITES_FOR_ONE_PUSH, office.writes())
        assertEquals(WRITES_FOR_ONE_PUSH, sanctuary.writes())
    }

    @Test
    fun `what an older version remembered still counts after an update`() {
        CalendarStore(folder).save(CalendarDocument(services = listOf(service())))
        val office = Computer("office")
        office.round()
        PushedStateStore(folder).file("office").renameTo(File(folder, "state-sync.json"))
        CatalogSyncStore(folder).file("office").renameTo(File(folder, "catalog-sync.json"))

        office.round()

        assertEquals(WRITES_FOR_ONE_PUSH, office.writes())
    }

    @Test
    fun `an instance id never names a file outside the folder`() {
        assertEquals(folder, PushedStateStore(folder).file("../../elsewhere").parentFile)
    }

    private fun service() = PlannedService(
        id = "s1",
        date = "2026-09-27",
        name = "Sunday",
        startTime = "10:00",
        updatedAt = "2026-09-19T00:00:00Z",
    )

    private companion object {
        const val TOKEN = "desk-token"
        const val ROUNDS = 4
        const val ROUND_SECONDS = 300L
        const val WRITES_FOR_ONE_PUSH = 3
    }
}
