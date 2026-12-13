package com.deven.jarvis.data

import android.app.KeyguardManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Contrôles d'hygiène de l'appareil lui-même (verrouillage, patch de sécurité, débogage, root…). */
object DeviceChecker {

    fun run(context: Context): List<DeviceCheck> {
        val ctx = context.applicationContext
        val out = ArrayList<DeviceCheck>()

        val km = ctx.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        out.add(
            if (km.isDeviceSecure) DeviceCheck("Verrouillage d'écran", "Un code, schéma ou biométrie protège l'appareil.", CheckStatus.OK)
            else DeviceCheck("Verrouillage d'écran", "AUCUN verrouillage : n'importe qui peut ouvrir ton téléphone.", CheckStatus.BAD)
        )

        out.add(patchCheck())

        val adb = Settings.Global.getInt(ctx.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        out.add(
            if (adb) DeviceCheck("Débogage USB", "Activé : un PC branché peut accéder au téléphone. Désactive-le si tu n'en as pas besoin.", CheckStatus.WARN)
            else DeviceCheck("Débogage USB", "Désactivé.", CheckStatus.OK)
        )

        val dev = Settings.Global.getInt(ctx.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
        out.add(
            DeviceCheck(
                "Options pour les développeurs",
                if (dev) "Activées (normal si tu utilises Shizuku ou ADB)." else "Désactivées.",
                if (dev) CheckStatus.INFO else CheckStatus.OK
            )
        )

        out.add(rootCheck())

        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        val vpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        out.add(
            DeviceCheck(
                "VPN",
                if (vpn) "Un VPN est actif : le trafic passe par lui." else "Aucun VPN actif.",
                CheckStatus.INFO
            )
        )
        return out
    }

    private fun patchCheck(): DeviceCheck {
        return try {
            val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(Build.VERSION.SECURITY_PATCH)
            val days = TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis() - date!!.time)
            val status = when {
                days > 240 -> CheckStatus.BAD
                days > 120 -> CheckStatus.WARN
                else -> CheckStatus.OK
            }
            DeviceCheck("Patch de sécurité", "Niveau ${Build.VERSION.SECURITY_PATCH} (il y a $days jours).", status)
        } catch (e: Exception) {
            DeviceCheck("Patch de sécurité", "Niveau ${Build.VERSION.SECURITY_PATCH}.", CheckStatus.INFO)
        }
    }

    /** Détection basique : un root bien caché passera à travers. */
    private fun rootCheck(): DeviceCheck {
        val paths = listOf("/system/bin/su", "/system/xbin/su", "/sbin/su", "/system/app/Superuser.apk", "/data/adb/magisk")
        val found = paths.any { File(it).exists() } || (Build.TAGS?.contains("test-keys") == true)
        return if (found) DeviceCheck("Root", "Indices de root détectés (su, Magisk ou build non officiel).", CheckStatus.WARN)
        else DeviceCheck("Root", "Aucun indice de root (détection basique).", CheckStatus.OK)
    }
}
