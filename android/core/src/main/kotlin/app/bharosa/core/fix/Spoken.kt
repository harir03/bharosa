package app.bharosa.core.fix

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Times and dates as Bharosa says them back before it creates anything.
 * 12-hour clock with the part of the day, because "18:00" is not how the
 * people Bharosa is for say a time, and "5:00 in the morning" catches a
 * misheard hour before the yes.
 */
object Spoken {
    enum class DayPart { MORNING, AFTERNOON, EVENING, NIGHT }

    fun dayPart(hour: Int): DayPart = when (hour) {
        in 4..11 -> DayPart.MORNING
        in 12..15 -> DayPart.AFTERNOON
        in 16..19 -> DayPart.EVENING
        else -> DayPart.NIGHT
    }

    /** "6:00", "12:30": the 12-hour clock without am/pm. */
    fun clock12(hour: Int, minute: Int): String {
        val h = when (val x = hour % 12) { 0 -> 12; else -> x }
        return "%d:%02d".format(h, minute)
    }

    /** "18:30" for the readout judges see. */
    fun clock24(hour: Int, minute: Int): String = "%02d:%02d".format(hour, minute)

    /** en "6:00 in the morning", hi "सुबह 6:00 बजे", te "ఉదయం 6:00కి". */
    fun time(hour: Int, minute: Int): Tri {
        val c = clock12(hour, minute)
        return when (dayPart(hour)) {
            DayPart.MORNING -> Tri("$c in the morning", "सुबह $c बजे", "ఉదయం ${c}కి")
            DayPart.AFTERNOON -> Tri("$c in the afternoon", "दोपहर $c बजे", "మధ్యాహ్నం ${c}కి")   // needs native check
            DayPart.EVENING -> Tri("$c in the evening", "शाम $c बजे", "సాయంత్రం ${c}కి")
            DayPart.NIGHT -> Tri("$c at night", "रात $c बजे", "రాత్రి ${c}కి")
        }
    }

    private val WEEKDAY_HI = mapOf(   // needs native check
        DayOfWeek.MONDAY to "सोमवार", DayOfWeek.TUESDAY to "मंगलवार", DayOfWeek.WEDNESDAY to "बुधवार",
        DayOfWeek.THURSDAY to "गुरुवार", DayOfWeek.FRIDAY to "शुक्रवार", DayOfWeek.SATURDAY to "शनिवार", DayOfWeek.SUNDAY to "रविवार",
    )
    private val WEEKDAY_TE = mapOf(   // needs native check
        DayOfWeek.MONDAY to "సోమవారం", DayOfWeek.TUESDAY to "మంగళవారం", DayOfWeek.WEDNESDAY to "బుధవారం",
        DayOfWeek.THURSDAY to "గురువారం", DayOfWeek.FRIDAY to "శుక్రవారం", DayOfWeek.SATURDAY to "శనివారం", DayOfWeek.SUNDAY to "ఆదివారం",
    )
    private val MONTH_EN = listOf("January", "February", "March", "April", "May", "June", "July",
        "August", "September", "October", "November", "December")
    private val MONTH_HI = listOf("जनवरी", "फ़रवरी", "मार्च", "अप्रैल", "मई", "जून", "जुलाई",     // needs native check
        "अगस्त", "सितंबर", "अक्टूबर", "नवंबर", "दिसंबर")
    private val MONTH_TE = listOf("జనవరి", "ఫిబ్రవరి", "మార్చి", "ఏప్రిల్", "మే", "జూన్", "జూలై",   // needs native check
        "ఆగస్టు", "సెప్టెంబర్", "అక్టోబర్", "నవంబర్", "డిసెంబర్")

    /** en "Friday", hi "शुक्रवार", te "శుక్రవారం". */
    fun weekday(d: DayOfWeek): Tri = Tri(d.name.lowercase().replaceFirstChar { it.uppercase() },
        WEEKDAY_HI.getValue(d), WEEKDAY_TE.getValue(d))

    /** en "Friday, 25 December", hi "शुक्रवार, 25 दिसंबर", te "శుక్రవారం, 25 డిసెంబర్". */
    fun date(d: LocalDate): Tri {
        val en = d.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
        val m = d.monthValue - 1
        return Tri("$en, ${d.dayOfMonth} ${MONTH_EN[m]}",
            "${WEEKDAY_HI.getValue(d.dayOfWeek)}, ${d.dayOfMonth} ${MONTH_HI[m]}",
            "${WEEKDAY_TE.getValue(d.dayOfWeek)}, ${d.dayOfMonth} ${MONTH_TE[m]}")
    }
}
