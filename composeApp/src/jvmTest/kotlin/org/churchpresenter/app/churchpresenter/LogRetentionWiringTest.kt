package org.churchpresenter.app.churchpresenter

import org.churchpresenter.diagnostics.LogRetention
import org.churchpresenter.settings.LOG_RETENTION_FOREVER
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LogRetentionWiringTest {

    private val saved = LogRetention.days

    @AfterTest fun restore() {
        LogRetention.days = saved
    }

    @Test fun `the setting is what the loggers prune by`() {
        applyLogRetention(180)
        assertEquals(180L, LogRetention.days)

        applyLogRetention(LOG_RETENTION_FOREVER)
        assertNull(LogRetention.cutoff())
    }
}
