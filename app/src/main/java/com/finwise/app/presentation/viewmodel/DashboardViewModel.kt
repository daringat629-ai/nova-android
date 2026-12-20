package com.finwise.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finwise.app.data.FinanceRepository
import com.finwise.app.data.SettingsRepository
import com.finwise.app.database.CategoryEntity
import com.finwise.app.database.TransactionEntity
import com.finwise.app.database.TxType
import com.finwise.app.domain.FinanceCalculator as C
import kotlinx.coroutines.flow.*
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

data class CategoryAmount(val category: CategoryEntity, val amount: BigDecimal)
data class TxItem(val tx: TransactionEntity, val category: CategoryEntity?)

data class DashboardState(
    val loaded: Boolean = false,
    val currency: String = "KGS",
    val balance: BigDecimal = BigDecimal.ZERO,
    val monthIncome: BigDecimal = BigDecimal.ZERO,
    val monthExpense: BigDecimal = BigDecimal.ZERO,
    val available: BigDecimal = BigDecimal.ZERO,
    val availableFromBudget: Boolean = false,
    val expenseChange: BigDecimal? = null,
    val byCategory: List<CategoryAmount> = emptyList(),
    val recent: List<TxItem> = emptyList(),
    val otherCurrencies: List<Pair<String, BigDecimal>> = emptyList(),
)

class DashboardViewModel(repo: FinanceRepository, settings: SettingsRepository) : ViewModel() {
    val state: StateFlow<DashboardState> = combine(repo.transactions, repo.categories, settings.settings) { all, cats, s ->
        val cur = s.baseCurrency
        val txs = C.inCurrency(all, cur)
        val month = YearMonth.from(LocalDate.now())
        val m = C.inMonth(txs, month)
        val inc = C.sum(m, TxType.INCOME); val exp = C.sum(m, TxType.EXPENSE)
        val prevExp = C.sum(C.inMonth(txs, month.minusMonths(1)), TxType.EXPENSE)
        val catMap = cats.associateBy { it.id }
        DashboardState(
            loaded = true, currency = cur, balance = C.balance(txs), monthIncome = inc, monthExpense = exp,
            available = s.monthlyBudget?.let { C.money(it - exp) } ?: C.money(inc - exp),
            availableFromBudget = s.monthlyBudget != null,
            expenseChange = C.changePercent(exp, prevExp),
            byCategory = C.expensesByCategory(m).mapNotNull { (id, a) -> catMap[id]?.let { CategoryAmount(it, a) } }.sortedByDescending { it.amount },
            recent = all.take(6).map { TxItem(it, catMap[it.categoryId]) },
            otherCurrencies = all.map { it.currency }.distinct().filter { it != cur }.map { it to C.balance(C.inCurrency(all, it)) },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardState())
}
