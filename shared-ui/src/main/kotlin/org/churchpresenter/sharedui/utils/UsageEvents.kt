package org.churchpresenter.sharedui.utils

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.churchpresenter.core.models.io.writeTextAtomically
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Something an operator actually did during a service, as opposed to something they configured.
 *
 * A setting says what a church *could* do — a second language selected, a tab left visible. An
 * event only exists because the thing happened, which is the difference between "bilingual songs
 * are switched on" and "bilingual songs are being sung".
 */
enum class UsageEvent(
    /**
     * The name this event is sent under. Spelled out rather than derived from the constant, so
     * renaming the constant cannot quietly change the wire contract the server counts on.
     */
    val param: String,
) {
    /** A song carrying a second language went live on an output that shows that language. */
    SONG_DUAL_LANGUAGE("songDualLanguage"),

    /** A passage went live with two or more translations on screen at once. */
    BIBLE_MULTI_TRANSLATION("bibleMultiTranslation"),

    /**
     * A Blackmagic DeckLink output was opened on real hardware. Once per run — see [UsageEventStore.recordOncePerRun].
     */
    DECKLINK_OUTPUT("decklinkOutput"),

    /**
     * An NDI receiver actually connected to one of this app's NDI sources. Once per run.
     *
     * The receiver, not the sender: NDI keeps announcing an unwatched source, so an output that is
     * merely switched on says nothing. This counts the services where something on the network took
     * the feed, which is the same thing [DECKLINK_OUTPUT] counts for SDI.
     */
    NDI_OUTPUT("ndiOutput"),

    /** An OMT receiver actually connected to one of this app's OMT sources. Once per run, as [NDI_OUTPUT]. */
    OMT_OUTPUT("omtOutput"),

    /** A Browser Source client actually streamed frames from an output. Once per run. */
    BROWSER_SOURCE_OUTPUT("browserSourceOutput"),

    /** A phone or tablet connected to the companion server. Once per run. */
    MOBILE_APP_CONNECTED("mobileAppConnected"),

    /** A plan was imported from Planning Center. */
    PLANNING_CENTER_IMPORT("planningCenterImport"),

    /** A Companion Satellite surface reached CONNECTED. Once per run. */
    COMPANION_SATELLITE("companionSatellite"),

    /** A song carrying chords went live with the chord chart drawn on a stage monitor. */
    SONG_CHORD_CHART("songChordChart"),

    /** A passage went live with different outputs showing different translations. */
    BIBLE_SPLIT_SCREEN("bibleSplitScreen"),

    /** A song went live with different outputs showing different languages. */
    SONG_SPLIT_SCREEN("songSplitScreen"),

    /** A new lower third was saved out of the built-in Lottie generator. */
    LOWER_THIRD_GENERATED("lowerThirdGenerated"),

    /** A translation was downloaded and installed from the in-app catalogue. */
    BIBLE_INSTALLED("bibleInstalled"),

    /**
     * Content reached an audience output for the first time on this install — a second display or
     * a DeckLink device, not just the operator's preview. Recorded once ever, so its absence is the
     * signal: an install that pings week after week and never sends this never got working.
     */
    FIRST_LIVE_ON_SCREEN("firstLiveOnScreen"),

    CALENDAR_OPENED("calendarOpened"),
    CALENDAR_SERVICE_ADDED("calendarServiceAdded"),
    CALENDAR_PHONE_ADDED("calendarPhoneAdded"),
    CALENDAR_PHONE_INVITED("calendarPhoneInvited"),
    CALENDAR_EXPORTED("calendarExported"),
    SONG_LIBRARY_OPENED("songLibraryOpened"),
    SONG_EDITED("songEdited"),
    SONG_THREE_LANGUAGES("songThreeLanguages"),
    SONG_FOUR_LANGUAGES("songFourLanguages"),
    BIBLE_LOTTIE_BAND("bibleLottieBand"),
    SONG_LOTTIE_BAND("songLottieBand"),
    CALENDAR_LOADED("calendarLoaded"),
    CALENDAR_AUTO_LOADED("calendarAutoLoaded"),
    CALENDAR_CUE_FIRED("calendarCueFired"),
    QA_SESSION_STARTED("qaSessionStarted"),
    QA_QUESTION_RECEIVED("qaQuestionReceived"),
    STAGE_MONITOR("stageMonitorShown"),
    CONVERTER_OPENED("converterOpened"),
    CONVERTED_BIBLE("convertedBible"),
    CONVERTED_EASYSLIDES("convertedEasySlides"),
    CONVERTED_EASYWORSHIP("convertedEasyWorship"),
    CONVERTED_FREESHOW("convertedFreeShow"),
    CONVERTED_FREEWORSHIP("convertedFreeWorship"),
    CONVERTED_MEDIASHOUT("convertedMediaShout"),
    CONVERTED_OPENLP("convertedOpenLp"),
    CONVERTED_OPENSONG("convertedOpenSong"),
    CONVERTED_PROPRESENTER("convertedProPresenter"),
    CONVERTED_QUELEA("convertedQuelea"),
    CONVERTED_SOFTPROJECTOR("convertedSoftProjector"),
    CONVERTED_SONGBEAMER("convertedSongBeamer"),
    CONVERTED_VIDEOPSALM("convertedVideoPsalm"),
    CONVERTED_DOCUMENTS("convertedDocuments"),
    BIBLE_REFERENCE_DETECTED("bibleReferenceDetected"),
    BIBLE_REFERENCE_AUTO_FOLLOWED("bibleReferenceAutoFollowed"),
    BIBLE_REFERENCE_ACCEPTED("bibleReferenceAccepted"),
    STRONGS_LOOKUP("strongsLookup"),
    STRONGS_SHOWN("strongsShown"),
    SETUP_WIZARD_OPENED("setupWizardOpened"),
    SETUP_WIZARD_FINISHED("setupWizardFinished"),
    SETUP_WIZARD_SKIPPED("setupWizardSkipped"),
    SETUP_WIZARD_OPENED_SETTINGS("setupWizardOpenedSettings"),
    SETUP_WIZARD_OPENED_CONVERTER("setupWizardOpenedConverter"),
    SONG_TRANSPOSED("songTransposed"),
    REMOTE_ADDED_TO_SCHEDULE("remoteAddedToSchedule"),
    REMOTE_PUT_LIVE("remotePutLive"),
    REMOTE_APPROVED("remoteApproved"),
    REMOTE_DENIED("remoteDenied"),
    CALENDAR_SERVICE_COPIED("calendarServiceCopied"),
    CALENDAR_TEMPLATE_SAVED("calendarTemplateSaved"),
    CALENDAR_MISSING_FILE_FIXED("calendarMissingFileFixed"),
    CALENDAR_SYNC_ENABLED("calendarSyncEnabled"),
    SONG_LIBRARY_BULK_EDIT("songLibraryBulkEdit"),
    SONG_LIBRARY_SONGBOOK_CREATED("songLibrarySongbookCreated"),
    SONG_LIBRARY_SONGS_DELETED("songLibrarySongsDeleted"),

    /**
     * Wick carried out something the operator asked for — a request, a tour, a guess they accepted.
     * Opening the bubble, browsing tips and requests it did not understand do not count. Once per run;
     * nothing typed is ever sent.
     */
    WICK_USED("wickUsed"),

    /** A different song went live from the Songs tab, whatever it was shown with. */
    SONG_LIVE("songLive"),

    /** A passage went live from a translation whose book names the operator renamed. */
    BIBLE_BOOK_OVERRIDE("bibleBookOverride"),

    /** A page drawn on a phone or tablet's canvas was allowed live. */
    MOBILE_DRAWING_LIVE("mobileDrawingLive"),
}

