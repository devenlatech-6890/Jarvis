package com.deven.jarvis.data

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipFile

data class TrackerSig(val name: String, val prefixes: List<String>)

/**
 * Détecte les traqueurs publicitaires / analytiques dans le code des applis, en comparant les noms de
 * classes présents dans leurs fichiers .dex aux signatures de la base ouverte Exodus Privacy.
 * Limite : une appli très obfusquée peut cacher un traqueur (on ne voit que ce qui est lisible).
 */
class TrackerDetector(context: Context) {
    private val cache = JsonCache(context, "exodus_trackers.json")

    companion object {
        private const val API = "https://reports.exodus-privacy.eu.org/api/trackers"
        private const val MAX_AGE_MS = 7L * 24 * 3600 * 1000

        /** Liste de secours si Exodus est injoignable. */
        val BUILTIN = listOf(
            TrackerSig("Google Analytics", listOf("com.google.android.gms.analytics", "com.google.firebase.analytics", "com.google.android.gms.measurement")),
            TrackerSig("Google AdMob", listOf("com.google.android.gms.ads")),
            TrackerSig("Google Firebase Crashlytics", listOf("com.crashlytics.android", "com.google.firebase.crashlytics")),
            TrackerSig("Facebook Ads", listOf("com.facebook.ads")),
            TrackerSig("Facebook Analytics", listOf("com.facebook.appevents")),
            TrackerSig("AppsFlyer", listOf("com.appsflyer")),
            TrackerSig("Adjust", listOf("com.adjust.sdk")),
            TrackerSig("Branch", listOf("io.branch")),
            TrackerSig("Mixpanel", listOf("com.mixpanel")),
            TrackerSig("Amplitude", listOf("com.amplitude")),
            TrackerSig("Segment", listOf("com.segment.analytics")),
            TrackerSig("Unity Ads", listOf("com.unity3d.ads")),
            TrackerSig("AppLovin", listOf("com.applovin")),
            TrackerSig("ironSource", listOf("com.ironsource")),
            TrackerSig("Vungle", listOf("com.vungle")),
            TrackerSig("Chartboost", listOf("com.chartboost")),
            TrackerSig("InMobi", listOf("com.inmobi")),
            TrackerSig("Flurry", listOf("com.flurry")),
            TrackerSig("OneSignal", listOf("com.onesignal")),
            TrackerSig("Braze (Appboy)", listOf("com.appboy", "com.braze")),
            TrackerSig("Singular", listOf("com.singular.sdk")),
            TrackerSig("Kochava", listOf("com.kochava")),
            TrackerSig("Tapjoy", listOf("com.tapjoy")),
            TrackerSig("Yandex Metrica", listOf("com.yandex.metrica")),
            TrackerSig("Microsoft AppCenter", listOf("com.microsoft.appcenter"))
        )
    }

    /** Version de la base : sert à invalider le cache d'analyse quand elle change. */
    var dbLabel: String = "intégrée"
        private set

    fun loadSignatures(forceRefresh: Boolean = false): List<TrackerSig> {
        val obj = cache.read()
        val stale = forceRefresh || obj.length() == 0 || cache.ageMs() > MAX_AGE_MS
        if (stale) {
            val fresh = download()
            if (fresh != null) {
                cache.write(fresh)
                return parse(fresh).also { dbLabel = "Exodus (${it.size})" }
            }
        }
        val parsed = parse(obj)
        if (parsed.isNotEmpty()) {
            dbLabel = "Exodus (${parsed.size})"
            return parsed
        }
        dbLabel = "intégrée (${BUILTIN.size})"
        return BUILTIN
    }

    private fun download(): JSONObject? = try {
        val c = URL(API).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 30000
        c.setRequestProperty("Accept", "application/json")
        if (c.responseCode == 200) JSONObject(c.inputStream.bufferedReader().readText()) else null
    } catch (e: Exception) {
        null
    }

    private fun parse(root: JSONObject): List<TrackerSig> {
        val trackers = root.optJSONObject("trackers") ?: return emptyList()
        val out = ArrayList<TrackerSig>()
        val keys = trackers.keys()
        while (keys.hasNext()) {
            val t = trackers.optJSONObject(keys.next()) ?: continue
            val sig = t.optString("code_signature", "")
            if (sig.isBlank()) continue
            val prefixes = sig.split('|')
                .map { it.trim().replace("\\.", ".") }
                .filter { it.length > 4 && it.none { c -> c in "()[]*+?^$\\{}" } }
            if (prefixes.isNotEmpty()) out.add(TrackerSig(t.optString("name", "?"), prefixes))
        }
        return out
    }

    /** Analyse les fichiers .dex d'une appli (APK de base + splits) et renvoie les noms de traqueurs. */
    fun detect(apkPaths: List<String>, sigs: List<TrackerSig>): List<String> {
        val descriptors = ArrayList<String>()
        for (path in apkPaths) {
            try {
                ZipFile(path).use { zip ->
                    val entries = zip.entries()
                    while (entries.hasMoreElements()) {
                        val e = entries.nextElement()
                        if (!e.name.endsWith(".dex") || e.name.contains('/')) continue
                        val bytes = zip.getInputStream(e).use { it.readBytes() }
                        collectTypeDescriptors(bytes, descriptors)
                    }
                }
            } catch (_: Exception) {
            }
        }
        if (descriptors.isEmpty()) return emptyList()
        descriptors.sort()
        val found = LinkedHashSet<String>()
        for (sig in sigs) {
            for (prefix in sig.prefixes) {
                if (hasPrefix(descriptors, "L" + prefix.replace('.', '/'))) {
                    found.add(sig.name)
                    break
                }
            }
        }
        return found.toList()
    }

    private fun hasPrefix(sorted: List<String>, prefix: String): Boolean {
        var lo = 0
        var hi = sorted.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (sorted[mid] < prefix) lo = mid + 1 else hi = mid
        }
        return lo < sorted.size && sorted[lo].startsWith(prefix)
    }

    /** Lit la table des chaînes d'un .dex et garde les descripteurs de classes (« Lcom/foo/Bar; »). */
    private fun collectTypeDescriptors(dex: ByteArray, out: MutableList<String>) {
        if (dex.size < 112) return
        val bb = ByteBuffer.wrap(dex).order(ByteOrder.LITTLE_ENDIAN)
        val count = bb.getInt(56)
        val tableOff = bb.getInt(60)
        if (count <= 0 || tableOff <= 0 || tableOff + count * 4L > dex.size) return
        for (i in 0 until count) {
            var p = bb.getInt(tableOff + i * 4)
            if (p <= 0 || p >= dex.size) continue
            while (p < dex.size && (dex[p].toInt() and 0x80) != 0) p++
            p++
            if (p >= dex.size || dex[p] != 'L'.code.toByte()) continue
            var e = p
            while (e < dex.size && dex[e] != 0.toByte()) e++
            if (e - p < 4 || dex[e - 1] != ';'.code.toByte()) continue
            out.add(String(dex, p, e - p, Charsets.UTF_8))
        }
    }
}
