package org.churchpresenter.schedule

import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.churchpresenter.sharedui.filechooser.FileChooser
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The key is derived once the app says startup is over (`warmCipherAfter`), not at construction; a
 * save or open that comes first derives it itself and gets the same result.
 */
class ScheduleCipherWarmTest {

    private lateinit var home: File
    private var realHome: String? = null
    private lateinit var chooser: FileChooser
    private val created = mutableListOf<ScheduleViewModel>()

    @BeforeTest
    fun setUp() {
        realHome = System.getProperty("user.home")
        home = Files.createTempDirectory("cp-cipher-warm-test").toFile()
        System.setProperty("user.home", home.absolutePath)
        chooser = mockk()
        mockkObject(FileChooser.Companion)
        every { FileChooser.platformInstance } returns chooser
    }

    @AfterTest
    fun tearDown() {
        created.forEach { runCatching { it.dispose() } }
        created.clear()
        unmockkObject(FileChooser.Companion)
        realHome?.let { System.setProperty("user.home", it) }
        home.deleteRecursively()
    }

    private fun vm(after: suspend () -> Unit, warm: () -> Unit = ScheduleCipher::warm) =
        ScheduleViewModel(warmCipherAfter = after, warmCipher = warm).also { created.add(it) }

    @Test
    fun `the key is not derived until the gate opens, then it is, once`() {
        val parked = CountDownLatch(1)
        val open = CompletableDeferred<Unit>()
        val warmed = CountDownLatch(1)
        val calls = AtomicInteger()

        vm(after = {
            parked.countDown()
            open.await()
        }, warm = {
            calls.incrementAndGet()
            warmed.countDown()
        })

        assertTrue(parked.await(WAIT_S, TimeUnit.SECONDS), "the warm-up reached its gate")
        // It is parked at the gate, and the derivation comes after the gate in the same coroutine.
        assertEquals(0, calls.get(), "nothing is derived while the gate is shut")

        open.complete(Unit)

        assertTrue(warmed.await(WAIT_S, TimeUnit.SECONDS), "the key is derived once the gate opens")
        assertEquals(1, calls.get())
    }

    @Test
    fun `a save and an open before the gate opens work, and the gate never opening costs nothing`() = runBlocking {
        val file = File(home, "service.cps")
        coEvery { chooser.save(any(), any(), any(), any()) } returns file.toPath()
        coEvery { chooser.chooseSingle(any(), any(), any(), any()) } returns file.toPath()
        val never = CompletableDeferred<Unit>()

        val saver = vm(after = { never.await() })
        saver.addSong(1, "Amazing Grace", "Hymnal")
        saver.saveScheduleAs()
        assertTrue(file.exists())

        val loader = vm(after = { never.await() })
        loader.loadSchedule()
        withTimeout(WAIT_MS) { assertEquals(1, loader.scheduleItems.size) }
        assertTrue(!never.isCompleted)
    }

    private companion object {
        const val WAIT_S = 10L
        const val WAIT_MS = 10_000L
    }
}
