package com.finwise.app.domain

import com.finwise.app.database.RecurringEntity
import com.finwise.app.database.TxType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class RecurringSchedulerTest {
    private fun r(day: Int, start: String, last: String? = null) = RecurringEntity(title = "Аренда", type = TxType.EXPENSE,
        amount = BigDecimal("15000"), currency = "KGS", categoryId = 1, dayOfMonth = day, startMonth = start, lastGeneratedMonth = last)

    @Test fun generatesMissedMonths() {
        val d = RecurringScheduler.dueDates(r(5, "2026-10"), LocalDate.of(2026, 12, 20))
        assertEquals(listOf(LocalDate.of(2026, 10, 5), LocalDate.of(2026, 11, 5), LocalDate.of(2026, 12, 5)), d)
    }

    @Test fun doesNotGenerateFutureDay() {
        val d = RecurringScheduler.dueDates(r(25, "2026-12"), LocalDate.of(2026, 12, 20))
        assertEquals(emptyList<LocalDate>(), d)
    }

    @Test fun skipsAlreadyGenerated() {
        val d = RecurringScheduler.dueDates(r(5, "2026-10", last = "2026-11"), LocalDate.of(2026, 12, 20))
        assertEquals(listOf(LocalDate.of(2026, 12, 5)), d)
    }

    @Test fun day31InShortMonth() {
        assertEquals(LocalDate.of(2027, 2, 28), RecurringScheduler.dateIn(java.time.YearMonth.of(2027, 2), 31))
    }

    @Test fun nextDate() {
        assertEquals(LocalDate.of(2026, 12, 25), RecurringScheduler.nextDate(r(25, "2026-12"), LocalDate.of(2026, 12, 20)))
        assertEquals(LocalDate.of(2027, 1, 5), RecurringScheduler.nextDate(r(5, "2026-12", last = "2026-12"), LocalDate.of(2026, 12, 20)))
    }
}
