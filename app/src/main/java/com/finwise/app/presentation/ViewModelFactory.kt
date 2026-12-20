package com.finwise.app.presentation

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.finwise.app.FinWiseApp
import com.finwise.app.presentation.viewmodel.*

object AppViewModelFactory {
    val Factory: ViewModelProvider.Factory = viewModelFactory {
        fun c(e: androidx.lifecycle.viewmodel.CreationExtras) = (e[APPLICATION_KEY] as FinWiseApp).container
        initializer { DashboardViewModel(c(this).repository, c(this).settings) }
        initializer { TransactionsViewModel(c(this).repository, c(this).settings) }
        initializer { BudgetViewModel(c(this).repository, c(this).settings) }
        initializer { GoalsViewModel(c(this).repository, c(this).settings) }
        initializer { AssistantViewModel(c(this).repository, c(this).settings, c(this).advisor) }
        initializer { StatsViewModel(c(this).repository, c(this).settings) }
        initializer { RecurringViewModel(c(this).repository, c(this).settings) }
        initializer { SettingsViewModel(c(this)) }
    }
}
