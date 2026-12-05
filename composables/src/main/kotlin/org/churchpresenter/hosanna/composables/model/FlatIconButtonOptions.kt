package org.churchpresenter.hosanna.composables.model

/** How big a flat icon button is: its side in dp, as toolbars, rows and headers lay them out. */
enum class FlatIconButtonSize { Toolbar, Row, Panel, Header, Compact, Tiny }

/**
 * What color a flat icon button's icon is drawn in: [Plain] the content color, [Quiet] the secondary
 * one, [Dimmed] faded as something switched off that can still be pressed, and [Accent], [Critical],
 * [Success] by what it does.
 */
enum class IconTone { Plain, Quiet, Dimmed, Accent, Critical, Success }
