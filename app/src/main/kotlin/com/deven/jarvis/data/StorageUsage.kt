package com.deven.jarvis.data

import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import android.os.storage.StorageManager

/** Stockage par appli + dernière utilisation. Nécessite l'accès « données d'utilisation ». */
class StorageUsage(context: Context) {
    private val ctx = context.applicationContext
    private val ssm = ctx.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
    private val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

    fun device(): DeviceStorage? = try {
        DeviceStorage(
            ssm.getTotalBytes(StorageManager.UUID_DEFAULT),
            ssm.getFreeBytes(StorageManager.UUID_DEFAULT)
        )
    } catch (e: Exception) {
        null
    }

    fun forPackage(pkg: String): AppStorage? = try {
        val s = ssm.queryStatsForPackage(StorageManager.UUID_DEFAULT, pkg, Process.myUserHandle())
        AppStorage(s.appBytes, s.dataBytes, s.cacheBytes)
    } catch (e: Exception) {
        null
    }

    /** Dernière utilisation par appli (ms epoch). Android ne garde qu'un historique limité. */
    fun lastUsed(): Map<String, Long> = try {
        val now = System.currentTimeMillis()
        val agg = usm.queryAndAggregateUsageStats(now - 365L * 24 * 3600 * 1000, now)
        agg.filterValues { it.lastTimeUsed > 0 }.mapValues { it.value.lastTimeUsed }
    } catch (e: Exception) {
        emptyMap()
    }
}
