package com.dextral.habits

import android.app.Application
import android.content.Context
import com.dextral.habits.ads.AdsManager
import com.dextral.habits.billing.BillingManager
import com.dextral.habits.data.HabitDatabase
import com.dextral.habits.data.HabitRepository
import com.dextral.habits.data.Prefs
import com.dextral.habits.reminders.ReminderEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Manual DI container: everything is created lazily, once. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val prefs: Prefs by lazy { Prefs(appContext) }
    val db: HabitDatabase by lazy { HabitDatabase.create(appContext) }
    val repo: HabitRepository by lazy { HabitRepository(db, prefs) }
    val billing: BillingManager by lazy { BillingManager(appContext) }
    val ads: AdsManager by lazy { AdsManager(appContext) { billing.premium.value } }
}

class HabitsApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        ReminderEngine.createChannel(this)
        ReminderEngine.ensureSafetyNet(this)
        CoroutineScope(Dispatchers.IO).launch {
            container.repo.ensureWater(LocalDate.now())
            ReminderEngine.rescheduleAll(this@HabitsApp)
            ReminderEngine.catchUpAll(this@HabitsApp)
        }
    }
}
