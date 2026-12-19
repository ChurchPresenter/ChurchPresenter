package org.churchpresenter.app.churchpresenter.remote

import kotlinx.coroutines.runBlocking
import org.churchpresenter.core.models.presentation.AnimationType
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.liveoutput.PresenterManager
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.BibleTranslationSettings
import org.churchpresenter.settings.MessageTemplate
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.OutputScaleMode
import org.churchpresenter.settings.ProjectionSettings
import org.churchpresenter.settings.PropDefinition
import org.churchpresenter.settings.cycleBibleTranslations
import org.churchpresenter.settings.orderBibleTranslations
import org.churchpresenter.settings.swapBibleTranslations
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.sharedui.models.Tabs
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.showcontrol.ActionRunner
import org.churchpresenter.songs.SongCommand
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The Macro Builder's steps, through the host: what each hands the app, and what each refuses. */
class AppShowHostStepsTest {

    private val pm = PresenterManager(showPresenterWindowInitially = false)
    private val dir: File = Files.createTempDirectory("cp-show-steps").toFile()
    private val done = mutableListOf<Any>()
    private var settingsOpen = false
    private var dev = true

    private var settings = AppSettings(
        bibleSettings = BibleSettings(
            storageDirectory = dir.absolutePath,
            translations = listOf(BibleTranslationSettings("kjv.spb"), BibleTranslationSettings("rst.spb")),
        ),
        messageTemplates = listOf(MessageTemplate("msg1", "Nursery", "Parent of {number}")),
        props = listOf(PropDefinition("prop1", "Logo")),
    )

    private val host = AppShowHost(
        pm,
        { settings },
        ShowOutlets(
            goLive = { item, plays -> done += "live:${item.id}x$plays" },
            devMode = { dev },
            selectTab = { done += it },
            changeSettings = { change ->
                !settingsOpen && true.also { settings = change(settings) }
            },
            searchBible = { done += "bibleSearch:$it" },
            showPassage = { done += "passage:$it" },
            showSong = { query -> query == "123".also { done += "song:$query" } },
            songCommand = { done += it },
            openItem = { done += it },
            slideCommand = { done += it },
            showMedia = { done += it },
            mediaChange = { done += it },
            awaitMediaEnd = { done += "waitMedia" },
            awaitOperator = { done += "waitOperator:$it" },
        ),
    )

    init {
        listOf("kjv.spb", "rst.spb", "ukr.spb").forEach { File(dir, it).writeText("bible") }
        File(dir, "Welcome").mkdirs()
        File(dir, "Sermon.pptx").writeText("deck")
        File(dir, "Intro.mp4").writeText("clip")
    }

    @AfterTest
    fun cleanUp() {
        pm.pauseAnnouncementTimer()
        dir.deleteRecursively()
    }

    private fun run(vararg actions: Action) = runBlocking { ActionRunner(host, this).perform(actions.toList()) }

    private val errors = mutableListOf<String>()

    private fun refused(action: Action): String {
        val reporting = AppShowHost(pm, { settings }, ShowOutlets(log = { errors += it }))
        errors.clear()
        runBlocking { ActionRunner(reporting, this).perform(listOf(action)) }
        return errors.single().substringAfter("): ")
    }

    private fun stack() = settings.bibleSettings.translationList().map { it.fileName }

    @Test
    fun `a tab is switched to by its name, and a name that is no tab is refused`() {
        run(Action.SelectTab("SONGS"))
        assertEquals(listOf<Any>(Tabs.SONGS), done)
        assertEquals("No tab NOPE", refused(Action.SelectTab("NOPE")))
    }

    @Test
    fun `the Bible stack is set in an order, turned, and its top two swapped`() {
        run(Action.BibleOrder(listOf("ukr.spb", "kjv.spb", "gone.spb")))
        assertEquals(listOf("ukr.spb", "kjv.spb"), stack(), "a file that is not there is left out")
        run(Action.CycleBible(forward = true))
        assertEquals(listOf("kjv.spb", "ukr.spb"), stack())
        run(Action.SwapBibles)
        assertEquals(listOf("ukr.spb", "kjv.spb"), stack())
        run(Action.CycleBible(forward = false))
        assertEquals(listOf("kjv.spb", "ukr.spb"), stack())
        run(Action.BibleOrder(emptyList()))
        assertEquals(listOf("kjv.spb", "ukr.spb"), stack(), "nothing named leaves it as it is")
    }

