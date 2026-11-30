package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.theme.AppShape

/** Test handle for the not-found banner. */
const val SEARCH_NOT_FOUND_TAG = "search_not_found"

/** Search-result yellow, and the near-black that reads on it in either theme. */
private val NOT_FOUND_YELLOW = Color(0xFFFFD54F)
private val NOT_FOUND_INK = Color(0xFF1F1A00)

/**
 * Says, in bold on yellow, that what was searched for is not there -- drawn in the search banner's
 * own place, so the lists under it stay exactly where they were and the operator sees at a glance
 * that the search came back empty rather than that the tab lost its contents.
 */
@Composable
fun SearchNotFoundBanner(
    text: String,
    modifier: Modifier = Modifier,
    /** See [FocusHintBanner]. */
    topPadding: Dp = BANNER_GAP,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = topPadding, bottom = BANNER_GAP)
            .heightIn(min = 48.dp)
            .background(NOT_FOUND_YELLOW, AppShape(10.dp))
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag(SEARCH_NOT_FOUND_TAG),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        Icon(Icons.Filled.SearchOff, contentDescription = null, tint = NOT_FOUND_INK, modifier = Modifier.size(20.dp))
        Text(
            text = text,
            color = NOT_FOUND_INK,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
    }
}
