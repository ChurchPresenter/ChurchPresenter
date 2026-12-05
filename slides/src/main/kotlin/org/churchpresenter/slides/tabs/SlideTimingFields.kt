package org.churchpresenter.slides.tabs

import androidx.compose.runtime.Composable
import org.churchpresenter.hosanna.composables.model.NumberFieldActions
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.timer_step_decrease
import org.churchpresenter.strings.generated.resources.timer_step_increase
import org.jetbrains.compose.resources.stringResource

/** How far one arrow press moves a slide transition, in milliseconds. */
internal const val TRANSITION_STEP_MS = 50

/** The arrows' screen-reader names: `Increase Transition (ms)`. */
@Composable
internal fun stepActions(label: String) = NumberFieldActions(
    increase = stringResource(Res.string.timer_step_increase, label),
    decrease = stringResource(Res.string.timer_step_decrease, label),
)
