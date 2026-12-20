package com.finwise.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finwise.app.data.FinanceRepository
import com.finwise.app.data.SettingsRepository
import com.finwise.app.database.CategoryEntity
import com.finwise.app.database.TxType
import com.finwise.app.domain.BudgetUsage
import com.finwise.app.domain.FinanceCalculator as C
import com.finwise.app.domain.Split503020
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

data class CategoryBudget(val category: CategoryEntity, val spent: BigDecimal, val usage: BudgetUsage?)

data class BudgetState(
    val currency: String = "KGS",
    val month: YearMonth = YearMonth.now(),
    val monthlyBudget: BigDecimal? = null,
    val usage: BudgetUsage? = null,
    val spent: BigDecimal = BigDecimal.ZERO,
    val income: BigDecimal = BigDecimal.ZERO,
    val split: Split503020? = null,
    val categories: List<CategoryBudget> = emptyList(),
)

class BudgetViewModel(private val repo: FinanceRepository, private val settings: SettingsRepository) : ViewModel() {
    val state = combine(repo.transactions, repo.categories, settings.settings) { all, cats, s ->
        val month = YearMonth.from(LocalDate.now())
        val m = C.inMonth(C.inCurrency(all, s.baseCurrency), month)
        val spent = C.sum(m, TxType.EXPENSE); val income = C.sum(m, TxType.INCOME)
        val byCat = C.expensesByCategory(m)
        BudgetState(
            currency = s.baseCurrency, month = month, monthlyBudget = s.monthlyBudget,
            usage = s.monthlyBudget?.let { C.budgetUsage(spent, it) }, spent = spent, income = income,
            split = if (income.signum() > 0) C.split503020(income) else null,
            categories = cats.filter { it.type == TxType.EXPENSE }.map { c ->
                val sp = byCat[c.id] ?: BigDecimal.ZERO
                CategoryBudget(c, sp, c.limitAmount?.let { C.budgetUsage(sp, it) })
            }.sortedWith(compareByDescending<CategoryBudget> { it.usage?.percent ?: -1 }.thenByDescending { it.spent }),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BudgetState())

    fun setMonthlyBudget(v: BigDecimal?) = viewModelScope.launch { settings.setMonthlyBudget(v) }
    fun setLimit(c: CategoryEntity, v: BigDecimal?) = viewModelScope.launch { repo.saveCategory(c.copy(limitAmount = v)) }
    fun apply503020(income: BigDecimal) = viewModelScope.launch { settings.setMonthlyBudget(C.split503020(income).let { it.needs + it.wants }) }
}
