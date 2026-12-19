package org.churchpresenter.app.churchpresenter

import com.sun.jna.platform.win32.Advapi32
import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.WinNT
import org.churchpresenter.diagnostics.Log
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.TimeUnit

/*
 * Who may be trusted with the startup archive's folder.
 *
 * The launcher names the archive's path in a JVM option, and the JVM maps whatever file it finds there
 * before any of our code runs. So a folder (or a file) that another user made, or that another user can
 * write to, is a way for them to hand code to the next launch of the app. The app cannot stop the JVM
 * mapping such a file, but it can refuse to build into, report as ready, or keep trusting a folder it
 * cannot vouch for, and it creates its own folder closed to everyone else.
 */

/** What the startup archive asks of the file system's access rules. */
internal interface ArchiveTrust {
    /** Why [folder], or a file directly in it, cannot be trusted; null when it can, or when it is not there. */
    fun problem(folder: File): String?

    /** Makes [folder] (and the folders above it) with access for this user to write and for others only to read. */
    fun create(folder: File): Boolean
}

/** The startup archive's folder: whether it can be trusted, whether it can be made, whether it takes a file. */
internal class ArchiveFolder(private val folder: File, private val trust: ArchiveTrust) {
    private var loggedUntrusted: String? = null

    /**
     * Why the folder or what is in it cannot be trusted (see [ArchiveTrust]); null when it can. Said once in
     * the log per reason, with what to do about it.
     */
    fun untrustedReason(): String? {
        val reason = trust.problem(folder) ?: return null
        if (reason != loggedUntrusted) {
            loggedUntrusted = reason
            Log.warn(
                "StartupArchive",
                "${folder.path} is not trusted ($reason): no archive is built or reported ready. The JVM still " +
                    "maps a file there at launch; delete the folder as an administrator and the app makes it anew.",
            )
        }
        return reason
    }

    /** The folder is there, made by us closed to everyone else if it was not; false if it cannot be made. */
    fun prepare(): Boolean = folder.isDirectory || (trust.create(folder) && folder.isDirectory)

    /** An existing folder takes a file; one not yet there can be made if some folder above it exists. */
    fun writable(): Boolean = runCatching {
        if (folder.exists()) {
            File.createTempFile("probe", ".tmp", folder).delete()
        } else {
            generateSequence(folder.parentFile) { it.parentFile }.firstOrNull { it.exists() }?.isDirectory == true
        }
    }.getOrDefault(false)
}

/** One access-allowed entry of a folder's or file's rules, as the file system reports it. */
internal data class AllowEntry(val sid: String, val mask: Int, val inheritOnly: Boolean)

/** Well-known security identifiers. */
internal object Sids {
    const val SYSTEM = "S-1-5-18"
    const val ADMINISTRATORS = "S-1-5-32-544"
    const val USERS = "S-1-5-32-545"

    /** The owner of the Windows installer's own files. */
    const val TRUSTED_INSTALLER = "S-1-5-80-956008885-3418522649-1831038044-1853292631-2271478464"
}

private const val FILE_ADD_FILE = 0x2
private const val FILE_ADD_SUBDIRECTORY = 0x4
private const val FILE_DELETE_CHILD = 0x40
private const val DELETE = 0x10000
private const val WRITE_DAC = 0x40000
private const val WRITE_OWNER = 0x80000
private const val GENERIC_ALL = 0x10000000
private const val GENERIC_WRITE = 0x40000000

/** The rights with which another account could change what the JVM would map. */
private const val WRITE_RIGHTS = FILE_ADD_FILE or FILE_ADD_SUBDIRECTORY or FILE_DELETE_CHILD or DELETE or
    WRITE_DAC or WRITE_OWNER or GENERIC_ALL or GENERIC_WRITE

/**
 * Why an object owned by [owner] and allowing [entries] is not one only the [trusted] accounts can change;
 * null when it is. An entry that only applies to what is made inside (inherit-only) changes nothing here.
 */
internal fun accessProblem(owner: String?, entries: List<AllowEntry>?, trusted: Set<String>): String? {
    if (owner == null || owner !in trusted) return "owned by ${owner ?: "an unknown account"}"
    if (entries == null) return "open to everyone (no access list)"
    val other = entries.firstOrNull { !it.inheritOnly && it.sid !in trusted && it.mask and WRITE_RIGHTS != 0 }
    return other?.let { "${it.sid} may write" }
}

private const val ACCESS_ALLOWED_TYPE: Byte = 0
private const val INHERIT_ONLY = 0x08

/** The kinds of access-allowed entry this reads no further (object, callback): counted as open. */
private val OTHER_ALLOW_TYPES = setOf<Byte>(4, 5, 9, 11)

/** One entry of an access list as Windows reports it: its kind, who it names (if anyone), its rights and flags. */
internal data class RawAce(val type: Byte, val sid: String?, val mask: Int, val flags: Int)

