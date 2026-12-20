package com.finwise.app

import android.content.Context
import com.finwise.app.analytics.Advisor
import com.finwise.app.analytics.RuleBasedAdvisor
import com.finwise.app.data.FinanceRepository
import com.finwise.app.data.SettingsRepository
import com.finwise.app.database.FinWiseDatabase

/** Простой DI-контейнер. */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val repository = FinanceRepository(FinWiseDatabase.get(context))
    val settings = SettingsRepository(context)
    val advisor: Advisor = RuleBasedAdvisor()
}
