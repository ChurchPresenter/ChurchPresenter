package org.churchpresenter.showcontrol

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.yield
import java.time.Duration
import java.time.LocalTime
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

/**
 * Runs action lists against a [ShowHost], each in order on its own coroutine in [scope]: a `wait`
 * suspends its list, a macro runs its actions in place, and an action that fails is reported and
 * passed over. A run started under a key replaces the one still going under it -- a row firing
 * again, a macro pressed twice.
 */
class ActionRunner(
    private val host: ShowHost,
    private val scope: CoroutineScope,
    /** The time of day, for `waitUntil`; a test passes its own. */
    private val clock: () -> LocalTime = LocalTime::now,
) {
    private val runs = mutableMapOf<String, Job>()

    /**
     * Runs [actions] under [key], cancelling what was still running under it first. [chainDepth] is
     * how many row-action lists led to this one -- see [ChainDepth]. [onStep] is told the index of
     * each of [actions] as it starts.
     */
    fun run(
        actions: List<Action>,
        key: String = ANONYMOUS,
        chainDepth: Int = 0,
        onStep: (Int) -> Unit = {},
    ): Job = synchronized(runs) {
        if (key != ANONYMOUS) runs.remove(key)?.cancel()
        val job = scope.launch(ChainDepth(chainDepth)) { perform(actions, onStep = onStep) }
        if (key != ANONYMOUS) {
            runs[key] = job
            job.invokeOnCompletion { synchronized(runs) { if (runs[key] === job) runs.remove(key) } }
        }
        job
    }

    /** Stops the run going under [key], if one is. */
    fun cancel(key: String) {
        synchronized(runs) { runs.remove(key) }?.cancel()
    }

    /** Stops every keyed run -- what Clear All does to the actions still waiting. */
    fun cancelAll() {
        synchronized(runs) { runs.values.toList().also { runs.clear() } }.forEach { it.cancel() }
    }

    /** Whether a run is going under [key]. */
    fun isRunning(key: String): Boolean = synchronized(runs) { runs[key]?.isActive == true }

    /** Runs [actions] here, in order; [depth] is how many macros deep this list is; [onStep] as for [run]. */
    suspend fun perform(actions: List<Action>, depth: Int = 0, onStep: (Int) -> Unit = {}) {
        var index = 0
        while (index < actions.size) {
            val action = actions[index]
            onStep(index)
            index += when (action) {
                is Action.Repeat -> {
                    val rest = actions.drop(index + 1)
                    val from = index + 1
                    repeatSteps(action, rest, depth) { onStep(it + from) }
                    return
                }
                // Each says how many steps it moves on: past the ones it passes over.
                is Action.IfLive -> {
                    // A condition that cannot be read is reported, and counts as holding.
                    var holds = true
                    attempt(action) { holds = host.isLive(action.content) == action.live }
                    if (holds) 1 else 2
                }
                else -> {
                    runOne(action, depth)
                    1
                }
            }
        }
    }

    private suspend fun runOne(action: Action, depth: Int) {
        when (action) {
            is Action.Wait -> delay((action.seconds.coerceAtLeast(0.0) * MILLIS_PER_SECOND).toLong())
            is Action.WaitUntil -> attempt(action) { waitUntil(action.time, clock) }
            is Action.RunMacro -> runMacro(action, depth)
            is Action.RunMacroInBackground -> scope.launch(currentCoroutineContext()[ChainDepth] ?: ChainDepth(0)) {
                runMacro(Action.RunMacro(action.name), depth)
            }
            Action.StopOtherMacros -> stopRunsBut(runs, currentCoroutineContext()[Job])
            is Action.Unknown -> Unit
            else -> attempt(action) { host.dispatch(action) }
        }
    }

    /**
     * Runs [rest] -- the actions after [repeat] -- its number of times, or until the run is stopped.
     * An endless repeat needs something in it that waits, or it would turn as fast as it can: one
     * without is reported and run once.
     */
    private suspend fun repeatSteps(repeat: Action.Repeat, rest: List<Action>, depth: Int, onStep: (Int) -> Unit) {
        if (rest.isEmpty()) return
        val endless = repeat.times <= 0
        if (endless && rest.none { it.waits() }) {
            host.reportError(repeat, IllegalArgumentException("An endless repeat needs a wait in it"))
            perform(rest, depth, onStep)
            return
        }
        var pass = 0
        while (endless || pass < repeat.times) {
            perform(rest, depth, onStep)
            pass++
            yield()
        }
    }

    private suspend fun runMacro(action: Action.RunMacro, depth: Int) {
        val steps = host.macro(action.name)
        when {
            steps == null -> host.reportError(action, IllegalArgumentException("No macro called ${action.name}"))
            depth >= MAX_MACRO_DEPTH ->
                host.reportError(action, IllegalStateException("Macros nested deeper than $MAX_MACRO_DEPTH"))
            else -> perform(steps, depth + 1)
        }
    }

    // Any failure of one action is reported and passed over, whatever its type: a host call reaches
    // media, devices and the network, and one that escaped would end the run and, with it, the
    // scope it runs in. Cancellation is not a failure and goes on up.
    @Suppress("TooGenericExceptionCaught")
    private suspend fun attempt(action: Action, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            host.reportError(action, e)
        }
    }

    companion object {
        /** How many macros deep a run may go before the next one is refused. */
        const val MAX_MACRO_DEPTH = 8

        /** How many row-action lists deep a chain of next and previous may go before it stops. */
        const val MAX_CHAIN_DEPTH = 8
        private const val ANONYMOUS = ""
        private const val MILLIS_PER_SECOND = 1000
    }
}

