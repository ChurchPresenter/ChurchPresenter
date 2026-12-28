package org.churchpresenter.converter

import org.sqlite.SQLiteConfig
import java.io.File
import java.sql.Connection

/**
 * Opens another program's SQLite database for reading. Read-only, so converting a library cannot
 * change it, and a path that holds no database is not created.
 */
internal fun openSourceDatabase(file: File): Connection =
    SQLiteConfig().apply { setReadOnly(true) }.createConnection("jdbc:sqlite:${file.absolutePath}")
