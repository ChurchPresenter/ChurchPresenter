package org.churchpresenter.profiles

import org.churchpresenter.settings.ProfileSection

/**
 * What the Profiles tab can do to the selected profile's link, and what it has just done: the
 * profile it was unlinked from a moment ago, with the way back.
 */
internal class ProfileLinkActions(
    val onUnlink: () -> Unit,
    val onLink: (masterId: String, keepOwnValues: Boolean) -> Unit,
    /** Points a linked profile's section at another master: null for its main master, or [OWN_SECTION]. */
    val onSectionMaster: (section: ProfileSection, masterId: String?) -> Unit,
    val onCreateLinked: () -> Unit,
    val onSelectProfile: (String) -> Unit,
    /** The master the profile was unlinked from just now, or null. */
    val unlinkedFrom: String? = null,
    val onUndoUnlink: () -> Unit = {},
)
