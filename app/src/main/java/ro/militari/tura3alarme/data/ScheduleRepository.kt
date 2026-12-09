package ro.militari.tura3alarme.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import ro.militari.tura3alarme.logic.RomanianHolidayProvider
import ro.militari.tura3alarme.logic.ShiftCalculator
import ro.militari.tura3alarme.model.*
import java.time.LocalDate
import java.time.YearMonth

class ScheduleRepository(context: Context) {

    private val prefs = context.getSharedPreferences("tura3_alarme_prefs", Context.MODE_PRIVATE)

    /** Exportă toate setările într-un JSON (backup / transfer pe alt telefon). */
    fun exportAllToJson(): String {
        val root = JSONObject()
        root.put("app", "ProgramTure")
        root.put("format", 1)
        val data = JSONObject()
        for ((key, value) in prefs.all) {
            val entry = JSONObject()
            when (value) {
                is String -> { entry.put("t", "s"); entry.put("v", value) }
                is Int -> { entry.put("t", "i"); entry.put("v", value) }
                is Long -> { entry.put("t", "l"); entry.put("v", value) }
                is Float -> { entry.put("t", "f"); entry.put("v", value.toDouble()) }
                is Boolean -> { entry.put("t", "b"); entry.put("v", value) }
                is Set<*> -> { entry.put("t", "ss"); entry.put("v", JSONArray(value.map { it.toString() })) }
                else -> continue
            }
            data.put(key, entry)
        }
        root.put("data", data)
        return root.toString(2)
    }

