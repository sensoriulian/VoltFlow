package ro.militari.tura3alarme.model

import java.time.LocalDate
import java.util.UUID

enum class ShiftType(
    val fullName: String,
    val shortName: String,
    val hoursLabel: String,
    val code: String
) {
    DIMINEATA("Dimineață", "Dim.", "06:00 - 14:00", "1"),
    AMIAZA("Amiază", "Amiaza", "14:00 - 22:00", "2"),
    NOAPTE("Noapte", "Noapte", "22:00 - 06:00", "3"),
    LIBER("Liber", "Liber", "Zi liberă", "L");

    companion object {
        fun fromCodeChar(ch: Char): ShiftType? = when (ch.uppercaseChar()) {
            '1' -> DIMINEATA
            '2' -> AMIAZA
            '3' -> NOAPTE
            'L' -> LIBER
            else -> null
        }
    }
}

enum class DayStatusOverride(val label: String, val cellBadgeText: String) {
    NONE("Normal", ""),
    CO("CO (Concediu)", "CO"),
    LIBER_1("Liber1", "Liber1"),
    SUPL("Supl. (Ore suplimentare)", "Supl.")
}

enum class HolidayCategory {
    CHRISTMAS,
    NEW_YEAR,
    NATIONAL,
    EASTER,
    RELIGIOUS,
    SPECIAL
}

data class HolidayInfo(
    val name: String,
    val subtitle: String,
    val emoji: String,
    val category: HolidayCategory,
    val isPublicHoliday: Boolean = true
)

enum class AlarmCategory(val label: String) {
    PRE_SHIFT("Înainte de tură"),
    TABLET_TASK("Task pe tabletă")
}

enum class CycleDayFilter(val label: String) {
    BOTH_DAYS("Ambele zile din ciclu"),
    DAY_1_ONLY("Doar Ziua 1"),
    DAY_2_ONLY("Doar Ziua 2")
}

data class AlarmRule(
    val id: String = UUID.randomUUID().toString(),
    val hour: Int,
    val minute: Int,
    val title: String,
    val message: String,
    val category: AlarmCategory = AlarmCategory.TABLET_TASK,
    val cycleDayFilter: CycleDayFilter = CycleDayFilter.BOTH_DAYS,
    val snoozeMinutes: Int = 5,
    val enabled: Boolean = true
) {
    fun formattedTime(): String = String.format("%02d:%02d", hour, minute)
}

data class CycleRule(
    val id: String = UUID.randomUUID().toString(),
    val patternCode: String,
    val anchorDate: LocalDate,
    val validFrom: LocalDate,
    val validTo: LocalDate,
    val scopeDescription: String
) {
    fun formattedPattern(): String = patternCode.uppercase().toCharArray().joinToString("-")
}

data class DayScheduleInfo(
    val date: LocalDate,
    val baseShift: ShiftType,
    val effectiveAlarmShift: ShiftType,
    val cycleDayNumber: Int,
    val override: DayStatusOverride,
    val holiday: HolidayInfo?,
    val personalNote: String,
    val activeAlarms: List<AlarmRule>,
    // Ore calendaristice efective în intervalul 00:00 - 24:00 al acestei zile
    val calendarHoursWorked: Int = 0,
    val calendarFestiveWeekendHours: Int = 0,
    val isFestiveOrWeekendCalendarDay: Boolean = false
) {
    val isWorkShiftActive: Boolean
        get() = when (override) {
            DayStatusOverride.CO, DayStatusOverride.LIBER_1 -> false
            DayStatusOverride.SUPL -> true
            DayStatusOverride.NONE -> baseShift != ShiftType.LIBER
        }

    val isWeekendDay: Boolean
        get() = date.dayOfWeek.value >= 6

    val isPublicHolidayDay: Boolean
        get() = holiday != null && holiday.isPublicHoliday
}

data class MonthlyPontajSummary(
    val normalWorkDays: Int,
    val normalWorkHours: Int,
    val nightShiftsCount: Int,
    val nightHoursTotal: Int,
    val festiveWeekendHours: Int,
    val festiveWeekendDaysCount: Int,
    val totalFestiveCalendarDaysInMonth: Int,
    val coDays: Int,
    val liber1Days: Int,
    val suplDays: Int
)

sealed class ApplyScope {
    data class OnlyThisDay(val date: LocalDate) : ApplyScope()
    data class WholeMonth(val year: Int, val month: Int, val shiftType: ShiftType) : ApplyScope()
    data class WholeYear(val shiftType: ShiftType) : ApplyScope()
}
