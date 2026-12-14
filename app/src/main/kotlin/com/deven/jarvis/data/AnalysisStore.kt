package com.deven.jarvis.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Résultats d'analyse sauvegardés sur disque, partagés entre l'appli et les tâches de fond. */
class AnalysisStore(ctx: Context) {
    private val trackerCache = JsonCache(ctx, "trackers_scan.json")
    private val vtCache = JsonCache(ctx, "vt_cache.json")
    private val snapshotCache = JsonCache(ctx, "snapshot.json")
    private val whitelist = JsonCache(ctx, "whitelist.json")

    /** Liste blanche : paquet -> empreinte de signature approuvée. */
    fun loadTrusted(): Map<String, String> {
        val root = whitelist.read()
        val out = HashMap<String, String>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = root.optString(k, "")
            if (v.isNotEmpty()) out[k] = v
        }
        return out
    }

    fun saveTrusted(map: Map<String, String>) {
        val root = JSONObject()
        for ((k, v) in map) root.put(k, v)
        whitelist.write(root)
    }

    fun loadTrackers(apps: List<AppInfo>): Map<String, List<String>> {
        val root = trackerCache.read()
        val out = HashMap<String, List<String>>()
        for (a in apps) {
            val o = root.optJSONObject(a.pkg) ?: continue
            if (o.optLong("lu") != a.lastUpdate) continue
            val arr = o.optJSONArray("t") ?: JSONArray()
            out[a.pkg] = List(arr.length()) { arr.getString(it) }
        }
        return out
    }

    fun saveTrackers(apps: List<AppInfo>, found: Map<String, List<String>>) {
        val root = JSONObject()
        for (a in apps) {
            val t = found[a.pkg] ?: continue
            root.put(a.pkg, JSONObject().put("lu", a.lastUpdate).put("t", JSONArray(t)))
        }
        trackerCache.write(root)
    }

    fun clearTrackers() = trackerCache.write(JSONObject())

    fun loadVt(apps: List<AppInfo>): Map<String, VtResult> {
        val root = vtCache.read()
        val out = HashMap<String, VtResult>()
        for (a in apps) {
            val o = root.optJSONObject(a.pkg) ?: continue
            if (o.optLong("lu") != a.lastUpdate) continue
            out[a.pkg] = VtResult(
                o.optBoolean("known"), o.optInt("m"), o.optInt("s"),
                o.optInt("h"), o.optInt("u"), o.optLong("t")
            )
        }
        return out
    }

    fun saveVt(apps: List<AppInfo>, results: Map<String, VtResult>) {
        val root = JSONObject()
        for (a in apps) {
            val r = results[a.pkg] ?: continue
            root.put(
                a.pkg,
                JSONObject().put("lu", a.lastUpdate).put("known", r.known).put("m", r.malicious)
                    .put("s", r.suspicious).put("h", r.harmless).put("u", r.undetected).put("t", r.checkedAt)
            )
        }
        vtCache.write(root)
    }

    /** Instantané de référence pour repérer les nouvelles applis et les changements de risque. */
    data class SnapEntry(val lastUpdate: Long, val score: Int)

    fun loadSnapshot(): Map<String, SnapEntry> {
        val root = snapshotCache.read()
        val out = HashMap<String, SnapEntry>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val o = root.optJSONObject(k) ?: continue
            out[k] = SnapEntry(o.optLong("lu"), o.optInt("s"))
        }
        return out
    }

    fun saveSnapshot(reports: List<AppReport>) {
        val root = JSONObject()
        for (r in reports) root.put(r.app.pkg, JSONObject().put("lu", r.app.lastUpdate).put("s", r.score))
        snapshotCache.write(root)
    }
}
