package com.deven.jarvis.data

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

enum class ShizukuState(val label: String) {
    NOT_RUNNING("Shizuku n'est pas démarré"),
    NO_PERMISSION("Jarvis n'est pas autorisé dans Shizuku"),
    DENIED("Autorisation refusée : accorde-la depuis l'appli Shizuku"),
    READY("Shizuku prêt")
}

/**
 * Exécute des commandes avec les droits « shell » (comme ADB) via Shizuku.
 * Les commandes sont passées en tableau d'arguments, sans interpréteur de commandes :
 * impossible d'y injecter une commande supplémentaire.
 */
object ShizukuShell {
    const val REQUEST_CODE = 4242
    const val SHIZUKU_PKG = "moe.shizuku.privileged.api"
    private val PKG_NAME = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")

    data class Out(val code: Int, val out: String, val err: String) {
        val ok: Boolean get() = code == 0 && !out.contains("Failure", true) && !err.contains("Exception", true)
        val message: String get() = (out + "\n" + err).trim().take(300)
    }

    fun state(): ShizukuState = try {
        when {
            !Shizuku.pingBinder() -> ShizukuState.NOT_RUNNING
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> ShizukuState.READY
            Shizuku.shouldShowRequestPermissionRationale() -> ShizukuState.DENIED
            else -> ShizukuState.NO_PERMISSION
        }
    } catch (t: Throwable) {
        ShizukuState.NOT_RUNNING
    }

    fun requestPermission() {
        try {
            if (Shizuku.pingBinder() && !Shizuku.shouldShowRequestPermissionRationale()) {
                Shizuku.requestPermission(REQUEST_CODE)
            }
        } catch (_: Throwable) {
        }
    }

    fun isValidPackage(pkg: String): Boolean = PKG_NAME.matches(pkg) && pkg.length < 200

    /** Lance une commande. À appeler hors du thread principal. */
    fun run(vararg cmd: String): Out {
        if (state() != ShizukuState.READY) return Out(-1, "", "Shizuku indisponible")
        return try {
            // L'API publique de Shizuku 13 n'expose plus newProcess : on y accède par réflexion.
            val m = Shizuku::class.java.getDeclaredMethod(
                "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
            )
            m.isAccessible = true
            val p = m.invoke(null, arrayOf(*cmd), null, null) as Process
            val out = p.inputStream.bufferedReader().readText()
            val err = p.errorStream.bufferedReader().readText()
            val code = p.waitFor()
            Out(code, out.take(4000), err.take(4000))
        } catch (t: Throwable) {
            Out(-1, "", t.message ?: t.javaClass.simpleName)
        }
    }
}
