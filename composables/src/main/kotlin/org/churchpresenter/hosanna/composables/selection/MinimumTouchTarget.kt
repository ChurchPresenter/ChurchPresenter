package org.churchpresenter.hosanna.composables.selection

import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.Modifier

/**
 * Keeps the room a control that can be pressed takes up, for one that shows its state but is pressed
 * through the row around it, so it lines up with its neighbours.
 */
fun Modifier.minimumTouchTarget(): Modifier = minimumInteractiveComponentSize()
