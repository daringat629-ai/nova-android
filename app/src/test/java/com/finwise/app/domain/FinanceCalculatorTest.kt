package com.finwise.app.domain

import com.finwise.app.database.TransactionEntity
import com.finwise.app.database.TxType
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

class FinanceCalculatorTest {
    private fun bd(s: String) = BigDecimal(s)
    private fun tx(type: TxType, amount: String, date: LocalDate = LocalDate.of(2026, 12, 10), cat: Long = 1, cur: String = "KGS") =
        TransactionEntity(type = type, amount = bd(amount), currency = cur, categoryId = cat, date = date.toEpochDay())

    @Test fun balanceIsExactWithoutFloatingErrors() {
        // 0.1 + 0.2 в double дало бы 0.30000000000000004
        val txs = listOf(tx(TxType.INCOME, "0.10"), tx(TxType.INCOME, "0.20"))
        assertEquals(bd("0.30"), FinanceCalculator.balance(txs))
    }

    @Test fun balanceIncomeMinusExpense() {
        val txs = listOf(tx(TxType.INCOME, "50000"), tx(TxType.EXPENSE, "12345.67"), tx(TxType.EXPENSE, "1000.33"))
        assertEquals(bd("36654.00"), FinanceCalculator.balance(txs))
        assertEquals(bd("13346.00"), FinanceCalculator.sum(txs, TxType.EXPENSE))
    }

    @Test fun balanceAfterEditAndDelete() {
        val list = mutableListOf(tx(TxType.INCOME, "1000"), tx(TxType.EXPENSE, "300"))
        list[1] = list[1].copy(amount = bd("450"))
        assertEquals(bd("550.00"), FinanceCalculator.balance(list))
        list.removeAt(1)
        assertEquals(bd("1000.00"), FinanceCalculator.balance(list))
    }

    @Test fun currenciesAreNotMixed() {
        val txs = listOf(tx(TxType.INCOME, "100", cur = "USD"), tx(TxType.INCOME, "5000"))
        assertEquals(bd("5000.00"), FinanceCalculator.balance(FinanceCalculator.inCurrency(txs, "KGS")))
    }

    @Test fun monthFilter() {
        val txs = listOf(tx(TxType.EXPENSE, "10", LocalDate.of(2026, 11, 30)), tx(TxType.EXPENSE, "20", LocalDate.of(2026, 12, 1)),
            tx(TxType.EXPENSE, "30", LocalDate.of(2026, 12, 31)), tx(TxType.EXPENSE, "40", LocalDate.of(2027, 1, 1)))
        assertEquals(bd("50.00"), FinanceCalculator.sum(FinanceCalculator.inMonth(txs, YearMonth.of(2026, 12)), TxType.EXPENSE))
    }

    @Test fun budgetUsageStatuses() {
        assertEquals(BudgetStatus.OK, FinanceCalculator.budgetUsage(bd("500"), bd("1000")).status)
        val w = FinanceCalculator.budgetUsage(bd("850"), bd("1000"))
        assertEquals(BudgetStatus.WARNING, w.status); assertEquals(85, w.percent); assertEquals(bd("150.00"), w.remaining)
        val e = FinanceCalculator.budgetUsage(bd("1200"), bd("1000"))
        assertEquals(BudgetStatus.EXCEEDED, e.status); assertEquals(120, e.percent); assertEquals(bd("-200.00"), e.remaining)
    }

    @Test fun split503020SumsToIncome() {
        val s = FinanceCalculator.split503020(bd("40000"))
        assertEquals(bd("20000.00"), s.needs); assertEquals(bd("12000.00"), s.wants); assertEquals(bd("8000.00"), s.savings)
        val odd = FinanceCalculator.split503020(bd("333.33"))
        assertEquals(bd("333.33"), odd.needs + odd.wants + odd.savings)
    }

    @Test fun goalCalculations() {
        assertEquals(40, FinanceCalculator.goalProgress(bd("50000"), bd("20000")))
        assertEquals(100, FinanceCalculator.goalProgress(bd("100"), bd("150")))
        assertEquals(6, FinanceCalculator.monthsToGoal(bd("50000"), bd("20000"), bd("5000")))
        assertEquals(7, FinanceCalculator.monthsToGoal(bd("50000"), bd("20000"), bd("4500"))) // 6.67 -> 7
        assertEquals(0, FinanceCalculator.monthsToGoal(bd("100"), bd("100"), bd("0")))
        assertNull(FinanceCalculator.monthsToGoal(bd("100"), bd("10"), bd("0")))
        assertEquals(bd("32000.00"), FinanceCalculator.projectedSavings(bd("20000"), bd("2000"), 6))
    }

    @Test fun monthComparison() {
        assertEquals(bd("25.0"), FinanceCalculator.changePercent(bd("125"), bd("100")))
        assertEquals(bd("-50.0"), FinanceCalculator.changePercent(bd("50"), bd("100")))
        assertNull(FinanceCalculator.changePercent(bd("50"), BigDecimal.ZERO))
    }

    @Test fun savingsRate() {
        assertEquals(20, FinanceCalculator.savingsRate(bd("1000"), bd("800")))
        assertEquals(0, FinanceCalculator.savingsRate(BigDecimal.ZERO, bd("800")))
    }

    @Test fun expensesByCategory() {
        val m = FinanceCalculator.expensesByCategory(listOf(tx(TxType.EXPENSE, "10", cat = 1), tx(TxType.EXPENSE, "5.5", cat = 1),
            tx(TxType.EXPENSE, "7", cat = 2), tx(TxType.INCOME, "100", cat = 3)))
        assertEquals(bd("15.50"), m[1L]); assertEquals(bd("7.00"), m[2L]); assertFalse(m.containsKey(3L))
    }
}
