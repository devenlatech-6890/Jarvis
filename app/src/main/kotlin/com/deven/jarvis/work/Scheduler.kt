package com.deven.jarvis.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.deven.jarvis.data.Prefs
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Programme (ou annule) les tâches de fond selon les réglages. À rappeler après chaque changement. */
object Scheduler {
    private const val AUTO = "jarvis-auto-scan"
    private const val WEEKLY = "jarvis-weekly"

    fun apply(ctx: Context, prefs: Prefs) {
        val wm = WorkManager.getInstance(ctx.applicationContext)

        if (prefs.autoScan) {
            wm.enqueueUniquePeriodicWork(
                AUTO,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<NewAppWorker>(15, TimeUnit.MINUTES)
                    .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                    .build()
            )
        } else {
            wm.cancelUniqueWork(AUTO)
        }

        if (prefs.weeklyReport || prefs.unusedReminder) {
            wm.enqueueUniquePeriodicWork(
                WEEKLY,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<WeeklyWorker>(7, TimeUnit.DAYS)
                    .setInitialDelay(msUntilNextSunday10(), TimeUnit.MILLISECONDS)
                    .build()
            )
        } else {
            wm.cancelUniqueWork(WEEKLY)
        }
    }

    /** Lance tout de suite un passage du scan automatique (pour tester). */
    fun runScanNow(ctx: Context) {
        WorkManager.getInstance(ctx.applicationContext).enqueue(OneTimeWorkRequestBuilder<NewAppWorker>().build())
    }

    /** Lance tout de suite le rapport hebdo et le rappel d'applis inutilisées (pour tester). */
    fun runWeeklyNow(ctx: Context) {
        WorkManager.getInstance(ctx.applicationContext).enqueue(
            OneTimeWorkRequestBuilder<WeeklyWorker>()
                .setInputData(Data.Builder().putBoolean(WeeklyWorker.KEY_FORCE, true).build())
                .build()
        )
    }

    private fun msUntilNextSunday10(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
        cal.set(Calendar.HOUR_OF_DAY, 10)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (cal.timeInMillis <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_YEAR, 7)
        return cal.timeInMillis - System.currentTimeMillis()
    }
}
