package com.deven.jarvis.data

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class Prefs(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("jarvis", Context.MODE_PRIVATE)

    var vtKey: String
        get() = sp.getString("vt_key", "") ?: ""
        set(v) = sp.edit().putString("vt_key", v.trim()).apply()

    var scanSystemApps: Boolean
        get() = sp.getBoolean("scan_system", false)
        set(v) = sp.edit().putBoolean("scan_system", v).apply()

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
