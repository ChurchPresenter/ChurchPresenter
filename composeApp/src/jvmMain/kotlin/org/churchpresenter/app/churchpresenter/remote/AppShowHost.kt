package org.churchpresenter.app.churchpresenter.remote

import org.churchpresenter.showcontrol.currentChainDepth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.churchpresenter.app.churchpresenter.findLottiePresetFile
import org.churchpresenter.liveoutput.PresenterManager
import org.churchpresenter.liveoutput.ScreenHold
import org.churchpresenter.liveoutput.clearGroup
import org.churchpresenter.liveoutput.clearLayer
import org.churchpresenter.liveoutput.clearTextOnly
import org.churchpresenter.liveoutput.layerForName
import org.churchpresenter.liveoutput.propsOnAir
import org.churchpresenter.liveoutput.setPropOn
import org.churchpresenter.liveoutput.showLowerThird
import org.churchpresenter.liveoutput.showMessage
import org.churchpresenter.liveoutput.toggleProp
import org.churchpresenter.atem.AtemClient
import org.churchpresenter.atem.AtemKey
import org.churchpresenter.bibletab.BibleStep
import org.churchpresenter.controlin.OutMessage
import org.churchpresenter.controlin.TriggerKinds
import org.churchpresenter.calendar.model.isContentRow
import org.churchpresenter.calendar.model.nextContentRow
import org.churchpresenter.calendar.model.previousContentRow
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.core.models.schedule.TimerModes
import org.churchpresenter.liveshow.Cue
import org.churchpresenter.liveshow.Layer
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.cycleBibleTranslations
import org.churchpresenter.settings.orderBibleTranslations
import org.churchpresenter.settings.swapBibleTranslations
import org.churchpresenter.settings.languageDisplayOrder
import org.churchpresenter.core.models.songs.MAX_SONG_TRANSLATIONS
import org.churchpresenter.songs.SongCommand
import org.churchpresenter.settings.fillMessage
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.sharedui.models.Tabs
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.showcontrol.MediaCommand
import org.churchpresenter.showcontrol.ShowHost
import org.churchpresenter.showcontrol.parseTimeOfDay
import java.io.File
import java.util.UUID
import org.churchpresenter.settings.OutputScaleMode
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.utils.withMediaScaleEverywhere
import org.churchpresenter.core.models.presentation.AnimationType

/**
 * What the show host reaches beyond the live output: the root's schedule, media and devices. Lambdas,
 * every one defaulted, as [org.churchpresenter.calendar.CalendarHost] is, so a test fills in only
 * what it drives.
 */
