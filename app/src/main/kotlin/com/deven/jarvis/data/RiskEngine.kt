package com.deven.jarvis.data

/** Calcule un score de risque (0 = sain, 100 = très suspect) à partir de signaux concrets et expliqués. */
object RiskEngine {

    fun evaluate(
        app: AppInfo,
        rawTrackers: List<String>?,
        vt: VtResult?,
        duplicateName: Boolean = false,
        trustedSigner: String? = null
    ): AppReport {
        val trackers = rawTrackers?.realTrackers()
        val reasons = ArrayList<Reason>()
        // Applis système (préinstallées, même mises à jour par le Play Store) : leurs accès étendus sont
        // normaux (ex. Services Google Play, Android Auto). On les juge sur VirusTotal et l'analyse du code.
        val pureSystem = app.isSystem

        fun add(text: String, pts: Int) { reasons.add(Reason(text, pts)) }

        // Les apps système préinstallées ont légitimement beaucoup d'accès : on les juge surtout sur VirusTotal.
        if (!pureSystem) {
            if (!app.fromPlayStore && !app.isSystem) {
                add(
                    if (app.installer == null) "Installée hors store (ADB ou APK manuel)"
                    else "Installée depuis « ${app.installerLabel} » (pas le Play Store)",
                    12
                )
            }
            val s = app.special
            if (s.accessibility) add("Service d'accessibilité ACTIVÉ : peut lire l'écran et agir à ta place", 35)
            if (s.deviceAdmin) add("Administrateur de l'appareil : difficile à désinstaller", 25)
            if (s.overlay) add("Peut s'afficher par-dessus les autres applis", 18)
            if (s.notificationListener) add("Lit tes notifications (codes SMS, messages)", 15)
            if (s.installUnknown) add("Peut installer d'autres APK", 10)
            if (s.allFiles) add("Accès à tous les fichiers du téléphone", 8)
            if (s.usageAccess) add("Voit quelles applis tu utilises", 5)

            val g = app.grantedSensitive
            val sms = g.count { it.endsWith("READ_SMS") || it.endsWith("RECEIVE_SMS") || it.endsWith("SEND_SMS") }
            if (sms > 0) add("Accès aux SMS", 18)
            if (g.any { it.endsWith("READ_CALL_LOG") }) add("Accès au journal d'appels", 10)
            if (g.any { it.endsWith("ACCESS_BACKGROUND_LOCATION") }) add("Position en arrière-plan", 8)
            if (g.any { it.endsWith("RECORD_AUDIO") }) add("Micro autorisé", 4)
            if (g.any { it.endsWith("CAMERA") }) add("Caméra autorisée", 3)
            if (g.any { it.endsWith("READ_CONTACTS") }) add("Contacts autorisés", 4)

            if (!app.isSystem && app.targetSdk < 29) {
                add("Conçue pour un très vieil Android (SDK ${app.targetSdk}) : protections modernes contournées", 10)
            }
            if (trackers != null && trackers.isNotEmpty()) {
                add("${trackers.size} traqueur(s) : ${trackers.take(4).joinToString(", ")}" +
                    if (trackers.size > 4) "…" else "", minOf(trackers.size * 3, 15))
            }
        }

        if (rawTrackers != null && rawTrackers.analysisFailed()) {
            add("Analyse du code impossible : APK corrompu, piégé ou démesuré. Une appli qui met en échec le scanner est suspecte", 20)
        }
        if (duplicateName && !app.isSystem) {
            add("Porte le même nom qu'une autre appli installée (usurpation possible)", 12)
        }

        if (vt != null) {
            if (vt.malicious >= 5) add("VirusTotal : ${vt.malicious} moteurs la jugent MALVEILLANTE", 70)
            else if (vt.malicious >= 1) add("VirusTotal : ${vt.malicious} moteur(s) la signalent (peut être un faux positif)", 25)
            if (vt.suspicious >= 1) add("VirusTotal : ${vt.suspicious} moteur(s) la jugent suspecte", 10)
            if (!vt.known && !app.isSystem && !app.fromPlayStore) add("Inconnue de VirusTotal (rare ou récente)", 6)
        }

        // Liste blanche : valable seulement si la signature est celle que tu as approuvée
        // et que VirusTotal ne signale rien.
        var trusted = false
        if (trustedSigner != null) {
            when {
                app.signerSha256 == null || app.signerSha256 != trustedSigner ->
                    add("Signature DIFFÉRENTE de celle que tu avais approuvée : ce n'est peut-être plus la même appli", 40)
                vt != null && vt.malicious >= 1 ->
                    add("Confiance suspendue : VirusTotal signale cette appli", 0)
                else -> trusted = true
            }
        }

        val raw = reasons.sumOf { it.points }
        val score = if (trusted) 0 else raw.coerceIn(0, 100)
        val level = when {
            score >= 70 -> RiskLevel.DANGER
            score >= 40 -> RiskLevel.SUSPECT
            score >= 20 -> RiskLevel.SURVEILLER
            else -> RiskLevel.SAIN
        }
        if (trusted) {
            val ignored = listOf(Reason("Marquée de confiance par toi (signature vérifiée) : signaux ignorés", 0)) +
                reasons.sortedByDescending { it.points }.map { it.copy(points = 0) }
            return AppReport(app, trackers, vt, 0, RiskLevel.SAIN, ignored, trusted = true)
        }
        return AppReport(app, trackers, vt, score, level, reasons.sortedByDescending { it.points })
    }

    fun buildAll(
        apps: List<AppInfo>,
        trackers: Map<String, List<String>>,
        vt: Map<String, VtResult>,
        trusted: Map<String, String> = emptyMap()
    ): List<AppReport> {
        val nameCount = apps.filter { !it.isSystem }.groupingBy { it.label.lowercase() }.eachCount()
        return apps.map {
            evaluate(it, trackers[it.pkg], vt[it.pkg], (nameCount[it.label.lowercase()] ?: 0) > 1, trusted[it.pkg])
        }
    }

    /** Indice global 0-100 (100 = tout va bien). */
    fun globalScore(reports: List<AppReport>, checks: List<DeviceCheck>): Int {
        var s = 100
        for (r in reports) {
            s -= when (r.level) {
                RiskLevel.DANGER -> 25
                RiskLevel.SUSPECT -> 8
                RiskLevel.SURVEILLER -> 1
                RiskLevel.SAIN -> 0
            }
        }
        for (c in checks) {
            s -= when (c.status) {
                CheckStatus.BAD -> 15
                CheckStatus.WARN -> 5
                else -> 0
            }
        }
        return s.coerceIn(0, 100)
    }
}
