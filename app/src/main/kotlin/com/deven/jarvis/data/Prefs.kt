package com.deven.jarvis.data

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class Prefs(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("jarvis", Context.MODE_PRIVATE)

    /** Clé API VirusTotal, chiffrée dans l'Android Keystore (migre l'ancien stockage en clair). */
    var vtKey: String
        get() {
            val enc = sp.getString("vt_key_enc", null)
            if (enc != null) return SecretBox.decrypt(enc) ?: ""
            val legacy = sp.getString("vt_key", null)
            if (!legacy.isNullOrBlank()) {
                vtKey = legacy
                return legacy
            }
            return ""
        }
        set(v) {
            val e = sp.edit().remove("vt_key")
            if (v.isBlank()) e.remove("vt_key_enc") else e.putString("vt_key_enc", SecretBox.encrypt(v.trim()))
            e.apply()
        }

    var scanSystemApps: Boolean
        get() = sp.getBoolean("scan_system", false)
        set(v) = sp.edit().putBoolean("scan_system", v).apply()

    // ---- Automatisation (V2)
    var autoScan: Boolean
        get() = sp.getBoolean("auto_scan", true)
        set(v) = sp.edit().putBoolean("auto_scan", v).apply()

    var weeklyReport: Boolean
        get() = sp.getBoolean("weekly_report", true)
        set(v) = sp.edit().putBoolean("weekly_report", v).apply()

    var unusedReminder: Boolean
        get() = sp.getBoolean("unused_reminder", true)
        set(v) = sp.edit().putBoolean("unused_reminder", v).apply()

    var lastUnusedReminder: Long
        get() = sp.getLong("last_unused_reminder", 0L)
        set(v) = sp.edit().putLong("last_unused_reminder", v).apply()

    var notifAsked: Boolean
        get() = sp.getBoolean("notif_asked", false)
        set(v) = sp.edit().putBoolean("notif_asked", v).apply()

    private fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    /** Quota gratuit VirusTotal : 500 requêtes par jour. */
    fun vtUsedToday(): Int =
        if (sp.getString("vt_day", "") == today()) sp.getInt("vt_count", 0) else 0

    fun vtCountOne() {
        val t = today()
        val c = if (sp.getString("vt_day", "") == t) sp.getInt("vt_count", 0) else 0
        sp.edit().putString("vt_day", t).putInt("vt_count", c + 1).apply()
    }
}
