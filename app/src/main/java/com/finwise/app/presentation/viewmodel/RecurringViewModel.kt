package com.finwise.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finwise.app.data.FinanceRepository
import com.finwise.app.data.SettingsRepository
import com.finwise.app.database.RecurringEntity
import com.finwise.app.domain.RecurringScheduler
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate

data class RecurringItem(val r: RecurringEntity, val categoryName: String, val next: LocalDate)

class RecurringViewModel(private val repo: FinanceRepository, settings: SettingsRepository) : ViewModel() {
    val baseCurrency = settings.settings.map { it.baseCurrency }.stateIn(viewModelScope, SharingStarted.Eagerly, "KGS")
    val categories = repo.categories.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val items = combine(repo.recurring, repo.categories) { list, cats ->
        val m = cats.associateBy { it.id }
        list.map { RecurringItem(it, m[it.categoryId]?.name ?: "—", RecurringScheduler.nextDate(it, LocalDate.now())) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun save(r: RecurringEntity) = viewModelScope.launch {
        val today = LocalDate.now()
        // Новый платёж, чей день в этом месяце уже прошёл, начинается со следующего месяца.
        val fixed = if (r.id == 0L && RecurringScheduler.dateIn(java.time.YearMonth.from(today), r.dayOfMonth).isBefore(today))
            r.copy(lastGeneratedMonth = java.time.YearMonth.from(today).toString()) else r
        repo.saveRecurring(fixed); repo.processRecurring(today)
    }
    fun delete(r: RecurringEntity) = viewModelScope.launch { repo.deleteRecurring(r) }
}
