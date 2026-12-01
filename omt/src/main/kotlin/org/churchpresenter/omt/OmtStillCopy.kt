package org.churchpresenter.omt

/** The most waiting frames read from the tap in one go. */
private const val MAX_DRAIN = 8

/** Repeats without a word from the tap before it is replaced: two seconds of a 30fps output. */
private const val TAP_PATIENCE = 60

/**
 * The library's compressed copy of the picture an [OmtSender] has on air, got back through a
 * receiver of that source's own — the tap.
 *
 * **Not thread-safe.** The sender calls it under its own lock.
 */
internal class OmtStillCopy(private val library: OmtLibrary) {
    private var tap = 0L

    /** The copy of the picture on air, or null until it has come back. */
    var frame: OmtCompressedFrame? = null
        private set

    /** Whether the tap has connected, from when it is one of the library's connections. */
    @Volatile
    var connected = false
        private set

    /** Repeats since the tap last delivered, or since it was last asked for and refused. */
    private var silentRepeats = 0

    /** The picture on air has changed, so the copy held is of an old one. */
    fun forget() {
        frame = null
    }

    /**
     * Opens the tap on [address], and starts again with a new one when it has been silent too long:
     * a dead one would leave every repeat to be encoded, and the sender's receiver count one short.
     */
    fun follow(address: String) {
        val silent = ++silentRepeats > TAP_PATIENCE
        if (silent) release()
        if (tap == 0L && (silent || silentRepeats == 1)) tap = library.recvCreateCompressed(address)
    }

    /** Reads what is waiting, keeping the copy of the picture tagged [tag] and no older one. */
    fun drain(tag: Long) {
        if (tap == 0L) return
        repeat(MAX_DRAIN) {
            val received = library.recvCompressed(tap, if (frame == null) tag else 0L) ?: return
            connected = true
            silentRepeats = 0
            if (frame == null && received.tag == tag && received.data != null) frame = received
        }
    }

    /** Disconnects the tap; the next [follow] opens another. */
    fun release() {
        if (tap != 0L) library.recvDestroy(tap)
        tap = 0L
        connected = false
        silentRepeats = 0
    }
}
