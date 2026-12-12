package org.churchpresenter.server

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.churchpresenter.calendar.sync.RemoteRow
import org.churchpresenter.core.models.schedule.RowTiming

/*
 * What the web planner page reads and sends. Its own shapes, never a `ScheduleItem` or its DTO:
 * a row leaves this desktop as a kind, a title and the few fields the page draws, and arrives back
 * as a [RemoteRow] that the desktop rebuilds against its own library.
 */

/** `POST /api/planner/connect`: the name the operator sees in the approval prompt. */
@Serializable
internal data class PlannerConnectBody(val deviceName: String = "")

/** The services in the asked-for dates, and what a planner picks from when adding one. */
@Serializable
internal data class PlannerCalendarResponse(
    val services: List<PlannerService>,
    val templates: List<PlannerTemplate>,
    val sections: List<PlannerSection>,
    val use24HourClock: Boolean,
    val defaultStartTime: String,
    /** Whether this device may change services, or only look at them. */
    val canEdit: Boolean,
)

/** One planned service as the page draws it. [updatedAt] goes back with an edit, as `expect`. */
@Serializable
internal data class PlannerService(
    val id: String,
    val date: String,
    val name: String,
    val startTime: String,
    val kind: String,
    val armed: Boolean,
    val seriesId: String,
    val repeat: String,
    val updatedAt: String,
    val rows: List<PlannerRow>,
    val plannedTotalSeconds: Int,
)

/**
 * One row of a run of show. [kind] is the wire's kind word (`song`, `bible`, `cue`, …); [songId],
 * [bookId] and [presetId] are set where the row can be opened in the picker again.
 */
@Serializable
internal data class PlannerRow(
    val id: String,
    val kind: String,
    val title: String,
    val subtitle: String = "",
    val color: String = "",
    val songId: String = "",
    val bookId: Int = 0,
    val plannedSeconds: Int? = null,
    val timing: RowTiming? = null,
    /** `HH:mm`, or empty when the row has no clock time. */
    val clock: String = "",
    val clockExact: Boolean = true,
    /** A cue row's own `HH:mm`, or empty when it is timed from the service start. */
    val cueAt: String = "",
    /** A cue row's minutes from the service start, when [cueAt] is empty. */
    val cueOffsetMinutes: Int = 0,
    /** A cue row's tick; true for every other row. */
    val enabled: Boolean = true,
    /** Why a row from elsewhere could not be matched here, or empty. */
    val unresolved: String = "",
)

@Serializable
internal data class PlannerTemplate(val id: String, val name: String, val kind: String, val startTime: String)

@Serializable
internal data class PlannerSection(val name: String, val color: String)

/** A song in the search results: enough to list it and to open its lyrics. */
@Serializable
internal data class PlannerSongHit(
    val songId: String,
    val number: String,
    val title: String,
    val songbook: String,
    val firstLine: String,
)

@Serializable
internal data class PlannerSongsResponse(val songbooks: List<String>, val songs: List<PlannerSongHit>, val total: Int)

/** An installed translation; [id] is its file's place in the Bible folder's listing. */
@Serializable
internal data class PlannerBible(val id: Int, val title: String, val abbreviation: String)

@Serializable
internal data class PlannerBibleBook(val bookId: Int, val name: String, val chapters: Int)

@Serializable
internal data class PlannerBibleBooksResponse(val bible: PlannerBible, val books: List<PlannerBibleBook>)

@Serializable
internal data class PlannerVerse(val verse: Int, val text: String)

@Serializable
internal data class PlannerChapterResponse(
    val bible: PlannerBible,
    val bookId: Int,
    val bookName: String,
    val chapter: Int,
    val verses: List<PlannerVerse>,
)

/** A preset as the picker lists it; [detail] is what it shows, never a path. */
@Serializable
internal data class PlannerPreset(val id: String, val name: String, val kind: String, val detail: String)

/**
 * One change a planner makes, as `POST /api/planner/edit` receives it. [expect] is the service's
 * `updatedAt` as the page last read it: when the service has changed since, the edit is refused
 * with `409` and the page reads it again, instead of writing over somebody else's change.
 */
@Serializable
internal sealed class PlannerEdit {
    open val expect: String? get() = null

    /** An edit to one service's run of show or its cues. */
    sealed interface RowEdit {
        val serviceId: String
    }

