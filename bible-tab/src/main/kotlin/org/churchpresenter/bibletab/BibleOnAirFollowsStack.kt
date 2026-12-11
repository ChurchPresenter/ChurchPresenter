package org.churchpresenter.bibletab

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.settings.AppSettings

/**
 * The view model following a change to the settings, whichever it is: it keeps a copy that a search,
 * a reload or a re-cut reads later, so the copy has to be the settings the app holds. The app calls
 * it from its own wiring, so the view model follows whichever tab is open; the tab calls it as well,
 * and a second call with nothing new in it changes nothing. It is given the whole settings value and
 * works out for itself what moved, so there is no list of fields to keep up to date.
 */
fun BibleViewModel.followSettings(newSettings: AppSettings) = updateSettings(newSettings)

/**
 * The Bible view model and the verses on air following the stack of translations, whichever tab is
 * open -- composed by the app beside the tab, which is not composed while another one is open.
 *
 * A swap, a cycle or an order set from a macro, Companion or a remote runs from any tab, and the
 * tab is the only other thing that tells the view model about settings. Without this a change made
 * from another tab leaves the view model on the old stack, the output on the old order, and the tab
 * -- which does not catch up when it comes back -- showing the old order too.
 *
 * What is on air is read again from what is on air, in the new order: not from what the tab has
 * selected, which may be another verse, and which must never go on the output because the stack
 * moved. Under a hold the hold stays on and the held verse is redrawn.
 *
 * @param output The live output: what is on air, and the hold.
 * @param isPresenting Whether the Bible is what the output is showing.
 * @param onVerseSelected Where verses go on air -- the same way the tab sends them.
 */
@Composable
fun BibleOnAirFollowsStack(
    viewModel: BibleViewModel,
    appSettings: AppSettings,
    output: BibleOutput,
    isPresenting: Boolean,
    onVerseSelected: (List<SelectedVerse>) -> Unit,
) {
    val presenting by rememberUpdatedState(isPresenting)
    val send by rememberUpdatedState(onVerseSelected)
    // The view model was built from the settings as they were, so the first composition has nothing to follow
    val first = remember { mutableStateOf(true) }
    LaunchedEffect(appSettings) {
        if (first.value) first.value = false else viewModel.followSettings(appSettings)
    }
    LaunchedEffect(viewModel) {
        var seen = emptyList<String>()
        // Empty while a reload is under way: the stack that comes after it is compared with the one before
        snapshotFlow { viewModel.loadedTranslations.value.map { it.fileName } }
            .collect { stack ->
                if (stack.isEmpty()) return@collect
                val before = seen
                seen = stack
                if (before.isNotEmpty() && before != stack) viewModel.resendOnAir(output, { presenting }, send)
            }
    }
}

/**
 * Puts the verses on air again in the order the stack has now, if the Bible is what is presenting. Held,
 * they are redrawn where they are; otherwise they go the way a selection does. Nothing is sent if what is
 * on air changed while they were being read -- the operator has moved on.
 */
internal suspend fun BibleViewModel.resendOnAir(
    output: BibleOutput,
    isPresenting: () -> Boolean,
    send: (List<SelectedVerse>) -> Unit,
) {
    val onAir = output.displayedVerses.value
    if (!isPresenting() || onAir.isEmpty()) return
    val reordered = versesOnAirInStackOrder(onAir)
    if (reordered.isEmpty() || reordered == onAir) return
    if (!isPresenting() || output.displayedVerses.value != onAir) return
    if (output.bibleHold.value) output.setDisplayedVerses(reordered) else send(reordered)
}
