package com.deven.jarvis.data

import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.provider.Settings
import java.io.File

/** Liste et décrit toutes les applications installées. Aucune donnée ne quitte le téléphone ici. */
class AppScanner(context: Context) {
    private val ctx = context.applicationContext
    private val pm = ctx.packageManager

    companion object {
        /** Permissions sensibles, avec un nom lisible. */
        val SENSITIVE = linkedMapOf(
            "android.permission.READ_SMS" to "Lire les SMS",
            "android.permission.RECEIVE_SMS" to "Recevoir les SMS",
            "android.permission.SEND_SMS" to "Envoyer des SMS",
            "android.permission.READ_CALL_LOG" to "Journal d'appels",
            "android.permission.READ_CONTACTS" to "Contacts",
            "android.permission.RECORD_AUDIO" to "Micro",
            "android.permission.CAMERA" to "Caméra",
            "android.permission.ACCESS_FINE_LOCATION" to "Position précise",
            "android.permission.ACCESS_BACKGROUND_LOCATION" to "Position en arrière-plan",
            "android.permission.READ_PHONE_STATE" to "État du téléphone",
            "android.permission.CALL_PHONE" to "Passer des appels",
            "android.permission.READ_CALENDAR" to "Agenda",
            "android.permission.BODY_SENSORS" to "Capteurs corporels"
        )

        const val OP_OVERLAY = "android:system_alert_window"
        const val OP_USAGE = "android:get_usage_stats"
        const val OP_INSTALL = "android:request_install_packages"
        const val OP_ALL_FILES = "android:manage_external_storage"
    }

    fun scan(): List<AppInfo> {
        val flags = PackageManager.PackageInfoFlags.of(
            (PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNING_CERTIFICATES).toLong()
        )
        val packages = pm.getInstalledPackages(flags)

        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val launcherPkgs = pm.queryIntentActivities(
            launcherIntent, PackageManager.ResolveInfoFlags.of(0L)
        ).map { it.activityInfo.packageName }.toSet()

        val accessibility = enabledComponentPackages(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        val listeners = enabledComponentPackages("enabled_notification_listeners")
        val admins = try {
            val dpm = ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            dpm.activeAdmins?.map { it.packageName }?.toSet() ?: emptySet()
        } catch (e: Exception) {
            emptySet()
        }
        val appOps = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager

        return packages.mapNotNull { p -> build(p, launcherPkgs, accessibility, listeners, admins, appOps) }
            .sortedBy { it.label.lowercase() }
    }

    private fun build(
        p: PackageInfo,
        launcherPkgs: Set<String>,
        accessibility: Set<String>,
        listeners: Set<String>,
        admins: Set<String>,
        appOps: AppOpsManager
    ): AppInfo? {
        val ai = p.applicationInfo ?: return null
        val pkg = p.packageName
        val label = cleanLabel(
            try {
                pm.getApplicationLabel(ai).toString()
            } catch (e: Exception) {
                pkg
            },
            pkg
        )
        val requested = p.requestedPermissions ?: emptyArray()
        val reqFlags = p.requestedPermissionsFlags ?: IntArray(0)
        val granted = ArrayList<String>()
        for (i in requested.indices) {
            val isGranted = i < reqFlags.size &&
                (reqFlags[i] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
            if (isGranted && SENSITIVE.containsKey(requested[i])) granted.add(requested[i])
        }
        val installer = try {
            pm.getInstallSourceInfo(pkg).installingPackageName
        } catch (e: Exception) {
            null
        }
        val paths = ArrayList<String>()
        ai.sourceDir?.let { paths.add(it) }
        ai.splitSourceDirs?.let { paths.addAll(it) }
        val size = paths.sumOf { File(it).length() }
        val isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        val isUpdated = (ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0

        val special = SpecialAccess(
            accessibility = pkg in accessibility,
            notificationListener = pkg in listeners,
            deviceAdmin = pkg in admins,
            overlay = opAllowed(appOps, OP_OVERLAY, ai.uid, pkg),
            usageAccess = opAllowed(appOps, OP_USAGE, ai.uid, pkg),
            installUnknown = opAllowed(appOps, OP_INSTALL, ai.uid, pkg),
            allFiles = opAllowed(appOps, OP_ALL_FILES, ai.uid, pkg)
        )

        return AppInfo(
            pkg = pkg,
            label = label,
            uid = ai.uid,
            isSystem = isSystem,
            isUpdatedSystem = isUpdated,
            hasLauncher = pkg in launcherPkgs,
            installer = installer,
            firstInstall = p.firstInstallTime,
            lastUpdate = p.lastUpdateTime,
            targetSdk = ai.targetSdkVersion,
            versionName = p.versionName ?: "?",
            grantedSensitive = granted,
            declaredPermCount = requested.size,
            special = special,
            apkPaths = paths,
            apkSize = size,
            signerSha256 = signerOf(p),
            enabled = ai.enabled
        )
    }

    /** Certificat actuel du développeur (gère la rotation de clé et les signataires multiples). */
    private fun signerOf(p: PackageInfo): String? = try {
        val si = p.signingInfo
        val cert = when {
            si == null -> null
            si.hasMultipleSigners() -> si.apkContentsSigners?.firstOrNull()
            else -> si.signingCertificateHistory?.lastOrNull()
        }
        cert?.let { c ->
            java.security.MessageDigest.getInstance("SHA-256").digest(c.toByteArray())
                .joinToString("") { "%02x".format(it) }
        }
    } catch (e: Exception) {
        null
    }

    /**
     * Le nom d'une appli est choisi par son auteur : on retire les caractères invisibles ou de
     * direction (qui servent à tromper l'affichage), et on limite la longueur.
     */
    private fun cleanLabel(raw: String, fallback: String): String {
        val sb = StringBuilder()
        for (ch in raw) {
            val t = Character.getType(ch)
            if (t == Character.CONTROL.toInt() || t == Character.FORMAT.toInt()) continue
            sb.append(ch)
        }
        val cleaned = sb.toString().replace(Regex("\\s+"), " ").trim().take(60)
        return cleaned.ifEmpty { fallback }
    }

    private fun opAllowed(ops: AppOpsManager, op: String, uid: Int, pkg: String): Boolean = try {
        ops.unsafeCheckOpNoThrow(op, uid, pkg) == AppOpsManager.MODE_ALLOWED
    } catch (e: Exception) {
        false
    }

    /** Lit une liste « pkg/classe:pkg2/classe2 » stockée dans les réglages sécurisés. */
    private fun enabledComponentPackages(key: String): Set<String> {
        val raw = Settings.Secure.getString(ctx.contentResolver, key) ?: return emptySet()
        return raw.split(':')
            .mapNotNull { ComponentName.unflattenFromString(it)?.packageName }
            .toSet()
    }
}
