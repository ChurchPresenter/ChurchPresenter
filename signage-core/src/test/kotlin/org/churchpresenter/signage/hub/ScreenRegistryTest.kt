package org.churchpresenter.signage.hub

import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.churchpresenter.signage.core.Platform
import org.churchpresenter.signage.core.serverProof
import org.churchpresenter.signage.core.sha256Hex
import java.security.SecureRandom
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createDirectory
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.io.path.isDirectory
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalPathApi::class)
class ScreenRegistryTest {
    private val dir = createTempDirectory("signage-registry")
    private val file = dir.resolve("screens.json")
    private val scope = SaveScope()

    @AfterTest
    fun cleanUp() {
        // A save still writing would hold the folder open as it is deleted.
        runBlocking { scope.settle() }
        scope.cancel()
        dir.deleteRecursively()
    }

    private fun registry() = ScreenRegistry(file, scope, clock = { 1_000 }, random = SecureRandom())

    @Test
    fun aScreenPairedByAnotherComputerSharingTheFileIsReadOnTheNextLook() = runTest {
        val here = registry().also { it.load() }
        scope.settle()
        val there = registry().also { it.load() }
        assertEquals(here.ownerId, there.ownerId)
        // Nothing changed elsewhere yet.
        assertFalse(here.reloadIfChanged())
        there.pair(PendingScreen("player-9", "1234", Platform.LINUX_ARM64, "26.0.32", 1920, 1080, "10.0.0.9"), "Hall")
        scope.settle()
        assertTrue(here.reloadIfChanged())
        assertEquals(listOf("Hall"), here.screens.value.map { it.name })
        assertFalse(here.reloadIfChanged())
    }

    @Test
    fun aScreenMovedToTheEncryptedLinkGetsANewTokenOnceItIsTaken() = runTest {
        val registry = registry().also { it.load() }
        val old = registry.pair(pending(), "Lobby")
        val first = assertNotNull(registry.connectedSecurely("player-1", old))
        assertEquals("Lobby", registry.byToken(old)?.name, "still accepted until the new one is used")
        assertEquals(2, registry.proofs("player-1", "n", "c").size)
        val again = assertNotNull(registry.connectedSecurely("player-1", old), "the first was lost on the way")
        assertNull(registry.byToken(first))
        assertNull(registry.connectedSecurely("player-1", again))
        assertNull(registry.byToken(old))
        assertNull(registry.connectedSecurely("player-1", again), "nothing more to send")
        assertNull(registry.connectedSecurely("player-1", "not-it"))
        assertNull(registry.connectedSecurely("nobody", again))
        val expected = serverProof(sha256Hex(again.toByteArray()), "player-1", "n", "c")
        assertEquals(listOf(expected), registry.proofs("player-1", "n", "c"))
        scope.settle()
        assertTrue(registry().also { it.load() }.screen("player-1")?.secure == true)
    }

    @Test
    fun aRemovedScreenFromTheEncryptedLinkIsRememberedPastTheUsualTime() = runTest {
        var now = 1_000L
        val registry = ScreenRegistry(file, scope, clock = { now }, random = SecureRandom()).also { it.load() }
        val token = registry.pair(pending(), "Lobby")
        val fresh = assertNotNull(registry.connectedSecurely("player-1", token))
        registry.remove("player-1")
        now += ScreenRegistry.REMOVED_KEEP_MS * 2
        assertTrue(registry.proofs("player-1", "n", "c").isNotEmpty())
        assertEquals("Lobby", registry.removed.take(fresh)?.name)
        assertEquals(emptyList(), registry.proofs("player-1", "n", "c"))
    }

    @Test
    fun aNewRegistryMakesAnOwnerIdAndKeepsIt() = runTest {
        val first = registry().also { it.load() }
        scope.settle()
        val again = registry().also { it.load() }
        assertTrue(first.ownerId.isNotBlank())
        assertEquals(first.ownerId, again.ownerId)
    }

    @Test
    fun pairingKeepsOnlyTheTokensHashAndFindsTheScreenByIt() = runTest {
        val registry = registry().also { it.load() }
        val token = registry.pair(pending(), "Lobby")
        scope.settle()
        assertEquals("Lobby", registry.byToken(token)?.name)
        assertNull(registry.byToken("not-$token"))
        assertTrue(token !in file.readText(), "the token itself is never written")

        val reloaded = registry().also { it.load() }
        assertEquals("Lobby", reloaded.screen("player-1")?.name)
    }

    @Test
    fun pairingAgainKeepsTheNameButIssuesANewToken() = runTest {
        val registry = registry().also { it.load() }
        val first = registry.pair(pending(), "Lobby")
        registry.rename("player-1", "Front door")
        val second = registry.pair(pending(), "Screen 2")
        assertNotEquals(first, second)
        assertNull(registry.byToken(first))
        assertEquals("Front door", registry.screen("player-1")?.name)
    }

    @Test
    fun aHelloKeepsWhatThePlayerSaysAboutItselfCurrent() = runTest {
        val registry = registry().also { it.load() }
        registry.pair(pending(), "Lobby")
        registry.refreshFrom(hello(code = null, version = "26.0.9"))
        assertEquals("26.0.9", registry.screen("player-1")?.agentVersion)
        registry.refreshFrom(hello(id = "stranger"))
        assertEquals(1, registry.screens.value.size)
        assertEquals(Platform.LINUX_X64, registry.screen("player-1")?.platform)
    }

