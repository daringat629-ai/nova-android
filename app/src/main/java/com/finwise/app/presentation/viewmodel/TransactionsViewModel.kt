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
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate

enum class Period(val label: String) { ALL("Всё время"), MONTH("Этот месяц"), DAYS30("30 дней"), YEAR("Этот год") }

data class TxFilter(val query: String = "", val type: TxType? = null, val categoryId: Long? = null, val period: Period = Period.ALL)

data class TxListState(
    val groups: List<Pair<Long, List<TxItem>>> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val filter: TxFilter = TxFilter(),
    val totalIncome: BigDecimal = BigDecimal.ZERO,
    val totalExpense: BigDecimal = BigDecimal.ZERO,
    val currency: String = "KGS",
)

class TransactionsViewModel(private val repo: FinanceRepository, settings: SettingsRepository) : ViewModel() {
    private val filter = MutableStateFlow(TxFilter())
    val categories = repo.categories.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val baseCurrency = settings.settings.map { it.baseCurrency }.stateIn(viewModelScope, SharingStarted.Eagerly, "KGS")

    val state: StateFlow<TxListState> = combine(repo.transactions, repo.categories, filter, settings.settings) { all, cats, f, s ->
        val catMap = cats.associateBy { it.id }
        val today = LocalDate.now()
        val q = f.query.trim().lowercase()
        val list = all.filter { t ->
            (f.type == null || t.type == f.type) &&
            (f.categoryId == null || t.categoryId == f.categoryId) &&
            when (f.period) {
                Period.ALL -> true
                Period.MONTH -> LocalDate.ofEpochDay(t.date).let { it.year == today.year && it.month == today.month }
                Period.DAYS30 -> t.date >= today.minusDays(30).toEpochDay()
                Period.YEAR -> LocalDate.ofEpochDay(t.date).year == today.year
            } &&
            (q.isEmpty() || t.note.lowercase().contains(q) || (catMap[t.categoryId]?.name?.lowercase()?.contains(q) == true) ||
                t.amount.toPlainString().contains(q))
        }
        val inCur = C.inCurrency(list, s.baseCurrency)
        TxListState(
            groups = list.groupBy { it.date }.toList().map { (d, l) -> d to l.map { TxItem(it, catMap[it.categoryId]) } },
            categories = cats, filter = f, totalIncome = C.sum(inCur, TxType.INCOME), totalExpense = C.sum(inCur, TxType.EXPENSE),
            currency = s.baseCurrency,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TxListState())

    fun setQuery(q: String) = filter.update { it.copy(query = q) }
    fun setType(t: TxType?) = filter.update { it.copy(type = t, categoryId = null) }
    fun setCategory(id: Long?) = filter.update { it.copy(categoryId = id) }
    fun setPeriod(p: Period) = filter.update { it.copy(period = p) }

    suspend fun load(id: Long) = repo.getTransaction(id)
    fun save(t: TransactionEntity, done: () -> Unit) = viewModelScope.launch { repo.saveTransaction(t); done() }
    fun delete(t: TransactionEntity, done: () -> Unit) = viewModelScope.launch { repo.deleteTransaction(t); done() }
    fun saveCategory(c: CategoryEntity) = viewModelScope.launch { repo.saveCategory(c) }
}
