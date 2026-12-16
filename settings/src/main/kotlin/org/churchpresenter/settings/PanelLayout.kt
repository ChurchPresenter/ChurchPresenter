package org.churchpresenter.settings

import kotlinx.serialization.Serializable

/**
 * How a tab's panels are arranged: [columns] left to right, each a stack of panel ids top to bottom.
 *
 * Empty is the tab's own default. Ids are kept even while their panel is not shown (the Songs live
 * column comes and goes), so it comes back where it was.
 */
@Serializable
data class PanelLayout(
    val columns: List<List<String>> = emptyList(),
    /** The panels popped out into windows of their own; only the docking style shows them so. */
    val floating: List<String> = emptyList(),
    /** Each stacked panel's share of its column's height, against the others in that column. */
    val heights: Map<String, Float> = emptyMap(),
    /** A column's share of the width the stretching columns split, keyed by its top panel. */
    val widths: Map<String, Float> = emptyMap(),
    /** The panels taken off the tab altogether, in both styles, until they are turned back on. */
    val hidden: List<String> = emptyList(),
)

/** How the Bible and Songs columns are moved. */
@Serializable
enum class PanelLayoutStyle {
    /** A column is dragged by its own heading. */
    SIMPLE,

    /** Every column gets a title bar to drag it by and a button to pop it out into a window. */
    DOCKING,
}