internal data class ShowOutlets(
    val rows: () -> List<ScheduleItem> = { emptyList() },
    /** The schedule row on air, or selected -- where next and previous count from. */
    val currentRowId: () -> String? = { null },
    /** Puts [item] on air from the schedule, played [plays] times -- as a fired cue does. */
    val goLive: (item: ScheduleItem, plays: Int) -> Unit = { _, _ -> },
    /** Runs the row actions of [item], which next or previous just put on air, a chain level deeper. */
    val rowActions: (item: ScheduleItem, chainDepth: Int) -> Unit = { _, _ -> },
    /** Cues [item] on Preview. */
    val toPreview: (item: ScheduleItem) -> Unit = {},
    val media: (MediaCommand) -> Unit = {},
    val obsScene: (String) -> Unit = {},
    /** Starts, stops or -- null -- toggles OBS's stream, or its recording when not stream. */
    val obsOutput: (stream: Boolean, on: Boolean?) -> Unit = { _, _ -> },
    /** Sends a MIDI or OSC message on its output port; false when that port is not open. */
    val controlOut: (OutMessage) -> Boolean = { false },
    /** Sends an HTTP request and returns its status code. */
    val http: suspend (Action.HttpRequest) -> Int = ::sendHttp,
    /** Presses a Companion button; false when no surface answers to it. */
    val companion: (Action.CompanionPress) -> Boolean = { false },
    /** Runs [block] on the configured ATEM switcher. */
    val atem: suspend (block: suspend (AtemClient) -> Unit) -> Unit = {},
    val macro: (String) -> List<Action>? = { null },
    /** Whether dev mode is on: messages and props, still dev mode only, are refused outside it. */
    val devMode: () -> Boolean = { true },
    /** Shows [Tabs] in the main window. */
    val selectTab: (Tabs) -> Unit = {},
    /** Saves [change] to the settings; false when it cannot be made now -- the Settings window is open. */
    val changeSettings: ((AppSettings) -> AppSettings) -> Boolean = { false },
    /** Searches the Bible tab for what was typed. */
    val searchBible: (String) -> Unit = {},
    /** Puts a passage, as typed, live from the Bible tab. */
    val showPassage: (String) -> Unit = {},
    /** Puts the song [query] finds live; false when none does. */
    val showSong: (query: String) -> Boolean = { false },
    /** Opens the Songs tab and hands it [SongCommand]. */
    val songCommand: (SongCommand) -> Unit = {},
    /** Opens [ScheduleItem] in its tab, as a remote's select does; nothing goes live. */
    val openItem: (ScheduleItem) -> Unit = {},
    /** Hands [SlideCommand] to the main screen. */
    val slideCommand: (SlideCommand) -> Unit = {},
    /** Loads [ScheduleItem.MediaItem] into the player, puts it on the output and plays it. */
    val showMedia: (ScheduleItem.MediaItem) -> Unit = {},
    /** Makes a [MediaChange] to the media in the Media tab. */
    val mediaChange: (MediaChange) -> Unit = {},
    /** The main window's tabs, in the order they show, and the one open. */
    val tabs: () -> List<Tabs> = { emptyList() },
    val currentTab: () -> Tabs? = { null },
    /** Opens the window an Open a window step names; false for one it does not know. */
    val openWindow: (String) -> Boolean = { false },
    /** What goes live from the Web, Canvas, Q&A and STT tabs, without opening them. */
    val live: LiveSteps = LiveSteps(),
    /** What the Bible, schedule, sound and event steps ask of the app. */
    val more: MoreSteps = MoreSteps(),
    /** The media's volume, 0 to 100. */
    val mediaVolume: () -> Int = { 0 },
    /** Shows the operator a note in the Macros strip. */
    val showNote: (String) -> Unit = {},
    /** Selects a schedule row without putting it live; false when there is no such row. */
    val selectRow: (rowId: String) -> Boolean = { false },
    /** Returns once the playing media has stopped, or at once when none starts. */
    val awaitMediaEnd: suspend () -> Unit = {},
    /** Returns once the operator presses Continue, having been shown the prompt. */
    val awaitOperator: suspend (prompt: String) -> Unit = {},
    /** Blanks the presentation's output, brings it back, or -- null -- toggles; false when there is none to blank. */
    val blankPresentation: (on: Boolean?) -> Boolean = { false },
    val log: (message: String) -> Unit = {},
)

/**
 * Carries out show-control actions on the app (`docs/SHOW_CONTROL.md`, Actions): the live output
 * through [presenterManager], saved things -- clear groups, messages, props -- by id or by name
 * from [settings], and everything else through [outlets]. An action that names something that is
 * not there throws [IllegalArgumentException], which the runner reports and passes over.
 */
