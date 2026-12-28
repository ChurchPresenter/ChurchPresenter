package org.churchpresenter.signage.hub

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import org.churchpresenter.signage.core.Platform
import org.churchpresenter.signage.core.PlayerMessage
import org.churchpresenter.signage.core.SignageJson
import org.churchpresenter.signage.core.sha256Hex
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedQueue

/** A screen this ChurchPresenter owns. Its token is kept only as a hash. */
@Serializable
data class PairedScreen(
    /** The player's own id, made once at install. */
    val id: String,
    val name: String,
    val tokenSha256: String,
    val platform: Platform,
    val agentVersion: String,
    val screenWidth: Int,
    val screenHeight: Int,
    val pairedAtMs: Long,
    /** The IP address it last connected from, which ChurchPresenter knocks on while it is away. */
    val lastAddress: String? = null,
    /** When it was last connected: when it connected, or when it went away. */
    val lastSeenAtMs: Long? = null,
    /** True once it has connected over the encrypted link; its token is then refused on the plain one. */
    val secure: Boolean = false,
    /** The token it had before the one it was just sent, accepted until the new one is used. */
    val previousTokenSha256: String? = null,
) {
    /** The hashes of the tokens it may show: its own, and the one being replaced. */
    val tokenHashes: List<String> get() = listOfNotNull(tokenSha256, previousTokenSha256)
}

/**
 * A screen removed from here, kept for [ScreenRegistry.REMOVED_KEEP_MS] so that, if it was away when
 * it was removed, it is recognised by its old token when it comes back and held back then.
 */
@Serializable
data class RemovedScreen(
    val id: String,
    val name: String,
    val tokenSha256: String,
    val removedAtMs: Long,
    val previousTokenSha256: String? = null,
    /**
     * Kept past [ScreenRegistry.REMOVED_KEEP_MS]: a player on the encrypted link trusts only a
     * ChurchPresenter that still knows its token, so this is the only way it can be told it was removed.
     */
    val secure: Boolean = false,
) {
    val tokenHashes: List<String> get() = listOfNotNull(tokenSha256, previousTokenSha256)
}

@Serializable
internal data class RegistryFile(
    val ownerId: String,
    val screens: List<PairedScreen> = emptyList(),
    val removed: List<RemovedScreen> = emptyList(),
) {
    /** Without [id] among the removed screens. */
    fun without(id: String): RegistryFile = copy(removed = removed.filterNot { it.id == id })
}

/**
 * The screens this ChurchPresenter owns, and its own owner id, kept in [file]. Writes happen on
 * [Dispatchers.IO] in [scope], one at a time; the in-memory list is the truth in between.
 */
