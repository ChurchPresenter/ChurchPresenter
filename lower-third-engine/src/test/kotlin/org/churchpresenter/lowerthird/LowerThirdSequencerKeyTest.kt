package org.churchpresenter.lowerthird

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.churchpresenter.atem.AtemConnectionManager
import org.churchpresenter.atem.FakeAtemSwitcher
import org.churchpresenter.settings.AtemSettings
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LowerThirdSequencerKeyTest {

    @AfterTest
    fun reset() = runBlocking {
        LowerThirdSequencer.stop()
        AtemConnectionManager.invalidate()
    }

    private fun atem(port: Int) = AtemSettings(
        host = "127.0.0.1",
        port = port,
        keyPreRollMs = 0,
        keyPostRollMs = 0,
    )

    /**
     * A fake switcher for one test, torn down in the order the sequencer requires: stopped while
     * the switcher is still answering, and only then closed.
     *
     * [LowerThirdSequencer.stop] drives a key-off at the switcher and awaits its ack, deliberately
     * — preemption is only deterministic if the previous key is off before the next goes on. A
     * switcher that has already been closed acks nothing, so that wait runs out the client's full
     * `CMD_TIMEOUT_MS` (8s) and `releaseKeyLocked` swallows the resulting failure. Closing the fake
     * first therefore cost 8 seconds per test that left a sequence running — three of them here,
     * 24 of this suite's 24 seconds — and bought a teardown that exercised the timeout path rather
     * than the key-off it is meant to perform.
     */
    private fun withSwitcher(block: (FakeAtemSwitcher) -> Unit) {
        FakeAtemSwitcher().use { fake ->
            try {
                block(fake)
            } finally {
                runBlocking { LowerThirdSequencer.stop() }
            }
        }
    }

    private fun dskCommands(fake: FakeAtemSwitcher) =
        fake.commandsNamed("CDsL") + fake.commandsNamed("DDsA")

    private fun awaitDsk(fake: FakeAtemSwitcher): List<ByteArray> = runBlocking {
        withTimeout(5_000) {
            while (dskCommands(fake).isEmpty()) yield()
            dskCommands(fake)
        }
    }

    /** Runs a sequence and returns once the lower third itself has reached the UI layer. */
    private fun runAndAwaitShow(
        fake: FakeAtemSwitcher,
        mixEffect: Int? = 0,
        keyer: Int? = 0,
        useDownstreamKey: Boolean = false,
    ): String? = runBlocking {
        val shown = Channel<LowerThirdSequencer.ShowRequest>(capacity = 1)
        val collector = launch { LowerThirdSequencer.onShow.collect { shown.trySend(it) } }
        LowerThirdSequencer.onShow.subscriptionCount.first { it > 0 }
        val keyError = LowerThirdSequencer.run(
            clip = LowerThirdClip(
                name = "Welcome",
                json = "{}",
                durationMs = 0L,
                pauseAtFrame = false,
                pauseDurationMs = 0L,
            ),
            key = LowerThirdKey(mixEffect = mixEffect, keyer = keyer, useDownstreamKey = useDownstreamKey),
            atem = atem(fake.port),
            autoEnd = false,
        )
        withTimeout(5_000) { shown.receive() }
        collector.cancel()
        keyError
    }

    @Test
    fun `going live cuts the upstream key on air`() {
        withSwitcher { fake ->
            val keyError = runAndAwaitShow(fake, mixEffect = 1, keyer = 2)

            assertNull(keyError, "the switcher answered, so there is nothing to report")
            val cmd = fake.awaitCommandsNamed("CKOn", 1).first()
            assertEquals(1, cmd[0].toInt())
            assertEquals(2, cmd[1].toInt())
            assertEquals(1, cmd[2].toInt(), "the key goes ON as the lower third starts")
        }
    }

    @Test
    fun `stopping cuts the same key back off`() {
        withSwitcher { fake ->
            runAndAwaitShow(fake, mixEffect = 1, keyer = 2)
            fake.awaitCommandsNamed("CKOn", 1)

            runBlocking { LowerThirdSequencer.stop() }

            val cuts = fake.awaitCommandsNamed("CKOn", 2)
            assertEquals(0, cuts.last()[2].toInt(), "the key must come off the air again")
            assertEquals(1, cuts.last()[0].toInt(), "and off the M/E it went on")
            assertEquals(2, cuts.last()[1].toInt())
        }
    }

    @Test
    fun `a downstream key is driven as a DSK rather than an upstream keyer`() {
        withSwitcher { fake ->
            runAndAwaitShow(fake, mixEffect = 0, keyer = 1, useDownstreamKey = true)

            assertEquals(1, awaitDsk(fake).first()[0].toInt(), "byte 0 is the DSK index")
            assertTrue(fake.commandsNamed("CKOn").isEmpty(), "a DSK lower third must not touch an upstream keyer")
        }
    }

    @Test
    fun `a downstream key is taken off the same way`() {
        withSwitcher { fake ->
            runAndAwaitShow(fake, mixEffect = 0, keyer = 1, useDownstreamKey = true)
            awaitDsk(fake)

            runBlocking { LowerThirdSequencer.stop() }

            runBlocking { withTimeout(5_000) { while (dskCommands(fake).size < 2) yield() } }
            assertTrue(fake.commandsNamed("CKOn").isEmpty())
        }
    }

    @Test
    fun `a sequence with no keyer configured never opens a connection`() {
        withSwitcher { fake ->
            val keyError = runAndAwaitShow(fake, mixEffect = null, keyer = null)

            assertNull(keyError)
            assertTrue(fake.received.isEmpty(), "nothing was asked of the switcher at all")
        }
    }

    @Test
    fun `a keyer with no mix effect is not driven either`() {
        withSwitcher { fake ->
            val keyError = runAndAwaitShow(fake, mixEffect = null, keyer = 2)

            assertNull(keyError)
            assertTrue(fake.received.isEmpty())
        }
    }

    @Test
    fun `a mix effect with no keyer is not driven either`() {
        withSwitcher { fake ->
            val keyError = runAndAwaitShow(fake, mixEffect = 1, keyer = null)

            assertNull(keyError)
            assertTrue(fake.received.isEmpty())
        }
    }

    @Test
    fun `a key with no switcher address set is not driven`() {
        withSwitcher { fake ->
            val keyError = runBlocking {
                LowerThirdSequencer.run(
                    clip = LowerThirdClip("Welcome", "{}", durationMs = 0L, pauseAtFrame = false, pauseDurationMs = 0L),
                    key = LowerThirdKey(mixEffect = 0, keyer = 0),
                    atem = AtemSettings(),
                    autoEnd = false,
                )
            }

            assertNull(keyError, "with no host there is nothing to fail")
            assertTrue(fake.received.isEmpty())
        }
    }

    @Test
    fun `a preempting sequence takes the previous key off before its own goes on`() {
        withSwitcher { fake ->
            runAndAwaitShow(fake, mixEffect = 1, keyer = 2)
            fake.awaitCommandsNamed("CKOn", 1)

            runAndAwaitShow(fake, mixEffect = 3, keyer = 0)

            val cuts = fake.awaitCommandsNamed("CKOn", 3)
            assertEquals(0, cuts[1][2].toInt(), "the first key comes off")
            assertEquals(1, cuts[1][0].toInt())
            assertEquals(1, cuts[2][2].toInt(), "before the second goes on")
            assertEquals(3, cuts[2][0].toInt())
        }
    }

    @Test
    fun `a sequence that ends on its own takes the key off with it`() {
        withSwitcher { fake ->
            val cleared = Channel<Unit>(capacity = 1)
            runBlocking {
                val collector = launch { LowerThirdSequencer.onClear.collect { cleared.trySend(Unit) } }
                LowerThirdSequencer.onClear.subscriptionCount.first { it > 0 }
                LowerThirdSequencer.run(
                    clip = LowerThirdClip(
                        name = "AutoEnd",
                        json = "{}",
                        durationMs = 0L,
                        pauseAtFrame = false,
                        pauseDurationMs = 0L,
                    ),
                    key = LowerThirdKey(mixEffect = 1, keyer = 2),
                    atem = atem(fake.port),
                    autoEnd = true,
                )
                // `run` starts by stopping whatever came before, and that stop sends an onClear of
                // its own -- so the first clear is not this sequence ending. Its end is the status
                // going back to idle, which the sequencer sets before it sends the closing clear.
                withTimeout(5_000) { LowerThirdSequencer.status.first { it == "idle" } }
                withTimeout(5_000) { cleared.receive() }
                collector.cancel()
            }

            val cuts = fake.awaitCommandsNamed("CKOn", 2)
            assertEquals(0, cuts.last()[2].toInt())
            assertEquals("idle", LowerThirdSequencer.status.value)
        }
    }
}
