package org.churchpresenter.dialogs

import androidx.compose.ui.graphics.Color
import org.churchpresenter.settings.Macro
import org.churchpresenter.settings.colorHex
import org.churchpresenter.settings.forKeySlot
import org.churchpresenter.sharedui.models.MACRO_ACTIONS
import org.churchpresenter.sharedui.models.ShortcutAction
import org.churchpresenter.sharedui.utils.Utils

/** The macro in each Run Macro key's slot, by that key, with its color. */
internal fun macroOwners(macros: List<Macro>): Map<ShortcutAction, Pair<String, Color>> =
    MACRO_ACTIONS.withIndex().mapNotNull { (i, action) ->
        macros.forKeySlot(i + 1)?.let { macro ->
            action to (macro.name to Utils.parseHexColor(macro.colorHex(macros.indexOf(macro))))
        }
    }.toMap()