/** Hands [action] -- one that is neither flow nor unknown -- to its call on [this]. */
@Suppress("CyclomaticComplexMethod") // One branch per action, by design.
internal suspend fun ShowHost.dispatch(action: Action) {
    when (action) {
        is Action.GoLive -> goLive(action)
        is Action.ToPreview -> toPreview(action)
        is Action.Take -> take(action.layer)
        is Action.Clear -> clear(action.layer)
        Action.ClearAll -> clearAll()
        is Action.ClearGroup -> clearGroup(action.group)
        is Action.HoldScreen -> holdScreen(action)
        is Action.Message -> message(action)
        is Action.Prop -> prop(action)
        is Action.LowerThird -> lowerThird(action.preset)
        is Action.Timer -> timer(action)
        is Action.Media -> media(action.command)
        is Action.ObsScene -> obsScene(action.scene)
        is Action.AtemKey -> atemKey(action)
        is Action.AtemMacro -> atemMacro(action.index)
        is Action.AtemCut, is Action.StepTab, is Action.StepBible, is Action.TransposeChords,
        is Action.StepSongRow, is Action.AddToSchedule, is Action.LoadSchedule, is Action.ShowPictureFile,
        is Action.WaitForEvent, is Action.PlaySound, is Action.VmixFunction, is Action.AtemAux,
        is Action.AtemTransition, is Action.OpenWindow, is Action.ShowWebPage, is Action.ShowScene,
        Action.NextQuestion, Action.ClearQuestion, is Action.Captions, is Action.FadeVolume,
        is Action.SwitchOutputProfile, is Action.SwitchOutput, is Action.AtemAuto, is Action.AtemPreview,
        is Action.ObsStream, is Action.ObsRecord, is Action.HttpRequest, is Action.SendOsc, is Action.SendMidi,
        -> dispatchIntegration(action)
        is Action.CompanionPress -> companion(action)
        Action.NextItem -> next()
        Action.PreviousItem -> previous()
        Action.Advance -> advance(forward = true)
        Action.Retreat -> advance(forward = false)
        is Action.SelectTab -> selectTab(action.tab)
        is Action.BibleOrder -> bibleOrder(action.translations)
        is Action.CycleBible -> cycleBible(action.forward)
        Action.SwapBibles -> swapBibles()
        is Action.SearchBible -> searchBible(action.query)
        is Action.ShowPassage -> showPassage(action.reference)
        is Action.ShowSong -> showSong(action.query)
        is Action.SearchSongs -> searchSongs(action.query)
        is Action.SongSection -> songSection(action.forward)
        Action.SongTitle -> songTitle()
        is Action.SongLanguageOrder -> songLanguageOrder(action.languages)
        is Action.CycleSongLanguage -> cycleSongLanguage(action.forward)
        is Action.FilterSongbook -> filterSongbook(action.songbook)
        is Action.OpenPictures -> openPictures(action.folder)
        is Action.ShowPictures -> showPictures(action.folder)
        is Action.ShowPicture -> showPicture(action.index)
        is Action.StepPicture -> stepPicture(action.forward)
        is Action.PlaySlideshow -> playSlideshow(action)
        Action.PauseSlideshow -> pauseSlideshow()
        Action.ToggleSlideshow -> toggleSlideshow()
        is Action.OpenPresentation -> openPresentation(action.file)
        is Action.ShowPresentation -> showPresentation(action.file)
        is Action.GoToSlide -> goToSlide(action.index)
        is Action.StepSlide -> stepSlide(action.forward)
        is Action.PlayPresentation -> playPresentation(action)
        Action.PausePresentation -> pausePresentation()
        Action.TogglePresentation -> togglePresentation()
        is Action.PresentationBlank -> presentationBlank(action.on)
        Action.ClearPresentation -> clearPresentation()
        is Action.OpenMedia -> openMedia(action.file)
        is Action.ShowMedia -> showMedia(action.file)
        is Action.MediaVolume -> mediaVolume(action.percent)
        is Action.MediaMute -> mediaMute(action.on)
        is Action.MediaSubtitles -> mediaSubtitles(action.on)
        is Action.MediaScale -> mediaScale(action.mode)
        is Action.MediaLoop -> mediaLoop(action.on)
        is Action.MediaSeek -> mediaSeek(action.seconds, action.relative)
        is Action.ShowAnnouncement -> showAnnouncement(action.text)
        is Action.AnnouncementTextColor, is Action.AnnouncementBackground, is Action.AnnouncementPosition,
        is Action.AnnouncementAlignment, is Action.AnnouncementAnimation, is Action.AnnouncementLoops,
        is Action.AnnouncementShowFor, is Action.AnnouncementSpeed, is Action.AnnouncementFont,
        -> styleAnnouncement(action)
        Action.ResetAnnouncementTimer -> resetAnnouncementTimer()
        is Action.OperatorNote -> showNote(action.text)
        is Action.GoToSection -> goToSection(action.label)
        is Action.SongLine -> songLine(action.forward)
        Action.ClearText -> clearText()
        is Action.Blackout -> blackout(action.on)
        Action.ReleaseScreens -> releaseScreens()
        is Action.SelectRow -> selectRow(action.rowId)
        Action.HideLowerThird -> hideLowerThird()
        Action.WaitForMediaEnd -> awaitMediaEnd()
        is Action.WaitForOperator -> awaitOperator(action.prompt)
        is Action.PresentationLoop -> presentationLoop(action.on)
        is Action.Wait, is Action.WaitUntil, is Action.Repeat, is Action.RunMacro, is Action.Unknown,
        Action.StopOtherMacros, is Action.RunMacroInBackground, is Action.IfLive,
        -> Unit
    }
}

