package org.churchpresenter.calendar.model

/*
 * The section headings a planner offers, as plain functions of the document. Names are the identity
 * -- see [CalendarPreferences.sections] -- so two entries called `Worship` would be two rules for the
 * same heading, and which one won would depend on list order. Shared by the window and the web planner.
 */

private fun CalendarDocument.withSections(
    sections: List<SectionStyle>,
    pdf: PdfExportSettings = preferences.pdfExport,
) =
    copy(preferences = preferences.copy(sections = sections, pdfExport = pdf))

/** Adds a section, or returns the document unchanged if the name is blank or already there. */
fun CalendarDocument.addingSection(name: String, colorHex: String): CalendarDocument {
    val trimmed = name.trim()
    val existing = preferences.sections
    if (trimmed.isEmpty() || existing.any { it.name.equals(trimmed, ignoreCase = true) }) return this
    return withSections(existing + SectionStyle(trimmed, colorHex))
}

/** Sets section [name]'s colour. */
fun CalendarDocument.settingSectionColor(name: String, colorHex: String) =
    withSections(preferences.sections.map { if (it.name == name) it.copy(colorHex = colorHex) else it })

/** Renames a section, leaving headings already placed in a run of show untouched. */
fun CalendarDocument.renamingSection(from: String, to: String): CalendarDocument {
    val trimmed = to.trim()
    val existing = preferences.sections
    if (trimmed.isEmpty() || existing.any { it.name.equals(trimmed, ignoreCase = true) && it.name != from }) return this
    return withSections(
        existing.map { if (it.name == from) it.copy(name = trimmed) else it },
        preferences.pdfExport.withSectionRenamed(from, trimmed),
    )
}

/** Removes section [name] from the list. */
fun CalendarDocument.removingSection(name: String) = withSections(preferences.sections.filterNot { it.name == name })
