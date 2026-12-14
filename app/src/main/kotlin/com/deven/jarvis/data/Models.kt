package com.deven.jarvis.data

enum class RiskLevel(val label: String) {
    SAIN("SAIN"),
    SURVEILLER("À SURVEILLER"),
    SUSPECT("SUSPECT"),
    DANGER("DANGER")
}

/** Accès « spéciaux » que seul l'utilisateur peut accorder : ce sont les favoris des malwares. */
data class SpecialAccess(
    val accessibility: Boolean = false,
    val notificationListener: Boolean = false,
    val deviceAdmin: Boolean = false,
    val overlay: Boolean = false,
    val usageAccess: Boolean = false,
    val installUnknown: Boolean = false,
    val allFiles: Boolean = false
) {
    val any: Boolean
        get() = accessibility || notificationListener || deviceAdmin || overlay ||
            usageAccess || installUnknown || allFiles
}

data class AppInfo(
    val pkg: String,
    val label: String,
    val uid: Int,
    val isSystem: Boolean,
    val isUpdatedSystem: Boolean,
    val hasLauncher: Boolean,
    val installer: String?,
    val firstInstall: Long,
    val lastUpdate: Long,
    val targetSdk: Int,
    val versionName: String,
    val grantedSensitive: List<String>,
    val declaredPermCount: Int,
    val special: SpecialAccess,
    val apkPaths: List<String>,
    val apkSize: Long,
    /** Empreinte SHA-256 du certificat du développeur : identifie qui a signé l'appli. */
    val signerSha256: String? = null,
    /** Faux si l'appli a été désactivée (par toi ou par Jarvis via Shizuku). */
    val enabled: Boolean = true
) {
    /** App installée par l'utilisateur (ou système mise à jour) : celles qu'on analyse en priorité. */
    val isUserFacing: Boolean get() = !isSystem || isUpdatedSystem

    val fromPlayStore: Boolean
        get() = installer == "com.android.vending"

    val installerLabel: String
        get() = when (installer) {
            null -> "Inconnu (ADB / sideload)"
            "com.android.vending" -> "Google Play"
            "com.sec.android.app.samsungapps" -> "Galaxy Store"
            "com.heytap.market", "com.oppo.market", "com.oplus.appmarket" -> "Store OnePlus / Oppo"
            "com.android.packageinstaller", "com.google.android.packageinstaller" -> "Installateur manuel (APK)"
            "org.fdroid.fdroid" -> "F-Droid"
            else -> installer
        }
}

data class VtResult(
    val known: Boolean,
    val malicious: Int,
    val suspicious: Int,
    val harmless: Int,
    val undetected: Int,
    val checkedAt: Long
)

data class AppStorage(val appBytes: Long, val dataBytes: Long, val cacheBytes: Long) {
    val total: Long get() = appBytes + dataBytes + cacheBytes
}

data class DeviceStorage(val totalBytes: Long, val freeBytes: Long) {
    val usedBytes: Long get() = totalBytes - freeBytes
}

data class UidTraffic(
    val wifiRx: Long = 0,
    val wifiTx: Long = 0,
    val mobileRx: Long = 0,
    val mobileTx: Long = 0
) {
    val wifi: Long get() = wifiRx + wifiTx
    val mobile: Long get() = mobileRx + mobileTx
    val total: Long get() = wifi + mobile
    operator fun plus(o: UidTraffic) = UidTraffic(
        wifiRx + o.wifiRx, wifiTx + o.wifiTx, mobileRx + o.mobileRx, mobileTx + o.mobileTx
    )
}

enum class NetPeriod(val label: String, val days: Int) {
    TODAY("Aujourd'hui", 0),
    WEEK("7 jours", 7),
    MONTH("30 jours", 30)
}

/** Débit en direct d'un UID, en octets par seconde. */
data class LiveRate(val uid: Int, val rxPerSec: Long, val txPerSec: Long) {
    val total: Long get() = rxPerSec + txPerSec
}

data class LiveSnapshot(
    val rows: List<LiveRate> = emptyList(),
    val totalRx: Long = 0,
    val totalTx: Long = 0,
    val history: List<Long> = emptyList()
)

enum class CheckStatus { OK, WARN, BAD, INFO }

data class DeviceCheck(val title: String, val detail: String, val status: CheckStatus)

data class Reason(val text: String, val points: Int)

data class AppReport(
    val app: AppInfo,
    val trackers: List<String>?,
    val vt: VtResult?,
    val score: Int,
    val level: RiskLevel,
    val reasons: List<Reason>,
    val trusted: Boolean = false
)