@Suppress("TooManyFunctions") // One call per action, as ShowHost has.
internal class AppShowHost(
    private val presenterManager: PresenterManager,
    private val settings: () -> AppSettings,
    private val outlets: ShowOutlets,
) : ShowHost {

    override suspend fun goLive(action: Action.GoLive) = outlets.goLive(itemOf(action.item, action.rowId), action.plays)

    override suspend fun toPreview(action: Action.ToPreview) {
        require(settings().projectionSettings.previewModeEnabled) { "Preview mode is off" }
        outlets.toPreview(itemOf(action.item, action.rowId))
    }

    override suspend fun take(layer: String) {
        require(presenterManager.previewBus.enabled.value) { "Preview mode is off" }
        require(layer.isBlank()) { "Taking one layer at a time is not supported yet" }
        presenterManager.previewBus.take()
    }

    override suspend fun clear(layer: String) {
        val named = layerForName(layer) ?: Layer.entries.firstOrNull { it.name.equals(layer.trim(), ignoreCase = true) }
        presenterManager.clearLayer(requireNotNull(named) { "No layer called $layer" })
    }

    override suspend fun clearAll() = presenterManager.requestClearDisplay()

    override suspend fun holdScreen(action: Action.HoldScreen) {
        val hold = when (action.mode.trim().lowercase()) {
            "hold" -> ScreenHold.HOLD
            "blank" -> ScreenHold.BLANK
            else -> throw IllegalArgumentException("No hold mode called ${action.mode}")
        }
        val all = action.screen.trim().equals("all", ignoreCase = true)
        val index = if (all) 0 else requireNotNull(action.screen.trim().toIntOrNull()) {
            "No screen called ${action.screen}"
        } - 1
        val holds = presenterManager.screenHolds.value
        // Absent toggles: release what is held, otherwise hold. "all" releases only when every screen is held.
        val on = action.on ?: if (all) holds.size < presenterManager.screenCount else index !in holds
        val held = hold.takeIf { on }
        if (all) presenterManager.holdAllScreens(held) else presenterManager.setScreenHold(index, held)
    }

    override suspend fun clearGroup(group: String) {
        val found = settings().clearGroups.named(group, { it.id }, { it.name })
        presenterManager.clearGroup(requireNotNull(found) { "No clear group called $group" })
    }

    override suspend fun message(action: Action.Message) {
        require(outlets.devMode()) { "Messages are dev mode only" }
        val template = action.template.takeIf { it.isNotBlank() }?.let { wanted ->
            requireNotNull(settings().messageTemplates.named(wanted, { it.id }, { it.name })) {
                "No saved message called $wanted"
            }
        }
        val text = template?.let { fillMessage(it.text, action.tokens) } ?: action.text
        require(text.isNotBlank()) { "A message needs words" }
        val duration = action.durationSeconds ?: template?.durationSeconds
        presenterManager.showMessage(Cue.Message(text, template?.name, duration))
        presenterManager.setShowPresenterWindow(true)
    }

    override suspend fun prop(action: Action.Prop) {
        require(outlets.devMode()) { "Props are dev mode only" }
        val prop = requireNotNull(settings().props.named(action.prop, { it.id }, { it.name })) {
            "No prop called ${action.prop}"
        }
        action.on?.let { presenterManager.setPropOn(prop.id, it) } ?: presenterManager.toggleProp(prop.id)
        if (prop.id in presenterManager.propsOnAir) presenterManager.setShowPresenterWindow(true)
    }

    override suspend fun lowerThird(preset: String) {
        val folder = File(settings().streamingSettings.lowerThirdFolder)
        val file = withContext(Dispatchers.IO) {
            findLottiePresetFile(folder.listFiles()?.toList(), preset.trim(), preset.trim())?.takeIf { it.isFile }
        }
        requireNotNull(file) { "No lower third called $preset" }
        val json = withContext(Dispatchers.IO) { file.readText() }
        presenterManager.previewBus.showLowerThird(json, false, -1f, 0L, file.nameWithoutExtension)
    }

    override suspend fun timer(action: Action.Timer) {
        val announcements = settings().announcementsSettings
        when (action.mode) {
            TimerModes.COUNT_UP -> presenterManager.startAnnouncementCountUp(0)
            TimerModes.CLOCK -> {
                val until = requireNotNull(parseTimeOfDay(action.until)) {
                    "A clock timer needs a time, HH:mm"
                }
                presenterManager.startAnnouncementSpecificTime(until.hour, until.minute, until.second)
            }
            TimerModes.CLOCK_DISPLAY -> presenterManager.startAnnouncementClockDisplay(announcements.liveClockFormat)
            TimerModes.DURATION -> presenterManager.startAnnouncementCountdown(
                action.seconds.coerceAtLeast(0),
                announcements.timerExpiredText,
            )
            else -> throw IllegalArgumentException("No timer mode called ${action.mode}")
        }
        presenterManager.setAnnouncementTickerLive(true)
        presenterManager.setPresentingMode(Presenting.ANNOUNCEMENTS)
        presenterManager.setShowPresenterWindow(true)
    }

    override suspend fun media(command: MediaCommand) = outlets.media(command)

    override suspend fun obsScene(scene: String) = outlets.obsScene(scene)

    override suspend fun atemKey(action: Action.AtemKey) = outlets.atem {
        val key = AtemKey(useDsk = action.downstream, mixEffect = action.mixEffect, keyer = action.keyer)
        it.setKeyOnAir(key, action.on)
    }

    override suspend fun atemMacro(index: Int) = outlets.atem { it.runMacro(index) }

    override suspend fun atemCut(mixEffect: Int) = outlets.atem { it.cut(mixEffect) }

    override suspend fun atemAuto(mixEffect: Int) = outlets.atem { it.auto(mixEffect) }

    override suspend fun atemPreview(mixEffect: Int, input: Int) = outlets.atem { it.setPreviewInput(mixEffect, input) }

    override suspend fun obsOutput(stream: Boolean, on: Boolean?) = outlets.obsOutput(stream, on)

    override suspend fun httpRequest(action: Action.HttpRequest) {
        require(action.url.isNotBlank()) { "No address for the HTTP request" }
        val status = outlets.http(action)
        require(status in HTTP_OK) { "${action.method} ${action.url} answered $status" }
    }

    override suspend fun sendOsc(action: Action.SendOsc) {
        require(action.address.startsWith("/")) { "An OSC address starts with /: ${action.address}" }
        val message = OutMessage(kind = TriggerKinds.OSC, address = action.address, argument = action.argument)
        require(outlets.controlOut(message)) { "The OSC output is not open" }
    }

    override suspend fun sendMidi(action: Action.SendMidi) {
        val message = OutMessage(
            kind = if (action.controlChange) TriggerKinds.MIDI_CC else TriggerKinds.MIDI_NOTE,
            channel = action.channel,
            number = action.number,
            value = action.value,
        )
        require(outlets.controlOut(message)) { "The MIDI output is not open" }
    }

    override suspend fun companion(action: Action.CompanionPress) =
        require(outlets.companion(action)) { "No Companion surface for ${action.connection}" }

    override suspend fun next() {
        val rows = outlets.rows()
        val current = outlets.currentRowId()
        val target = if (current == null) rows.firstOrNull { it.isContentRow() } else rows.nextContentRow(current)
        target?.let { step(it) }
    }

    override suspend fun previous() {
        outlets.currentRowId()?.let { outlets.rows().previousContentRow(it) }?.let { step(it) }
    }

    override suspend fun advance(forward: Boolean) = when {
        presenterManager.isLive(Presenting.LYRICS) -> outlets.songCommand(SongCommand.Advance(forward))
        presenterManager.isLive(Presenting.PICTURES) || presenterManager.isLive(Presenting.PRESENTATION) ->
            outlets.slideCommand(SlideCommand.Advance(forward))
        forward -> next()
        else -> previous()
    }

    /** Puts [row] on air as a step through the schedule: with its own actions, unlike `set`. */
    private suspend fun step(row: ScheduleItem) {
        outlets.goLive(row, 1)
        outlets.rowActions(row, currentChainDepth())
    }

    override suspend fun selectTab(tab: String) {
        val known = requireNotNull(Tabs.entries.firstOrNull { it.name == tab }) { "No tab $tab" }
        outlets.selectTab(known)
    }

    override suspend fun bibleOrder(translations: List<String>) {
        // Only the translations whose files are there: a step can outlive a Bible that was removed.
        val present = withContext(Dispatchers.IO) {
            val folder = settings().bibleSettings.storageDirectory
            translations.filter { File(folder, it).isFile }
        }
        changeBibles { it.orderBibleTranslations(present) }
    }

    override suspend fun cycleBible(forward: Boolean) = changeBibles { it.cycleBibleTranslations(forward) }

    override suspend fun swapBibles() = changeBibles { it.swapBibleTranslations() }

    /** Edits the stack as the Bible tab's own buttons do, so every profile's looks go with their places. */
    private fun changeBibles(change: (AppSettings) -> AppSettings) =
        require(outlets.changeSettings(change)) { "The Settings window is open" }

    override suspend fun searchBible(query: String) {
        require(query.isNotBlank()) { "Nothing to search for" }
        outlets.searchBible(query.trim())
    }

    override suspend fun showPassage(reference: String) {
        require(reference.isNotBlank()) { "No passage named" }
        outlets.showPassage(reference.trim())
    }

    override suspend fun showSong(query: String) {
        require(query.isNotBlank()) { "No song named" }
        require(outlets.showSong(query.trim())) { "No song $query" }
    }

    override suspend fun searchSongs(query: String) = outlets.songCommand(SongCommand.Search(query.trim()))

    override suspend fun songSection(forward: Boolean) = outlets.songCommand(SongCommand.Section(forward))

    override suspend fun songTitle() = outlets.songCommand(SongCommand.TitleSlide)

    override suspend fun songLanguageOrder(languages: List<Int>) {
        if (languages.isEmpty()) return
        val placed = languages.filter { it in 0 until MAX_SONG_TRANSLATIONS }.distinct()
        require(
            outlets.changeSettings { s ->
                val order = placed + s.songSettings.languageDisplayOrder().filterNot { it in placed }
                s.copy(songSettings = s.songSettings.copy(languageOrder = order))
            },
        ) { "The Settings window is open" }
    }

    override suspend fun cycleSongLanguage(forward: Boolean) = outlets.songCommand(SongCommand.CycleLanguage(forward))

    override suspend fun filterSongbook(songbook: String) = outlets.songCommand(SongCommand.Songbook(songbook))

    override suspend fun openPictures(folder: String) = outlets.openItem(picturesIn(folder))

    override suspend fun showPictures(folder: String) =
        outlets.slideCommand(SlideCommand.ShowFolder(picturesIn(folder).folderPath))

    override suspend fun showPicture(index: Int) = outlets.slideCommand(SlideCommand.ShowPicture(index))

    override suspend fun stepPicture(forward: Boolean) = outlets.slideCommand(SlideCommand.StepPicture(forward))

    override suspend fun playSlideshow(action: Action.PlaySlideshow) = outlets.slideCommand(
        SlideCommand.PlaySlideshow(playbackOf(action.loop, action.interval, action.transitionMs, action.animation)),
    )

    /** A Play step's settings as the tabs take them; an animation this build does not know is left as it is. */
    private fun playbackOf(loop: Boolean?, interval: Double?, transitionMs: Int?, animation: String?) =
        SlideshowSettings(
            loop = loop,
            interval = interval?.takeIf { it > 0 }?.toFloat(),
            transitionMs = transitionMs?.takeIf { it >= 0 }?.toFloat(),
            animation = animation?.let { name -> AnimationType.entries.firstOrNull { it.name == name } },
        )

    override suspend fun pauseSlideshow() = outlets.slideCommand(SlideCommand.Slideshow(play = false))

    override suspend fun toggleSlideshow() = outlets.slideCommand(SlideCommand.Slideshow(play = null))

    override suspend fun openPresentation(file: String) = outlets.openItem(deckAt(file))

    override suspend fun showPresentation(file: String) =
        outlets.slideCommand(SlideCommand.ShowDeck(deckAt(file).filePath))

    override suspend fun goToSlide(index: Int) = outlets.slideCommand(SlideCommand.GoToSlide(index))

    override suspend fun stepSlide(forward: Boolean) = outlets.slideCommand(SlideCommand.StepSlide(forward))

    override suspend fun playPresentation(action: Action.PlayPresentation) = outlets.slideCommand(
        SlideCommand.PlayDeck(playbackOf(action.loop, action.interval, action.transitionMs, action.animation)),
    )

    override suspend fun pausePresentation() = outlets.slideCommand(SlideCommand.Play(play = false))

    override suspend fun togglePresentation() = outlets.slideCommand(SlideCommand.Play(play = null))

    override suspend fun presentationBlank(on: Boolean?) =
        require(outlets.blankPresentation(on)) { "No presentation is live to blank" }

    override suspend fun clearPresentation() = outlets.slideCommand(SlideCommand.ClearPresentation)

    override suspend fun presentationLoop(on: Boolean?) = outlets.slideCommand(SlideCommand.Loop(on))

    /** [folder] as a schedule row of pictures, once it is there to open. */
    private suspend fun picturesIn(folder: String): ScheduleItem.PictureItem {
        val dir = File(folder.trim())
        require(withContext(Dispatchers.IO) { dir.isDirectory }) { "No picture folder $folder" }
        return ScheduleItem.PictureItem(
            id = UUID.randomUUID().toString(),
            folderPath = dir.path,
            folderName = dir.name,
            imageCount = 0,
        )
    }

    /** [file] as a schedule row of a deck, once it is there to open. */
    private suspend fun deckAt(file: String): ScheduleItem.PresentationItem {
        val deck = File(file.trim())
        require(withContext(Dispatchers.IO) { deck.isFile }) { "No presentation $file" }
        return ScheduleItem.PresentationItem(
            id = UUID.randomUUID().toString(),
            filePath = deck.path,
            fileName = deck.name,
            slideCount = 0,
            fileType = deck.extension.lowercase(),
        )
    }

    override suspend fun openMedia(file: String) = outlets.openItem(mediaAt(file))

    override suspend fun showMedia(file: String) = outlets.showMedia(mediaAt(file))

    override suspend fun mediaVolume(percent: Int) =
        outlets.mediaChange(MediaChange.Volume(percent.coerceIn(0, MAX_VOLUME_PERCENT)))

    override suspend fun mediaMute(on: Boolean?) = outlets.mediaChange(MediaChange.Mute(on))

    override suspend fun mediaSubtitles(on: Boolean?) = outlets.mediaChange(MediaChange.Subtitles(on))

    override suspend fun mediaLoop(on: Boolean?) = outlets.mediaChange(MediaChange.Loop(on))

    override suspend fun mediaSeek(seconds: Double, relative: Boolean) =
        outlets.mediaChange(MediaChange.Seek(seconds, relative))

    override suspend fun mediaScale(mode: String) {
        val scale = requireNotNull(OutputScaleMode.entries.firstOrNull { it.name == mode }) { "No scale $mode" }
        require(outlets.changeSettings { it.withMediaScaleEverywhere(scale) }) { "The Settings window is open" }
    }

    /** [file] as a schedule row of media, once it is there to open. */
    private suspend fun mediaAt(file: String): ScheduleItem.MediaItem {
        networkMediaAt(file)?.let { return it }
        val media = File(file.trim())
        require(withContext(Dispatchers.IO) { media.isFile }) { "No media file $file" }
        return ScheduleItem.MediaItem(
            id = UUID.randomUUID().toString(),
            mediaUrl = media.path,
            mediaTitle = media.nameWithoutExtension,
            mediaType = Constants.MEDIA_TYPE_LOCAL,
        )
    }

    override suspend fun showAnnouncement(text: String) {
        if (text.isNotBlank()) {
            val saved = outlets.changeSettings { s ->
                s.copy(announcementsSettings = s.announcementsSettings.copy(text = text))
            }
            require(saved) { "The Settings window is open" }
        }
        // As the tab's Go Live: the text, not the timer, is what goes up.
        presenterManager.pauseAnnouncementTimer()
        presenterManager.setAnnouncementTickerLive(false)
        presenterManager.setAnnouncementText(settings().announcementsSettings.text)
        presenterManager.setPresentingMode(Presenting.ANNOUNCEMENTS)
        presenterManager.setShowPresenterWindow(true)
    }

    override suspend fun styleAnnouncement(action: Action) = require(
        outlets.changeSettings { it.copy(announcementsSettings = it.announcementsSettings.styledBy(action)) },
    ) { "The Settings window is open" }

    override suspend fun resetAnnouncementTimer() {
        settings().announcementsSettings.timerResetSeconds()?.let { presenterManager.pauseAnnouncementTimer(it) }
    }

    override suspend fun showNote(text: String) = outlets.showNote(text)

    override suspend fun goToSection(label: String) {
        require(label.isNotBlank()) { "No section named" }
        outlets.songCommand(SongCommand.GoTo(label.trim()))
    }

    override suspend fun songLine(forward: Boolean) = outlets.songCommand(SongCommand.Line(forward))

    override suspend fun clearText() = presenterManager.clearTextOnly()

    override suspend fun blackout(on: Boolean?) {
        val black = presenterManager.screenHolds.value.values.count { it == ScreenHold.BLANK }
        val all = presenterManager.screenCount
        val blackNow = on ?: (all == 0 || black < all)
        presenterManager.holdAllScreens(ScreenHold.BLANK.takeIf { blackNow })
    }

    override suspend fun releaseScreens() = presenterManager.holdAllScreens(null)

    override suspend fun selectRow(rowId: String) = require(outlets.selectRow(rowId)) { "No schedule row $rowId" }

    override suspend fun hideLowerThird() = presenterManager.clearLayer(Layer.GRAPHICS)

    override fun isLive(content: String): Boolean = when (val wanted = content.trim().uppercase()) {
        "ANY" -> presenterManager.anythingLive
        "NOTHING" -> !presenterManager.anythingLive
        else -> {
            val mode = Presenting.entries.firstOrNull { it.name == wanted }
            presenterManager.isLive(requireNotNull(mode) { "Nothing called $content" })
        }
    }

    override suspend fun stepTab(forward: Boolean) {
        val tabs = outlets.tabs()
        require(tabs.isNotEmpty()) { "No tabs to move between" }
        val at = tabs.indexOf(outlets.currentTab())
        val next = if (at < 0) 0 else (at + if (forward) 1 else -1).mod(tabs.size)
        outlets.selectTab(tabs[next])
    }

    override suspend fun openWindow(window: String) =
        require(outlets.openWindow(window)) { "No window called $window" }

    override suspend fun showWebPage(url: String) {
        require(url.isNotBlank()) { "No web address" }
        outlets.live.webPage(url.trim())
    }

    override suspend fun showScene(name: String) = require(outlets.live.scene(name.trim())) { "No scene called $name" }

    override suspend fun nextQuestion() = require(outlets.live.nextQuestion()) { "No approved question to show" }

    override suspend fun clearQuestion() = outlets.live.clearQuestion()

    override suspend fun captions(on: Boolean?) {
        val up = on ?: !presenterManager.isLive(Presenting.STT)
        if (up) outlets.live.captions() else presenterManager.clearLayer(Layer.CAPTIONS)
    }

    override suspend fun fadeVolume(percent: Int, seconds: Double) =
        fadeBetween(outlets.mediaVolume(), percent.coerceIn(0, MAX_VOLUME_PERCENT), seconds) {
            outlets.mediaChange(MediaChange.Volume(it))
        }

    override suspend fun switchOutputProfile(screen: String, profile: String) {
        var found = false
        val saved = outlets.changeSettings { s ->
            s.withOutputProfile(screen, profile).also { found = it != null } ?: s
        }
        require(saved) { "Settings are open: close them to switch the output profile" }
        require(found) { "No screen $screen or no profile called $profile" }
    }

    override suspend fun switchOutput(action: Action.SwitchOutput) {
        var found = false
        val saved = outlets.changeSettings { s ->
            s.withOutputSwitched(action).also { found = it != null } ?: s
        }
        require(saved) { "Settings are open: close them to switch the output" }
        require(found) { "No ${action.kind} output called ${action.name}" }
    }

    override suspend fun stepBible(step: String) {
        val known = requireNotNull(BibleStep.entries.firstOrNull { it.name == step.trim().uppercase() }) {
            "No Bible step $step"
        }
        outlets.more.bibleStep(known)
    }

    override suspend fun transposeChords(steps: Int) =
        require(outlets.more.transpose(steps)) { "No Browser Source output shows chords to transpose" }

    override suspend fun stepSongRow(forward: Boolean) {
        val rows = outlets.rows()
        val at = rows.indexOfFirst { it.id == outlets.currentRowId() }
        val songs = rows.withIndex().filter { it.value is ScheduleItem.SongItem }
        val target = if (forward) songs.firstOrNull { it.index > at } else songs.lastOrNull { it.index < at }
        step(requireNotNull(target?.value) { "No ${if (forward) "next" else "previous"} song in the schedule" })
    }

    override suspend fun addToSchedule(kind: String, value: String) {
        require(value.isNotBlank()) { "Nothing to add" }
        require(outlets.more.addToSchedule(kind.trim().lowercase(), value.trim())) { "Could not add $kind $value" }
    }

    override suspend fun loadSchedule(file: String) {
        val path = File(file.trim())
        require(withContext(Dispatchers.IO) { path.isFile }) { "No schedule file $file" }
        require(outlets.more.loadSchedule(path.toPath())) { "Could not open $file" }
    }

    override suspend fun showPictureFile(file: String) {
        val picture = File(file.trim())
        require(withContext(Dispatchers.IO) { picture.isFile }) { "No picture $file" }
        outlets.slideCommand(SlideCommand.ShowFolder(picture.parentFile.path, picture.name))
    }

    override suspend fun playSound(file: String, volume: Int) {
        val sound = File(file.trim())
        require(withContext(Dispatchers.IO) { sound.isFile }) { "No sound file $file" }
        outlets.more.playSound(sound, volume.coerceIn(0, MAX_VOLUME_PERCENT))
    }

    override suspend fun vmix(action: Action.VmixFunction) {
        require(action.function.isNotBlank()) { "No vMix function" }
        val status = outlets.http(Action.HttpRequest(vmixUrl(action)))
        require(status in HTTP_OK) { "vMix answered $status to ${action.function}" }
    }

    override suspend fun atemAux(aux: Int, input: Int) = outlets.atem { it.setAuxSource(aux, input) }

    override suspend fun atemTransition(mixEffect: Int, style: String) {
        val number = requireNotNull(atemTransitionStyle(style)) { "No ATEM transition called $style" }
        outlets.atem { it.setTransitionStyle(mixEffect, number) }
    }

    override suspend fun awaitEvent(event: String) {
        val known = event.trim().lowercase()
        require(known in setOf("row", "live", "clear")) { "No event called $event" }
        outlets.more.awaitEvent(known)
    }

    override suspend fun awaitMediaEnd() = outlets.awaitMediaEnd()

    override suspend fun awaitOperator(prompt: String) = outlets.awaitOperator(prompt)

    override fun macro(name: String): List<Action>? = outlets.macro(name)

    override fun reportError(action: Action, error: Throwable) {
        outlets.log("Show control could not run $action: ${error.message}")
    }

    /**
     * [item] itself, or the schedule row [rowId] names -- refused when it is a heading or a cue, which
     * have nothing to put on screen: the row-action editor never offers them, and next and previous
     * step over them.
     */
    private fun itemOf(item: ScheduleItem?, rowId: String): ScheduleItem {
        val row = item ?: requireNotNull(outlets.rows().firstOrNull { it.id == rowId }) { "No schedule row $rowId" }
        require(row.isContentRow()) { "Schedule row ${row.id} has nothing to put on screen" }
        return row
    }
}

/** The first of [this] whose id is [wanted], else the first whose name is, in any case. */
private fun <T> List<T>.named(wanted: String, id: (T) -> String, name: (T) -> String): T? =
    firstOrNull { id(it) == wanted } ?: firstOrNull { name(it).equals(wanted.trim(), ignoreCase = true) }

private const val MAX_VOLUME_PERCENT = 100

/** The statuses an HTTP request step counts as done: success and redirects. */
private val HTTP_OK = 200..399
