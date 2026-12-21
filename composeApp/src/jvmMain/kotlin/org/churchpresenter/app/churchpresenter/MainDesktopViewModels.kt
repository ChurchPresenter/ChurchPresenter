package org.churchpresenter.app.churchpresenter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import org.churchpresenter.bibletab.BibleEngineClient
import org.churchpresenter.bibletab.BibleViewModel
import org.churchpresenter.bibletab.onEngineScripture
import org.churchpresenter.bibletab.onEngineVersion
import org.churchpresenter.canvas.SceneViewModel
import org.churchpresenter.dictionary.DictionaryViewModel
import org.churchpresenter.media.soundtrack.SoundtrackPlayer
import org.churchpresenter.schedule.ScheduleViewModel
import org.churchpresenter.server.InstanceLinkLogSide
import org.churchpresenter.server.InstanceLinkLogger
import org.churchpresenter.server.InstanceLinkStatus
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.utils.AppDataDir
import org.churchpresenter.slides.viewmodel.PicturesViewModel
import org.churchpresenter.slides.viewmodel.PresentationViewModel
import org.churchpresenter.songs.SongsViewModel

/**
 * The ViewModels the main screen owns, created once and disposed with it.
 *
 * They are hoisted here, above the tabs, so they outlive a tab switch or a collapsed panel — the
 * schedule survives collapsing its panel, and the Bible engine survives leaving the Bible tab. This
 * holder goes only to MainDesktop's own wiring and layout files — the standing exception AGENT.md
 * records for the root screen — and never leaves them.
 *
 * [publish], [link] and [settings] are read through [State] so a callback handed to a ViewModel once always
 * reaches the latest one MainDesktop was given.
 */
internal class MainDesktopViewModels(
    appSettings: AppSettings,
    publish: State<MainDesktopPublishers>,
    link: State<InstanceLinkBridge>,
    settings: State<AppSettings>,
) {
    /** The picture slideshow's audio player (#1175), for the run. */
    val soundtrackPlayer = SoundtrackPlayer.create()
    val picturesViewModel = PicturesViewModel(
        appSettings,
        soundtrackOutput = FollowerSilentSoundtrack(soundtrackPlayer) {
            link.value.connectionStatus == InstanceLinkStatus.CONNECTED
        },
    )
    val presentationViewModel = PresentationViewModel(settings)
    val sceneViewModel = SceneViewModel()
    val songsViewModel = SongsViewModel(
        settings,
        onSongsLoaded = { songs -> publish.value.onSongsLoaded?.invoke(songs) },
        remoteSyncLog = { event, fields -> InstanceLinkLogger.log(InstanceLinkLogSide.FOLLOWER, event, fields) },
    )
    val bibleViewModel = BibleViewModel(
        settings,
        onBibleLoaded = { bible, translation -> publish.value.onBibleLoaded?.invoke(bible, translation) },
        onSecondaryBibleFilePathChanged = { path -> link.value.onSecondaryBibleFilePathChanged?.invoke(path) },
        onBibleFilePathsChanged = { paths -> link.value.onBibleFilePathsChanged?.invoke(paths) },
        remoteSyncLog = { event, fields -> InstanceLinkLogger.log(InstanceLinkLogSide.FOLLOWER, event, fields) },
        // The Bible editor's corrections, laid over each translation as it loads.
        verseEditsFolder = { AppDataDir.resolvedThisRun() },
    )

    /** The Bible Lookup Engine client — feeds detected scripture into the Bible tab and forwards the
     *  reverse-lookup level to the engine. */
    val bibleEngineClient = BibleEngineClient(onScripture = { e ->
        bibleViewModel.onEngineScripture(e)
    }, onVersion = { version ->
        bibleViewModel.onEngineVersion(version)
    }).also { client ->
        bibleViewModel.onTextMatchLevelChanged = { level -> client.setLevel(level.name.lowercase()) }
        bibleViewModel.onContinuationSpeedChanged = { speed -> client.setContinuationSpeed(speed.name.lowercase()) }
    }

    val dictionaryViewModel = DictionaryViewModel()
    val scheduleViewModel = ScheduleViewModel(
        onScheduleChanged = { items -> publish.value.onScheduleChanged?.invoke(items) },
        scheduleFolder = { settings.value.scheduleStorageDirectory },
        mediaFolder = { settings.value.mediaStorageDirectory },
        picturesFolder = { settings.value.pictureSettings.storageDirectory },
        warmCipherAfter = StartupArchiveRunner::awaitFirstFrameDrawn,
    )

    /** Disposes them newest first, the order their separate disposal effects used to run in. */
    fun dispose() {
        scheduleViewModel.dispose()
        dictionaryViewModel.dispose()
        bibleEngineClient.dispose()
        bibleViewModel.dispose()
        songsViewModel.dispose()
        presentationViewModel.dispose()
        picturesViewModel.dispose()
        soundtrackPlayer.close()
    }
}

@Composable
internal fun rememberMainDesktopViewModels(
    appSettings: AppSettings,
    publish: MainDesktopPublishers,
    link: InstanceLinkBridge,
): MainDesktopViewModels {
    val currentPublish = rememberUpdatedState(publish)
    val currentLink = rememberUpdatedState(link)
    val currentSettings = rememberUpdatedState(appSettings)
    val vms = remember {
        MainDesktopViewModels(appSettings, currentPublish, currentLink, currentSettings)
    }
    DisposableEffect(Unit) { onDispose { vms.dispose() } }
    return vms
}
