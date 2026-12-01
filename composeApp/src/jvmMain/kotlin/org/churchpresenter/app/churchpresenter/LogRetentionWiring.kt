package org.churchpresenter.app.churchpresenter

import org.churchpresenter.diagnostics.LogRetention

/**
 * Hands the log retention setting to the loggers. Each prunes once per run, the first of them as
 * crash reporting starts, so this has to be called as soon as the settings are read.
 */
internal fun applyLogRetention(days: Int) {
    LogRetention.days = days.toLong()
}
