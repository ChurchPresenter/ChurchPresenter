package org.churchpresenter.slides.viewmodel

import io.mockk.every
import io.mockk.mockk
import androidx.compose.runtime.mutableStateOf
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.PresentationSettings
import org.churchpresenter.core.models.presentation.AnimationType
import org.churchpresenter.presentationengine.model.Deck
import org.churchpresenter.presentationengine.model.DeckFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

/**
 * The runtime-adjustable playback settings on [PresentationViewModel] — seeded from
 * [PresentationSettings] and overridable live from the settings UI while a deck is open.
 *
 * These need no disk or rendering: the ViewModel holds them as plain observable state, so they are
 * set and read directly.
 */
class PresentationViewModelSettingsTest {

    private fun viewModel(settings: PresentationSettings = PresentationSettings()) =
        PresentationViewModel(AppSettings(presentationSettings = settings))

    @Test
    fun `the transition duration is overridable at runtime`() {
        val vm = viewModel(PresentationSettings(transitionDuration = 500f))
        assertEquals(500f, vm.transitionDuration, "it starts at the configured default")

        vm.transitionDuration = 900f

        assertEquals(900f, vm.transitionDuration, "the settings UI can change it live while a deck is open")
    }

    @Test
    fun `the auto-scroll interval, looping and animation type are overridable at runtime`() {
        val vm = viewModel()

        vm.autoScrollInterval = 12f
        vm.isLooping = false
        vm.animationType = AnimationType.SLIDE_RIGHT

        assertEquals(12f, vm.autoScrollInterval)
        assertEquals(false, vm.isLooping)
        assertEquals(AnimationType.SLIDE_RIGHT, vm.animationType)
    }

    // ── exposableDeck: whether a deck is handed to the animated player ───────────
    //
    // A mock Deck only needs its `format` stubbed; the decision is a pure function of that plus
    // the "Animate Keynote" setting.

    private fun deck(format: DeckFormat): Deck = mockk { every { this@mockk.format } returns format }

    private fun PresentationViewModel.exposableDeck(deck: Deck?): Deck? = loading.exposableDeck(deck)

    @Test
    fun `a keynote deck is withheld from playback when Animate Keynote is off`() {
        // Keynote animation rides on a reverse-engineered parser, so with the setting off the .key
        // deck stays on the static JPEG path — the animated player must never receive it.
        val vm = viewModel(PresentationSettings(animateKeynote = false))
        val keynote = deck(DeckFormat.KEYNOTE)

        assertNull(
            vm.exposableDeck(keynote),
            "the animated player must not start on a Keynote deck when the setting is off",
        )
    }

    @Test
    fun `a keynote deck is exposed when Animate Keynote is on`() {
        val vm = viewModel(PresentationSettings(animateKeynote = true))
        val keynote = deck(DeckFormat.KEYNOTE)

        assertSame(keynote, vm.exposableDeck(keynote))
    }

    @Test
    fun `turning Animate Keynote off in Settings applies to the next deck without a restart`() {
        val settings = mutableStateOf(AppSettings(presentationSettings = PresentationSettings(animateKeynote = true)))
        val vm = PresentationViewModel(settings)
        val keynote = deck(DeckFormat.KEYNOTE)
        assertSame(keynote, vm.exposableDeck(keynote))

        settings.value = settings.value.copy(
            presentationSettings = settings.value.presentationSettings.copy(animateKeynote = false),
        )

        assertNull(vm.exposableDeck(keynote), "the loader reads the app's settings as they are, not as they were")
    }

    @Test
    fun `a non-keynote deck is exposed regardless of the Animate Keynote setting`() {
        val pptx = deck(DeckFormat.PPTX)

        assertSame(pptx, viewModel(PresentationSettings(animateKeynote = false)).exposableDeck(pptx))
        assertSame(pptx, viewModel(PresentationSettings(animateKeynote = true)).exposableDeck(pptx))
    }

    @Test
    fun `no deck exposes nothing`() {
        assertNull(viewModel().exposableDeck(null))
    }

    @Test
    fun `with no app settings a keynote deck is still exposed`() {
        val keynote = deck(DeckFormat.KEYNOTE)

        assertSame(keynote, PresentationViewModel().exposableDeck(keynote))
    }
}
