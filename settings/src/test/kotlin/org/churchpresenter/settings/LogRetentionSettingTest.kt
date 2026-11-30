package org.churchpresenter.settings

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class LogRetentionSettingTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test fun `a settings file from before the setting keeps logs for the default`() {
        assertEquals(DEFAULT_LOG_RETENTION_DAYS, json.decodeFromString<AppSettings>("{}").logRetentionDays)
        assertEquals(30, DEFAULT_LOG_RETENTION_DAYS)
    }

    @Test fun `the chosen retention is saved and read back`() {
        for (days in listOf(LOG_RETENTION_FOREVER, 365)) {
            val saved = json.encodeToString(AppSettings.serializer(), AppSettings(logRetentionDays = days))
            assertEquals(days, json.decodeFromString<AppSettings>(saved).logRetentionDays)
        }
    }
}