    /** An edit to the section headings the planner offers. */
    sealed interface SectionEdit

    @Serializable
    @SerialName("addService")
    data class AddService(
        val date: String,
        val name: String,
        val startTime: String,
        val kind: String = "",
        /** A template's id, or a service's id to copy, or empty for a blank one. */
        val from: String = "",
    ) : PlannerEdit()

    @Serializable
    @SerialName("updateService")
    data class UpdateService(
        val serviceId: String,
        val date: String,
        val name: String,
        val startTime: String,
        val kind: String,
        val wholeSeries: Boolean = false,
        override val expect: String? = null,
    ) : PlannerEdit()

    @Serializable
    @SerialName("deleteService")
    data class DeleteService(
        val serviceId: String,
        val wholeSeries: Boolean = false,
        override val expect: String? = null,
    ) : PlannerEdit()

    @Serializable
    @SerialName("copyService")
    data class CopyService(
        val serviceId: String,
        val dates: List<String>,
        val includeRunOfShow: Boolean = true,
        val includeCues: Boolean = true,
        val repeat: String = "",
    ) : PlannerEdit()

    @Serializable
    @SerialName("saveTemplate")
    data class SaveTemplate(
        val serviceId: String,
        val name: String,
        val includeSections: Boolean = true,
        val includeItems: Boolean = true,
        val includeCues: Boolean = true,
    ) : PlannerEdit()

    @Serializable
    @SerialName("deleteTemplate")
    data class DeleteTemplate(val templateId: String) : PlannerEdit()

    @Serializable
    @SerialName("layOutTimes")
    data class LayOutTimes(override val serviceId: String, override val expect: String? = null) : PlannerEdit(), RowEdit

    @Serializable
    @SerialName("setArmed")
    data class SetArmed(
        override val serviceId: String,
        val armed: Boolean,
        override val expect: String? = null,
    ) : PlannerEdit(), RowEdit

    @Serializable
    @SerialName("setCueEnabled")
    data class SetCueEnabled(
        override val serviceId: String,
        val rowId: String,
        val enabled: Boolean,
        override val expect: String? = null,
    ) : PlannerEdit(), RowEdit

    @Serializable
    @SerialName("addRows")
    data class AddRows(
        override val serviceId: String,
        val rows: List<RemoteRow>,
        val at: Int? = null,
        override val expect: String? = null,
    ) : PlannerEdit(), RowEdit

    @Serializable
    @SerialName("replaceRow")
    data class ReplaceRow(
        override val serviceId: String,
        val rowId: String,
        val rows: List<RemoteRow>,
        override val expect: String? = null,
    ) : PlannerEdit(), RowEdit

    @Serializable
    @SerialName("removeRow")
    data class RemoveRow(
        override val serviceId: String,
        val rowId: String,
        override val expect: String? = null,
    ) : PlannerEdit(), RowEdit

    @Serializable
    @SerialName("moveRow")
    data class MoveRow(
        override val serviceId: String,
        val from: Int,
        val to: Int,
        override val expect: String? = null,
    ) : PlannerEdit(), RowEdit

    @Serializable
    @SerialName("setPlannedSeconds")
    data class SetPlannedSeconds(
        override val serviceId: String,
        val rowId: String,
        val seconds: Int? = null,
        override val expect: String? = null,
    ) : PlannerEdit(), RowEdit

    @Serializable
    @SerialName("setTiming")
    data class SetTiming(
        override val serviceId: String,
        val rowId: String,
        val timing: RowTiming,
        override val expect: String? = null,
    ) : PlannerEdit(), RowEdit

    @Serializable
    @SerialName("addSection")
    data class AddSection(val name: String, val color: String) : PlannerEdit(), SectionEdit

    @Serializable
    @SerialName("setSectionColor")
    data class SetSectionColor(val name: String, val color: String) : PlannerEdit(), SectionEdit

    @Serializable
    @SerialName("renameSection")
    data class RenameSection(val from: String, val to: String) : PlannerEdit(), SectionEdit

    @Serializable
    @SerialName("removeSection")
    data class RemoveSection(val name: String) : PlannerEdit(), SectionEdit
}

/** What an edit answers: the id of a service it made, so the page can open it. */
@Serializable
internal data class PlannerEditReply(val ok: Boolean = true, val serviceId: String = "")