    @Test
    fun `the macro actions edit the stack as the Bible tab does, every profile's looks going with their places`() {
        val profile = OutputProfile(
            id = "p1",
            bibleSettings = BibleSettings(
                looksFollowPosition = true,
                translations = listOf(
                    BibleTranslationSettings("kjv.spb", textFontSize = 70),
                    BibleTranslationSettings("rst.spb", textFontSize = 40),
                ),
            ),
        )
        // The stack as the app saves it, with the legacy primary and secondary names a stack edit keeps current
        settings = settings.copy(
            bibleSettings = settings.bibleSettings.withTranslations(settings.bibleSettings.translationList()),
            projectionSettings = ProjectionSettings(outputProfiles = listOf(profile)),
        )
        val start = settings

        run(Action.SwapBibles)
        assertEquals(start.swapBibleTranslations(), settings)
        val sizes = settings.projectionSettings.outputProfiles.single().bibleSettings.translations
        assertEquals(listOf("rst.spb" to 70, "kjv.spb" to 40), sizes.map { it.fileName to it.textFontSize })

        run(Action.SwapBibles)
        assertEquals(start, settings, "swapped again, everything is back where it was")

        run(Action.CycleBible(forward = true))
        assertEquals(start.cycleBibleTranslations(forward = true), settings)
        run(Action.CycleBible(forward = false))
        assertEquals(start, settings)

        run(Action.BibleOrder(listOf("ukr.spb", "kjv.spb")))
        assertEquals(start.orderBibleTranslations(listOf("ukr.spb", "kjv.spb")), settings)
    }

    @Test
    fun `while the Settings window is open the Bible stack is left alone`() {
        settingsOpen = true
        val before = stack()
        run(Action.SwapBibles)
        assertEquals(before, stack())
    }

    @Test
    fun `a search and a passage go to the Bible tab, and blank ones are refused`() {
        run(Action.SearchBible(" love "), Action.ShowPassage("Psalm 23:1-6"))
        assertEquals(listOf<Any>("bibleSearch:love", "passage:Psalm 23:1-6"), done)
        assertEquals("Nothing to search for", refused(Action.SearchBible(" ")))
        assertEquals("No passage named", refused(Action.ShowPassage("")))
    }

    @Test
    fun `song steps reach the Songs tab, and a song is found or refused`() {
        run(
            Action.ShowSong("123"),
            Action.SearchSongs(" grace "),
            Action.SongSection(forward = false),
            Action.SongTitle,
            Action.CycleSongLanguage(),
            Action.FilterSongbook("Hymns"),
        )
        assertEquals(
            listOf<Any>(
                "song:123",
                SongCommand.Search("grace"),
                SongCommand.Section(false),
                SongCommand.TitleSlide,
                SongCommand.CycleLanguage(true),
                SongCommand.Songbook("Hymns"),
            ),
            done,
        )
        assertEquals("No song named", refused(Action.ShowSong("")))
        assertEquals("No song 999", refused(Action.ShowSong("999")))
    }

    @Test
    fun `the song languages are put in the order given, the rest after`() {
        run(Action.SongLanguageOrder(listOf(2, 0, 9, 2)))
        assertEquals(listOf(2, 0, 1, 3), settings.songSettings.languageOrder)
        val before = settings
        run(Action.SongLanguageOrder(emptyList()))
        assertEquals(before, settings)
    }

    @Test
    fun `a picture folder and a deck are opened or shown, and one that is not there is refused`() {
        val folder = File(dir, "Welcome").path
        val deck = File(dir, "Sermon.pptx").path
        run(
            Action.OpenPictures(folder),
            Action.ShowPictures(folder),
            Action.OpenPresentation(deck),
            Action.ShowPresentation(deck),
        )
        assertEquals(folder, (done[0] as ScheduleItem.PictureItem).folderPath)
        assertEquals(SlideCommand.ShowFolder(folder), done[1])
        assertEquals("pptx", (done[2] as ScheduleItem.PresentationItem).fileType)
        assertEquals(SlideCommand.ShowDeck(deck), done[3])
        assertTrue(refused(Action.OpenPictures("/nowhere")).startsWith("No picture folder"))
        assertTrue(refused(Action.ShowPresentation("/nowhere.pptx")).startsWith("No presentation"))
    }

    @Test
    fun `picture and slide steps hand the main screen what to do`() {
        run(
            Action.ShowPicture(2), Action.StepPicture(forward = false), Action.PauseSlideshow,
            Action.ToggleSlideshow,
            Action.PlaySlideshow(loop = true, interval = 4.0, transitionMs = 300, animation = "FADE"),
            Action.GoToSlide(1), Action.StepSlide(), Action.PausePresentation, Action.TogglePresentation,
            Action.PlayPresentation(interval = -1.0, transitionMs = -5, animation = "NO SUCH"),
            Action.PresentationLoop(on = true), Action.ClearPresentation,
        )
        assertEquals(
            listOf<Any>(
                SlideCommand.ShowPicture(2), SlideCommand.StepPicture(false), SlideCommand.Slideshow(false),
                SlideCommand.Slideshow(null),
                SlideCommand.PlaySlideshow(
                    SlideshowSettings(loop = true, interval = 4f, transitionMs = 300f, animation = AnimationType.FADE),
                ),
                SlideCommand.GoToSlide(1), SlideCommand.StepSlide(true), SlideCommand.Play(false),
                SlideCommand.Play(null),
                SlideCommand.PlayDeck(SlideshowSettings()),
                SlideCommand.Loop(true), SlideCommand.ClearPresentation,
            ),
            done,
        )
    }

