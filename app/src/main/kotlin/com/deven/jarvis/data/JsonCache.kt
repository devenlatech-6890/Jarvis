package com.deven.jarvis.data

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * Petit cache JSON dans le dossier privé de l'appli (pas besoin de base de données).
 * L'écriture est atomique (fichier temporaire puis renommage) : l'appli et les tâches de fond
 * peuvent écrire en même temps sans jamais laisser un fichier à moitié écrit.
 */
class JsonCache(ctx: Context, name: String) {
    private val file = File(ctx.applicationContext.filesDir, name)
    private val tmp = File(ctx.applicationContext.filesDir, "$name.tmp")

    fun read(): JSONObject = try {
        if (file.exists() && file.length() < 20_000_000) JSONObject(file.readText()) else JSONObject()
    } catch (e: Exception) {
        JSONObject()
    }

    @Synchronized
    fun write(obj: JSONObject) {
        try {
            tmp.writeText(obj.toString())
            if (!tmp.renameTo(file)) {
                file.delete()
                tmp.renameTo(file)
            }
        } catch (_: Exception) {
        }
    }

    fun ageMs(): Long = if (file.exists()) System.currentTimeMillis() - file.lastModified() else Long.MAX_VALUE
}
