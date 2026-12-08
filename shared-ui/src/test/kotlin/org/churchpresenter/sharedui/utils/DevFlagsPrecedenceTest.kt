package org.churchpresenter.sharedui.utils

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What the other [DevFlags] read, against the order they document: the environment variable first,
 * then the system property, then the default. The test JVM sets none of them, so each is read at
 * its default unless the machine running the suite has set one, and the expectation is worked out
 * the same way the flag is.
 */
class DevFlagsPrecedenceTest {

    private fun flag(env: String, property: String): String? =
        System.getenv(env)?.toBoolean()?.toString() ?: System.getProperty(property)

    @Test
    fun `software decoding is forced unless it is switched off`() {
        val expected = flag("CHURCHPRESENTER_FORCE_AVCODEC", "churchpresenter.forceAvcodec")?.toBoolean() ?: true
        assertEquals(expected, DevFlags.forceAvcodec)
    }

    @Test
    fun `watching the event thread is off unless asked for`() {
        val expected = flag("CHURCHPRESENTER_WATCH_EVENT_THREAD_IO", "churchpresenter.watchEventThreadIo")
            ?.toBoolean() ?: false
        assertEquals(expected, DevFlags.watchEventThreadIo)
    }

    @Test
    fun `a render API is only overridden when one is named`() {
        val expected = System.getenv("CHURCHPRESENTER_RENDER_API")?.takeIf { it.isNotBlank() }
            ?: System.getProperty("churchpresenter.renderApi")
        assertEquals(expected, DevFlags.renderApiOverride)
    }
}
