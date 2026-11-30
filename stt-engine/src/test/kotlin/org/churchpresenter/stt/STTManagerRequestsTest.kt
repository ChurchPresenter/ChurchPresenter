package org.churchpresenter.stt

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The count of asks, which tells a connection made by hand from one still waiting at startup. */
class STTManagerRequestsTest {

    private val stt = STTManager()

    @AfterTest
    fun cleanUp() = stt.dispose()

    @Test
    fun `every connect and disconnect counts`() {
        assertEquals(0, stt.requests.value)

        stt.connect(SILENT_STT_URL)
        assertEquals(1, stt.requests.value)

        stt.disconnect()
        assertEquals(2, stt.requests.value)
    }

    @Test
    fun `a connect that does nothing does not count, and nor does what the socket reports`() {
        stt.connect(SILENT_STT_URL)

        stt.connect(SILENT_STT_URL)
        stt.applyConnected()
        stt.connect(SILENT_STT_URL)
        stt.applyDisconnected(reason = "ping timeout")
        stt.applyConnectError()

        assertEquals(1, stt.requests.value)
    }
}
