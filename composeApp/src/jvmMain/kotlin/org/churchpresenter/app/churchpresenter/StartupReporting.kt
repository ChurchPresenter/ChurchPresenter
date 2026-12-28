package org.churchpresenter.app.churchpresenter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import org.churchpresenter.app.churchpresenter.utils.appTelemetryIdentity
import org.churchpresenter.diagnostics.BuildIdentity
import org.churchpresenter.diagnostics.CrashReporter
import org.churchpresenter.diagnostics.Log
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.signageFolder
import org.churchpresenter.sharedui.utils.UsageEventStore
import org.churchpresenter.sharedui.utils.UsageEvents
import org.churchpresenter.signage.hub.SignageHub
import org.churchpresenter.songs.bundledSongCount
import org.churchpresenter.telemetry.LibraryTally
import org.churchpresenter.telemetry.LiveMapReporter
import org.churchpresenter.telemetry.mostSongs
import org.churchpresenter.updater.UpdateChecker
import java.io.File

/*
 * A jar can go missing from an installed app -- an update cut short, an antivirus quarantine -- and
 * the app then fails the first time it reaches a class from it, often mid-start with a
 * NoClassDefFoundError that says nothing about the install. Checked once at startup, as soon as
 * crash reporting is up, so the report that follows says which file went missing.
 */

/** Sets up crash reporting for this build and records the start, the first breadcrumb of the run. */
internal fun startCrashReporting(enabled: Boolean) {
    CrashReporter.initialize(
        enabled,
        // BuildConfig is generated into :composeApp, so :diagnostics is told what this build is
        // rather than reading it.
        BuildIdentity(
            versionDisplay = BuildConfig.VERSION_DISPLAY,
            appVersion = BuildConfig.APP_VERSION,
            isRelease = BuildConfig.IS_RELEASE,
            buildType = BuildConfig.BUILD_TYPE,
            buildChannel = BuildConfig.BUILD_CHANNEL,
        ),
    )
    CrashReporter.breadcrumb("Application started", category = "lifecycle")
}

/** What the launch ping reports of the library and the screens, gathered by [launchLibrary]. */
internal data class LaunchLibrary(val songs: Pair<Int, Int>, val bibles: Int, val screens: Int)

/**
 * The library and the screens the launch ping reports, each the larger of two counts: the song
 * folder and the settings as they are at launch, or what the Songs and Bible tabs loaded once they
 * have; the displays at launch, or once the tabs have loaded, so a projector switched on after the
 * app counts. Logged, and left in the crash report's trail, so a report says what the app ran on.
 */
internal suspend fun launchLibrary(settings: AppSettings, tally: LibraryTally): LaunchLibrary {
    val screensAtLaunch = LiveMapReporter.detectScreenCount()
    val folder = LiveMapReporter.gatherSongCounts(settings, ::bundledSongCount)
    val loaded = tally.await(LibraryTally.FIRST_LOAD_WAIT, LibraryTally.settleFor(settings))
    val library = LaunchLibrary(
        songs = mostSongs(folder, loaded.songs) ?: folder,
        bibles = maxOf(settings.bibleSettings.translationList().size, loaded.bibles),
        screens = maxOf(screensAtLaunch, LiveMapReporter.detectScreenCount()),
    )
    val line = "Library: ${library.songs.second} songs in ${library.songs.first} songbooks " +
        "(folder ${folder.second}, Songs tab ${loaded.songs?.second ?: "not loaded"}), " +
        "${library.bibles} Bibles, ${library.screens} screens"
    Log.info("Startup", line)
    CrashReporter.breadcrumb(line, category = "lifecycle")
    return library
}

/** Follows the user's analytics setting: with sharing off nothing is counted and nothing is sent. */
internal fun applyAnalyticsSharing(sharing: Boolean, events: UsageEventStore = UsageEvents) {
    events.counting = sharing
    UpdateChecker.countsDownloads = sharing
    if (!sharing) LiveMapReporter.cancelPending()
}

/** Keeps [applyAnalyticsSharing] current while the app runs. */
@Composable
internal fun AppRootState.AnalyticsSharingEffect() {
    val sharing = appSettings.analyticsReportingEnabled
    LaunchedEffect(sharing) { applyAnalyticsSharing(sharing) }
}

/** Sends the launch ping to the live map, with the setup facts and the usage events not yet reported. */
internal fun pingLiveMap(settings: AppSettings, libraryTally: LibraryTally) {
    val unreportedEvents = UsageEvents.unreported()
    val previousRun = UsageEvents.lastRun()
    LiveMapReporter.pingOnOpen(
        identity = appTelemetryIdentity,
        installId = CrashReporter.installId(),
        updateCheckInterval = settings.updateCheckInterval,
        setup = {
            val library = launchLibrary(settings, libraryTally)
            LiveMapReporter.setupFacts(
                settings,
                screenCount = library.screens,
                songCounts = library.songs,
                loadedBibles = library.bibles,
                sessionMinutes = previousRun.sessionMinutes,
                liveMinutes = previousRun.liveMinutes,
                liveStalls = previousRun.liveStalls,
                signageScreens = SignageHub.pairedScreensByPlatform(settings.signageFolder().toPath()),
            )
        },
        events = LiveMapReporter.eventsToReport(settings, unreportedEvents),
        onDelivered = {
            // Everything that was waiting, not only what was sent: a linked instance leaves out the
            // primary's share (see eventsToReport), and that share must not pile up for later.
            UsageEvents.markReported(unreportedEvents)
            if (!previousRun.isEmpty) UsageEvents.clearLastRun()
        },
    )
}

/**
 * The jars on the class path that are not on disk. Only jars: a run from Gradle also lists build
 * folders, some of which are never made, and those say nothing about an install.
 */
internal fun missingClassPathJars(
    classPath: String = System.getProperty("java.class.path").orEmpty(),
    exists: (File) -> Boolean = File::exists,
): List<File> = classPath.split(File.pathSeparator)
    .filter { it.endsWith(".jar", ignoreCase = true) }
    .map(::File)
    .filterNot(exists)

/** What Sentry is told about a damaged install: which files, by name only, so no user folder is sent. */
internal fun damagedInstallTags(missing: List<File>): Map<String, String> = mapOf(
    "install.missing_count" to missing.size.toString(),
    "install.missing" to missing.joinToString(",") { it.name }.take(MAX_TAG_LENGTH),
)

/**
 * Reports a jar the app was installed with that is gone, and carries on: the app may well run
 * without it, and a check is never a reason to keep an operator from their service.
 */
internal fun reportIfInstallDamaged(missing: List<File> = missingClassPathJars()) {
    if (missing.isEmpty()) return
    Log.warn("Startup", "Installation damaged; missing: ${missing.joinToString { it.name }}")
    CrashReporter.reportWarning("Installation damaged: files missing", tags = damagedInstallTags(missing))
}

private const val MAX_TAG_LENGTH = 200