    @Test
    fun `the presentation is blanked only while it is live, and brought back any time`() {
        assertEquals("No presentation is live to blank", refused(Action.PresentationBlank(on = true)))
    }

    @Test
    fun `media is opened, shown and changed, and a missing file is refused`() {
        val clip = File(dir, "Intro.mp4").path
        run(
            Action.OpenMedia(clip),
            Action.ShowMedia(clip),
            Action.MediaVolume(140),
            Action.MediaMute(),
            Action.MediaSubtitles(on = true),
            Action.MediaLoop(on = false),
            Action.MediaSeek(-10.0, relative = true),
        )
        assertEquals("Intro", (done[0] as ScheduleItem.MediaItem).mediaTitle)
        assertEquals(Constants.MEDIA_TYPE_LOCAL, (done[1] as ScheduleItem.MediaItem).mediaType)
        assertEquals(
            listOf<Any>(
                MediaChange.Volume(100),
                MediaChange.Mute(null),
                MediaChange.Subtitles(true),
                MediaChange.Loop(false),
                MediaChange.Seek(-10.0, true),
            ),
            done.drop(2),
        )
        assertTrue(refused(Action.ShowMedia("/nowhere.mp4")).startsWith("No media file"))
    }

    @Test
    fun `media scale is set on every output, and a scale that is none is refused`() {
        run(Action.MediaScale("STRETCH"))
        assertEquals(OutputScaleMode.STRETCH, settings.mediaScaleMode)
        assertEquals("No scale WIDE", refused(Action.MediaScale("WIDE")))
    }

    @Test
    fun `an announcement goes live with its text, and its look is set step by step`() {
        run(Action.ShowAnnouncement("Welcome!"))
        assertEquals("Welcome!", settings.announcementsSettings.text)
        assertEquals("Welcome!", pm.announcementText.value)
        assertTrue(pm.isLive(Presenting.ANNOUNCEMENTS))
        run(Action.ShowAnnouncement(""))
        assertEquals("Welcome!", pm.announcementText.value, "blank keeps the text it has")
        run(
            Action.AnnouncementTextColor("#FFEE00"), Action.AnnouncementBackground("#80000000"),
            Action.AnnouncementPosition(Constants.BOTTOM_CENTER), Action.AnnouncementAlignment(Constants.LEFT),
            Action.AnnouncementAnimation(Constants.ANIMATION_FADE), Action.AnnouncementLoops(-3),
            Action.AnnouncementShowFor(30), Action.AnnouncementSpeed(0.1),
            Action.AnnouncementFont(font = "Inter", size = 60, bold = true),
            Action.AnnouncementFont(font = " ", size = 0),
        )
        with(settings.announcementsSettings) {
            assertEquals(listOf("#FFEE00", "#80000000"), listOf(textColor, backgroundColor))
            assertEquals(listOf(Constants.BOTTOM_CENTER, Constants.LEFT), listOf(position, horizontalAlignment))
            assertEquals(Constants.ANIMATION_FADE, animationType)
            assertEquals(listOf(0, 30, 500), listOf(loopCount, showForSeconds, animationDuration))
            assertEquals(listOf("Inter", 60, true), listOf(fontType, fontSize, bold), "a blank font keeps the one set")
        }
    }

    @Test
    fun `the announcement timer is reset to its start, to 0 counting up, and not at all for a clock`() {
        settings = settings.copy(
            announcementsSettings = settings.announcementsSettings.copy(timerMinutes = 2, timerSeconds = 5),
        )
        run(Action.ResetAnnouncementTimer)
        assertEquals(125, pm.timerRemainingSeconds.value)
        val timer = settings.announcementsSettings
        assertEquals(0, timer.copy(timerMode = Constants.TIMER_MODE_COUNT_UP).timerResetSeconds())
        assertEquals(null, timer.copy(timerMode = Constants.TIMER_MODE_CLOCK).timerResetSeconds())
    }

    @Test
    fun `the host's waits are the app's own, and messages and props are dev mode only`() {
        run(Action.WaitForMediaEnd, Action.WaitForOperator("Ready?"))
        assertEquals(listOf<Any>("waitMedia", "waitOperator:Ready?"), done)
        dev = false
        val dark = AppShowHost(pm, { settings }, ShowOutlets(devMode = { dev }, log = { errors += it }))
        errors.clear()
        runBlocking { ActionRunner(dark, this).perform(listOf(Action.Prop("Logo"), Action.Message(text = "Hi"))) }
        assertEquals(
            listOf("Props are dev mode only", "Messages are dev mode only"),
            errors.map { it.substringAfter("): ") },
        )
    }

    @Test
    fun `take needs preview mode on`() {
        assertEquals("Preview mode is off", refused(Action.Take()))
    }
}
