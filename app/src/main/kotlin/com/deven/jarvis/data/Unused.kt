package com.deven.jarvis.data

/** Applis installées par l'utilisateur, avec icône, et pas utilisées depuis [days] jours. */
object Unused {
    fun find(apps: List<AppInfo>, lastUsed: Map<String, Long>, days: Long = 60): List<AppInfo> {
        val limit = System.currentTimeMillis() - days * 24 * 3600 * 1000
        return apps.filter { a ->
            !a.isSystem && a.hasLauncher && a.firstInstall < limit && (lastUsed[a.pkg] ?: 0L) < limit
        }
    }
}