@Serializable
internal data class UsageEventLog(
    /** event name -> how many times it has ever happened on this install. */
    val total: Map<String, Int> = emptyMap(),
    /** event name -> how much of [total] has already been delivered to the server. */
    val reported: Map<String, Int> = emptyMap(),
    /**
     * How long the previous run lasted, in whole minutes; 0 once reported or never recorded.
     *
     * Written at shutdown and read at the next launch, because the only moment the app talks to the
     * server is startup — by the time a session's length is known, the ping for it has long gone. A
     * run that ends in a crash or a hard kill records nothing and is simply not counted.
     */
    val lastSessionMinutes: Int = 0,
    /**
     * How long the previous run had an output live, in whole minutes, and how many UI stalls past
     * half a second began while it was; both 0 once reported. Written and read with
     * [lastSessionMinutes].
     */
    val lastLiveMinutes: Int = 0,
    val lastLiveStalls: Int = 0,
)

/**
 * What one run reports about itself at the next launch: how long it lasted, how long an output was
 * live, and how many UI stalls past half a second began while one was -- all in whole minutes or
 * counts, and nothing about what was shown.
 */
data class RunRecord(val sessionMinutes: Int = 0, val liveMinutes: Int = 0, val liveStalls: Int = 0) {
    /** Whether there is anything to report. */
    val isEmpty: Boolean get() = sessionMinutes <= 0 && liveMinutes <= 0 && liveStalls <= 0
}