/** The access-allowed entries among [aces], as [AllowEntry]s; an allow of a kind not read further counts as open. */
internal fun allowEntriesOf(aces: List<RawAce>): List<AllowEntry> = aces.mapNotNull { ace ->
    when {
        ace.type == ACCESS_ALLOWED_TYPE && ace.sid != null ->
            AllowEntry(ace.sid, ace.mask, ace.flags and INHERIT_ONLY != 0)
        ace.type in OTHER_ALLOW_TYPES -> AllowEntry("an unreadable entry", GENERIC_ALL, false)
        else -> null
    }
}

/** Who owns a file or folder and which accounts its access list allows; no list at all is [entries] null. */
internal data class FileRules(val owner: String?, val entries: List<AllowEntry>?)

private fun rawAce(header: WinNT.ACE_HEADER): RawAce =
    if (header is WinNT.ACCESS_ACEStructure) {
        RawAce(header.AceType, header.sidString, header.Mask, header.AceFlags.toInt())
    } else {
        RawAce(header.AceType, null, 0, 0)
    }

/** [file]'s rules as Windows holds them, read through JNA. */
private fun windowsRules(file: File): FileRules {
    val descriptor = Advapi32Util.getFileSecurityDescriptor(file, false)
    val owner = descriptor.owner?.let(Advapi32Util::convertSidToStringSid)
    return FileRules(owner, descriptor.discretionaryACL?.let { acl -> allowEntriesOf(acl.getACEs().map(::rawAce)) })
}

/** [ArchiveTrust] over the Windows security descriptors, read through JNA and written through icacls. */
internal class WindowsArchiveTrust(
    private val me: () -> String? = ::currentUserSid,
    private val icacls: List<String> = listOf(systemTool("icacls.exe")),
    private val rules: (File) -> FileRules = ::windowsRules,
) : ArchiveTrust {
    private val trusted: Set<String>? by lazy {
        me()?.let { setOf(it, Sids.SYSTEM, Sids.ADMINISTRATORS, Sids.TRUSTED_INSTALLER) }
    }

    override fun problem(folder: File): String? {
        if (!folder.exists()) return null
        return runCatching { check(folder) }.getOrElse {
            Log.warn("StartupArchive", "could not read the access rules of ${folder.path}: ${it.message}")
            "access rules unreadable"
        }
    }

    private fun check(folder: File): String? {
        val sids = trusted ?: return "current account unknown"
        if (!isPlainDirectory(folder)) return "not a plain folder (link or junction)"
        val entries = folder.listFiles().orEmpty()
        return (listOf(folder) + entries).firstNotNullOfOrNull { file ->
            val found = rules(file)
            accessProblem(found.owner, found.entries, sids)?.let { "${file.name}: $it" }
        }
    }

    private fun isPlainDirectory(folder: File): Boolean {
        val path = folder.toPath()
        val attrs = Files.readAttributes(path, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
        val real = path.toRealPath()
        return attrs.isDirectory && !attrs.isSymbolicLink && !attrs.isOther &&
            real.toString().equals(path.toAbsolutePath().normalize().toString(), ignoreCase = true)
    }

    override fun create(folder: File): Boolean {
        val sid = me() ?: return false
        if (!folder.exists() && !folder.mkdirs()) {
            Log.warn("StartupArchive", "could not make ${folder.path}")
            return false
        }
        val grants = listOf(
            "*${Sids.SYSTEM}:(OI)(CI)F",
            "*${Sids.ADMINISTRATORS}:(OI)(CI)F",
            "*$sid:(OI)(CI)M",
            "*${Sids.USERS}:(OI)(CI)RX",
        )
        return runCatching {
            val process = ProcessBuilder(icacls + folder.path + "/inheritance:r" + "/grant:r" + grants)
                .redirectErrorStream(true).start()
            process.outputStream.close()
            process.inputStream.readBytes()
            process.waitFor(ICACLS_TIMEOUT_SECONDS, TimeUnit.SECONDS) && process.exitValue() == 0
        }.onFailure { Log.warn("StartupArchive", "could not close ${folder.path} to other users: $it") }
            .getOrDefault(false)
    }

    private companion object {
        const val ICACLS_TIMEOUT_SECONDS = 30L
    }
}

/** A tool from Windows' own System32, by full path so that nothing earlier on the search path can stand in. */
private fun systemTool(name: String): String =
    File(System.getenv("SystemRoot") ?: "C:/Windows", "System32/$name").path

/** The security identifier of the account this process runs as, or null if Windows will not say. */
internal fun currentUserSid(): String? = runCatching {
    val token = WinNT.HANDLEByReference()
    check(Advapi32.INSTANCE.OpenProcessToken(Kernel32.INSTANCE.GetCurrentProcess(), WinNT.TOKEN_QUERY, token))
    try {
        Advapi32Util.getTokenAccount(token.value).sidString
    } finally {
        Kernel32.INSTANCE.CloseHandle(token.value)
    }
}.onFailure { Log.warn("StartupArchive", "could not tell which account this is: $it") }.getOrNull()
