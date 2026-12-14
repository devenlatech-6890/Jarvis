package com.deven.jarvis.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deven.jarvis.UiState
import com.deven.jarvis.ui.components.AppIcon
import com.deven.jarvis.ui.components.Dim
import com.deven.jarvis.ui.components.NeonBar
import com.deven.jarvis.ui.components.NeonButton
import com.deven.jarvis.ui.components.NeonCard
import com.deven.jarvis.ui.components.ScoreRing
import com.deven.jarvis.ui.components.SectionTitle
import com.deven.jarvis.ui.components.StackedBar
import com.deven.jarvis.ui.components.formatBytes
import com.deven.jarvis.ui.openStorageSettings
import com.deven.jarvis.ui.openUsageAccessSettings
import com.deven.jarvis.ui.theme.Neon

@Composable
fun StorageScreen(state: UiState, onOpenApp: (String) -> Unit, actions: com.deven.jarvis.ui.ShizukuActions) {
    val ctx = LocalContext.current
    if (!state.hasUsageAccess) {
        Column(Modifier.padding(16.dp)) {
            NeonCard(accent = Neon.Amber) {
                Text("Accès requis", color = Neon.Amber, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                Dim("Le stockage par appli nécessite l'accès « données d'utilisation ».")
                Spacer(Modifier.height(10.dp))
                NeonButton("AUTORISER", color = Neon.Amber, onClick = { ctx.openUsageAccessSettings() })
            }
        }
        return
    }

    val rows = remember(state.storage, state.apps) {
        state.apps.mapNotNull { a -> state.storage[a.pkg]?.let { a to it } }
            .sortedByDescending { it.second.total }
            .take(80)
    }
    val maxTotal = (rows.firstOrNull()?.second?.total ?: 1L).coerceAtLeast(1L)
    val totalCache = state.storage.values.sumOf { it.cacheBytes }
    val dev = state.device

    LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        item {
            Spacer(Modifier.height(8.dp))
            if (dev != null && dev.totalBytes > 0) {
                val pct = (dev.usedBytes * 100 / dev.totalBytes).toInt()
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    ScoreRing(100 - pct, label = "ESPACE LIBRE")
                    Text(
                        "${formatBytes(dev.usedBytes)} utilisés sur ${formatBytes(dev.totalBytes)}",
                        color = Neon.Text, fontFamily = FontFamily.Monospace, fontSize = 13.sp
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            NeonCard(accent = Neon.Magenta) {
                Dim("CACHES (total de toutes les applis)")
                Text(formatBytes(totalCache), color = Neon.Magenta, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                if (state.shizuku == com.deven.jarvis.data.ShizukuState.READY) {
                    Dim("Vide le cache de toutes les applis via Shizuku. Sans risque : les applis le recréent au besoin (ça peut juste les ralentir au prochain lancement).")
                    Spacer(Modifier.height(10.dp))
                    NeonButton(
                        if (state.busy) "NETTOYAGE…" else "VIDER TOUS LES CACHES",
                        Modifier.fillMaxWidth(), color = Neon.Magenta,
                        onClick = { if (!state.busy) actions.clearCaches() }
                    )
                } else {
                    Dim("Démarre Shizuku (onglet Nettoyage) pour vider les caches de toutes les applis en un geste.")
                    Spacer(Modifier.height(10.dp))
                    NeonButton("OUVRIR LE STOCKAGE ANDROID", onClick = { ctx.openStorageSettings() })
                }
            }
            SectionTitle("Applis les plus lourdes")
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Legend("Appli", Neon.Cyan)
                Legend("Données", Neon.Amber)
                Legend("Cache", Neon.Magenta)
            }
            Spacer(Modifier.height(8.dp))
        }
        if (rows.isEmpty()) {
            item { Dim("Calcul du stockage en cours…") }
        }
        items(rows, key = { it.first.pkg }) { (a, s) ->
            NeonCard(onClick = { onOpenApp(a.pkg) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(a.pkg, size = 34.dp)
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(a.label, color = Neon.Text, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Dim("Cache ${formatBytes(s.cacheBytes)}")
                    }
                    Text(formatBytes(s.total), color = Neon.Cyan, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                }
                Spacer(Modifier.height(8.dp))
                val base = s.total.toFloat().coerceAtLeast(1f)
                val scale = s.total.toFloat() / maxTotal
                StackedBar(
                    listOf(
                        s.appBytes / base * scale to Neon.Cyan,
                        s.dataBytes / base * scale to Neon.Amber,
                        s.cacheBytes / base * scale to Neon.Magenta
                    )
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun Legend(text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.padding(end = 6.dp).size(8.dp).background(color))
        Text(text, color = Neon.Dim, fontSize = 12.sp)
    }
}
