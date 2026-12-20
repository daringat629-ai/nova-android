package com.finwise.app

import android.app.Application
import com.finwise.app.utils.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate

class FinWiseApp : Application() {
    lateinit var container: AppContainer
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            container.repository.seedIfEmpty()
            container.repository.processRecurring(LocalDate.now())
        }
        ReminderScheduler.createChannel(this)
        ReminderScheduler.schedule(this)
    }
}
