package com.deven.jarvis.ui.components

import java.util.Locale
import java.util.concurrent.TimeUnit

fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes o"
    val units = arrayOf("Ko", "Mo", "Go", "To")
    var v = bytes.toDouble()
    var i = -1
    while (v >= 1024 && i < units.size - 1) {
        v /= 1024
        i++
    }
    val fmt = if (v >= 100 || i == 0) "%.0f %s" else "%.1f %s"
    return String.format(Locale.FRANCE, fmt, v, units[i])
}

fun formatRate(bytesPerSec: Long): String = formatBytes(bytesPerSec) + "/s"

fun daysAgo(ms: Long): String {
    if (ms <= 0) return "jamais"
    val d = TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis() - ms)
    return when {
        d <= 0 -> "aujourd'hui"
        d == 1L -> "hier"
        d < 60 -> "il y a $d j"
        d < 730 -> "il y a ${d / 30} mois"
        else -> "il y a ${d / 365} ans"
    }
}
