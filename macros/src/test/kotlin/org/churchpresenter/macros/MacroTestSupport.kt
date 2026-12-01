package org.churchpresenter.macros

import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/** [resource] in English, as the tests' default locale reads it. */
internal fun text(resource: StringResource, vararg args: Any): String = runBlocking { getString(resource, *args) }
