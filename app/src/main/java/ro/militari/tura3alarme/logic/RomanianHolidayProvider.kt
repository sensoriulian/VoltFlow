package ro.militari.tura3alarme.logic

import ro.militari.tura3alarme.model.HolidayCategory
import ro.militari.tura3alarme.model.HolidayInfo
import java.time.LocalDate

object RomanianHolidayProvider {

    fun getHolidayForDate(date: LocalDate): HolidayInfo? {
        val m = date.monthValue
        val d = date.dayOfMonth

        when {
            m == 1 && d == 1 -> return HolidayInfo(
                name = "Anul Nou (Prima zi)",
                subtitle = "Sărbătoare legală (00:00 – 24:00)",
                emoji = "🎆",
                category = HolidayCategory.NEW_YEAR,
                isPublicHoliday = true
            )
            m == 1 && d == 2 -> return HolidayInfo(
                name = "A doua zi de Anul Nou",
                subtitle = "Sărbătoare legală (00:00 – 24:00)",
                emoji = "🎆",
                category = HolidayCategory.NEW_YEAR,
                isPublicHoliday = true
            )
            m == 1 && d == 6 -> return HolidayInfo(
                name = "Boboteaza (Botezul Domnului)",
                subtitle = "Sărbătoare legală (00:00 – 24:00)",
                emoji = "✝️",
                category = HolidayCategory.RELIGIOUS,
                isPublicHoliday = true
            )
            m == 1 && d == 7 -> return HolidayInfo(
                name = "Sfântul Ioan Botezătorul",
                subtitle = "Sărbătoare legală (00:00 – 24:00)",
                emoji = "✝️",
                category = HolidayCategory.RELIGIOUS,
                isPublicHoliday = true
            )
            m == 1 && d == 24 -> return HolidayInfo(
                name = "Ziua Unirii Principatelor Române",
                subtitle = "Sărbătoare legală (00:00 – 24:00)",
                emoji = "🇷🇴",
                category = HolidayCategory.NATIONAL,
                isPublicHoliday = true
            )
            m == 3 && d == 1 -> return HolidayInfo(
                name = "Mărțișorul",
                subtitle = "Începutul primăverii",
                emoji = "🌸",
                category = HolidayCategory.SPECIAL,
                isPublicHoliday = false
            )
            m == 3 && d == 8 -> return HolidayInfo(
                name = "Ziua Internațională a Femeii",
                subtitle = "8 Martie",
                emoji = "💐",
                category = HolidayCategory.SPECIAL,
                isPublicHoliday = false
            )
            m == 5 && d == 1 -> return HolidayInfo(
                name = "Ziua Muncii",
                subtitle = "Sărbătoare legală (00:00 – 24:00)",
                emoji = "🛠️",
                category = HolidayCategory.NATIONAL,
                isPublicHoliday = true
            )
            m == 6 && d == 1 -> return HolidayInfo(
                name = "Ziua Copilului",
                subtitle = "Sărbătoare legală (00:00 – 24:00)",
                emoji = "🎈",
                category = HolidayCategory.SPECIAL,
                isPublicHoliday = true
            )
            m == 8 && d == 15 -> return HolidayInfo(
                name = "Adormirea Maicii Domnului",
                subtitle = "Sărbătoare legală (00:00 – 24:00)",
                emoji = "✝️",
                category = HolidayCategory.RELIGIOUS,
                isPublicHoliday = true
            )
            m == 11 && d == 30 -> return HolidayInfo(
                name = "Sfântul Apostol Andrei",
                subtitle = "Sărbătoare legală (00:00 – 24:00)",
                emoji = "✝️",
                category = HolidayCategory.RELIGIOUS,
                isPublicHoliday = true
            )
            m == 12 && d == 1 -> return HolidayInfo(
                name = "Ziua Națională a României",
                subtitle = "Sărbătoare legală (00:00 – 24:00)",
                emoji = "🇷🇴",
                category = HolidayCategory.NATIONAL,
                isPublicHoliday = true
            )
            m == 12 && d == 8 -> return HolidayInfo(
                name = "Ziua Constituției României",
                subtitle = "Zi națională",
                emoji = "📜",
                category = HolidayCategory.NATIONAL,
                isPublicHoliday = false
            )
            m == 12 && d == 24 -> return HolidayInfo(
                name = "Ajunul Crăciunului",
                subtitle = "Ajunul Nașterii Domnului",
                emoji = "🎄",
                category = HolidayCategory.CHRISTMAS,
                isPublicHoliday = false
            )
            m == 12 && d == 25 -> return HolidayInfo(
                name = "Crăciunul (Prima zi de Crăciun)",
                subtitle = "Sărbătoare legală (00:00 – 24:00)",
                emoji = "🎄",
                category = HolidayCategory.CHRISTMAS,
                isPublicHoliday = true
            )
            m == 12 && d == 26 -> return HolidayInfo(
                name = "A doua zi de Crăciun",
                subtitle = "Sărbătoare legală (00:00 – 24:00)",
                emoji = "🎄",
                category = HolidayCategory.CHRISTMAS,
                isPublicHoliday = true
            )
            m == 12 && d == 31 -> return HolidayInfo(
                name = "Ajunul Anului Nou (Revelion)",
                subtitle = "Ultima zi din an",
                emoji = "🥂",
                category = HolidayCategory.NEW_YEAR,
                isPublicHoliday = false
            )
        }

        val easter = getOrthodoxEaster(date.year)
        return when (date) {
            easter.minusDays(2) -> HolidayInfo(
                name = "Vinerea Mare",
                subtitle = "Sărbătoare legală (00:00 – 24:00)",
                emoji = "✝️",
                category = HolidayCategory.EASTER,
                isPublicHoliday = true
            )
            easter -> HolidayInfo(
                name = "Paștele Ortodox (Prima zi)",
                subtitle = "Sărbătoare legală (00:00 – 24:00)",
                emoji = "🥚",
                category = HolidayCategory.EASTER,
                isPublicHoliday = true
            )
            easter.plusDays(1) -> HolidayInfo(
                name = "A doua zi de Paști",
                subtitle = "Sărbătoare legală (00:00 – 24:00)",
                emoji = "🥚",
                category = HolidayCategory.EASTER,
                isPublicHoliday = true
            )
            easter.plusDays(39) -> HolidayInfo(
                name = "Înălțarea Domnului (Ziua Eroilor)",
                subtitle = "40 de zile după Paști",
                emoji = "✝️",
                category = HolidayCategory.RELIGIOUS,
                isPublicHoliday = false
            )
            easter.plusDays(49) -> HolidayInfo(
                name = "Rusaliile (Prima zi de Rusalii)",
                subtitle = "Sărbătoare legală (00:00 – 24:00)",
                emoji = "🕊️",
                category = HolidayCategory.EASTER,
                isPublicHoliday = true
            )
            easter.plusDays(50) -> HolidayInfo(
                name = "A doua zi de Rusalii",
                subtitle = "Sărbătoare legală (00:00 – 24:00)",
                emoji = "🕊️",
                category = HolidayCategory.EASTER,
                isPublicHoliday = true
            )
            else -> null
        }
    }

    fun getOrthodoxEaster(year: Int): LocalDate {
        val a = year % 4
        val b = year % 7
        val c = year % 19
        val d = (19 * c + 15) % 30
        val e = (2 * a + 4 * b - d + 34) % 7
        val month = (d + e + 114) / 31
        val day = ((d + e + 114) % 31) + 1
        return LocalDate.of(year, month, day).plusDays(13)
    }
}