/**
 * How many row-action lists led to the run in this coroutine. A row reached by `next` or `previous`
 * runs its own list one deeper, so two rows that step to each other stop at
 * [ActionRunner.MAX_CHAIN_DEPTH] instead of looping.
 */
class ChainDepth(val depth: Int) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<ChainDepth>
}

/** The [ChainDepth] of the run calling this, 0 outside one. */
suspend fun currentChainDepth(): Int = currentCoroutineContext()[ChainDepth]?.depth ?: 0

/** Waits until [time] of day; past it already, runs on at once. */
internal suspend fun waitUntil(time: String, clock: () -> LocalTime) {
    val target = requireNotNull(parseTimeOfDay(time)) { "No time of day $time" }
    val wait = Duration.between(clock(), target).toMillis()
    if (wait > 0) delay(wait)
}

/** Whether this job is [run] itself or one of the coroutines under it. */
internal fun Job?.isWithin(run: Job): Boolean =
    this != null && (this === run || run.children.any { isWithin(it) })

/** Whether [this] waits on something: an endless repeat needs one, or it turns as fast as it can. */
internal fun Action.waits(): Boolean = when (this) {
    is Action.Wait -> seconds > 0
    is Action.WaitUntil, Action.WaitForMediaEnd, is Action.WaitForOperator -> true
    else -> false
}

/** Stops every run in [runs] but the one [mine] is part of. */
internal fun stopRunsBut(runs: MutableMap<String, Job>, mine: Job?) {
    val others = synchronized(runs) {
        runs.filterValues { !mine.isWithin(it) }.also { it.keys.forEach(runs::remove) }.values.toList()
    }
    others.forEach { it.cancel() }
}

/** The navigation, output and integration steps, handed on by [dispatch]; any other is not one of them. */
private suspend fun ShowHost.dispatchIntegration(action: Action) = when (action) {
    is Action.AtemCut -> atemCut(action.mixEffect)
    is Action.StepTab -> stepTab(action.forward)
    is Action.StepBible -> stepBible(action.step)
    is Action.TransposeChords -> transposeChords(action.steps)
    is Action.StepSongRow -> stepSongRow(action.forward)
    is Action.AddToSchedule -> addToSchedule(action.kind, action.value)
    is Action.LoadSchedule -> loadSchedule(action.file)
    is Action.ShowPictureFile -> showPictureFile(action.file)
    is Action.WaitForEvent -> awaitEvent(action.event)
    is Action.PlaySound -> playSound(action.file, action.volume)
    is Action.VmixFunction -> vmix(action)
    is Action.AtemAux -> atemAux(action.aux, action.input)
    is Action.AtemTransition -> atemTransition(action.mixEffect, action.style)
    is Action.OpenWindow -> openWindow(action.window)
    is Action.ShowWebPage -> showWebPage(action.url)
    is Action.ShowScene -> showScene(action.name)
    Action.NextQuestion -> nextQuestion()
    Action.ClearQuestion -> clearQuestion()
    is Action.Captions -> captions(action.on)
    is Action.FadeVolume -> fadeVolume(action.percent, action.seconds)
    is Action.SwitchOutputProfile -> switchOutputProfile(action.screen, action.profile)
    is Action.SwitchOutput -> switchOutput(action)
    is Action.AtemAuto -> atemAuto(action.mixEffect)
    is Action.AtemPreview -> atemPreview(action.mixEffect, action.input)
    is Action.ObsStream -> obsOutput(stream = true, on = action.on)
    is Action.ObsRecord -> obsOutput(stream = false, on = action.on)
    is Action.HttpRequest -> httpRequest(action)
    is Action.SendOsc -> sendOsc(action)
    is Action.SendMidi -> sendMidi(action)
    else -> Unit
}
