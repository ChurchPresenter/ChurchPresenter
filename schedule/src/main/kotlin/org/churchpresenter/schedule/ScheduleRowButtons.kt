package org.churchpresenter.schedule

/** Where a schedule row's buttons are drawn, as the options menu offers it. */
enum class ScheduleRowButtons {
    /** Every button, fading in over the title's end while the pointer is on the row. */
    OVER_TITLE,

    /** Go live (Edit label on a section) and a button opening the row menu, over the title's end. */
    PLAY_AND_MENU,

    /** Every button on a line of its own under the title, always shown. */
    UNDER_TITLE,
    ;

    companion object {
        /**
         * The choice saved as [name]. Where none is saved, or one this build does not know,
         * [underTitle] -- the on/off setting this choice replaced -- decides.
         */
        fun fromSettings(name: String, underTitle: Boolean): ScheduleRowButtons =
            entries.firstOrNull { it.name == name } ?: if (underTitle) UNDER_TITLE else OVER_TITLE
    }
}
