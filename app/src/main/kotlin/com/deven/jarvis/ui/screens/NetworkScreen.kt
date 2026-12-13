package com.deven.jarvis.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deven.jarvis.UiState
import com.deven.jarvis.data.AppInfo
import com.deven.jarvis.data.NetPeriod
import com.deven.jarvis.data.UidTraffic
import com.deven.jarvis.ui.components.AppIcon
import com.deven.jarvis.ui.components.Dim
import com.deven.jarvis.ui.components.NeonBar
import com.deven.jarvis.ui.components.NeonButton
import com.deven.jarvis.ui.components.NeonCard
import com.deven.jarvis.ui.components.NeonChip
import com.deven.jarvis.ui.components.SectionTitle
import com.deven.jarvis.ui.components.Sparkline
import com.deven.jarvis.ui.components.formatBytes
import com.deven.jarvis.ui.components.formatRate
import com.deven.jarvis.ui.openUsageAccessSettings
import com.deven.jarvis.ui.theme.Neon

private data class UidInfo(val label: String, val pkg: String?)

private fun describeUid(uid: Int, byUid: Map<Int, List<AppInfo>>): UidInfo {
    val apps = byUid[uid]
    return when {
        apps != null && apps.isNotEmpty() -> UidInfo(apps.first().label + if (apps.size > 1) " +${apps.size - 1}" else "", apps.first().pkg)
        uid == 1000 -> UidInfo("Système Android", null)
        uid == 0 -> UidInfo("Noyau / root", null)
        uid == 1001 -> UidInfo("Radio / modem", null)
        else -> UidInfo("UID $uid (inconnu ou désinstallé)", null)
    }
}

@Composable
fun NetworkScreen(
    state: UiState,
    onOpenApp: (String) -> Unit,
    onStartLive: () -> Unit,
    onStopLive: () -> Unit,
    onReload: () -> Unit
) {
    val ctx = LocalContext.current
    var period by rememberSaveable { mutableStateOf(NetPeriod.WEEK) }
    val byUid = remember(state.apps) { state.apps.groupBy { it.uid } }

    DisposableEffect(state.hasUsageAccess) {
        if (state.hasUsageAccess) {
            onReload()
            onStartLive()
        }
        onDispose { onStopLive() }
    }

    if (!state.hasUsageAccess) {
        Column(Modifier.padding(16.dp)) {
            NeonCard(accent = Neon.Amber) {
                Text("Accès requis", color = Neon.Amber, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                Dim("Android ne donne les stats réseau par appli qu'avec l'accès « données d'utilisation ». Active-le pour Jarvis.")
                Spacer(Modifier.height(10.dp))
                NeonButton("AUTORISER", color = Neon.Amber, onClick = { ctx.openUsageAccessSettings() })
            }
        }
        return
    }

    val data: Map<Int, UidTraffic> = state.net[period] ?: emptyMap()
    val rows = remember(data) { data.entries.sortedByDescending { it.value.total }.take(60) }
    val maxTotal = (rows.firstOrNull()?.value?.total ?: 1L).coerceAtLeast(1L)
    val totalWifi = data.values.sumOf { it.wifi }
    val totalMobile = data.values.sumOf { it.mobile }

    LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        item {
            SectionTitle("En direct")
            NeonCard(accent = Neon.Green) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("↓ ${formatRate(state.live.totalRx)}", color = Neon.Green, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Text("↑ ${formatRate(state.live.totalTx)}", color = Neon.Magenta, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    }
                    Sparkline(state.live.history, Neon.Green, Modifier.weight(1f).height(54.dp))
                }
                Spacer(Modifier.height(8.dp))
                if (state.live.rows.isEmpty()) {
                    Dim("Aucun trafic détecté à cet instant.")
                }
                state.live.rows.take(5).forEach { r ->
                    val info = describeUid(r.uid, byUid)
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (info.pkg != null) AppIcon(info.pkg, size = 28.dp)
                        Text(info.label, color = Neon.Text, fontSize = 13.sp, maxLines = 1, modifier = Modifier.weight(1f).padding(start = 8.dp))
                        Text(formatRate(r.total), color = Neon.Green, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    }
                }
                Dim("Mesuré via les statistiques du système, avec quelques secondes de décalage. Le mode VPN local (V4) donnera du temps réel exact et les domaines contactés.")
            }
        }

        item {
            SectionTitle("Consommation")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NetPeriod.values().forEach { p ->
                    NeonChip(p.label, if (p == period) Neon.Cyan else Neon.Dim, filled = p == period, onClick = { period = p })
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NeonCard(Modifier.weight(1f), accent = Neon.Cyan) {
                    Dim("WI-FI")
                    Text(formatBytes(totalWifi), color = Neon.Cyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }
                NeonCard(Modifier.weight(1f), accent = Neon.Magenta) {
                    Dim("DONNÉES MOBILES")
                    Text(formatBytes(totalMobile), color = Neon.Magenta, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        items(rows, key = { it.key }) { (uid, t) ->
            val info = describeUid(uid, byUid)
            NeonCard(onClick = info.pkg?.let { p -> { onOpenApp(p) } }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (info.pkg != null) AppIcon(info.pkg, size = 34.dp)
                    Column(Modifier.weight(1f).padding(start = if (info.pkg != null) 10.dp else 0.dp)) {
                        Text(info.label, color = Neon.Text, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Dim("Wi-Fi ${formatBytes(t.wifi)} · Mobile ${formatBytes(t.mobile)}")
                    }
                    Text(formatBytes(t.total), color = Neon.Cyan, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                }
                Spacer(Modifier.height(8.dp))
                NeonBar(t.total.toFloat() / maxTotal, if (t.mobile > t.wifi) Neon.Magenta else Neon.Cyan)
            }
            Spacer(Modifier.height(8.dp))
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
