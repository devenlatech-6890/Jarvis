package com.deven.jarvis.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deven.jarvis.UiState
import com.deven.jarvis.data.AppReport
import com.deven.jarvis.data.AppScanner
import com.deven.jarvis.data.BloatList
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
import com.deven.jarvis.ui.theme.levelColor

@Composable
fun AppDetailScreen(
    report: AppReport,
    state: UiState,
    onBack: () -> Unit,
    onToggleTrust: () -> Unit,
    actions: com.deven.jarvis.ui.ShizukuActions
) {
    val ctx = LocalContext.current
    val a = report.app
    val color = levelColor(report.level)
    val storage = state.storage[a.pkg]
    val traffic = state.net[com.deven.jarvis.data.NetPeriod.MONTH]?.get(a.uid)
    val bloat = BloatList.find(a.pkg)
    var pending by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<com.deven.jarvis.ui.components.PendingAction?>(null) }
    pending?.let { p ->
        com.deven.jarvis.ui.components.ConfirmActionDialog(
            action = p,
            onConfirm = {
                if (p.kind == com.deven.jarvis.ui.components.PendingAction.Kind.DISABLE) actions.disable(p.pkg) else actions.uninstall(p.pkg)
                pending = null
            },
            onDismiss = { pending = null }
        )
    }
    val shizukuReady = state.shizuku == com.deven.jarvis.data.ShizukuState.READY

    LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour", tint = Neon.Cyan)
                }
                AppIcon(a.pkg, size = 48.dp)
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(a.label, color = Neon.Text, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Dim("${a.pkg} · v${a.versionName}")
                }
            }
            Spacer(Modifier.height(12.dp))
            NeonCard(accent = color) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("RISQUE", color = Neon.Dim, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                        Text(report.level.label, color = color, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                    }
                    Text("${report.score}/100", color = color, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 26.sp)
                }
            }
        }

        item { SectionTitle("Pourquoi ce score") }
        if (report.reasons.isEmpty()) {
            item { Dim("Aucun signal inquiétant pour cette appli.") }
        }
        report.reasons.forEach { r ->
            item {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                    Text("+${r.points}", color = Neon.Amber, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(end = 10.dp), fontSize = 13.sp)
                    Text(r.text, color = Neon.Text, fontSize = 14.sp)
                }
            }
        }

        item { SectionTitle("Réputation VirusTotal") }
        item {
            val vt = report.vt
            NeonCard(accent = Neon.Cyan) {
                when {
                    vt == null -> Dim("Pas encore analysée (clé API manquante ou file d'attente en cours).")
                    !vt.known -> Dim("Inconnue de VirusTotal : normal pour une appli rare ou récente. Ce n'est pas un signal de danger en soi.")
                    else -> {
                        Text(
                            "${vt.malicious} malveillant · ${vt.suspicious} suspect · ${vt.harmless + vt.undetected} sain",
                            color = if (vt.malicious > 0) Neon.Red else Neon.Green,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp
                        )
                        Dim("Vérifié ${daysAgo(vt.checkedAt)}")
                    }
                }
            }
        }

        item { SectionTitle("Traqueurs") }
        item {
            NeonCard(accent = Neon.Magenta) {
                val t = report.trackers
                when {
                    t == null -> Dim("Analyse du code en attente.")
                    t.isEmpty() -> Dim("Aucun traqueur connu détecté (une appli très obfusquée peut en cacher).")
                    else -> t.forEach { Text("• $it", color = Neon.Magenta, fontSize = 14.sp) }
                }
            }
        }

        item { SectionTitle("Accès spéciaux") }
        item {
            val s = a.special
            val items = buildList {
                if (s.accessibility) add("Service d'accessibilité" to true)
                if (s.deviceAdmin) add("Administrateur de l'appareil" to true)
                if (s.overlay) add("Affichage par-dessus les autres applis" to true)
                if (s.notificationListener) add("Lecture des notifications" to true)
                if (s.installUnknown) add("Installation d'autres APK" to false)
                if (s.allFiles) add("Accès à tous les fichiers" to false)
                if (s.usageAccess) add("Accès aux statistiques d'usage" to false)
            }
            NeonCard(accent = Neon.Amber) {
                if (items.isEmpty()) Dim("Aucun accès spécial accordé.")
                items.forEach { (txt, hot) ->
                    Text("• $txt", color = if (hot) Neon.Red else Neon.Amber, fontSize = 14.sp)
                }
            }
        }

        item { SectionTitle("Permissions sensibles accordées") }
        item {
            NeonCard {
                if (a.grantedSensitive.isEmpty()) Dim("Aucune permission sensible accordée.")
                a.grantedSensitive.forEach { Text("• ${AppScanner.SENSITIVE[it] ?: it}", color = Neon.Text, fontSize = 14.sp) }
                Dim("${a.declaredPermCount} permission(s) déclarées au total.")
            }
        }

        item { SectionTitle("Infos") }
        item {
            NeonCard {
                InfoLine("Source", a.installerLabel)
                InfoLine("Installée", daysAgo(a.firstInstall))
                InfoLine("Mise à jour", daysAgo(a.lastUpdate))
                InfoLine("Dernière utilisation", state.lastUsed[a.pkg]?.let { daysAgo(it) } ?: "inconnue")
                InfoLine("Cible Android", "SDK ${a.targetSdk}")
                InfoLine("Type", if (a.isSystem && !a.isUpdatedSystem) "Système" else if (a.isSystem) "Système (mise à jour)" else "Utilisateur")
                if (storage != null) {
                    InfoLine("Stockage", "${formatBytes(storage.total)} (cache ${formatBytes(storage.cacheBytes)})")
                }
                if (traffic != null) {
                    InfoLine("Données 30 j", "Wi-Fi ${formatBytes(traffic.wifi)} · Mobile ${formatBytes(traffic.mobile)}")
                }
            }
        }

        if (bloat != null) {
            item { SectionTitle("Bloatware connu") }
            item {
                NeonCard(accent = Neon.Amber) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(bloat.name, color = Neon.Text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        NeonChip(bloat.level.label, Neon.Amber)
                    }
                    Dim(bloat.why)
                }
            }
        }

        item {
            val inList = state.trusted.containsKey(a.pkg)
            SectionTitle("Liste blanche")
            NeonCard(accent = if (report.trusted) Neon.Green else if (inList) Neon.Amber else Neon.Dim) {
                Dim(
                    when {
                        report.trusted -> "De confiance : signature identique à celle que tu as approuvée, signaux ignorés."
                        inList -> "Dans ta liste blanche, mais confiance SUSPENDUE (voir « Pourquoi ce score »)."
                        else -> "Si tu connais cette appli, marque-la de confiance pour ignorer ses signaux. La confiance saute si sa signature change ou si VirusTotal la signale."
                    }
                )
                Dim("Signature : " + (a.signerSha256?.take(24)?.chunked(4)?.joinToString(":") ?: "illisible"))
                Spacer(Modifier.height(10.dp))
                if (a.signerSha256 != null || inList) {
                    NeonButton(
                        if (inList) "RETIRER DE LA LISTE BLANCHE" else "MARQUER DE CONFIANCE",
                        Modifier.fillMaxWidth(),
                        color = if (inList) Neon.Amber else Neon.Green,
                        onClick = onToggleTrust
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NeonButton("PARAMÈTRES DE L'APPLI", Modifier.weight(1f), onClick = { ctx.openAppInfo(a.pkg) })
                if (!a.isSystem) NeonButton("DÉSINSTALLER", Modifier.weight(1f), color = Neon.Red, onClick = { ctx.uninstallApp(a.pkg) })
            }
            if (shizukuReady) {
                Spacer(Modifier.height(10.dp))
                when {
                    !a.enabled -> NeonButton("RÉACTIVER (SHIZUKU)", Modifier.fillMaxWidth(), color = Neon.Green, onClick = { actions.restore(a.pkg) })
                    actions.isProtected(a.pkg) -> Dim("Appli protégée : Jarvis refuse de la désactiver, le téléphone pourrait ne plus fonctionner.")
                    else -> NeonButton("DÉSACTIVER (SHIZUKU)", Modifier.fillMaxWidth(), color = Neon.Amber, onClick = {
                        pending = com.deven.jarvis.ui.components.PendingAction(
                            a.pkg, a.label, com.deven.jarvis.ui.components.PendingAction.Kind.DISABLE,
                            risky = a.isSystem && (bloat == null || bloat.level != com.deven.jarvis.data.BloatLevel.SAFE),
                            why = bloat?.why ?: if (a.isSystem) "Appli système hors de la liste connue : vérifie à quoi elle sert avant." else ""
                        )
                    })
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun InfoLine(k: String, v: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(k, color = Neon.Dim, fontSize = 13.sp, modifier = Modifier.weight(0.45f))
        Text(v, color = Neon.Text, fontSize = 13.sp, modifier = Modifier.weight(0.55f))
    }
}
