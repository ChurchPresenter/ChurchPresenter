package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12

/** A tab's top section on its own card, inset to line up with the cards below it. */
fun Modifier.topBarCard(start: Dp = 4.dp, end: Dp = 4.dp): Modifier = this
    .padding(start = start, top = spacing04, end = end, bottom = spacing08)
    .bibleListCard()

/** [topBarCard] for a single search/toolbar row, with the row's own inset inside the card. */
fun Modifier.searchBarCard(end: Dp = 4.dp): Modifier =
    topBarCard(end = end).padding(horizontal = spacing12, vertical = spacing10)
