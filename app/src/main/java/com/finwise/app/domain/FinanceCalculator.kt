package com.finwise.app.domain

import com.finwise.app.database.TransactionEntity
import com.finwise.app.database.TxType
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth

enum class BudgetStatus { OK, WARNING, EXCEEDED }

data class BudgetUsage(val spent: BigDecimal, val limit: BigDecimal, val percent: Int, val remaining: BigDecimal, val status: BudgetStatus)

data class Split503020(val needs: BigDecimal, val wants: BigDecimal, val savings: BigDecimal)

/** Все денежные расчёты — только BigDecimal. Валюты не смешиваются: вызывающий код фильтрует по валюте. */
object FinanceCalculator {
    val HUNDRED = BigDecimal(100)
    const val WARNING_PERCENT = 80

    fun money(v: BigDecimal): BigDecimal = v.setScale(2, RoundingMode.HALF_UP)

    fun sum(txs: List<TransactionEntity>, type: TxType): BigDecimal =
        money(txs.filter { it.type == type }.fold(BigDecimal.ZERO) { acc, t -> acc + t.amount })

    fun balance(txs: List<TransactionEntity>): BigDecimal = money(sum(txs, TxType.INCOME) - sum(txs, TxType.EXPENSE))

    fun inMonth(txs: List<TransactionEntity>, month: YearMonth): List<TransactionEntity> {
        val from = month.atDay(1).toEpochDay(); val to = month.atEndOfMonth().toEpochDay()
        return txs.filter { it.date in from..to }
    }

    fun inRange(txs: List<TransactionEntity>, from: LocalDate, to: LocalDate) =
        txs.filter { it.date in from.toEpochDay()..to.toEpochDay() }

    fun inCurrency(txs: List<TransactionEntity>, currency: String) = txs.filter { it.currency == currency }

    fun expensesByCategory(txs: List<TransactionEntity>): Map<Long, BigDecimal> =
        txs.filter { it.type == TxType.EXPENSE }.groupBy { it.categoryId }
            .mapValues { (_, l) -> money(l.fold(BigDecimal.ZERO) { a, t -> a + t.amount }) }

    /** Процент от целого, округлённый до целого. */
    fun percent(part: BigDecimal, whole: BigDecimal): Int =
        if (whole.signum() <= 0) 0 else part.multiply(HUNDRED).divide(whole, 0, RoundingMode.HALF_UP).toInt()

    fun budgetUsage(spent: BigDecimal, limit: BigDecimal): BudgetUsage {
        val p = percent(spent, limit)
        val status = when {
            limit.signum() > 0 && spent > limit -> BudgetStatus.EXCEEDED
            p >= WARNING_PERCENT -> BudgetStatus.WARNING
            else -> BudgetStatus.OK
        }
        return BudgetUsage(money(spent), money(limit), p, money(limit - spent), status)
    }

    /** Правило 50/30/20: 50% — необходимое, 30% — желания, 20% — накопления. Остаток копеек уходит в накопления. */
    fun split503020(income: BigDecimal): Split503020 {
        val needs = money(income.multiply(BigDecimal("0.50")))
        val wants = money(income.multiply(BigDecimal("0.30")))
        val savings = money(income) - needs - wants
        return Split503020(needs, wants, savings)
    }

    fun goalProgress(target: BigDecimal, saved: BigDecimal): Int =
        percent(saved, target).coerceIn(0, 100)

    /** Сколько месяцев нужно для достижения цели. null — если взнос не задан. 0 — цель уже достигнута. */
    fun monthsToGoal(target: BigDecimal, saved: BigDecimal, monthly: BigDecimal): Int? {
        val left = target - saved
        if (left.signum() <= 0) return 0
        if (monthly.signum() <= 0) return null
        return left.divide(monthly, 0, RoundingMode.CEILING).toInt()
    }

    /** Сколько будет накоплено через n месяцев при ежемесячном откладывании. */
    fun projectedSavings(current: BigDecimal, monthly: BigDecimal, months: Int): BigDecimal =
        money(current + monthly.multiply(BigDecimal(months)))

    /** Изменение в процентах относительно прошлого периода. null — если прошлый период = 0. */
    fun changePercent(current: BigDecimal, previous: BigDecimal): BigDecimal? =
        if (previous.signum() == 0) null
        else (current - previous).multiply(HUNDRED).divide(previous.abs(), 1, RoundingMode.HALF_UP)

    /** Норма сбережений: (доход − расход) / доход, в %. */
    fun savingsRate(income: BigDecimal, expense: BigDecimal): Int =
        if (income.signum() <= 0) 0 else percent(income - expense, income)

    fun averageMonthlyExpense(txs: List<TransactionEntity>, today: LocalDate, months: Int): BigDecimal {
        val cur = YearMonth.from(today)
        val total = (1..months).fold(BigDecimal.ZERO) { acc, i -> acc + sum(inMonth(txs, cur.minusMonths(i.toLong())), TxType.EXPENSE) }
        return total.divide(BigDecimal(months), 2, RoundingMode.HALF_UP)
    }
}
