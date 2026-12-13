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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deven.jarvis.UiState
import com.deven.jarvis.data.AppInfo
import com.deven.jarvis.data.BloatEntry
import com.deven.jarvis.data.BloatLevel
import com.deven.jarvis.ui.components.AppIcon
import com.deven.jarvis.ui.components.Dim
import com.deven.jarvis.ui.components.NeonButton
import com.deven.jarvis.ui.components.NeonCard
import com.deven.jarvis.ui.components.NeonChip
import com.deven.jarvis.ui.components.SectionTitle
import com.deven.jarvis.ui.components.daysAgo
import com.deven.jarvis.ui.components.formatBytes
import com.deven.jarvis.ui.openAppInfo
import com.deven.jarvis.ui.uninstallApp
import com.deven.jarvis.ui.theme.Neon

private const val UNUSED_DAYS = 60L

@Composable
fun CleanScreen(state: UiState, onOpenApp: (String) -> Unit) {
    val ctx = LocalContext.current
    val installed = remember(state.apps) { state.apps.associateBy { it.pkg } }
    val bloat: List<Pair<BloatEntry, AppInfo>> = remember(state.apps) {
        com.deven.jarvis.data.BloatList.entries.mapNotNull { e -> installed[e.pkg]?.let { e to it } }
    }
    val unused = remember(state.apps, state.lastUsed) {
        val limit = System.currentTimeMillis() - UNUSED_DAYS * 24 * 3600 * 1000
        state.apps.filter { a ->
            !a.isSystem && a.hasLauncher && a.firstInstall < limit &&
                (state.lastUsed[a.pkg] ?: 0L) < limit
        }.sortedByDescending { state.storage[it.pkg]?.total ?: 0L }
    }

    LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        item {
            SectionTitle("Bloatware détecté")
            NeonCard(accent = Neon.Amber) {
                Dim("Liste de départ pour OnePlus et Google. Retirer une appli système est possible seulement avec Shizuku (V3). En attendant, tu peux désinstaller celles que tu as ajoutées, ou les désactiver depuis les paramètres de l'appli.")
            }
            Spacer(Modifier.height(8.dp))
        }
        if (bloat.isEmpty()) {
            item { Dim("Aucune appli de la liste n'est présente sur ce téléphone.") }
        }
        items(bloat, key = { it.first.pkg }) { (e, a) ->
            val color = when (e.level) {
                BloatLevel.SAFE -> Neon.Green
                BloatLevel.CAUTION -> Neon.Amber
                BloatLevel.RISKY -> Neon.Red
            }
            NeonCard(accent = color) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(a.pkg, size = 36.dp)
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text(e.name, color = Neon.Text, fontWeight = FontWeight.SemiBold)
                        Dim(e.pkg)
                    }
                    NeonChip(e.level.label, color)
                }
                Spacer(Modifier.height(6.dp))
                Dim(e.why)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NeonButton("PARAMÈTRES", Modifier.weight(1f), onClick = { ctx.openAppInfo(a.pkg) })
                    if (!a.isSystem) NeonButton("DÉSINSTALLER", Modifier.weight(1f), color = Neon.Red, onClick = { ctx.uninstallApp(a.pkg) })
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        item {
            SectionTitle("Applis inutilisées (+${UNUSED_DAYS} jours)")
            if (!state.hasUsageAccess) {
                Dim("Autorise l'accès « données d'utilisation » pour connaître la dernière utilisation de chaque appli.")
            } else {
                Dim("Android ne garde pas toujours un historique très long : une appli peut apparaître ici alors qu'elle sert rarement, pas jamais.")
            }
            Spacer(Modifier.height(8.dp))
        }
        if (state.hasUsageAccess && unused.isEmpty()) {
            item { Dim("Rien à signaler.") }
        }
        if (state.hasUsageAccess) {
            items(unused, key = { "u-" + it.pkg }) { a ->
                NeonCard(onClick = { onOpenApp(a.pkg) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(a.pkg, size = 36.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                            Text(a.label, color = Neon.Text, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Dim("Dernière utilisation : ${state.lastUsed[a.pkg]?.let { daysAgo(it) } ?: "inconnue"}")
                        }
                        Text(
                            state.storage[a.pkg]?.let { formatBytes(it.total) } ?: "",
                            color = Neon.Cyan, fontFamily = FontFamily.Monospace, fontSize = 13.sp
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
