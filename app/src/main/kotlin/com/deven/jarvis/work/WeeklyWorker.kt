package com.deven.jarvis.work

import android.app.AppOpsManager
import android.content.Context
import android.os.Process
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.deven.jarvis.data.AnalysisStore
import com.deven.jarvis.data.AppScanner
import com.deven.jarvis.data.DeviceChecker
import com.deven.jarvis.data.NetPeriod
import com.deven.jarvis.data.NetworkUsage
import com.deven.jarvis.data.Prefs
import com.deven.jarvis.data.RiskEngine
import com.deven.jarvis.data.RiskLevel
import com.deven.jarvis.data.StorageUsage
import com.deven.jarvis.data.Unused
import com.deven.jarvis.data.realTrackers
import com.deven.jarvis.ui.components.formatBytes

/** Rapport hebdomadaire (dimanche matin) + rappel des applis inutilisées. */
class WeeklyWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    companion object {
        const val KEY_FORCE = "force"
        private const val REMINDER_SPACING_MS = 14L * 24 * 3600 * 1000
        private const val ID_REPORT = 9001
        private const val ID_UNUSED = 9002
    }

    private fun hasUsageAccess(ctx: Context): Boolean = try {
        val ops = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        ops.unsafeCheckOpNoThrow(AppScanner.OP_USAGE, Process.myUid(), ctx.packageName) == AppOpsManager.MODE_ALLOWED
    } catch (e: Exception) {
        false
    }

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val prefs = Prefs(ctx)
        val force = inputData.getBoolean(KEY_FORCE, false)
        val store = AnalysisStore(ctx)
        val apps = AppScanner(ctx).scan()
        val usage = hasUsageAccess(ctx)

        if (prefs.weeklyReport || force) {
            val reports = RiskEngine.buildAll(apps, store.loadTrackers(apps), store.loadVt(apps), store.loadTrusted())
            val checks = DeviceChecker.run(ctx)
            val score = RiskEngine.globalScore(reports, checks)
            val weekAgo = System.currentTimeMillis() - 7L * 24 * 3600 * 1000

            val newApps = apps.filter { !it.isSystem && it.firstInstall > weekAgo }
            val userReports = reports.filter { it.app.isUserFacing }
            val risky = userReports.filter { it.level == RiskLevel.SUSPECT || it.level == RiskLevel.DANGER }
            val trackerApps = userReports.count { it.trackers?.realTrackers()?.isNotEmpty() == true }
            val badChecks = checks.filter { it.status == com.deven.jarvis.data.CheckStatus.BAD || it.status == com.deven.jarvis.data.CheckStatus.WARN }

            val lines = ArrayList<String>()
            lines.add("Indice de sécurité : $score/100")
            lines.add("${newApps.size} nouvelle(s) appli(s) cette semaine")
            lines.add(
                if (risky.isEmpty()) "Aucune appli suspecte"
                else "${risky.size} appli(s) suspecte(s) : " + risky.take(3).joinToString(", ") { it.app.label }
            )
            lines.add("$trackerApps appli(s) avec traqueurs")
            badChecks.take(2).forEach { lines.add("⚠ ${it.title} : ${it.detail}") }

            if (usage) {
                try {
                    val net = NetworkUsage(ctx).totals(NetPeriod.WEEK)
                    val byUid = apps.groupBy { it.uid }
                    val top = net.entries.sortedByDescending { it.value.total }.take(3)
                    if (top.isNotEmpty()) {
                        lines.add(
                            "Réseau 7 j : " + formatBytes(net.values.sumOf { it.wifi }) + " Wi-Fi, " +
                                formatBytes(net.values.sumOf { it.mobile }) + " mobile"
                        )
                        lines.add(
                            "Plus gros consommateurs : " + top.joinToString(", ") {
                                (byUid[it.key]?.firstOrNull()?.label ?: "UID ${it.key}") + " " + formatBytes(it.value.total)
                            }
                        )
                    }
                    StorageUsage(ctx).device()?.let { lines.add("Stockage libre : ${formatBytes(it.freeBytes)}") }
                } catch (e: Exception) {
                    // stats indisponibles : le rapport reste valable sans cette partie
                }
            }

            Notifier.post(
                ctx, ID_REPORT, Notifier.CH_REPORT,
                title = "Rapport Jarvis de la semaine",
                text = "Indice $score/100 · ${risky.size} suspecte(s) · ${newApps.size} nouvelle(s)",
                bigText = lines.joinToString("\n")
            )
        }

        if ((prefs.unusedReminder && usage &&
                System.currentTimeMillis() - prefs.lastUnusedReminder > REMINDER_SPACING_MS) || (force && usage)
        ) {
            val storage = StorageUsage(ctx)
            val unused = Unused.find(apps, storage.lastUsed())
            if (unused.size >= 3 || force) {
                val sizes = unused.associate { it.pkg to (storage.forPackage(it.pkg)?.total ?: 0L) }
                val total = sizes.values.sum()
                val top = unused.sortedByDescending { sizes[it.pkg] ?: 0L }.take(6)
                Notifier.post(
                    ctx, ID_UNUSED, Notifier.CH_REPORT,
                    title = "${unused.size} applis inutilisées depuis 60+ jours",
                    text = "Elles occupent ${formatBytes(total)}. Désinstalle ce qui ne sert plus.",
                    bigText = "Elles occupent ${formatBytes(total)} :\n" +
                        top.joinToString("\n") { "• ${it.label} (${formatBytes(sizes[it.pkg] ?: 0L)})" }
                )
                prefs.lastUnusedReminder = System.currentTimeMillis()
            }
        }
        return Result.success()
    }
}
