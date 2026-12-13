package org.churchpresenter.converter.viewmodel

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.churchpresenter.converter.ui.ConvertState
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The state behind a conversion panel, without a window: which files were chosen, the preview, the
 * progress and the log. The panels only draw this, so the rules that keep an operator from converting
 * the wrong thing live here.
 */
class ConversionViewModelTest {

    /** A job that records what it was asked and converts any file but one named `bad…`. */
    private class FakeJob : ConversionJob<String> {
        val previewed = mutableListOf<Pair<List<File>, File?>>()
        var whileBuildingPreview: () -> Unit = {}

        override fun preview(files: List<File>, destination: File?): String {
            previewed += files to destination
            whileBuildingPreview()
            return "preview of ${files.size}"
        }

        override fun converterFor(files: List<File>, destination: File?): (File) -> List<String> = { file ->
            if (file.name.startsWith("bad")) {
                listOf("ERROR: ${file.name} - broken")
            } else {
                listOf("OK: ${file.name} -> ${file.nameWithoutExtension}.song")
            }
        }
    }

    private fun model(job: FakeJob = FakeJob(), onConverted: () -> Unit = {}) = ConversionViewModel(
        scope = CoroutineScope(Dispatchers.Unconfined),
        job = job,
        io = Dispatchers.Unconfined,
        onConverted = onConverted,
    )

    private fun files(vararg names: String) = names.map { File(it) }

    @Test
    fun `choosing nothing leaves the panel as it was`() {
        val vm = model()
        vm.choose(files("a.sng"), "one file")

        vm.choose(emptyList(), "none")

        assertEquals(files("a.sng"), vm.files)
        assertEquals("one file", vm.summary)
    }

    @Test
    fun `choosing files forgets an earlier run's results`() {
        val vm = model()
        vm.choose(files("a.sng"), "one file")
        vm.runConvert()
        assertEquals(ConvertState.DONE, vm.state)

        vm.choose(files("b.sng", "c.sng"), "two files")

        assertEquals(ConvertState.SELECT, vm.state)
        assertTrue(vm.log.isEmpty(), "the old log belongs to the old files")
        assertEquals(0, vm.completed)
    }

    @Test
    fun `a preview is built for the chosen files and the chosen destination`() {
        val job = FakeJob()
        val vm = model(job)
        vm.choose(files("a.sng", "b.sng"), "two files")
        vm.chooseOutputDir(File("out"))

        vm.runPreview()

        assertEquals(ConvertState.PREVIEW, vm.state)
        assertEquals("preview of 2", vm.preview)
        assertEquals(listOf<Pair<List<File>, File?>>(files("a.sng", "b.sng") to File("out")), job.previewed)
        assertEquals(false, vm.previewing, "the spinner stops once the preview is in")
    }

    @Test
    fun `a preview that finishes after the files changed is dropped`() {
        val job = FakeJob()
        val vm = model(job)
        vm.choose(files("a.sng"), "one file")
        job.whileBuildingPreview = { vm.choose(files("other.sng"), "another") }

        vm.runPreview()

        assertNull(vm.preview, "a preview of files that are no longer chosen must not be shown")
        assertEquals(ConvertState.SELECT, vm.state)
        assertEquals(files("other.sng"), vm.files)
    }

    @Test
    fun `going back from the preview keeps the files`() {
        val vm = model()
        vm.choose(files("a.sng"), "one file")
        vm.runPreview()

        vm.backToSelect()

        assertEquals(ConvertState.SELECT, vm.state)
        assertNull(vm.preview)
        assertEquals(files("a.sng"), vm.files)
    }

    @Test
    fun `converting logs every file, counts them, and tells the panel once`() {
        var told = 0
        val vm = model(onConverted = { told++ })
        vm.choose(files("a.sng", "bad.sng", "c.sng"), "three files")

        vm.runConvert()

        assertEquals(ConvertState.DONE, vm.state)
        assertEquals(3, vm.completed)
        assertEquals(
            listOf("OK: a.sng -> a.song", "ERROR: bad.sng - broken", "OK: c.sng -> c.song"),
            vm.log,
        )
        assertEquals(1, told, "one run is one notice, however many files it converted")
    }

    @Test
    fun `a run that converted nothing does not announce a conversion`() {
        var told = 0
        val vm = model(onConverted = { told++ })
        vm.choose(files("bad1.sng", "bad2.sng"), "two files")

        vm.runConvert()

        assertEquals(ConvertState.DONE, vm.state)
        assertEquals(0, told)
    }

    @Test
    fun `starting over forgets the files and everything that came of them`() {
        val vm = model()
        vm.choose(files("a.sng"), "one file")
        vm.runConvert()

        vm.startOver()

        assertTrue(vm.files.isEmpty())
        assertEquals("", vm.summary)
        assertTrue(vm.log.isEmpty())
        assertEquals(ConvertState.SELECT, vm.state)
    }

    @Test
    fun `a chosen folder is searched and described by what was found`() {
        val vm = model()

        vm.chooseFolder(File("songs"), find = { files("one.sng", "two.sng") }) { "${it.size} found" }

        assertEquals(files("one.sng", "two.sng"), vm.files)
        assertEquals("2 found", vm.summary)
    }

    @Test
    fun `a folder with nothing in it chooses nothing`() {
        val vm = model()
        vm.choose(files("kept.sng"), "kept")

        vm.chooseFolder(File("empty"), find = { emptyList() }) { "0 found" }

        assertEquals(files("kept.sng"), vm.files, "an empty search must not wipe the choice")
    }
}
