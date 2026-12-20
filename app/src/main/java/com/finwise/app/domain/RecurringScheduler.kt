package com.finwise.app.domain

import com.finwise.app.database.RecurringEntity
import java.time.LocalDate
import java.time.YearMonth

object RecurringScheduler {
    fun dateIn(month: YearMonth, day: Int): LocalDate = month.atDay(day.coerceIn(1, month.lengthOfMonth()))

    /** Даты, на которые операция должна была создаться, но ещё не создана (включая сегодня). */
    fun dueDates(r: RecurringEntity, today: LocalDate): List<LocalDate> {
        val start = YearMonth.parse(r.startMonth)
        var m = r.lastGeneratedMonth?.let { YearMonth.parse(it).plusMonths(1) } ?: start
        if (m.isBefore(start)) m = start
        val result = mutableListOf<LocalDate>()
        val current = YearMonth.from(today)
        while (!m.isAfter(current)) {
            val d = dateIn(m, r.dayOfMonth)
            if (!d.isAfter(today)) result += d
            m = m.plusMonths(1)
        }
        return result
    }

    /** Ближайшая будущая дата платежа (сегодня или позже), для которой операция ещё не создана. */
    fun nextDate(r: RecurringEntity, today: LocalDate): LocalDate {
        val thisMonth = dateIn(YearMonth.from(today), r.dayOfMonth)
        val generatedThisMonth = r.lastGeneratedMonth == YearMonth.from(today).toString()
        return if (!generatedThisMonth && !thisMonth.isBefore(today)) thisMonth
        else dateIn(YearMonth.from(today).plusMonths(1), r.dayOfMonth)
    }
}
