package com.finwise.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finwise.app.data.FinanceRepository
import com.finwise.app.data.SettingsRepository
import com.finwise.app.database.GoalEntity
import com.finwise.app.domain.FinanceCalculator as C
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate

data class GoalItem(val goal: GoalEntity, val progress: Int, val monthsLeft: Int?, val eta: LocalDate?)

class GoalsViewModel(private val repo: FinanceRepository, settings: SettingsRepository) : ViewModel() {
    val baseCurrency = settings.settings.map { it.baseCurrency }.stateIn(viewModelScope, SharingStarted.Eagerly, "KGS")
    val goals = repo.goals.map { list ->
        list.map { g ->
            val months = C.monthsToGoal(g.target, g.saved, g.monthlyContribution)
            GoalItem(g, C.goalProgress(g.target, g.saved), months, months?.let { LocalDate.now().plusMonths(it.toLong()) })
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun save(g: GoalEntity) = viewModelScope.launch { repo.saveGoal(g) }
    fun delete(g: GoalEntity) = viewModelScope.launch { repo.deleteGoal(g) }
    fun deposit(g: GoalEntity, amount: BigDecimal) = viewModelScope.launch {
        repo.saveGoal(g.copy(saved = C.money((g.saved + amount).max(BigDecimal.ZERO))))
    }
}
