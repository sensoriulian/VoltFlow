package ro.militari.tura3alarme.logic

import ro.militari.tura3alarme.model.CycleDayFilter
import ro.militari.tura3alarme.model.CycleRule
import ro.militari.tura3alarme.model.ShiftType
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object ShiftCalculator {
    val DEFAULT_RULE = CycleRule(
        id = "default_tura3",
        patternCode = "11233LLL",
        anchorDate = LocalDate.of(2026, 11, 24),
        validFrom = LocalDate.of(2026, 1, 1),
        validTo = LocalDate.of(2030, 12, 31),
        scopeDescription = "Implicit (2026 - 2030)"
    )

    fun sanitizePatternCode(raw: String): String {
        val cleaned = raw.uppercase().filter { it in listOf('1', '2', '3', 'L') }
        return cleaned.ifEmpty { "11233LLL" }
    }

    fun parsePattern(patternCode: String): List<Pair<ShiftType, Int>> {
        val validCode = sanitizePatternCode(patternCode)
        val shifts = validCode.mapNotNull { ShiftType.fromCodeChar(it) }
        if (shifts.isEmpty()) return listOf(ShiftType.LIBER to 1)

        val result = mutableListOf<Pair<ShiftType, Int>>()
        for (i in shifts.indices) {
            val current = shifts[i]
            var consecutiveCount = 1
            var j = i - 1
            while (j >= 0 && shifts[j] == current) {
                consecutiveCount++
                j--
            }
            result.add(current to consecutiveCount)
        }
        return result
    }

    fun evaluateRuleForDate(rule: CycleRule, date: LocalDate): Pair<ShiftType, Int> {
        val cycle = parsePattern(rule.patternCode)
        val n = cycle.size.toLong()
        val daysBetween = ChronoUnit.DAYS.between(rule.anchorDate, date)
        val index = (((daysBetween % n) + n) % n).toInt()
        return cycle[index]
    }

    fun getShiftForDate(date: LocalDate, rules: List<CycleRule>): Pair<ShiftType, Int> {
        val matchingRule = rules.asReversed().firstOrNull { rule ->
            !date.isBefore(rule.validFrom) && !date.isAfter(rule.validTo)
        } ?: rules.lastOrNull() ?: DEFAULT_RULE

        return evaluateRuleForDate(matchingRule, date)
    }

    fun matchesCycleDayFilter(cycleDayNumber: Int, filter: CycleDayFilter): Boolean {
        return when (filter) {
            CycleDayFilter.BOTH_DAYS -> true
            CycleDayFilter.DAY_1_ONLY -> cycleDayNumber == 1
            CycleDayFilter.DAY_2_ONLY -> cycleDayNumber == 2
        }
    }
}
