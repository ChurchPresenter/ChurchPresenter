package org.churchpresenter.calendar.sync

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** A sealed service is believed only under its own id, and the songbook records split where they must. */
class SealedRecordIdTest {

    private val envelope = Envelope(ByteArray(Envelope.KEY_BYTES) { 5 })
    private val sealing = Sealing(envelope, "inst")

    @Test
    fun `a service sealed under another record's id is not opened as that record`() {
        val service = RemoteService(id = "real", date = "2026-09-20", startTime = "10:00", name = "Sunday")
        val text = Json.encodeToString(RemoteService.serializer(), service)
        val box = envelope.seal(text.toByteArray(), "inst", "other")
        val swapped = SealedRecord(id = "other", keepUntil = "2027-01-01", box = box)

        assertNull(sealing.open(swapped))
        assertEquals("real", sealing.open(sealing.seal(service))?.id)
    }

    @Test
    fun `no songs make no parts, and a part is cut before it passes the size cap`() {
        val big = "x".repeat(WireLimits.CATALOG_PART_BYTES / 2 + 100)
        val songs = (1..3).map { CatalogSong(n = "$it", t = big) }

        assertEquals(emptyList(), Projection.catalogParts(emptyList()))
        assertEquals(listOf(1, 1, 1), Projection.catalogParts(songs).map { it.size })
    }
}