class ScreenRegistry(
    private val file: Path,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
    private val random: SecureRandom = SecureRandom(),
) {
    private val _screens = MutableStateFlow<List<PairedScreen>>(emptyList())
    val screens: StateFlow<List<PairedScreen>> = _screens.asStateFlow()

    /** Which ChurchPresenter this is, to its players: made on first use and kept. */
    @Volatile var ownerId: String = ""
        private set

    /** The screens removed from here lately, known by their old tokens; saved with the paired ones. */
    val removed = RemovedScreens(clock) { id -> save { file -> file.without(id) } }

    /** Whether [file] has been read, or found not to be there: until then no token can be judged. */
    @Volatile var loaded: Boolean = false
        private set

    private val saving = Mutex()
    private val shared = RegistryStore(file)

    /** The changes made here that are not written yet, to be made again on top of another computer's. */
    private val unwritten = ConcurrentLinkedQueue<(RegistryFile) -> RegistryFile>()

    /**
     * Reads [file], or starts a new owner id when there is none or it is damaged (a copy of it is
     * kept). A file that is there but cannot be read is left alone and tried again by
     * [reloadIfChanged]: writing a new one over it would unpair every screen on every computer that
     * shares it.
     */
    suspend fun load() {
        val fresh = withContext(Dispatchers.IO) {
            saving.withLock {
                (Files.notExists(file) || shared.setAsideDamaged()).also { fresh ->
                    if (fresh) {
                        ownerId = UUID.randomUUID().toString()
                        loaded = true
                        shared.write(RegistryFile(ownerId))
                    }
                }
            }
        }
        if (!fresh) reloadIfChanged()
    }

    /**
     * Reads [file] again when another computer sharing the signage folder has changed it since it was
     * read or written here: screens it paired, renamed or removed. True when it did.
     */
    suspend fun reloadIfChanged(): Boolean = withContext(Dispatchers.IO) {
        saving.withLock {
            val stored = shared.changedElsewhere() ?: return@withLock false
            take(stored)
            loaded = true
            true
        }
    }

    /** Makes [stored] what this registry holds. */
    private val take: (RegistryFile) -> Unit = { stored ->
        ownerId = stored.ownerId
        _screens.value = stored.screens
        removed.list.value = stored.removed
    }

    fun screen(id: String): PairedScreen? = _screens.value.firstOrNull { it.id == id }

    /** The screen whose token is [token], compared in constant time. */
    fun byToken(token: String): PairedScreen? {
        val hash = sha256Hex(token.toByteArray())
        return _screens.value.firstOrNull { screen -> screen.tokenHashes.any { sameHash(it, hash) } }
    }

    /** A screen's next token: random, and safe to carry in a header. */
    internal val newToken: () -> String = {
        Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(TOKEN_BYTES).also(random::nextBytes))
    }

    /** Pairs [player] (again, if it was paired before) under [name] and returns its new token. */
    fun pair(player: PendingScreen, name: String): String {
        val token = newToken()
        val screen = PairedScreen(
            id = player.playerId,
            name = screen(player.playerId)?.name ?: name,
            tokenSha256 = sha256Hex(token.toByteArray()),
            platform = player.platform,
            agentVersion = player.agentVersion,
            screenWidth = player.screenWidth,
            screenHeight = player.screenHeight,
            pairedAtMs = clock(),
        )
        _screens.update { list -> list.filterNot { it.id == screen.id } + screen }
        removed.list.update { list -> list.filterNot { it.id == screen.id } }
        save { stored ->
            stored.copy(
                screens = stored.screens.filterNot { it.id == screen.id } + screen,
                removed = stored.removed.filterNot { it.id == screen.id },
            )
        }
        return token
    }

    /**
     * Keeps what a paired player says about itself current, and when it was last seen: connecting
     * from [address], kept so ChurchPresenter can knock there while it is away, or going away (no
     * address), which keeps the one it had.
     */
    fun refreshFrom(hello: PlayerMessage.Hello, address: String? = null) {
        val old = screen(hello.playerId) ?: return
        val new = old.copy(
            platform = hello.platform,
            agentVersion = hello.agentVersion,
            screenWidth = hello.screenWidth,
            screenHeight = hello.screenHeight,
            lastAddress = address ?: old.lastAddress,
            lastSeenAtMs = clock(),
        )
        if (new != old) replace(new)
    }

    fun rename(id: String, name: String) {
        val old = screen(id) ?: return
        if (name.isNotBlank() && name != old.name) replace(old.copy(name = name.trim()))
    }

    /** Removes [id], remembering its token for a while so it is recognised if it was away. */
    fun remove(id: String) {
        val old = screen(id)
        _screens.update { list -> list.filterNot { it.id == id } }
        val entry = old?.let {
            RemovedScreen(it.id, it.name, it.tokenSha256, clock(), it.previousTokenSha256, it.secure)
        }
        if (entry != null) removed.list.update { list -> list.filterNot { it.id == id } + entry }
        save { stored ->
            stored.copy(
                screens = stored.screens.filterNot { it.id == id },
                removed = if (entry == null) stored.removed else stored.removed.filterNot { it.id == id } + entry,
            )
        }
    }

    internal fun replace(screen: PairedScreen) {
        _screens.update { list -> list.map { if (it.id == screen.id) screen else it } }
        save { stored -> stored.copy(screens = stored.screens.map { if (it.id == screen.id) screen else it }) }
    }

    /**
     * Writes the list as it is when the write runs, not when it was asked for: saves run one at a
     * time but not necessarily in order, and a list taken earlier could overwrite a newer one. When
     * another computer has written [file] since it was seen here, [change] and any others still
     * unwritten are made on top of what it wrote, so neither loses the other's.
     */
    private fun save(change: (RegistryFile) -> RegistryFile) {
        unwritten.add(change)
        scope.launch(Dispatchers.IO) {
            saving.withLock {
                val changes = generateSequence { unwritten.poll() }.toList()
                shared.changedElsewhere()?.let { theirs -> take(changes.fold(theirs) { file, each -> each(file) }) }
                shared.write(RegistryFile(ownerId, _screens.value, removed.kept()))
            }
        }
    }

    companion object {
        /** How long a removed screen's token is remembered: long enough for a screen left off for weeks. */
        const val REMOVED_KEEP_MS = 30L * 24 * 60 * 60 * 1000

        private const val TOKEN_BYTES = 32
    }
}

/** The screens removed from a [ScreenRegistry], kept for [ScreenRegistry.REMOVED_KEEP_MS]; [taken] saves a take. */
class RemovedScreens internal constructor(private val clock: () -> Long, private val taken: (id: String) -> Unit) {
    internal val list = MutableStateFlow<List<RemovedScreen>>(emptyList())

    /**
     * The removed screen whose old token is [token], compared in constant time, and forgotten as it is
     * taken: it is recognised once. Null when there is none, or it is past its keeping.
     */
    fun take(token: String): RemovedScreen? {
        val hash = sha256Hex(token.toByteArray())
        val found = kept().firstOrNull { screen -> screen.tokenHashes.any { sameHash(it, hash) } } ?: return null
        list.update { all -> all.filterNot { it.id == found.id } }
        taken(found.id)
        return found
    }

    internal fun kept(): List<RemovedScreen> {
        val since = clock() - ScreenRegistry.REMOVED_KEEP_MS
        return list.value.filter { it.secure || it.removedAtMs > since }
    }
}

/** Compared in constant time, as a token's hash is. */
internal fun sameHash(a: String, b: String): Boolean = MessageDigest.isEqual(a.toByteArray(), b.toByteArray())

/**
 * How many of the screens in [file] are on each platform; empty when there is no file or it cannot
 * be read. Reads only: unlike [ScreenRegistry.load], it never starts a file of its own.
 */
internal fun countByPlatform(file: Path): Map<Platform, Int> = try {
    if (Files.exists(file)) {
        SignageJson.decodeFromString(RegistryFile.serializer(), Files.readString(file))
            .screens.groupingBy { it.platform }.eachCount()
    } else {
        emptyMap()
    }
} catch (_: IOException) {
    emptyMap()
} catch (_: SerializationException) {
    emptyMap()
}
