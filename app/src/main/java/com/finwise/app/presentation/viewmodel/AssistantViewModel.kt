package com.finwise.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finwise.app.analytics.Advisor
import com.finwise.app.analytics.AdvisorInput
import com.finwise.app.analytics.AdvisorReport
import com.finwise.app.data.FinanceRepository
import com.finwise.app.data.SettingsRepository
import kotlinx.coroutines.flow.*
import java.time.LocalDate

data class AssistantState(val report: AdvisorReport? = null, val currency: String = "KGS")

class AssistantViewModel(repo: FinanceRepository, settings: SettingsRepository, advisor: Advisor) : ViewModel() {
    val state = combine(repo.transactions, repo.categories, repo.goals, settings.settings) { t, c, g, s ->
        AssistantState(advisor.analyze(AdvisorInput(t, c, g, s.baseCurrency, s.monthlyBudget, LocalDate.now())), s.baseCurrency)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AssistantState())
}
