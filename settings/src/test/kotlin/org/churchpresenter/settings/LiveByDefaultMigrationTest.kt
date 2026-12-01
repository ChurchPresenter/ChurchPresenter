package org.churchpresenter.settings

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Version 28: the split view's Live column in Songs, Pictures, Presentations and Media, and an
 * announcement over the content, are on -- turned on once for a file written while they were off,
 * and left as the operator set them in a current one.
 */
class LiveByDefaultMigrationTest {

    private lateinit var home: File
    private var realHome: String? = null

    @BeforeTest
    fun isolateHome() {
        realHome = System.getProperty("user.home")
        home = Files.createTempDirectory("cp-live-by-default-migration-test").toFile()
        System.setProperty("user.home", home.absolutePath)
    }

    @AfterTest
    fun restoreHome() {
        realHome?.let { System.setProperty("user.home", it) }
        home.deleteRecursively()
    }

    private fun decode(raw: String): AppSettings = SettingsManager().migrateAndDecode(raw)

    private fun document(version: Int) = """
        {
          "settingsVersion": $version,
          "songSplitBrowse": false,
          "picturesSplitBrowse": false,
          "presentationSplitBrowse": false,
          "mediaSplitBrowse": false,
          "projectionSettings": {
            "outputProfiles": [ { "id": "main", "name": "Main", "announcementsOverContent": false } ]
          }
        }
    """.trimIndent()

    @Test
    fun `an older file has the Live columns and announcements over content turned on`() {
        val settings = decode(document(version = 27))
        assertTrue(settings.songSplitBrowse && settings.picturesSplitBrowse)
        assertTrue(settings.presentationSplitBrowse && settings.mediaSplitBrowse)
        assertTrue(settings.projectionSettings.outputProfiles.all { it.announcementsOverContent })
    }

    @Test
    fun `a current file keeps what the operator turned off`() {
        val settings = decode(document(version = AppSettings.CURRENT_SETTINGS_VERSION))
        assertFalse(settings.songSplitBrowse)
        assertFalse(settings.mediaSplitBrowse)
        assertFalse(settings.projectionSettings.outputProfiles.single().announcementsOverContent)
    }

    @Test
    fun `a new install starts with them on`() {
        val fresh = AppSettings()
        assertTrue(fresh.songSplitBrowse && fresh.picturesSplitBrowse)
        assertTrue(fresh.presentationSplitBrowse && fresh.mediaSplitBrowse)
        assertTrue(OutputProfile().announcementsOverContent)
    }
}
