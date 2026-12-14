package com.deven.jarvis

import android.app.AppOpsManager
import android.app.Application
import android.os.Process
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.deven.jarvis.data.AnalysisStore
import com.deven.jarvis.data.AppInfo
import com.deven.jarvis.data.AppReport
import com.deven.jarvis.data.AppScanner
import com.deven.jarvis.data.AppStorage
import com.deven.jarvis.data.Debloater
import com.deven.jarvis.data.DeviceChecker
import com.deven.jarvis.data.HistoryEntry
import com.deven.jarvis.data.ShizukuShell
import com.deven.jarvis.data.ShizukuState
import com.deven.jarvis.data.DeviceCheck
import com.deven.jarvis.data.DeviceStorage
import com.deven.jarvis.data.LiveRate
import com.deven.jarvis.data.LiveSnapshot
import com.deven.jarvis.data.NetPeriod
import com.deven.jarvis.data.NetworkUsage
import com.deven.jarvis.data.Prefs
import com.deven.jarvis.data.RiskEngine
import com.deven.jarvis.data.StorageUsage
import com.deven.jarvis.data.TrackerDetector
import com.deven.jarvis.data.UidTraffic
import com.deven.jarvis.data.VirusTotalClient
import com.deven.jarvis.data.VtOutcome
import com.deven.jarvis.data.VtResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku
import com.deven.jarvis.work.Notifier
import com.deven.jarvis.work.Scheduler

data class UiState(
    val loading: Boolean = true,
    val apps: List<AppInfo> = emptyList(),
    val reports: List<AppReport> = emptyList(),
    val score: Int = 100,
    val deviceChecks: List<DeviceCheck> = emptyList(),
    val trackers: Map<String, List<String>> = emptyMap(),
    val vt: Map<String, VtResult> = emptyMap(),
    val trusted: Map<String, String> = emptyMap(),
    val storage: Map<String, AppStorage> = emptyMap(),
    val device: DeviceStorage? = null,
    val lastUsed: Map<String, Long> = emptyMap(),
    val hasUsageAccess: Boolean = false,
    val notificationsOn: Boolean = false,
    val trackerProgress: Pair<Int, Int>? = null,
    val trackerDb: String = "",
    val vtProgress: Pair<Int, Int>? = null,
    val vtMessage: String? = null,
    val net: Map<NetPeriod, Map<Int, UidTraffic>> = emptyMap(),
    val live: LiveSnapshot = LiveSnapshot(),
    val shizuku: ShizukuState = ShizukuState.NOT_RUNNING,
    val history: Map<String, HistoryEntry> = emptyMap(),
    val busy: Boolean = false,
    val actionMessage: String? = null
)

class JarvisViewModel(application: Application) : AndroidViewModel(application) {
    private val ctx = application.applicationContext
    val prefs = Prefs(ctx)

    private val scanner = AppScanner(ctx)
    private val detector = TrackerDetector(ctx)
    private val netUsage = NetworkUsage(ctx)
    private val storageUsage = StorageUsage(ctx)
    private val store = AnalysisStore(ctx)
    private val debloater = Debloater(ctx)

    // Shizuku prévient quand il démarre, s'arrête, ou quand l'utilisateur répond à la demande d'autorisation.
    private val binderReceived = Shizuku.OnBinderReceivedListener { refreshShizuku() }
    private val binderDead = Shizuku.OnBinderDeadListener { refreshShizuku() }
    private val permissionResult = Shizuku.OnRequestPermissionResultListener { _, _ -> refreshShizuku() }

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var refreshJob: Job? = null
    private var liveJob: Job? = null

    /** Met à jour l'état, et recalcule les rapports de risque si les données d'analyse ont changé. */
    private fun commit(block: UiState.() -> UiState) {
        _state.update { old ->
            val n = old.block()
            if (n.apps !== old.apps || n.trackers !== old.trackers ||
                n.vt !== old.vt || n.deviceChecks !== old.deviceChecks || n.trusted !== old.trusted
            ) {
                val reports = RiskEngine.buildAll(n.apps, n.trackers, n.vt, n.trusted)
                n.copy(reports = reports, score = RiskEngine.globalScore(reports, n.deviceChecks))
            } else n
        }
    }

    private fun usageAccessGranted(): Boolean = try {
        val ops = ctx.getSystemService(android.content.Context.APP_OPS_SERVICE) as AppOpsManager
        ops.unsafeCheckOpNoThrow(AppScanner.OP_USAGE, Process.myUid(), ctx.packageName) == AppOpsManager.MODE_ALLOWED
    } catch (e: Exception) {
        false
    }