    /** Importă setările dintr-un JSON exportat anterior. Înlocuiește tot ce există. */
    fun importAllFromJson(json: String): Boolean {
        return try {
            val root = JSONObject(json)
            val data = root.getJSONObject("data")
            val editor = prefs.edit().clear()
            val keys = data.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val entry = data.getJSONObject(key)
                when (entry.getString("t")) {
                    "s" -> editor.putString(key, entry.getString("v"))
                    "i" -> editor.putInt(key, entry.getInt("v"))
                    "l" -> editor.putLong(key, entry.getLong("v"))
                    "f" -> editor.putFloat(key, entry.getDouble("v").toFloat())
                    "b" -> editor.putBoolean(key, entry.getBoolean("v"))
                    "ss" -> {
                        val arr = entry.getJSONArray("v")
                        editor.putStringSet(key, (0 until arr.length()).map { arr.getString(it) }.toSet())
                    }
                }
            }
            editor.commit()
        } catch (e: Exception) {
            false
        }
    }

    fun getFontScale(): Float = prefs.getFloat("font_scale", 1.0f).coerceIn(0.85f, 1.45f)

    fun setFontScale(scale: Float) {
        prefs.edit().putFloat("font_scale", scale.coerceIn(0.85f, 1.45f)).apply()
    }

    fun getProfileTitle(): String =
        prefs.getString("profile_title", "Tura 3 - Iulian") ?: "Tura 3 - Iulian"

    fun setProfileTitle(title: String) {
        val clean = title.trim().ifEmpty { "Tura 3 - Iulian" }
        prefs.edit().putString("profile_title", clean).apply()
    }

    fun getDepotName(): String =
        prefs.getString("depot_name", "Depoul Militari") ?: "Depoul Militari"

    fun setDepotName(depot: String) {
        val clean = depot.trim().ifEmpty { "Depoul Militari" }
        prefs.edit().putString("depot_name", clean).apply()
    }

    fun isShowHolidaysEnabled(): Boolean = prefs.getBoolean("show_holidays", true)

    fun setShowHolidaysEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("show_holidays", enabled).apply()
    }

    fun getShiftHoursPerDay(): Int = prefs.getInt("shift_hours_per_day", 8).coerceIn(4, 12)

    fun setShiftHoursPerDay(hours: Int) {
        prefs.edit().putInt("shift_hours_per_day", hours.coerceIn(4, 12)).apply()
    }

    fun getPersonalNoteForDate(date: LocalDate): String =
        prefs.getString("note_${date}", "") ?: ""

    fun setPersonalNoteForDate(date: LocalDate, note: String) {
        val clean = note.trim()
        val editor = prefs.edit()
        if (clean.isEmpty()) {
            editor.remove("note_${date}")
        } else {
            editor.putString("note_${date}", clean)
        }
        editor.apply()
    }

    fun getCycleRules(): List<CycleRule> {
        val raw = prefs.getString("cycle_rules_list", null) ?: return listOf(ShiftCalculator.DEFAULT_RULE)
        val list = parseCycleRules(raw)
        return list.ifEmpty { listOf(ShiftCalculator.DEFAULT_RULE) }
    }

    fun addOrApplyCycleRule(newRule: CycleRule) {
        val current = getCycleRules().toMutableList()
        current.removeAll { existing ->
            !existing.validFrom.isBefore(newRule.validFrom) && !existing.validTo.isAfter(newRule.validTo)
        }
        current.add(newRule)
        prefs.edit().putString("cycle_rules_list", serializeCycleRules(current)).apply()
    }

    fun resetCycleRulesToDefault() {
        prefs.edit().remove("cycle_rules_list").apply()
    }

    fun getActiveCycleRuleForDate(date: LocalDate): CycleRule {
        val rules = getCycleRules()
        return rules.asReversed().firstOrNull { rule ->
            !date.isBefore(rule.validFrom) && !date.isAfter(rule.validTo)
        } ?: rules.lastOrNull() ?: ShiftCalculator.DEFAULT_RULE
    }

    fun getTemplateForShift(shiftType: ShiftType): List<AlarmRule> {
        val raw = prefs.getString("template_${shiftType.name}", null)
        return if (raw != null) {
            parseAlarmList(raw)
        } else {
            val defaults = defaultRulesFor(shiftType)
            saveTemplateForShift(shiftType, defaults)
            defaults
        }
    }

    fun saveTemplateForShift(shiftType: ShiftType, rules: List<AlarmRule>) {
        prefs.edit().putString("template_${shiftType.name}", serializeAlarmList(rules)).apply()
    }

    fun getDayOverrideStatus(date: LocalDate): DayStatusOverride {
        val raw = prefs.getString("status_${date}", null) ?: return DayStatusOverride.NONE
        return try {
            DayStatusOverride.valueOf(raw)
        } catch (_: Exception) {
            DayStatusOverride.NONE
        }
    }

    fun getOvertimeShiftForDate(date: LocalDate): ShiftType? {
        val raw = prefs.getString("supl_shift_${date}", null) ?: return null
        return try {
            ShiftType.valueOf(raw)
        } catch (_: Exception) {
            null
        }
    }

    fun setDayOverrideStatus(
        date: LocalDate,
        status: DayStatusOverride,
        overtimeShiftOnFreeDay: ShiftType? = null
    ) {
        val editor = prefs.edit()
        if (status == DayStatusOverride.NONE) {
            editor.remove("status_${date}")
            editor.remove("supl_shift_${date}")
        } else {
            editor.putString("status_${date}", status.name)
            if (status == DayStatusOverride.SUPL && overtimeShiftOnFreeDay != null) {
                editor.putString("supl_shift_${date}", overtimeShiftOnFreeDay.name)
            } else {
                editor.remove("supl_shift_${date}")
            }
        }
        editor.apply()
    }

    fun getCustomAlarmsForDate(date: LocalDate): List<AlarmRule>? {
        val raw = prefs.getString("day_alarms_${date}", null) ?: return null
        return parseAlarmList(raw)
    }

    fun saveCustomAlarmsForDate(date: LocalDate, rules: List<AlarmRule>) {
        prefs.edit().putString("day_alarms_${date}", serializeAlarmList(rules)).apply()
    }

    fun getRawRulesForDate(date: LocalDate): List<AlarmRule> {
        val info = getDayScheduleInfo(date)
        return getCustomAlarmsForDate(date) ?: getTemplateForShift(info.effectiveAlarmShift)
    }

    // Calculează tura activă a unei zile fără recursivitate
    private fun resolveActiveShiftOnDate(date: LocalDate, cycleRules: List<CycleRule>): ShiftType? {
        val (baseShift, _) = ShiftCalculator.getShiftForDate(date, cycleRules)
        val override = getDayOverrideStatus(date)
        return when (override) {
            DayStatusOverride.CO, DayStatusOverride.LIBER_1 -> null
            DayStatusOverride.SUPL -> {
                if (baseShift == ShiftType.LIBER) {
                    getOvertimeShiftForDate(date) ?: ShiftType.DIMINEATA
                } else {
                    baseShift
                }
            }
            DayStatusOverride.NONE -> if (baseShift == ShiftType.LIBER) null else baseShift
        }
    }

    // Calculează exact orele lucrate în intervalul calendaristic 00:00 - 24:00 al zilei `date` (Varianta B)
    private fun computeCalendarHours00to24(date: LocalDate, cycleRules: List<CycleRule>): Int {
        val hoursPerShift = getShiftHoursPerDay()
        var hoursToday = 0

        // 1. Tura care începe în ziua `date`
        val todayShift = resolveActiveShiftOnDate(date, cycleRules)
        if (todayShift != null) {
            hoursToday += when (todayShift) {
                ShiftType.DIMINEATA, ShiftType.AMIAZA -> hoursPerShift // 06:00-14:00 sau 14:00-22:00 (integral în ziua curentă)
                ShiftType.NOAPTE -> 2 // 22:00-24:00 (2 ore până la miezul nopții)
                ShiftType.LIBER -> 0
            }
        }

        // 2. Dacă ziua anterioară a avut tură de Noapte (22:00-06:00), orele 00:00-06:00 (6h) intră în ziua `date`
        val prevDayShift = resolveActiveShiftOnDate(date.minusDays(1), cycleRules)
        if (prevDayShift == ShiftType.NOAPTE) {
            hoursToday += (hoursPerShift - 2).coerceAtLeast(0) // 6 ore (00:00 - 06:00)
        }

        return hoursToday
    }

    fun getDayScheduleInfo(date: LocalDate): DayScheduleInfo {
        val cycleRules = getCycleRules()
        val (baseShift, cycleDayNumber) = ShiftCalculator.getShiftForDate(date, cycleRules)
        val override = getDayOverrideStatus(date)
        val holiday = if (isShowHolidaysEnabled()) RomanianHolidayProvider.getHolidayForDate(date) else null
        val personalNote = getPersonalNoteForDate(date)

        val effectiveShift = when (override) {
            DayStatusOverride.SUPL -> {
                if (baseShift == ShiftType.LIBER) {
                    getOvertimeShiftForDate(date) ?: ShiftType.LIBER
                } else {
                    baseShift
                }
            }
            else -> baseShift
        }

        val rawRules = getCustomAlarmsForDate(date) ?: getTemplateForShift(effectiveShift)

        val effectiveRules = when (override) {
            DayStatusOverride.CO, DayStatusOverride.LIBER_1 -> emptyList()
            DayStatusOverride.SUPL -> {
                if (effectiveShift == ShiftType.LIBER) {
                    rawRules.filter { it.enabled }
                } else if (baseShift == ShiftType.LIBER) {
                    rawRules.filter { it.enabled }
                } else {
                    rawRules.filter { rule ->
                        rule.enabled && ShiftCalculator.matchesCycleDayFilter(cycleDayNumber, rule.cycleDayFilter)
                    }
                }
            }
            DayStatusOverride.NONE -> {
                if (baseShift == ShiftType.LIBER) {
                    rawRules.filter { it.enabled }
                } else {
                    rawRules.filter { rule ->
                        rule.enabled && ShiftCalculator.matchesCycleDayFilter(cycleDayNumber, rule.cycleDayFilter)
                    }
                }
            }
        }.sortedWith(
            compareBy(
                { if (effectiveShift == ShiftType.NOAPTE && it.hour < 6) it.hour + 24 else it.hour },
                { it.minute }
            )
        )

        val calHours = computeCalendarHours00to24(date, cycleRules)
        val isWeekend = date.dayOfWeek.value >= 6
        val isLegalHoliday = holiday != null && holiday.isPublicHoliday
        val isFestiveOrWknd = isWeekend || isLegalHoliday
        val festiveWkndHours = if (isFestiveOrWknd) calHours else 0

        return DayScheduleInfo(
            date = date,
            baseShift = baseShift,
            effectiveAlarmShift = effectiveShift,
            cycleDayNumber = cycleDayNumber,
            override = override,
            holiday = holiday,
            personalNote = personalNote,
            activeAlarms = effectiveRules,
            calendarHoursWorked = calHours,
            calendarFestiveWeekendHours = festiveWkndHours,
            isFestiveOrWeekendCalendarDay = isFestiveOrWknd
        )
    }

    fun getMonthlyPontajSummary(yearMonth: YearMonth): MonthlyPontajSummary {
        val hoursPerDay = getShiftHoursPerDay()
        var normalDays = 0
        var nightShifts = 0
        var festiveWeekendHours = 0
        var festiveWeekendDays = 0
        var totalFestiveInMonth = 0
        var coDays = 0
        var lib1Days = 0
        var suplDays = 0

        for (d in 1..yearMonth.lengthOfMonth()) {
            val date = yearMonth.atDay(d)
            val info = getDayScheduleInfo(date)
            if (info.holiday != null) {
                totalFestiveInMonth++
            }
            when (info.override) {
                DayStatusOverride.CO -> coDays++
                DayStatusOverride.LIBER_1 -> lib1Days++
                DayStatusOverride.SUPL -> suplDays++
                DayStatusOverride.NONE -> {}
            }
            if (info.isWorkShiftActive) {
                normalDays++
                if (info.effectiveAlarmShift == ShiftType.NOAPTE) {
                    nightShifts++
                }
            }
            if (info.calendarFestiveWeekendHours > 0) {
                festiveWeekendHours += info.calendarFestiveWeekendHours
                festiveWeekendDays++
            }
        }

        return MonthlyPontajSummary(
            normalWorkDays = normalDays,
            normalWorkHours = normalDays * hoursPerDay,
            nightShiftsCount = nightShifts,
            nightHoursTotal = nightShifts * hoursPerDay,
            festiveWeekendHours = festiveWeekendHours,
            festiveWeekendDaysCount = festiveWeekendDays,
            totalFestiveCalendarDaysInMonth = totalFestiveInMonth,
            coDays = coDays,
            liber1Days = lib1Days,
            suplDays = suplDays
        )
    }

    fun applyRulesWithScope(rules: List<AlarmRule>, scope: ApplyScope) {
        val cycleRules = getCycleRules()
        when (scope) {
            is ApplyScope.OnlyThisDay -> {
                saveCustomAlarmsForDate(scope.date, rules)
            }
            is ApplyScope.WholeMonth -> {
                val ym = YearMonth.of(scope.year, scope.month)
                for (day in 1..ym.lengthOfMonth()) {
                    val date = ym.atDay(day)
                    val (shift, _) = ShiftCalculator.getShiftForDate(date, cycleRules)
                    if (shift == scope.shiftType) {
                        saveCustomAlarmsForDate(date, rules)
                    }
                }
            }
            is ApplyScope.WholeYear -> {
                saveTemplateForShift(scope.shiftType, rules)
                val start = LocalDate.of(2026, 1, 1)
                val end = LocalDate.of(2030, 12, 31)
                val editor = prefs.edit()
                var current = start
                while (!current.isAfter(end)) {
                    val (shift, _) = ShiftCalculator.getShiftForDate(current, cycleRules)
                    if (shift == scope.shiftType) {
                        editor.remove("day_alarms_${current}")
                    }
                    current = current.plusDays(1)
                }
                editor.apply()
            }
        }
    }

    private fun defaultRulesFor(shiftType: ShiftType): List<AlarmRule> {
        val depot = getDepotName()
        return when (shiftType) {
            ShiftType.DIMINEATA -> listOf(
                AlarmRule(
                    hour = 4,
                    minute = 30,
                    title = "Trezire Schimbul 1",
                    message = "Pregătire pentru tura de Dimineață (06:00 - 14:00)",
                    category = AlarmCategory.PRE_SHIFT,
                    snoozeMinutes = 5,
                    enabled = true
                ),
                AlarmRule(
                    hour = 4,
                    minute = 50,
                    title = "Plecare $depot",
                    message = "Alarma 2 - Plecare spre serviciu",
                    category = AlarmCategory.PRE_SHIFT,
                    snoozeMinutes = 5,
                    enabled = true
                ),
                AlarmRule(
                    hour = 6,
                    minute = 15,
                    title = "Conectare aplicație tabletă",
                    message = "Intră în aplicația de pe tabletă și pornește task-urile",
                    category = AlarmCategory.TABLET_TASK,
                    snoozeMinutes = 5,
                    enabled = true
                ),
                AlarmRule(
                    hour = 10,
                    minute = 30,
                    title = "Pornire task-uri tabletă",
                    message = "Verifică și pornește task-urile pe tabletă",
                    category = AlarmCategory.TABLET_TASK,
                    snoozeMinutes = 5,
                    enabled = true
                )
            )
            ShiftType.AMIAZA -> listOf(
                AlarmRule(
                    hour = 11,
                    minute = 30,
                    title = "Pregătire Schimbul 2",
                    message = "Intrare la 14:00 - Pregătire plecare $depot",
                    category = AlarmCategory.PRE_SHIFT,
                    snoozeMinutes = 5,
                    enabled = true
                ),
                AlarmRule(
                    hour = 14,
                    minute = 15,
                    title = "Conectare aplicație tabletă",
                    message = "Intră în aplicația de pe tabletă și pornește task-urile",
                    category = AlarmCategory.TABLET_TASK,
                    snoozeMinutes = 5,
                    enabled = true
                )
            )
            ShiftType.NOAPTE -> listOf(
                AlarmRule(
                    hour = 19,
                    minute = 30,
                    title = "Trezire Schimbul 3",
                    message = "Pregătire pentru tura de Noapte (22:00 - 06:00)",
                    category = AlarmCategory.PRE_SHIFT,
                    snoozeMinutes = 5,
                    enabled = true
                ),
                AlarmRule(
                    hour = 20,
                    minute = 15,
                    title = "Plecare $depot",
                    message = "Intrare în schimbul de noapte la 22:00",
                    category = AlarmCategory.PRE_SHIFT,
                    snoozeMinutes = 5,
                    enabled = true
                ),
                AlarmRule(
                    hour = 22,
                    minute = 15,
                    title = "Conectare aplicație tabletă",
                    message = "Intră în aplicația de pe tabletă și pornește task-urile",
                    category = AlarmCategory.TABLET_TASK,
                    snoozeMinutes = 5,
                    enabled = true
                ),
                AlarmRule(
                    hour = 2,
                    minute = 0,
                    title = "Verificare task-uri tabletă",
                    message = "Task de noapte pe tabletă (legat de tura începută la 22:00)",
                    category = AlarmCategory.TABLET_TASK,
                    snoozeMinutes = 5,
                    enabled = true
                )
            )
            ShiftType.LIBER -> emptyList()
        }
    }

    private fun serializeCycleRules(list: List<CycleRule>): String {
        val arr = JSONArray()
        for (r in list) {
            val obj = JSONObject()
            obj.put("id", r.id)
            obj.put("patternCode", r.patternCode)
            obj.put("anchorDate", r.anchorDate.toString())
            obj.put("validFrom", r.validFrom.toString())
            obj.put("validTo", r.validTo.toString())
            obj.put("scopeDescription", r.scopeDescription)
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun parseCycleRules(json: String): List<CycleRule> {
        val res = mutableListOf<CycleRule>()
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                res.add(
                    CycleRule(
                        id = obj.optString("id"),
                        patternCode = obj.getString("patternCode"),
                        anchorDate = LocalDate.parse(obj.getString("anchorDate")),
                        validFrom = LocalDate.parse(obj.getString("validFrom")),
                        validTo = LocalDate.parse(obj.getString("validTo")),
                        scopeDescription = obj.optString("scopeDescription", "")
                    )
                )
            }
        } catch (_: Exception) {
        }
        return res
    }

    private fun serializeAlarmList(list: List<AlarmRule>): String {
        val arr = JSONArray()
        for (rule in list) {
            val obj = JSONObject()
            obj.put("id", rule.id)
            obj.put("hour", rule.hour)
            obj.put("minute", rule.minute)
            obj.put("title", rule.title)
            obj.put("message", rule.message)
            obj.put("category", rule.category.name)
            obj.put("cycleDayFilter", rule.cycleDayFilter.name)
            obj.put("snoozeMinutes", rule.snoozeMinutes)
            obj.put("enabled", rule.enabled)
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun parseAlarmList(json: String): List<AlarmRule> {
        val result = mutableListOf<AlarmRule>()
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                result.add(
                    AlarmRule(
                        id = obj.optString("id"),
                        hour = obj.getInt("hour"),
                        minute = obj.getInt("minute"),
                        title = obj.getString("title"),
                        message = obj.getString("message"),
                        category = try {
                            AlarmCategory.valueOf(obj.optString("category", AlarmCategory.TABLET_TASK.name))
                        } catch (_: Exception) {
                            AlarmCategory.TABLET_TASK
                        },
                        cycleDayFilter = try {
                            CycleDayFilter.valueOf(obj.optString("cycleDayFilter", CycleDayFilter.BOTH_DAYS.name))
                        } catch (_: Exception) {
                            CycleDayFilter.BOTH_DAYS
                        },
                        snoozeMinutes = obj.optInt("snoozeMinutes", 5),
                        enabled = obj.optBoolean("enabled", true)
                    )
                )
            }
        } catch (_: Exception) {
        }
        return result
    }
}