    @Test
    fun renamingIgnoresABlankNameAndRemovingForgets() = runTest {
        val registry = registry().also { it.load() }
        registry.pair(pending(), "Lobby")
        registry.rename("player-1", "  ")
        registry.rename("nobody", "x")
        assertEquals("Lobby", registry.screen("player-1")?.name)
        registry.rename("player-1", " Hall ")
        assertEquals("Hall", registry.screen("player-1")?.name)
        registry.remove("player-1")
        scope.settle()
        assertEquals(emptyList(), registry().also { it.load() }.screens.value)
    }

    @Test
    fun theFileEndsWithTheLastChangeHoweverQuicklyTheyCome() = runTest {
        val registry = registry().also { it.load() }
        repeat(SCREENS) { registry.pair(pending(id = "p$it"), "Screen $it") }
        scope.settle()
        assertEquals(SCREENS, registry().also { it.load() }.screens.value.size)
    }

    @Test
    fun twoComputersSavingAtOnceKeepEachOthersScreens() = runTest {
        val here = registry().also { it.load() }
        scope.settle()
        val there = registry().also { it.load() }
        there.pair(pending(id = "theirs"), "Hall")
        scope.settle()
        // Saved here without having looked at what the other wrote.
        here.pair(pending(id = "mine"), "Lobby")
        scope.settle()

        val both = registry().also { it.load() }.screens.value.map { it.name }.toSet()
        assertEquals(setOf("Hall", "Lobby"), both)
        assertEquals(setOf("Hall", "Lobby"), here.screens.value.map { it.name }.toSet())
    }

    @Test
    fun aFileThatCannotBeReadIsNeverReplaced() = runTest {
        // A folder where the file should be: there, and unreadable.
        file.createDirectory()
        val registry = registry().also { it.load() }
        scope.settle()
        assertFalse(registry.loaded)
        assertEquals("", registry.ownerId)
        assertTrue(file.isDirectory())
    }

    @Test
    fun aDamagedFileIsKeptBesideTheNewOne() = runTest {
        file.writeText("{ not json")
        registry().load()
        assertEquals("{ not json", dir.resolve("screens.json.damaged").readText())
    }

    @Test
    fun aDamagedFileStartsAfreshRatherThanFailing() = runTest {
        file.writeText("{ not json")
        val registry = registry().also { it.load() }
        assertTrue(registry.ownerId.isNotBlank())
        assertEquals(emptyList(), registry.screens.value)
    }

    @Test
    fun theLaunchPingCountsPairedScreensByPlatformWithoutStartingAFile() = runTest {
        assertEquals(emptyMap(), SignageHub.pairedScreensByPlatform(dir))
        assertTrue(!file.toFile().exists(), "counting must not make a registry")
        val registry = registry().also { it.load() }
        registry.pair(pending(id = "a").copy(platform = Platform.LINUX_ARM64), "Lobby")
        registry.pair(pending(id = "b").copy(platform = Platform.LINUX_ARM64), "Hall")
        registry.pair(pending(id = "c").copy(platform = Platform.WINDOWS_X64), "Cafe")
        scope.settle()
        assertEquals(mapOf("linux_arm64" to 2, "windows_x64" to 1), SignageHub.pairedScreensByPlatform(dir))
    }

    @Test
    fun aFileThatCannotBeReadCountsAsNoScreens() {
        file.writeText("{ not json")
        assertEquals(emptyMap(), countByPlatform(file))
        // A folder where the file should be cannot be read at all.
        assertEquals(emptyMap(), countByPlatform(dir))
    }

    private companion object {
        const val SCREENS = 20
    }

    @Test
    fun aRemovedScreenIsKnownByItsOldTokenOnceAndOnlyForAWhile() = runTest {
        var now = 1_000L
        val registry = ScreenRegistry(file, scope, clock = { now }, random = SecureRandom())
        registry.load()
        val pending = PendingScreen("player-1", "1234", Platform.LINUX_ARM64, "26.0.32", 1920, 1080, "10.0.0.9")
        val token = registry.pair(pending, "Lobby")
        assertNull(registry.removed.take(token), "still paired")
        registry.remove("player-1")
        assertNull(registry.removed.take("another token"))

        scope.settle()
        val reread = ScreenRegistry(file, scope, clock = { now }, random = SecureRandom()).also { it.load() }
        assertEquals("Lobby", reread.removed.take(token)?.name, "kept on disk")
        assertEquals("player-1", registry.removed.take(token)?.id)
        assertNull(registry.removed.take(token), "taken once")

        val again = registry.pair(pending, "Lobby")
        registry.remove("player-1")
        registry.pair(pending, "Lobby")
        assertNull(registry.removed.take(again), "paired again")

        val last = registry.pair(pending, "Lobby")
        registry.remove("player-1")
        now += ScreenRegistry.REMOVED_KEEP_MS
        assertNull(registry.removed.take(last), "past its keeping")
    }
}
