package com.deven.jarvis.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import org.json.JSONObject

data class HistoryEntry(val pkg: String, val label: String, val action: String, val time: Long)

/**
 * Désactive / désinstalle (pour ton utilisateur seulement) des applis via Shizuku, et vide les caches.
 * Tout est réversible : « désactiver » se défait avec « réactiver », et « désinstaller pour l'utilisateur »
 * garde l'APK dans le système, on le restaure avec « install-existing ». Une réinitialisation d'usine remet tout.
 */
class Debloater(context: Context) {
    private val ctx = context.applicationContext
    private val history = JsonCache(ctx, "debloat_history.json")

    companion object {
        const val DISABLED = "disabled"
        const val UNINSTALLED = "uninstalled"

        /** Ne JAMAIS toucher : le téléphone pourrait ne plus démarrer ou ne plus téléphoner. */
        private val PROTECTED = setOf(
            "android", "com.android.systemui", "com.android.settings", "com.android.phone",
            "com.android.server.telecom", "com.android.shell", "com.android.nfc", "com.android.bluetooth",
            "com.android.networkstack", "com.google.android.networkstack", "com.android.se",
            "com.android.packageinstaller", "com.google.android.packageinstaller",
            "com.android.permissioncontroller", "com.google.android.permissioncontroller",
            "com.google.android.gms", "com.google.android.gsf", "com.android.vending",
            "com.android.externalstorage", "com.android.documentsui", "com.google.android.documentsui",
            "com.android.keychain", "com.android.location.fused", "com.android.wifi.resources",
            "com.android.inputmethod.latin", "com.google.android.inputmethod.latin",
            "com.oplus.wirelesssettings", "com.oplus.battery", "com.oplus.securitypermission",
            "com.android.launcher3", "com.oplus.launcher", "net.oneplus.launcher",
            ShizukuShell.SHIZUKU_PKG
        )
        private val PROTECTED_PREFIXES = listOf("com.android.providers.", "com.android.cellbroadcast", "com.qualcomm.")
    }

    /** Applis critiques + launcher et clavier actuels + Jarvis lui-même. */
    fun isProtected(pkg: String): Boolean {
        if (pkg == ctx.packageName || pkg in PROTECTED) return true
        if (PROTECTED_PREFIXES.any { pkg.startsWith(it) }) return true
        val home = try {
            ctx.packageManager.resolveActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )?.activityInfo?.packageName
        } catch (e: Exception) {
            null
        }
        if (pkg == home) return true
        val ime = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        if (ime != null && ime.substringBefore('/') == pkg) return true
        return false
    }

    fun disable(pkg: String, label: String): ShizukuShell.Out =
        guarded(pkg) { ShizukuShell.run("pm", "disable-user", "--user", "0", pkg) }
            .also { if (it.ok) record(pkg, label, DISABLED) }

    fun uninstallForUser(pkg: String, label: String): ShizukuShell.Out =
        guarded(pkg) { ShizukuShell.run("pm", "uninstall", "-k", "--user", "0", pkg) }
            .also { if (it.ok) record(pkg, label, UNINSTALLED) }

    /** Annule l'action enregistrée (ou réactive simplement l'appli). */
    fun restore(pkg: String): ShizukuShell.Out {
        if (!ShizukuShell.isValidPackage(pkg)) return ShizukuShell.Out(-1, "", "Nom de paquet invalide")
        val entry = loadHistory()[pkg]
        val out = if (entry?.action == UNINSTALLED) {
            ShizukuShell.run("cmd", "package", "install-existing", "--user", "0", pkg)
        } else {
            ShizukuShell.run("pm", "enable", "--user", "0", pkg)
        }
        if (out.ok) forget(pkg)
        return out
    }

    /** Demande à Android de libérer jusqu'à « tout » l'espace de cache de toutes les applis. */
    fun trimAllCaches(): ShizukuShell.Out = ShizukuShell.run("pm", "trim-caches", "9999G")

    private fun guarded(pkg: String, action: () -> ShizukuShell.Out): ShizukuShell.Out = when {
        !ShizukuShell.isValidPackage(pkg) -> ShizukuShell.Out(-1, "", "Nom de paquet invalide")
        isProtected(pkg) -> ShizukuShell.Out(-1, "", "Appli protégée : la toucher pourrait bloquer le téléphone.")
        else -> action()
    }

    fun loadHistory(): Map<String, HistoryEntry> {
        val root = history.read()
        val out = LinkedHashMap<String, HistoryEntry>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val o = root.optJSONObject(k) ?: continue
            out[k] = HistoryEntry(k, o.optString("label", k), o.optString("action", DISABLED), o.optLong("t"))
        }
        return out
    }

    private fun record(pkg: String, label: String, action: String) {
        val root = history.read()
        root.put(pkg, JSONObject().put("label", label).put("action", action).put("t", System.currentTimeMillis()))
        history.write(root)
    }

    private fun forget(pkg: String) {
        val root = history.read()
        root.remove(pkg)
        history.write(root)
    }
}
