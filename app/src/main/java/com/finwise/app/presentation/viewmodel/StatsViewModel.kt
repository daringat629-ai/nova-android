package com.finwise.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finwise.app.data.FinanceRepository
import com.finwise.app.data.SettingsRepository
import com.finwise.app.database.TxType
import com.finwise.app.domain.FinanceCalculator as C
import kotlinx.coroutines.flow.*
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

data class MonthBar(val month: YearMonth, val income: BigDecimal, val expense: BigDecimal)
data class CategoryCompare(val name: String, val color: Long, val current: BigDecimal, val previous: BigDecimal, val change: BigDecimal?)

data class StatsState(
    val currency: String = "KGS",
    val bars: List<MonthBar> = emptyList(),
    val current: MonthBar? = null,
    val previous: MonthBar? = null,
    val incomeChange: BigDecimal? = null,
    val expenseChange: BigDecimal? = null,
    val compare: List<CategoryCompare> = emptyList(),
    val periodMonths: Int = 1,
    val periodExpense: BigDecimal = BigDecimal.ZERO,
    val periodIncome: BigDecimal = BigDecimal.ZERO,
    val periodByCategory: List<CategoryAmount> = emptyList(),
)

class StatsViewModel(repo: FinanceRepository, settings: SettingsRepository) : ViewModel() {
    private val period = MutableStateFlow(1)
    fun setPeriod(m: Int) { period.value = m }

    val state = combine(repo.transactions, repo.categories, settings.settings, period) { all, cats, s, p ->
        val txs = C.inCurrency(all, s.baseCurrency)
        val now = YearMonth.from(LocalDate.now())
        val bars = (5 downTo 0).map { i ->
            val m = now.minusMonths(i.toLong()); val l = C.inMonth(txs, m)
            MonthBar(m, C.sum(l, TxType.INCOME), C.sum(l, TxType.EXPENSE))
        }
        val cur = bars.last(); val prev = bars[bars.size - 2]
        val catMap = cats.associateBy { it.id }
        val curBy = C.expensesByCategory(C.inMonth(txs, now)); val prevBy = C.expensesByCategory(C.inMonth(txs, now.minusMonths(1)))
        val compare = (curBy.keys + prevBy.keys).mapNotNull { id ->
            val c = catMap[id] ?: return@mapNotNull null
            val a = curBy[id] ?: BigDecimal.ZERO; val b = prevBy[id] ?: BigDecimal.ZERO
            CategoryCompare(c.name, c.color, a, b, C.changePercent(a, b))
        }.sortedByDescending { it.current }
        val from = now.minusMonths((p - 1).toLong()).atDay(1)
        val pl = C.inRange(txs, from, LocalDate.now())
        StatsState(s.baseCurrency, bars, cur, prev, C.changePercent(cur.income, prev.income), C.changePercent(cur.expense, prev.expense),
            compare, p, C.sum(pl, TxType.EXPENSE), C.sum(pl, TxType.INCOME),
            C.expensesByCategory(pl).mapNotNull { (id, a) -> catMap[id]?.let { CategoryAmount(it, a) } }.sortedByDescending { it.amount })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StatsState())
}
