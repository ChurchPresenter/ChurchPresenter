package org.churchpresenter.settings

import kotlinx.serialization.json.Json
import org.churchpresenter.settings.utils.Constants
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What is behind pictures and presentation slides, as a profile stores it (#1264). */
class SlideBackdropsTest {

    private val json = Json { ignoreUnknownKeys = true }

    private val blue = BackgroundConfig(backgroundType = Constants.BACKGROUND_COLOR, backgroundColor = "#336699")

    private val own = SlideBackdrop(SlideBackgroundSource.OWN_BACKGROUND, blue, ColorKey(keyEnabled = true))

    @Test
    fun `a new profile has no background behind either`() {
        val backdrops = newOutputProfile(emptyList()).slideBackdrops
        assertNull(backdrops.forPictures.config)
        assertNull(backdrops.forPresentation.config)
        assertTrue(backdrops.sameForBoth)
    }

    @Test
    fun `a profile saved before this had none, and still has none`() {
        val read = json.decodeFromString<OutputProfile>("""{"id":"p","name":"Main"}""")
        assertEquals(SlideBackdrops(), read.slideBackdrops)
    }

    @Test
    fun `what is chosen survives a save`() {
        val profile = OutputProfile(id = "p", slideBackdrops = SlideBackdrops(false, SlideBackdrop(), own))
        assertEquals(profile, json.decodeFromString(json.encodeToString(profile)))
    }

    @Test
    fun `each source draws its own background`() {
        assertNull(own.copy(backgroundSource = SlideBackgroundSource.NO_BACKGROUND).config)
        assertEquals(
            Constants.BACKGROUND_DEFAULT,
            own.copy(backgroundSource = SlideBackgroundSource.PROFILE_DEFAULT).config?.backgroundType,
        )
        assertEquals(blue, own.config)
    }

    @Test
    fun `the color key works only over a background, and only while it is on`() {
        assertEquals(own.key, own.activeKey)
        assertNull(own.copy(backgroundSource = SlideBackgroundSource.NO_BACKGROUND).activeKey)
        assertNull(own.copy(key = ColorKey()).activeKey)
    }

    @Test
    fun `shared, presentation draws what pictures do`() {
        val backdrops = SlideBackdrops(sameForBoth = true, pictures = own, presentation = SlideBackdrop())
        assertEquals(own, backdrops.forPresentation)
        assertEquals(SlideBackdrop(), backdrops.copy(sameForBoth = false).forPresentation)
    }

    @Test
    fun `taken apart, both start from the shared one`() {
        val apart = SlideBackdrops(pictures = own).withShared(false)
        assertEquals(own, apart.forPictures)
        assertEquals(own, apart.forPresentation)
    }

    @Test
    fun `put back together, the pictures one is kept for both`() {
        val apart = SlideBackdrops(sameForBoth = false, pictures = own, presentation = SlideBackdrop())
        assertEquals(own, apart.withShared(true).forPresentation)
    }

    @Test
    fun `asked for what it already is, nothing changes`() {
        val apart = SlideBackdrops(sameForBoth = false, pictures = own, presentation = SlideBackdrop())
        assertEquals(apart, apart.withShared(false))
    }

    @Test
    fun `a linked profile follows its master's until it has its own`() {
        val master = OutputProfile(id = "main", slideBackdrops = SlideBackdrops(pictures = own))
        val follower = OutputProfile(id = "side", parentId = "main")
        fun followed(profile: OutputProfile) = ProjectionSettings(outputProfiles = listOf(master, profile))
            .withLinksResolved().outputProfiles.first { it.id == "side" }.slideBackdrops.forPictures.backgroundSource
        assertEquals(SlideBackgroundSource.OWN_BACKGROUND, followed(follower))
        assertEquals(
            SlideBackgroundSource.NO_BACKGROUND,
            followed(follower.copy(overrides = setOf("slideBackdrops.pictures.backgroundSource"))),
        )
    }

    @Test
    fun `it is listed among what a profile changes`() {
        val base = newOutputProfile(emptyList())
        val changed = base.copy(slideBackdrops = SlideBackdrops(pictures = SlideBackdrop(own.backgroundSource)))
        assertEquals(listOf("slideBackdrops.pictures.backgroundSource"), defaultChanges(changed))
    }
}
