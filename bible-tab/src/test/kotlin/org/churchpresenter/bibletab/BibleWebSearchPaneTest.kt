package org.churchpresenter.bibletab

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The Web search panel: it opens on the verse list searching by words, a search there asks the
 * searcher, and the Google and Bible Gateway tabs open the site in the browser instead.
 */
@OptIn(ExperimentalTestApi::class)
class BibleWebSearchPaneTest {

    /** Every page the searcher was sent to; each answers that nothing was found. */
    private val asked = mutableListOf<String>()
    private val opened = mutableListOf<String>()

    private val searcher = WebVerseSearcher { url ->
        synchronized(asked) { asked += url }
        """{"results": []}"""
    }

    private fun ComposeUiTest.show() {
        setContent {
            CompositionLocalProvider(
                LocalWebVerseSearcher provides searcher,
                LocalWebPageOpener provides { url: String -> opened += url },
            ) {
                MaterialTheme {
                    Box(Modifier.size(700.dp, 400.dp)) {
                        BibleWebSearchPane(
                            state = WebSearchState(),
                            bibleName = "KJV",
                            label = { WebVerseLabel("Psalm 23:1", null) },
                            onOpen = { true },
                            onClose = {},
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
        waitForIdle()
    }

    @Test
    fun `the panel opens on the verse list, searching by words`() = runComposeUiTest {
        show()
        onNodeWithTag(WEB_SEARCH_FIELD_TAG)
            .assertContentDescriptionEquals("Words you remember, such as plans to prosper you")
        onNodeWithTag(WEB_SEARCH_FIELD_TAG).performTextInput("plans to prosper")
        onNodeWithText("Search").performClick()
        waitUntil { synchronized(asked) { asked.isNotEmpty() } }
        val first = synchronized(asked) { asked.first() }
        assertTrue(first.startsWith("https://bolls.life/") && "prosper" in first, "a words search asks bolls: $first")
        assertTrue(opened.isEmpty())
    }

    @Test
    fun `the google and bible gateway tabs open the site and drop topic and words`() = runComposeUiTest {
        show()
        onNodeWithTag(WEB_SEARCH_FIELD_TAG).performTextInput("hope")

        onNodeWithText("Google").performClick()
        waitForIdle()
        onNodeWithText("Words").assertDoesNotExist()
        onNodeWithText("Search").performClick()

        onNodeWithText("Bible Gateway").performClick()
        waitForIdle()
        onNodeWithText("Search").performClick()
        waitForIdle()

        assertEquals(
            listOf(
                WebSearchSource.GOOGLE.browserUrl("hope"),
                WebSearchSource.BIBLE_GATEWAY.browserUrl("hope"),
            ),
            opened,
        )
        assertTrue(asked.isEmpty(), "a browser search never asks the verse searcher")
    }
}
