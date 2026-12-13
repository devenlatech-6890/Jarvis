package com.deven.jarvis.data

import android.content.Context
import org.json.JSONObject
import java.io.File

/** Petit cache JSON dans le dossier privé de l'appli (pas besoin de base de données). */
class JsonCache(ctx: Context, name: String) {
    private val file = File(ctx.applicationContext.filesDir, name)

    fun read(): JSONObject = try {
        if (file.exists()) JSONObject(file.readText()) else JSONObject()
    } catch (e: Exception) {
        JSONObject()
    }

    fun write(obj: JSONObject) {
        try {
            file.writeText(obj.toString())
        } catch (_: Exception) {
        }
    }

    fun ageMs(): Long = if (file.exists()) System.currentTimeMillis() - file.lastModified() else Long.MAX_VALUE
}
