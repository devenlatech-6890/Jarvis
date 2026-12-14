package com.deven.jarvis.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deven.jarvis.UiState
import com.deven.jarvis.data.CheckStatus
import com.deven.jarvis.data.RiskLevel
import com.deven.jarvis.data.realTrackers
import com.deven.jarvis.ui.components.Dim
import com.deven.jarvis.ui.components.NeonBar
import com.deven.jarvis.ui.components.NeonButton
import com.deven.jarvis.ui.components.NeonCard
import com.deven.jarvis.ui.components.ScoreRing
import com.deven.jarvis.ui.components.SectionTitle
import com.deven.jarvis.ui.components.StatTile
import com.deven.jarvis.ui.openUsageAccessSettings
import com.deven.jarvis.ui.theme.Neon
import com.deven.jarvis.ui.theme.scoreColor
import com.deven.jarvis.ui.theme.statusColor

@Composable
fun HomeScreen(state: UiState, onOpenApp: (String) -> Unit, onRefresh: () -> Unit) {
    val ctx = LocalContext.current
    val atRisk = state.reports.count { it.level == RiskLevel.SUSPECT || it.level == RiskLevel.DANGER }
    val withTrackers = state.trackers.count { it.value.realTrackers().isNotEmpty() }
    val userApps = state.apps.count { !it.isSystem }
    val priority = state.reports
        .filter { it.level != RiskLevel.SAIN && !(it.app.isSystem && !it.app.isUpdatedSystem) }
        .sortedByDescending { it.score }
        .take(6)

    LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(8.dp))
                ScoreRing(state.score)
                Text(
                    text = when {
                        state.loading -> "Analyse en cours…"
                        state.score >= 80 -> "Système sain. Aucune menace majeure."
                        state.score >= 55 -> "Quelques points à vérifier."
                        else -> "Attention : des éléments demandent ton attention."
                    },
                    color = scoreColor(state.score),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp
                )
            }
        }
        item {
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("$userApps", "APPLIS INSTALLÉES", Neon.Cyan, Modifier.weight(1f))
                StatTile("$atRisk", "À RISQUE", if (atRisk > 0) Neon.Amber else Neon.Green, Modifier.weight(1f))
                StatTile("$withTrackers", "AVEC TRAQUEURS", Neon.Magenta, Modifier.weight(1f))
            }
        }
        if (!state.hasUsageAccess) {
            item {
                Spacer(Modifier.height(12.dp))
                NeonCard(accent = Neon.Amber) {
                    Text("Accès requis", color = Neon.Amber, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Dim("Pour voir le réseau par appli, le stockage et la dernière utilisation, autorise Jarvis dans « Accès aux données d'utilisation ».")
                    Spacer(Modifier.height(10.dp))
                    NeonButton("AUTORISER", color = Neon.Amber, onClick = { ctx.openUsageAccessSettings() })
                }
            }
        }
        state.trackerProgress?.let { (done, total) ->
            item {
                Spacer(Modifier.height(12.dp))
                NeonCard(accent = Neon.Magenta) {
                    Text("Détection des traqueurs  $done/$total", color = Neon.Magenta, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    NeonBar(done.toFloat() / total, Neon.Magenta)
                }
            }
        }
        state.vtMessage?.let { msg ->
            item {
                Spacer(Modifier.height(12.dp))
                NeonCard(accent = Neon.Cyan) {
                    Text("Réputation en ligne", color = Neon.Cyan, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                    Dim(msg)
                    state.vtProgress?.let { (done, total) ->
                        Spacer(Modifier.height(8.dp))
                        NeonBar(done.toFloat() / total, Neon.Cyan)
                        Dim("$done / $total (la limite gratuite est de 4 par minute : laisse l'appli ouverte)")
                    }
                }
            }
        }
        item { SectionTitle("Santé de l'appareil") }
        items(state.deviceChecks) { c ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = when (c.status) {
                        CheckStatus.OK -> Icons.Filled.CheckCircle
                        CheckStatus.WARN -> Icons.Filled.Warning
                        CheckStatus.BAD -> Icons.Filled.Error
                        CheckStatus.INFO -> Icons.Filled.Info
                    },
                    contentDescription = null,
                    tint = statusColor(c.status),
                    modifier = Modifier.size(20.dp)
                )
                Column(Modifier.padding(start = 10.dp)) {
                    Text(c.title, color = Neon.Text, style = MaterialTheme.typography.titleMedium, fontSize = 14.sp)
                    Dim(c.detail)
                }
            }
        }
        item { SectionTitle("À examiner en priorité") }
        if (priority.isEmpty()) {
            item {
                Dim(if (state.loading) "Analyse des applis…" else "Rien de louche détecté pour l'instant. Les analyses VirusTotal et traqueurs peuvent encore tourner.")
            }
        }
        items(priority, key = { it.app.pkg }) { r ->
            AppRow(r, onClick = { onOpenApp(r.app.pkg) })
            Spacer(Modifier.height(8.dp))
        }
        item {
            Spacer(Modifier.height(14.dp))
            NeonButton("RELANCER L'ANALYSE", Modifier.fillMaxWidth(), onClick = onRefresh)
            Spacer(Modifier.height(24.dp))
        }
    }
}
