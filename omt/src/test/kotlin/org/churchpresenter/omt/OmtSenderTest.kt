package org.churchpresenter.omt

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val HALF_RED = 0x80FF0000.toInt()

/** More repeats than a sender waits on a silent tap. */
private const val PAST_PATIENCE = 61

class OmtSenderTest {

    private fun stillSender(lib: FakeOmtLibrary) =
        OmtSender(lib, "Still", OmtOutputMode.ALPHA, 30).apply {
            open()
            send(intArrayOf(HALF_RED), 1, 1)
        }

    private fun copyOf(tag: Long) = OmtCompressedFrame(tag, byteArrayOf(tag.toByte()), 1, 1)

    @Test
    fun `a repeat before any picture, or after closing, sends nothing`() {
        val lib = FakeOmtLibrary()
        val sender = OmtSender(lib, "Still", OmtOutputMode.ALPHA, 30)
        sender.sendUnchanged()
        sender.open()
        sender.sendUnchanged()
        sender.send(intArrayOf(HALF_RED), 1, 1)
        sender.close()
        sender.sendUnchanged()
        assertEquals(1, lib.sent.size)
        assertTrue(lib.compressedReceivers.isEmpty() && lib.compressedSent.isEmpty())
    }

    @Test
    fun `a still picture is encoded again until its compressed copy is back, then the copy is sent`() {
        val lib = FakeOmtLibrary()
        val sender = stillSender(lib)
        sender.sendUnchanged()
        assertEquals("FAKEHOST (Still)", lib.compressedReceivers.single().second)
        assertEquals(listOf(1L, 1L), lib.sent.map { it.tag }, "the same picture under the same tag")

        lib.arriving += copyOf(1)
        sender.sendUnchanged()
        sender.sendUnchanged()
        assertEquals(2, lib.sent.size, "nothing more is encoded")
        assertEquals(listOf(1L, 1L), lib.compressedSent.map { it.second.tag })
    }

    @Test
    fun `a copy of an earlier picture is never sent in place of the one on air`() {
        val lib = FakeOmtLibrary()
        val sender = stillSender(lib)
        sender.sendUnchanged()
        lib.arriving += copyOf(1)
        sender.sendUnchanged()

        sender.send(intArrayOf(0), 1, 1)
        lib.arriving += copyOf(1)
        sender.sendUnchanged()
        assertEquals(1, lib.compressedSent.size, "only the copy sent before the picture changed")
        assertEquals(2L, lib.sent.last().tag)

        lib.arriving += copyOf(2)
        sender.sendUnchanged()
        assertEquals(2L, lib.compressedSent.last().second.tag)
    }

    @Test
    fun `a frame looked at without its bytes is not kept as the copy`() {
        val lib = FakeOmtLibrary()
        val sender = stillSender(lib)
        sender.sendUnchanged()
        lib.arriving += OmtCompressedFrame(1, null, 1, 1)
        sender.sendUnchanged()
        assertTrue(lib.compressedSent.isEmpty())
    }

    @Test
    fun `the sender's own tap is not counted as a receiver once it has connected`() {
        val lib = FakeOmtLibrary()
        val sender = stillSender(lib)
        lib.connections = 2
        sender.sendUnchanged()
        assertEquals(2, sender.receiverCount(), "not yet connected, so both are somebody else's")
        lib.arriving += copyOf(1)
        sender.sendUnchanged()
        assertEquals(1, sender.receiverCount())
        lib.connections = 0
        assertEquals(0, sender.receiverCount(), "never fewer than none")
    }

    @Test
    fun `releasing the tap disconnects it, counts every connection again, and the next repeat reopens it`() {
        val lib = FakeOmtLibrary()
        val sender = stillSender(lib)
        sender.sendUnchanged()
        lib.arriving += copyOf(1)
        sender.sendUnchanged()
        lib.connections = 1
        sender.releaseTap()
        sender.releaseTap()
        assertEquals(1, lib.receiversDestroyed.size)
        assertEquals(1, sender.receiverCount())
        sender.sendUnchanged()
        assertEquals(2, lib.compressedReceivers.size)
    }

    @Test
    fun `a tap that stays silent is replaced`() {
        val lib = FakeOmtLibrary()
        val sender = stillSender(lib)
        repeat(PAST_PATIENCE) { sender.sendUnchanged() }
        assertEquals(2, lib.compressedReceivers.size)
        assertEquals(listOf(lib.compressedReceivers.first().first), lib.receiversDestroyed.toList())
    }

    @Test
    fun `a refused tap leaves every repeat encoded, and is asked for again only after a wait`() {
        val lib = FakeOmtLibrary().apply { refuseCompressed = true }
        val sender = stillSender(lib)
        repeat(PAST_PATIENCE - 1) { sender.sendUnchanged() }
        assertEquals(1, lib.compressedAsks)
        assertEquals(PAST_PATIENCE, lib.sent.size)
        sender.sendUnchanged()
        assertEquals(2, lib.compressedAsks)
    }

    @Test
    fun `closing disconnects the tap before the source goes`() {
        val lib = FakeOmtLibrary()
        val sender = stillSender(lib)
        sender.sendUnchanged()
        sender.close()
        assertEquals(listOf(lib.compressedReceivers.single().first), lib.receiversDestroyed.toList())
    }

