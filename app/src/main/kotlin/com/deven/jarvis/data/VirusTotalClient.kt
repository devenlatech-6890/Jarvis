package com.deven.jarvis.data

import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

sealed class VtOutcome {
    data class Ok(val result: VtResult) : VtOutcome()
    data object RateLimited : VtOutcome()
    data object BadKey : VtOutcome()
    data class Failed(val message: String) : VtOutcome()
}

/**
 * Interroge VirusTotal avec le HASH de l'APK uniquement (SHA-256). Le fichier lui-même n'est jamais envoyé.
 * Un 404 veut dire « jamais vu par VirusTotal », ce qui est normal pour une appli rare ou récente.
 */
object VirusTotalClient {

    fun sha256(path: String): String? = try {
        val md = MessageDigest.getInstance("SHA-256")
        File(path).inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        md.digest().joinToString("") { "%02x".format(it) }
    } catch (e: Exception) {
        null
    }

    fun lookup(apiKey: String, sha256: String): VtOutcome {
        return try {
            val c = URL("https://www.virustotal.com/api/v3/files/$sha256").openConnection() as HttpURLConnection
            c.connectTimeout = 15000
            c.readTimeout = 30000
            c.setRequestProperty("x-apikey", apiKey)
            c.setRequestProperty("accept", "application/json")
            when (val code = c.responseCode) {
                200 -> {
                    val json = JSONObject(String(c.inputStream.readNBytes(2_000_000), Charsets.UTF_8))
                    val stats = json.getJSONObject("data").getJSONObject("attributes")
                        .getJSONObject("last_analysis_stats")
                    VtOutcome.Ok(
                        VtResult(
                            known = true,
                            malicious = stats.optInt("malicious"),
                            suspicious = stats.optInt("suspicious"),
                            harmless = stats.optInt("harmless"),
                            undetected = stats.optInt("undetected"),
                            checkedAt = System.currentTimeMillis()
                        )
                    )
                }
                404 -> VtOutcome.Ok(VtResult(false, 0, 0, 0, 0, System.currentTimeMillis()))
                429 -> VtOutcome.RateLimited
                401, 403 -> VtOutcome.BadKey
                else -> VtOutcome.Failed("HTTP $code")
            }
        } catch (e: Exception) {
            VtOutcome.Failed(e.message ?: "erreur réseau")
        }
    }
}
