package com.deven.jarvis.data

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import java.util.Calendar

/** Consommation réseau par appli (Wi-Fi / données mobiles), via l'accès « données d'utilisation ». */
class NetworkUsage(context: Context) {
    private val nsm = context.applicationContext.getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager

    fun startOf(period: NetPeriod): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.DAY_OF_YEAR, -period.days)
        return cal.timeInMillis
    }

    fun totals(period: NetPeriod): Map<Int, UidTraffic> =
        totalsBetween(startOf(period), System.currentTimeMillis() + 60_000)

    /** Lève SecurityException si l'accès « données d'utilisation » n'est pas accordé. */
    @Suppress("DEPRECATION")
    fun totalsBetween(start: Long, end: Long): Map<Int, UidTraffic> {
        val result = HashMap<Int, UidTraffic>()
        for (type in intArrayOf(ConnectivityManager.TYPE_WIFI, ConnectivityManager.TYPE_MOBILE)) {
            val stats = nsm.querySummary(type, null, start, end)
            val bucket = NetworkStats.Bucket()
            try {
                while (stats.hasNextBucket()) {
                    stats.getNextBucket(bucket)
                    val add = if (type == ConnectivityManager.TYPE_WIFI) {
                        UidTraffic(wifiRx = bucket.rxBytes, wifiTx = bucket.txBytes)
                    } else {
                        UidTraffic(mobileRx = bucket.rxBytes, mobileTx = bucket.txBytes)
                    }
                    result[bucket.uid] = (result[bucket.uid] ?: UidTraffic()) + add
                }
            } finally {
                stats.close()
            }
        }
        return result
    }
}