    @Test
    fun `a refused sender is not open and sends nothing`() {
        val lib = FakeOmtLibrary(refuseNames = setOf("Taken"))
        val sender = OmtSender(lib, "Taken", OmtOutputMode.ALPHA, 30)
        assertFalse(sender.open())
        assertFalse(sender.isOpen)
        sender.send(IntArray(1) { HALF_RED }, 1, 1)
        assertTrue(lib.sent.isEmpty())
        assertEquals(0, sender.receiverCount())
        assertEquals("", sender.address())
    }

    @Test
    fun `opening twice creates one source, told what made it`() {
        val lib = FakeOmtLibrary()
        val sender = OmtSender(lib, "Lyrics", OmtOutputMode.ALPHA, 30, OmtQuality.MEDIUM, "ChurchPresenter", "2.0")
        assertTrue(sender.open())
        assertTrue(sender.open())
        assertEquals(listOf("Lyrics"), lib.created)
        assertEquals(listOf(OmtQuality.MEDIUM), lib.qualities)
        assertEquals(listOf(Triple("ChurchPresenter", "ChurchPresenter", "2.0")), lib.senderInformation)
        assertEquals("FAKEHOST (Lyrics)", sender.address())
    }

    @Test
    fun `no product leaves the library's own sender information`() {
        val lib = FakeOmtLibrary()
        OmtSender(lib, "Lyrics", OmtOutputMode.ALPHA, 30).open()
        assertTrue(lib.senderInformation.isEmpty())
    }

    @Test
    fun `alpha mode sends transparency, flagged`() {
        val lib = FakeOmtLibrary()
        val sender = OmtSender(lib, "Lower", OmtOutputMode.ALPHA, 30).apply { open() }
        sender.send(intArrayOf(HALF_RED), 1, 1)
        val frame = lib.sent.single()
        assertTrue(frame.alpha)
        assertContentEquals(byteArrayOf(0, 0, 0xFF.toByte(), 0x80.toByte()), frame.bytes)
        assertEquals(30_000, frame.frameRateN)
        assertEquals(1_000, frame.frameRateD)
    }

    @Test
    fun `fill mode flattens alpha and says so`() {
        val lib = FakeOmtLibrary()
        val sender = OmtSender(lib, "Fill", OmtOutputMode.FILL, 25).apply { open() }
        sender.send(intArrayOf(HALF_RED), 1, 1)
        val frame = lib.sent.single()
        assertFalse(frame.alpha)
        assertEquals(0xFF.toByte(), frame.bytes[3])
        assertEquals(25_000, frame.frameRateN)
    }

    @Test
    fun `a blank frame is fully transparent in alpha mode and black in fill mode`() {
        val alphaLib = FakeOmtLibrary()
        OmtSender(alphaLib, "a", OmtOutputMode.ALPHA, 30).apply { open() }.sendBlank(2, 1)
        assertTrue(alphaLib.sent.single().bytes.all { it == 0.toByte() }, "every byte zero, alpha included")

        val fillLib = FakeOmtLibrary()
        OmtSender(fillLib, "f", OmtOutputMode.FILL, 30).apply { open() }.sendBlank(1, 1)
        assertContentEquals(byteArrayOf(0, 0, 0, 0xFF.toByte()), fillLib.sent.single().bytes)
    }

    @Test
    fun `a blank frame of no size is not sent`() {
        val lib = FakeOmtLibrary()
        OmtSender(lib, "x", OmtOutputMode.ALPHA, 30).apply { open() }.sendBlank(0, 10)
        assertTrue(lib.sent.isEmpty())
    }

    @Test
    fun `a zero-sized frame is not sent`() {
        val lib = FakeOmtLibrary()
        OmtSender(lib, "x", OmtOutputMode.ALPHA, 30).apply { open() }.send(IntArray(0), 0, 0)
        assertTrue(lib.sent.isEmpty())
    }

    @Test
    fun `a size change regrows the buffer`() {
        val lib = FakeOmtLibrary()
        val sender = OmtSender(lib, "x", OmtOutputMode.ALPHA, 30).apply { open() }
        sender.send(IntArray(1), 1, 1)
        sender.send(IntArray(4), 2, 2)
        assertEquals(listOf(4, 16), lib.sent.map { it.bytes.size })
    }

    @Test
    fun `the receiver count is the library's connection count`() {
        val lib = FakeOmtLibrary().apply { connections = 2 }
        val sender = OmtSender(lib, "x", OmtOutputMode.ALPHA, 30).apply { open() }
        assertEquals(2, sender.receiverCount())
    }

    @Test
    fun `closing takes the source off the network once`() {
        val lib = FakeOmtLibrary()
        val sender = OmtSender(lib, "x", OmtOutputMode.ALPHA, 30).apply { open() }
        sender.close()
        sender.close()
        assertEquals(1, lib.destroyed.size)
        assertFalse(sender.isOpen)
    }

    @Test
    fun `the frame rate is kept exact over a thousand, and never zero`() {
        assertEquals(30_000, OmtSender.frameRateNumerator(30))
        assertEquals(1_000, OmtSender.frameRateNumerator(0))
    }
}
