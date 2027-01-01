@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.media.composables

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.v2.runComposeUiTest
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import org.churchpresenter.media.viewmodel.MediaViewModel
import uk.co.caprica.vlcj.player.base.ControlsApi
import uk.co.caprica.vlcj.player.base.MediaApi
import uk.co.caprica.vlcj.player.base.MediaPlayer
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SoftwarePlaybackTest {

    private val url = "https://example.org/clip.mp4"
    private val dir: File = Files.createTempDirectory("cp-software-playback").toFile()

    @AfterTest
    fun cleanUp() {
        dir.deleteRecursively()
    }

    private class Player {
        val mp = mockk<MediaPlayer>(relaxed = true)
        val media = mockk<MediaApi>(relaxed = true)
        val controls = mockk<ControlsApi>(relaxed = true)

        init {
            every { mp.media() } returns media
            every { mp.controls() } returns controls
        }
    }

    @Test
    fun `the player listens, opens the clip, and is released when it leaves`() = runComposeUiTest {
        val player = Player()
        val vm = MediaViewModel().apply { loadMedia(url, "url") }
        var shown by mutableStateOf(true)
        var released = false
        setContent {
            if (shown) {
                SoftwarePlayback(
                    vm,
                    player.mp,
                    mutableStateOf(false),
                    audioEnabled = false,
                    release = { released = true },
                    stopOn = Runnable::run,
                )
            }
        }
        waitForIdle()
        verify { player.mp.events().addMediaPlayerEventListener(any()) }
        verify { player.media.play(url, *anyVararg()) }
        shown = false
        waitForIdle()
        assertTrue(released)
        verify { player.controls.stop() }
    }

    @Test
    fun `the stop before each load runs where the player is released, not on the event thread`() = runComposeUiTest {
        val player = Player()
        val vm = MediaViewModel().apply { loadMedia(url, "url") }
        val queued = mutableListOf<Runnable>()
        setContent {
            SoftwarePlayback(vm, player.mp, mutableStateOf(false), audioEnabled = false, stopOn = { queued += it })
        }
        waitForIdle()

        verify(exactly = 0) { player.controls.stop() }
        verify(exactly = 0) { player.media.play(any<String>(), *anyVararg()) }

        // The load is first in the queue: a play or pause asked for meanwhile runs after it.
        queued.removeAt(0).run()
        waitForIdle()
        verify { player.controls.stop() }
        verify { player.media.play(url, *anyVararg()) }
    }

    @Test
    fun `nothing loaded clears the shared frame and opens nothing`() = runComposeUiTest {
        val player = Player()
        SharedVideoOutput.frame.value = ImageBitmap(1, 1)
        setContent { SoftwarePlayback(MediaViewModel(), player.mp, mutableStateOf(false), audioEnabled = false) }
        waitForIdle()
        assertNull(SharedVideoOutput.frame.value)
        verify(exactly = 0) { player.media.play(any<String>(), *anyVararg()) }
    }

    @Test
    fun `a load with sound sets the volume first`() = runComposeUiTest {
        val player = Player()
        val vm = MediaViewModel().apply {
            loadMedia(url, "url")
            audio.setVolume(0.25f)
        }
        setContent {
            SoftwarePlayback(vm, player.mp, mutableStateOf(false), audioEnabled = true, stopOn = Runnable::run)
        }
        waitForIdle()
        verify { player.mp.audio().setVolume(25) }
        verify { player.mp.audio().setMute(true) }
    }

    @Test
    fun `a subtitle VLC must burn in reopens the clip where the operator was`() = runComposeUiTest {
        val player = Player()
        val vm = MediaViewModel().apply {
            loadMedia(url, "url")
            position.setDuration(60_000L)
        }
        setContent {
            SoftwarePlayback(vm, player.mp, mutableStateOf(false), audioEnabled = false, stopOn = Runnable::run)
        }
        waitForIdle()
        vm.position.setCurrentPosition(20_000L)
        val ass = File(dir, "styled.ass").apply { writeText("[Script Info]\n") }
        vm.subtitles.addSubtitleFile(ass.path)
        waitForIdle()
        verify(exactly = 2) { player.media.play(url, *anyVararg()) }
        verify { player.controls.setTime(20_000L) }
    }

    @Test
    fun `a new clip starts from the beginning`() = runComposeUiTest {
        val player = Player()
        val vm = MediaViewModel().apply { loadMedia(url, "url") }
        setContent {
            SoftwarePlayback(vm, player.mp, mutableStateOf(false), audioEnabled = false, stopOn = Runnable::run)
        }
        waitForIdle()
        vm.position.setCurrentPosition(20_000L)
        vm.loadMedia("https://example.org/next.mp4", "url")
        waitForIdle()
        verify { player.media.play("https://example.org/next.mp4", *anyVararg()) }
        verify(exactly = 0) { player.controls.setTime(20_000L) }
    }

    @Test
    fun `a play asked for while a clip is still opening runs after it has opened`() = runComposeUiTest {
        val player = Player()
        val vm = MediaViewModel().apply { loadMedia(url, "url") }
        val queued = ArrayDeque<Runnable>()
        setContent {
            SoftwarePlayback(vm, player.mp, mutableStateOf(false), audioEnabled = false, stopOn = { queued += it })
        }
        waitForIdle()
        vm.play()
        waitForIdle()
        verify(exactly = 0) { player.controls.play() }

        while (queued.isNotEmpty()) queued.removeFirst().run()
        verifyOrder {
            player.controls.stop()
            player.media.play(url, *anyVararg())
            player.controls.play()
        }
    }

    @Test
    fun `a clip replaced before its turn is never opened`() = runComposeUiTest {
        val next = "https://example.org/next.mp4"
        val player = Player()
        val vm = MediaViewModel().apply { loadMedia(url, "url") }
        val queued = ArrayDeque<Runnable>()
        setContent {
            SoftwarePlayback(vm, player.mp, mutableStateOf(false), audioEnabled = false, stopOn = { queued += it })
        }
        waitForIdle()
        vm.loadMedia(next, "url")
        waitForIdle()

        while (queued.isNotEmpty()) queued.removeFirst().run()
        verify(exactly = 0) { player.media.play(url, *anyVararg()) }
        verify(exactly = 1) { player.media.play(next, *anyVararg()) }
    }

    @Test
    fun `a player that leaves before its clip opens only stops and releases`() = runComposeUiTest {
        val player = Player()
        val vm = MediaViewModel().apply { loadMedia(url, "url") }
        val queued = ArrayDeque<Runnable>()
        var shown by mutableStateOf(true)
        var released = false
        setContent {
            if (shown) {
                SoftwarePlayback(
                    vm,
                    player.mp,
                    mutableStateOf(false),
                    audioEnabled = false,
                    release = { released = true },
                    stopOn = { queued += it },
                )
            }
        }
        waitForIdle()
        shown = false
        waitForIdle()

        while (queued.isNotEmpty()) queued.removeFirst().run()
        assertTrue(released)
        verify(exactly = 0) { player.media.play(any<String>(), *anyVararg()) }
        verify(exactly = 0) { player.controls.pause() }
    }
}
