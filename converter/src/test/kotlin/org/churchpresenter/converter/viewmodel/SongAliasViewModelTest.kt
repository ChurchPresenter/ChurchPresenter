package org.churchpresenter.converter.viewmodel

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.churchpresenter.converter.library.SongAliases
import org.churchpresenter.converter.ui.withTempDir
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The state behind the Song Alias tab: a folder read once, a pattern that only recomputes the new aliases,
 * and one write that applies them. Typing the pattern must stay cheap on a big library, which is why the
 * folder is not read again until something is written.
 */
class SongAliasViewModelTest {

    private val body = "---\nauthor: Someone\n---\n\n[Primary]\ntitle: T\n\nline\n"

    private fun song(dir: File, name: String): File = File(dir, name).apply {
        parentFile.mkdirs()
        writeText(body)
    }

    private fun model() = SongAliasViewModel(CoroutineScope(Dispatchers.Unconfined), Dispatchers.Unconfined)

    @Test
    fun `picking a folder reads it once and offers no change until a pattern is typed`() =
        withTempDir("alias-vm-pick") { dir ->
            song(dir, "0001 - One.song")
            song(dir, "0002 - Two.song")
            song(dir, "Loose.song")
            val vm = model()

            vm.chooseFolder(dir)

            assertEquals(dir, vm.directory)
            assertFalse(vm.working, "the scan is over")
            assertEquals(3, vm.entries.size)
            assertTrue(vm.changing.isEmpty(), "a blank pattern on songs with no alias changes nothing")
        }

    @Test
    fun `typing a pattern changes only the numbered songs and clears the last result`() =
        withTempDir("alias-vm-pattern") { dir ->
            song(dir, "0001 - One.song")
            song(dir, "0002 - Two.song")
            song(dir, "Loose.song")
            val vm = model()
            vm.chooseFolder(dir)
            vm.apply { written, failed -> "done $written/$failed" }

            vm.updatePattern("Ch {n}")

            assertEquals(listOf("Ch 1", "Ch 2"), vm.changing.map { it.newAlias })
            assertNull(vm.result, "a result belongs to the pattern that produced it")
        }

    @Test
    fun `applying writes the aliases, reports what was written, and reads the folder again`() =
        withTempDir("alias-vm-apply") { dir ->
            val one = song(dir, "0001 - One.song")
            val two = song(dir, "0002 - Two.song")
            val loose = song(dir, "Loose.song")
            val vm = model()
            vm.chooseFolder(dir)
            vm.updatePattern("Ch {n}")

            vm.apply { written, failed -> "wrote $written, failed $failed" }

            assertEquals("wrote 2, failed 0", vm.result)
            assertEquals("Ch 1", SongAliases.aliasIn(one.readText()))
            assertEquals("Ch 2", SongAliases.aliasIn(two.readText()))
            assertEquals(body, loose.readText(), "a song with no number is not touched")
            assertTrue(vm.changing.isEmpty(), "the folder was read again, so nothing is left to change")
            assertFalse(vm.working)
        }

    @Test
    fun `applying with no folder chosen does nothing`() {
        val vm = model()

        vm.apply { _, _ -> "never" }

        assertNull(vm.result)
        assertNull(vm.directory)
    }

    @Test
    fun `a blank pattern takes an alias off again`() = withTempDir("alias-vm-clear") { dir ->
        val one = song(dir, "0001 - One.song")
        val vm = model()
        vm.chooseFolder(dir)
        vm.updatePattern("Ch {n}")
        vm.apply { _, _ -> "set" }
        assertEquals("Ch 1", SongAliases.aliasIn(one.readText()))

        vm.updatePattern("")
        vm.apply { _, _ -> "cleared" }

        assertEquals("", SongAliases.aliasIn(one.readText()))
        assertEquals("cleared", vm.result)
    }
}
