package org.churchpresenter.converter

import java.io.File
import java.nio.file.Files
import java.sql.DriverManager
import java.sql.SQLException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class SourceDatabaseTest {

    private val dir: File = Files.createTempDirectory("cp-source-database").toFile()
    private val file = File(dir, "songs.sqlite")

    @AfterTest
    fun cleanUp() {
        dir.deleteRecursively()
    }

    private fun writeDatabase() {
        DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}").use { db ->
            db.createStatement().use {
                it.executeUpdate("CREATE TABLE songs (title TEXT)")
                it.executeUpdate("INSERT INTO songs VALUES ('One')")
            }
        }
    }

    @Test
    fun `a source database can be read and not written`() {
        writeDatabase()
        val before = file.readBytes()

        openSourceDatabase(file).use { db ->
            db.createStatement().use { statement ->
                val rows = statement.executeQuery("SELECT title FROM songs")
                rows.next()
                assertEquals("One", rows.getString(1))
                rows.close()
                assertFailsWith<SQLException> { statement.executeUpdate("DELETE FROM songs") }
            }
        }

        assertContentEquals(before, file.readBytes())
    }

    @Test
    fun `a missing database is not created`() {
        assertFailsWith<SQLException> { openSourceDatabase(file).close() }
        assertFalse(file.exists())
    }
}
