package com.deven.jarvis.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.deven.jarvis.data.AnalysisStore
import com.deven.jarvis.data.AppInfo
import com.deven.jarvis.data.AppScanner
import com.deven.jarvis.data.Prefs
import com.deven.jarvis.data.RiskEngine
import com.deven.jarvis.data.RiskLevel
import com.deven.jarvis.data.TrackerDetector
import com.deven.jarvis.data.VirusTotalClient
import com.deven.jarvis.data.VtOutcome
import com.deven.jarvis.data.VtResult
import kotlinx.coroutines.delay

/**
 * Tourne toutes les ~15 minutes (Android regroupe les tâches pour économiser la batterie).
 * Compare la liste des applis à la précédente, analyse les nouvelles ou mises à jour,
 * et prévient si une appli devient nettement plus risquable (ex. accessibilité activée).
 */
class NewAppWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val prefs = Prefs(ctx)
        if (!prefs.autoScan) return Result.success()

        val store = AnalysisStore(ctx)
        val apps = AppScanner(ctx).scan()
        val snapshot = store.loadSnapshot()
        val trackers = HashMap(store.loadTrackers(apps))
        val vt = HashMap(store.loadVt(apps))
        val trusted = store.loadTrusted()

        // Premier passage : on enregistre l'état actuel comme référence, sans rien notifier.
        if (snapshot.isEmpty()) {
            store.saveSnapshot(RiskEngine.buildAll(apps, trackers, vt, trusted))
            return Result.success()
        }

        val changed = apps.filter { a -> snapshot[a.pkg]?.lastUpdate != a.lastUpdate }
        val toAnalyse = changed.filter { it.isUserFacing }.take(8)

        if (toAnalyse.isNotEmpty()) {
            analyseTrackers(toAnalyse, trackers)
            analyseVirusTotal(toAnalyse, prefs, vt)
        }

        val reports = RiskEngine.buildAll(apps, trackers, vt, trusted)
        for (r in reports) {
            val prev = snapshot[r.app.pkg]
            val isNew = prev == null
            val risky = r.level == RiskLevel.SUSPECT || r.level == RiskLevel.DANGER
            val jumped = prev != null && r.score - prev.score >= 15 && (risky || r.level == RiskLevel.SURVEILLER)
            val reasonsText = r.reasons.take(4).joinToString("\n") { "• ${it.text}" }

            when {
                isNew && r.app.isUserFacing -> Notifier.post(
                    ctx,
                    id = r.app.pkg.hashCode(),
                    channel = if (r.level == RiskLevel.SAIN) Notifier.CH_REPORT else Notifier.CH_ALERTS,
                    title = "Nouvelle appli : ${r.app.label}",
                    text = "Risque ${r.level.label} (${r.score}/100)",
                    bigText = "Risque ${r.level.label} (${r.score}/100)\n" +
                        (if (reasonsText.isEmpty()) "Aucun signal inquiétant." else reasonsText),
                    openPkg = r.app.pkg
                )
                jumped -> Notifier.post(
                    ctx,
                    id = r.app.pkg.hashCode(),
                    channel = Notifier.CH_ALERTS,
                    title = "${r.app.label} est devenue plus risquée",
                    text = "Score ${prev!!.score} → ${r.score} (${r.level.label})",
                    bigText = "Score ${prev.score} → ${r.score} (${r.level.label})\n$reasonsText",
                    openPkg = r.app.pkg
                )
            }
        }

        store.saveTrackers(apps, trackers)
        store.saveVt(apps, vt)
        store.saveSnapshot(reports)
        return Result.success()
    }

    private fun analyseTrackers(apps: List<AppInfo>, out: MutableMap<String, List<String>>) {
        val detector = TrackerDetector(applicationContext)
        val sigs = detector.loadSignatures()
        for (a in apps) out[a.pkg] = detector.detect(a.apkPaths, sigs)
    }

    /** Au plus 3 requêtes par passage, pour rester sous la limite gratuite de VirusTotal. */
    private suspend fun analyseVirusTotal(apps: List<AppInfo>, prefs: Prefs, out: MutableMap<String, VtResult>) {
        val key = prefs.vtKey
        if (key.isBlank()) return
        var done = 0
        for (a in apps) {
            if (done >= 3 || prefs.vtUsedToday() >= 480) break
            val path = a.apkPaths.firstOrNull() ?: continue
            val sha = VirusTotalClient.sha256(path) ?: continue
            when (val res = VirusTotalClient.lookup(key, sha)) {
                is VtOutcome.Ok -> {
                    prefs.vtCountOne()
                    out[a.pkg] = res.result
                    done++
                    delay(16_000)
                }
                VtOutcome.RateLimited, VtOutcome.BadKey -> return
                is VtOutcome.Failed -> return
            }
        }
    }
}
