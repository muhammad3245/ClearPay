package com.clearpay.app

import android.app.Application
import com.clearpay.app.data.repo.ClearPayRepository
import com.clearpay.app.notifications.NotificationDispatcher
import com.clearpay.app.notifications.NotificationScheduler
import com.clearpay.app.widget.ClearPayWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ClearPayApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    lateinit var repository: ClearPayRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = ClearPayRepository(this)
        NotificationDispatcher.ensureChannels(this)
        appScope.launch {
            val current = repository.prefs.getSettings()
            if (BuildConfig.APPLICATION_ID.endsWith(".beta") && !current.onboardingCompleted) {
                repository.seedBetaPreviewIfFresh()
            } else if (current.onboardingCompleted && current.lastSeenVersionCode < 8) {
                runCatching {
                    val backupDir = java.io.File(filesDir, "backups").apply { mkdirs() }
                    java.io.File(backupDir, "pre_update_v8_backup.json").writeText(repository.buildBackupJson())
                }
                repository.prefs.update {
                    it.copy(
                        lastSeenVersionCode = 8,
                        paydayLagDays = if (it.lastSeenVersionCode < 6 && it.paydayLagDays == 5) 4 else it.paydayLagDays,
                        firstDayOfWeek = if (it.lastSeenVersionCode < 6 && it.firstDayOfWeek == java.time.DayOfWeek.SUNDAY.value) {
                            java.time.DayOfWeek.MONDAY.value
                        } else {
                            it.firstDayOfWeek
                        }
                    )
                }
            }
            repository.ensureAndRecalculatePayPeriods()
            NotificationScheduler.rescheduleAll(this@ClearPayApplication)
            ClearPayWidgetProvider.refreshNow(this@ClearPayApplication)
        }
    }
}
