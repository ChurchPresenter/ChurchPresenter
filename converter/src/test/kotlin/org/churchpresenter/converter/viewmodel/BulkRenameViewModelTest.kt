package org.churchpresenter.converter.viewmodel

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.churchpresenter.converter.ui.ConvertState
import org.churchpresenter.converter.ui.RenameEntry
import org.churchpresenter.converter.ui.withTempDir
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The state behind the Bulk Rename tab: the folder and options, the preview built from them, the rename
 * run and the files marked for deletion. The preview walks a folder and may read every song, so it is the
 * part that must never be built on the event thread; here it runs inline so each rule can be checked.
 */
class BulkRenameViewModelTest {

    private fun model(build: ((File, Boolean, Boolean, String) -> List<RenameEntry>)? = null) =
        if (build == null) {
            BulkRenameViewModel(CoroutineScope(Dispatchers.Unconfined), Dispatchers.Unconfined)
        } else {
            BulkRenameViewModel(CoroutineScope(Dispatchers.Unconfined), Dispatchers.Unconfined, build)
        }

    private fun song(dir: File, path: String): File = File(dir, path).apply {
        parentFile.mkdirs()
        writeText("[Primary]\ntitle: T\n\nline\n")
    }

    @Test
    fun `changing an option builds nothing until a preview is showing`() = withTempDir("rename-options") { dir ->
        val built = mutableListOf<Triple<Boolean, Boolean, String>>()
        val vm = model { _, strip, verse, case ->
            built += Triple(strip, verse, case)
            emptyList()
        }
        vm.chooseFolder(dir)

        vm.setOptions(caseOption = "UPPERCASE")
        assertTrue(built.isEmpty(), "nothing is shown yet, so there is nothing to follow")

        vm.runPreview()
        assertEquals(ConvertState.PREVIEW, vm.state)
        assertEquals(listOf(Triple(true, false, "UPPERCASE")), built)

        vm.setOptions(stripNumbers = false)
        assertEquals(Triple(false, false, "UPPERCASE"), built.last(), "a showing preview follows the options")
        assertEquals(2, built.size)
    }

    @Test
    fun `going back leaves the preview, and later changes do not rebuild it`() = withTempDir("rename-back") { dir ->
        var builds = 0
        val vm = model { _, _, _, _ ->
            builds++
            emptyList()
        }
        vm.chooseFolder(dir)
        vm.runPreview()

        vm.back()
        vm.setOptions(renameToFirstVerse = true)

        assertEquals(ConvertState.SELECT, vm.state)
        assertTrue(vm.preview.entries.isEmpty())
        assertEquals(1, builds, "only the one preview was ever built")
    }

    @Test
    fun `choosing another folder drops the old preview and log`() = withTempDir("rename-choose") { dir ->
        song(dir, "0001 - Alpha.song")
        val vm = model()
        vm.chooseFolder(dir)
        vm.runPreview()
        vm.runRename()
        assertEquals(ConvertState.DONE, vm.state)

        vm.chooseFolder(dir)

        assertEquals(ConvertState.SELECT, vm.state)
        assertTrue(vm.log.isEmpty())
        assertTrue(vm.preview.entries.isEmpty())
    }

    @Test
    fun `a rename run renames the files the preview promised, in subfolders too`() = withTempDir("rename-run") { dir ->
        song(dir, "0001 - Alpha.song")
        song(dir, "sub/0002 - Beta.song")
        val vm = model()
        vm.chooseFolder(dir)
        vm.runPreview()

        vm.runRename()

        assertEquals(ConvertState.DONE, vm.state)
        assertEquals(2, vm.log.count { it.startsWith("OK") }, vm.log.toString())
        assertTrue(File(dir, "Alpha.song").exists())
        assertTrue(File(dir, "sub/Beta.song").exists())
        assertFalse(File(dir, "0001 - Alpha.song").exists(), "the old name is gone, not copied")
    }

    @Test
    fun `a rename onto a file that is already there is skipped, not overwritten`() = withTempDir("rename-skip") { dir ->
        song(dir, "0001 - Alpha.song")
        File(dir, "Alpha.song").writeText("the other Alpha")
        val vm = model()
        vm.chooseFolder(dir)
        vm.runPreview()

        vm.runRename()

        assertTrue(vm.log.any { it.startsWith("SKIP") }, vm.log.toString())
        assertEquals("the other Alpha", File(dir, "Alpha.song").readText(), "the file in the way is untouched")
        assertTrue(File(dir, "0001 - Alpha.song").exists())
    }

    @Test
    fun `files that would take the same name in one folder are each other's matches`() =
        withTempDir("rename-same") { dir ->
            val numbered = song(dir, "0001 - Alpha.song")
            val plain = song(dir, "Alpha.song")
            val vm = model()
            vm.chooseFolder(dir)
            vm.runPreview()

            val matches = vm.preview.sameName

            assertEquals(listOf(plain), matches[numbered])
            assertEquals(listOf(numbered), matches[plain])
            assertEquals(numbered.canonicalPath, vm.preview.canonical[numbered])
        }

    @Test
    fun `deleting the marked files removes them and rebuilds the preview without them`() =
        withTempDir("rename-delete") { dir ->
            val numbered = song(dir, "0001 - Alpha.song")
            val plain = song(dir, "Alpha.song")
            val vm = model()
            vm.chooseFolder(dir)
            vm.runPreview()

            vm.toggleMarked(vm.preview.canonical.getValue(plain))
            assertEquals(1, vm.markedForDelete.size)
            vm.deleteMarked()

            assertFalse(plain.exists(), "the marked file is deleted")
            assertTrue(numbered.exists(), "and only that one")
            assertTrue(vm.markedForDelete.isEmpty())
            assertEquals(listOf(numbered), vm.preview.entries.map { it.file }, "the preview no longer lists it")
        }

    @Test
    fun `marking the same file twice unmarks it`() = withTempDir("rename-mark") { dir ->
        val vm = model()
        vm.chooseFolder(dir)

        vm.toggleMarked("/some/file.song")
        vm.toggleMarked("/some/file.song")

        assertTrue(vm.markedForDelete.isEmpty())
    }

    @Test
    fun `starting over after a run forgets the preview and the log`() = withTempDir("rename-over") { dir ->
        song(dir, "0001 - Alpha.song")
        val vm = model()
        vm.chooseFolder(dir)
        vm.runPreview()
        vm.runRename()

        vm.startOver()

        assertEquals(ConvertState.SELECT, vm.state)
        assertTrue(vm.log.isEmpty())
        assertTrue(vm.preview.entries.isEmpty())
        assertEquals(dir, vm.directory, "the folder stays chosen")
    }
}