internal fun UsageEventLog.recording(event: UsageEvent, times: Int = 1): UsageEventLog =
    copy(total = total + (event.name to (total[event.name] ?: 0) + times))

/** What has happened but not yet been reported, per event; events with nothing new are absent. */
internal fun UsageEventLog.unreported(): Map<UsageEvent, Int> =
    UsageEvent.entries.associateWith { (total[it.name] ?: 0) - (reported[it.name] ?: 0) }
        .filterValues { it > 0 }

internal fun UsageEventLog.markingReported(counts: Map<UsageEvent, Int>): UsageEventLog =
    copy(reported = reported + counts.map { (event, n) -> event.name to (reported[event.name] ?: 0) + n })

/**
 * Counts of [UsageEvent]s, kept in a small JSON file next to the other app state.
 *
 * Two numbers per event — how many have happened, and how many have been delivered — rather than a
 * log of occurrences. That makes the difference the only thing ever sent, so the server can simply
 * add up what arrives: a launch reports what is new since the last launch that got through, and an
 * event that happened while the network was down waits rather than being lost or double counted.
 * Nothing about the occurrence itself is stored — no song, no title, no language, no timestamp —
 * only that one happened.
 *
 * @param fileProvider resolved on every call rather than once, so it always reflects the current
 * `user.home`. A file latched at construction would be captured from whichever temp directory a
 * test happened to set first and then go on writing there after it was deleted.
 */
open class UsageEventStore(private val fileProvider: () -> File) {

    private val lock = Any()

    /** Set once counting has been off in this run, whose length would otherwise include that time. */
    @Volatile
    private var stoppedThisRun = false

    /** Whether anything is counted. Turning it off writes off everything not reported yet. */
    @Volatile
    var counting: Boolean = true
        set(enabled) {
            field = enabled
            if (enabled) return
            stoppedThisRun = true
            write { log ->
                log.markingReported(log.unreported())
                    .copy(lastSessionMinutes = 0, lastLiveMinutes = 0, lastLiveStalls = 0)
            }
        }

    /**
     * Applies [change] to the file on the store's writer thread.
     *
     * Recording is called from the event thread -- a song going live, a window opening -- and each
     * one reads and rewrites the file, which on a slow disk held the UI for over a second
     * (CHURCH-PRESENTER-DESKTOP-144). The file is resolved here, on the caller, so a write lands
     * where `user.home` pointed when the event happened.
     */
    private fun write(change: (UsageEventLog) -> UsageEventLog?) {
        val file = fileProvider()
        WRITER.execute {
            synchronized(lock) { change(loadUsageLog(file))?.let { saveUsageLog(file, it) } }
        }
    }

    /** Waits for every write handed to the writer so far, by any store, to land. */
    internal fun flush() {
        WRITER.submit {}.get()
    }

