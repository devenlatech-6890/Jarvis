package com.deven.jarvis.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.deven.jarvis.MainActivity
import com.deven.jarvis.R

object Notifier {
    const val CH_ALERTS = "alerts"
    const val CH_REPORT = "report"
    const val EXTRA_OPEN_PKG = "open_pkg"

    fun ensureChannels(ctx: Context) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CH_ALERTS, "Alertes de sécurité", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Nouvelle appli à risque, changement de comportement suspect."
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_REPORT, "Rapports et rappels", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Rapport hebdomadaire, applis inutilisées, nouvelles applis sans risque."
            }
        )
    }

    fun enabled(ctx: Context): Boolean = NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    /** [openPkg] : si renseigné, toucher la notification ouvre directement la fiche de cette appli. */
    fun post(
        ctx: Context,
        id: Int,
        channel: String,
        title: String,
        text: String,
        bigText: String? = null,
        openPkg: String? = null
    ) {
        if (!enabled(ctx)) return
        ensureChannels(ctx)
        val intent = Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (openPkg != null) intent.putExtra(EXTRA_OPEN_PKG, openPkg)
        val pi = PendingIntent.getActivity(
            ctx, id, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText ?: text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(
                if (channel == CH_ALERTS) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT
            )
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(id, n)
        } catch (e: SecurityException) {
            // permission retirée entre-temps : on ignore
        }
    }
}