    /** À appeler quand l'appli revient au premier plan (l'utilisateur a peut-être accordé un accès). */
    fun onResume() {
        refreshShizuku()
        val notif = Notifier.enabled(ctx)
        if (notif != _state.value.notificationsOn) commit { copy(notificationsOn = notif) }
        val granted = usageAccessGranted()
        if (granted != _state.value.hasUsageAccess) {
            commit { copy(hasUsageAccess = granted) }
            if (granted) viewModelScope.launch(Dispatchers.IO) {
                loadStorage(_state.value.apps)
                loadNetworkNow()
            }
        }
    }

    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch(Dispatchers.IO) {
            val granted = usageAccessGranted()
            commit { copy(loading = true, hasUsageAccess = granted, notificationsOn = Notifier.enabled(ctx)) }
            val apps = scanner.scan()
            val checks = DeviceChecker.run(ctx)
            val cachedTrackers = store.loadTrackers(apps)
            val cachedVt = store.loadVt(apps)
            val trusted = store.loadTrusted()
            commit {
                copy(
                    apps = apps, deviceChecks = checks, trackers = cachedTrackers,
                    vt = cachedVt, trusted = trusted, loading = false
                )
            }
            launch { if (granted) { loadStorage(apps); loadNetworkNow() } }
            launch { runTrackers(apps) }
            launch { runVirusTotal(apps) }
        }
    }

    // ---------------------------------------------------------------- Réseau

    /** Recharge les totaux réseau sans bloquer l'interface. */
    fun reloadNetwork() {
        viewModelScope.launch(Dispatchers.IO) { loadNetworkNow() }
    }

    private fun loadNetworkNow() {
        try {
            val map = NetPeriod.values().associateWith { netUsage.totals(it) }
            commit { copy(net = map) }
        } catch (e: Exception) {
            // accès « données d'utilisation » absent : l'écran l'explique
        }
    }

    fun startLive() {
        if (liveJob?.isActive == true) return
        liveJob = viewModelScope.launch(Dispatchers.IO) {
            val start = netUsage.startOf(NetPeriod.TODAY)
            var prev: Map<Int, UidTraffic>? = null
            var prevT = 0L
            val history = ArrayList<Long>()
            while (isActive) {
                try {
                    val now = System.currentTimeMillis()
                    val cur = netUsage.totalsBetween(start, now + 60_000)
                    val p = prev
                    if (p != null) {
                        val dt = ((now - prevT) / 1000.0).coerceAtLeast(0.5)
                        val rows = ArrayList<LiveRate>()
                        var totRx = 0L
                        var totTx = 0L
                        for ((uid, t) in cur) {
                            val o = p[uid] ?: t
                            val rx = ((t.wifiRx + t.mobileRx) - (o.wifiRx + o.mobileRx)).coerceAtLeast(0)
                            val tx = ((t.wifiTx + t.mobileTx) - (o.wifiTx + o.mobileTx)).coerceAtLeast(0)
                            totRx += rx
                            totTx += tx
                            if (rx + tx > 0) rows.add(LiveRate(uid, (rx / dt).toLong(), (tx / dt).toLong()))
                        }
                        history.add(((totRx + totTx) / dt).toLong())
                        while (history.size > 60) history.removeAt(0)
                        val snap = LiveSnapshot(
                            rows = rows.sortedByDescending { it.total }.take(15),
                            totalRx = (totRx / dt).toLong(),
                            totalTx = (totTx / dt).toLong(),
                            history = history.toList()
                        )
                        commit { copy(live = snap) }
                    }
                    prev = cur
                    prevT = now
                } catch (e: Exception) {
                    // on réessaie au prochain tour
                }
                delay(2000)
            }
        }
    }

    fun stopLive() {
        liveJob?.cancel()
        liveJob = null
    }

    // ------------------------------------------------------------- Stockage

    private suspend fun loadStorage(apps: List<AppInfo>) {
        val dev = storageUsage.device()
        val last = storageUsage.lastUsed()
        commit { copy(device = dev, lastUsed = last) }
        val result = HashMap<String, AppStorage>()
        coroutineScope {
            apps.chunked(40).forEach { chunk ->
                chunk.map { app ->
                    async(Dispatchers.IO) { storageUsage.forPackage(app.pkg)?.let { app.pkg to it } }
                }.awaitAll().filterNotNull().forEach { result[it.first] = it.second }
            }
        }
        commit { copy(storage = result.toMap()) }
    }

    // ------------------------------------------------------------ Traqueurs

    fun rescanTrackers(forceDb: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            store.clearTrackers()
            commit { copy(trackers = emptyMap()) }
            runTrackers(_state.value.apps, forceDb)
        }
    }

    private suspend fun runTrackers(apps: List<AppInfo>, forceDb: Boolean = false) {
        val sigs = detector.loadSignatures(forceDb)
        commit { copy(trackerDb = detector.dbLabel) }
        val scanSystem = prefs.scanSystemApps
        val targets = apps.filter { (it.isUserFacing || scanSystem) && _state.value.trackers[it.pkg] == null }
        if (targets.isEmpty()) return
        val found = HashMap(_state.value.trackers)
        var done = 0
        for (a in targets) {
            found[a.pkg] = detector.detect(a.apkPaths, sigs)
            done++
            if (done % 5 == 0 || done == targets.size) {
                val snapshot = found.toMap()
                commit { copy(trackers = snapshot, trackerProgress = if (done == targets.size) null else done to targets.size) }
            }
        }
        store.saveTrackers(apps, found)
    }

    // ---------------------------------------------------------- VirusTotal

    fun setVtKey(key: String) {
        prefs.vtKey = key
        viewModelScope.launch(Dispatchers.IO) { runVirusTotal(_state.value.apps) }
    }

    // ------------------------------------------------------------ Liste blanche

    /** Ajoute ou retire une appli de la liste blanche (liée à sa signature actuelle). */
    fun toggleTrust(pkg: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val cur = HashMap(_state.value.trusted)
            if (cur.containsKey(pkg)) {
                cur.remove(pkg)
            } else {
                val signer = _state.value.apps.firstOrNull { it.pkg == pkg }?.signerSha256 ?: return@launch
                cur[pkg] = signer
            }
            store.saveTrusted(cur)
            val snap = cur.toMap()
            commit { copy(trusted = snap) }
        }
    }

    // ----------------------------------------------------------- Automatisation (V2)

    fun setAutoScan(v: Boolean) {
        prefs.autoScan = v
        Scheduler.apply(ctx, prefs)
    }

    fun setWeeklyReport(v: Boolean) {
        prefs.weeklyReport = v
        Scheduler.apply(ctx, prefs)
    }

    fun setUnusedReminder(v: Boolean) {
        prefs.unusedReminder = v
        Scheduler.apply(ctx, prefs)
    }

    fun testScanNow() = Scheduler.runScanNow(ctx)

    fun testWeeklyNow() = Scheduler.runWeeklyNow(ctx)

    fun testNotification() {
        Notifier.post(
            ctx, 9000, Notifier.CH_ALERTS,
            title = "Jarvis : notification de test",
            text = "Si tu lis ça, les alertes fonctionnent.",
            bigText = "Si tu lis ça, les alertes fonctionnent. Tu seras prévenu pour les nouvelles applis à risque, le rapport du dimanche et les applis inutilisées."
        )
    }

    fun setScanSystem(v: Boolean) {
        prefs.scanSystemApps = v
        viewModelScope.launch(Dispatchers.IO) {
            val apps = _state.value.apps
            launch { runTrackers(apps) }
            launch { runVirusTotal(apps) }
        }
    }

    private var vtRunning = false

    init {
        try {
            Shizuku.addBinderReceivedListenerSticky(binderReceived)
            Shizuku.addBinderDeadListener(binderDead)
            Shizuku.addRequestPermissionResultListener(permissionResult)
        } catch (_: Throwable) {
        }
        refresh()
    }

    override fun onCleared() {
        try {
            Shizuku.removeBinderReceivedListener(binderReceived)
            Shizuku.removeBinderDeadListener(binderDead)
            Shizuku.removeRequestPermissionResultListener(permissionResult)
        } catch (_: Throwable) {
        }
        super.onCleared()
    }

    // ------------------------------------------------------------- Shizuku (V3)

    fun refreshShizuku() {
        val st = ShizukuShell.state()
        val hist = debloater.loadHistory()
        commit { copy(shizuku = st, history = hist) }
    }

    fun requestShizuku() {
        ShizukuShell.requestPermission()
        refreshShizuku()
    }

    fun isProtected(pkg: String): Boolean = debloater.isProtected(pkg)

    fun dismissMessage() = commit { copy(actionMessage = null) }

    private fun runAction(work: () -> String) {
        if (_state.value.busy) return
        viewModelScope.launch(Dispatchers.IO) {
            commit { copy(busy = true, actionMessage = null) }
            val msg = work()
            commit { copy(busy = false, actionMessage = msg, history = debloater.loadHistory()) }
            refreshAppsOnly()
        }
    }

    private fun labelOf(pkg: String) = _state.value.apps.firstOrNull { it.pkg == pkg }?.label ?: pkg

    fun disableApp(pkg: String) = runAction {
        val label = labelOf(pkg)
        val out = debloater.disable(pkg, label)
        if (out.ok) "$label désactivée. Tu peux la réactiver à tout moment (Nettoyage → Historique)."
        else "Échec pour $label : ${out.message}"
    }

    fun uninstallForUser(pkg: String) = runAction {
        val label = labelOf(pkg)
        val out = debloater.uninstallForUser(pkg, label)
        if (out.ok) "$label retirée pour ton utilisateur. Restaurable depuis Nettoyage → Historique."
        else "Échec pour $label : ${out.message}"
    }

    fun restoreApp(pkg: String) = runAction {
        val label = debloater.loadHistory()[pkg]?.label ?: labelOf(pkg)
        val out = debloater.restore(pkg)
        if (out.ok) "$label restaurée." else "Échec de la restauration de $label : ${out.message}"
    }

    fun clearAllCaches() = runAction {
        val before = storageUsage.device()?.freeBytes ?: 0L
        val out = debloater.trimAllCaches()
        val after = storageUsage.device()?.freeBytes ?: 0L
        if (out.ok) {
            val freed = (after - before).coerceAtLeast(0L)
            "Caches vidés : " + com.deven.jarvis.ui.components.formatBytes(freed) + " libérés."
        } else "Échec du nettoyage : ${out.message}"
    }

    /** Relit la liste des applis (état activé/désactivé) sans relancer toutes les analyses. */
    private suspend fun refreshAppsOnly() {
        val apps = scanner.scan()
        commit { copy(apps = apps) }
        if (_state.value.hasUsageAccess) loadStorage(apps)
    }

    private suspend fun runVirusTotal(apps: List<AppInfo>) {
        if (vtRunning) return
        val key = prefs.vtKey
        if (key.isBlank()) {
            commit { copy(vtMessage = "Ajoute ta clé VirusTotal dans Réglages pour activer la réputation en ligne.") }
            return
        }
        vtRunning = true
        try {
            val scanSystem = prefs.scanSystemApps
            val results = HashMap(_state.value.vt)
            val targets = apps
                .filter { (it.isUserFacing || scanSystem) && results[it.pkg] == null && it.apkPaths.isNotEmpty() }
                .sortedWith(compareByDescending<AppInfo> { !it.fromPlayStore && !it.isSystem }.thenBy { it.label })
            if (targets.isEmpty()) {
                commit { copy(vtProgress = null, vtMessage = "VirusTotal : toutes les applis sont à jour.") }
                return
            }
            var i = 0
            var done = 0
            while (i < targets.size) {
                if (prefs.vtUsedToday() >= 480) {
                    commit { copy(vtProgress = null, vtMessage = "Quota VirusTotal du jour atteint (500). Reprise demain.") }
                    break
                }
                val app = targets[i]
                commit { copy(vtProgress = done to targets.size, vtMessage = "VirusTotal : analyse de ${app.label}…") }
                val sha = VirusTotalClient.sha256(app.apkPaths.first())
                if (sha == null) { i++; continue }
                when (val out = VirusTotalClient.lookup(key, sha)) {
                    is VtOutcome.Ok -> {
                        prefs.vtCountOne()
                        results[app.pkg] = out.result
                        done++
                        i++
                        val snap = results.toMap()
                        commit { copy(vt = snap) }
                        store.saveVt(apps, snap)
                        delay(16_000) // limite gratuite : 4 requêtes par minute
                    }
                    VtOutcome.RateLimited -> delay(65_000)
                    VtOutcome.BadKey -> {
                        commit { copy(vtProgress = null, vtMessage = "Clé VirusTotal refusée. Vérifie-la dans Réglages.") }
                        return
                    }
                    is VtOutcome.Failed -> {
                        commit { copy(vtMessage = "VirusTotal injoignable (${out.message}). Nouvel essai…") }
                        i++
                        delay(5_000)
                    }
                }
            }
            commit { copy(vtProgress = null, vtMessage = "VirusTotal : analyse terminée.") }
        } finally {
            vtRunning = false
        }
    }
}