    /** The file as it stands once every write before this read has landed, so a read sees them. */
    private val current: UsageEventLog
        get() {
            flush()
            return synchronized(lock) { loadUsageLog(fileProvider()) }
        }

    /** Records one occurrence of [event]. */
    fun record(event: UsageEvent, times: Int = 1) {
        if (counting && times > 0) write { it.recording(event, times) }
    }

    /**
     * Records [event] at most once for the lifetime of this process.
     *
     * For things that are a *connection* rather than an action: a phone reconnects whenever its
     * screen sleeps and a DeckLink output reopens whenever the display config changes, so counting
     * every occurrence would measure network flakiness. Counting one per run makes the number
     * "services where this was connected", which is the question actually being asked.
     */
    fun recordOncePerRun(event: UsageEvent) {
        if (!counting) return
        val first = synchronized(recordedThisRun) { recordedThisRun.add(event) }
        if (first) write { it.recording(event) }
    }

    private val recordedThisRun = mutableSetOf<UsageEvent>()

    /**
     * Records [event] only if it has never been recorded on this install.
     *
     * For a milestone rather than an activity — "this install has managed to do X at all" — where
     * the count is meaningless and only the first time says anything.
     */
    fun recordOncePerInstall(event: UsageEvent) {
        if (!counting) return
        write { log -> if ((log.total[event.name] ?: 0) == 0) log.recording(event) else null }
    }

    /**
     * Stores what the run that is now ending reports about itself. Called from a shutdown hook, so it
     * waits for the write: the process is about to end. A run with nothing to report -- under a
     * minute, nothing live -- leaves the last one's record waiting.
     */
    fun recordRun(run: RunRecord) {
        if (run.isEmpty || stoppedThisRun) return
        write {
            it.copy(
                lastSessionMinutes = run.sessionMinutes,
                lastLiveMinutes = run.liveMinutes,
                lastLiveStalls = run.liveStalls,
            )
        }
        flush()
    }

    /** The previous run's record; empty if unknown or already reported. */
    fun lastRun(): RunRecord = current.let { RunRecord(it.lastSessionMinutes, it.lastLiveMinutes, it.lastLiveStalls) }

    /** Clears the previous run's record once it has been delivered, so it is reported once. */
    fun clearLastRun() {
        write { it.copy(lastSessionMinutes = 0, lastLiveMinutes = 0, lastLiveStalls = 0) }
    }

    /** What has happened since the last [markReported], per event. */
    fun unreported(): Map<UsageEvent, Int> = current.unreported()

    /**
     * Marks [counts] as delivered, so the next launch reports only what happened after them.
     *
     * Call only once the server has actually taken them: anything not marked is simply reported
     * again next time, which is the behaviour a failed send needs.
     */
    fun markReported(counts: Map<UsageEvent, Int>) {
        if (counts.isNotEmpty()) write { it.markingReported(counts) }
    }

    private companion object {
        /** One writer for every store, so a read on any of them waits for all of them. */
        val WRITER: ExecutorService = Executors.newSingleThreadExecutor { task ->
            Thread(task, "usage-events-writer").apply { isDaemon = true }
        }
    }
}

private val usageJson = Json {
    ignoreUnknownKeys = true
    prettyPrint = false
}

private fun loadUsageLog(file: File): UsageEventLog = try {
    if (file.exists()) {
        usageJson.decodeFromString(UsageEventLog.serializer(), file.readText())
    } else {
        UsageEventLog()
    }
} catch (_: Exception) {
    UsageEventLog()
}

private fun saveUsageLog(file: File, log: UsageEventLog) {
    try {
        file.parentFile?.mkdirs()
        file.writeTextAtomically(usageJson.encodeToString(UsageEventLog.serializer(), log))
    } catch (_: Exception) {
        // Usage counting must never break a live service — a read-only home directory or a
        // full disk simply means this install reports nothing.
    }
}

/** The app-wide store, in `~/.churchpresenter/` alongside the crash reports and Q&A state. */
object UsageEvents : UsageEventStore({
    File(System.getProperty("user.home"), ".churchpresenter/usage-events.json")
})
