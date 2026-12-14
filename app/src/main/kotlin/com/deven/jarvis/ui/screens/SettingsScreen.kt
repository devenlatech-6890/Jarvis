package com.deven.jarvis.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deven.jarvis.UiState
import com.deven.jarvis.data.Prefs
import com.deven.jarvis.ui.components.Dim
import com.deven.jarvis.ui.components.NeonButton
import com.deven.jarvis.ui.components.NeonCard
import com.deven.jarvis.ui.components.NeonChip
import com.deven.jarvis.ui.components.SectionTitle
import com.deven.jarvis.ui.openAccessibilitySettings
import com.deven.jarvis.ui.openUsageAccessSettings
import com.deven.jarvis.ui.theme.Neon

@Composable
fun SettingsScreen(
    state: UiState,
    prefs: Prefs,
    onBack: () -> Unit,
    onSaveKey: (String) -> Unit,
    onScanSystem: (Boolean) -> Unit,
    onRescanTrackers: () -> Unit,
    onAutoScan: (Boolean) -> Unit,
    onWeekly: (Boolean) -> Unit,
    onUnused: (Boolean) -> Unit,
    onRequestNotif: () -> Unit,
    onTestNotif: () -> Unit,
    onTestScan: () -> Unit,
    onTestWeekly: () -> Unit,
    onUntrust: (String) -> Unit
) {
    val ctx = LocalContext.current
    var key by remember { mutableStateOf(prefs.vtKey) }
    var scanSystem by remember { mutableStateOf(prefs.scanSystemApps) }
    var autoScan by remember { mutableStateOf(prefs.autoScan) }
    var weekly by remember { mutableStateOf(prefs.weeklyReport) }
    var unusedReminder by remember { mutableStateOf(prefs.unusedReminder) }

    LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour", tint = Neon.Cyan)
                }
                Text("RÉGLAGES", color = Neon.Cyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        }

        item {
            SectionTitle("VirusTotal")
            NeonCard {
                Dim("Crée un compte gratuit sur virustotal.com, copie ta clé API (profil → API key) et colle-la ici. Seul le hash SHA-256 de chaque APK est envoyé, jamais le fichier. Limite gratuite : 4 requêtes/minute, 500/jour, usage non commercial.")
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    placeholder = { Text("Clé API", color = Neon.Dim) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Neon.Cyan,
                        unfocusedBorderColor = Neon.Cyan.copy(alpha = 0.35f),
                        focusedTextColor = Neon.Text,
                        unfocusedTextColor = Neon.Text,
                        cursorColor = Neon.Cyan
                    )
                )
                Spacer(Modifier.height(10.dp))
                NeonButton("ENREGISTRER ET ANALYSER", Modifier.fillMaxWidth(), onClick = { onSaveKey(key) })
                Spacer(Modifier.height(6.dp))
                Dim("Requêtes utilisées aujourd'hui : ${prefs.vtUsedToday()} / 500")
                state.vtMessage?.let { Dim(it) }
            }
        }

        item {
            SectionTitle("Analyse")
            NeonCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Inclure les applis système", color = Neon.Text, fontWeight = FontWeight.SemiBold)
                        Dim("Traqueurs et VirusTotal sur les applis préinstallées aussi. Beaucoup plus long (VirusTotal : plusieurs heures à cause du quota).")
                    }
                    Switch(
                        checked = scanSystem,
                        onCheckedChange = { scanSystem = it; onScanSystem(it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = Neon.Cyan, checkedThumbColor = Neon.Bg)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Dim("Base de traqueurs : ${state.trackerDb.ifBlank { "chargement…" }}")
                Spacer(Modifier.height(8.dp))
                NeonButton("RETÉLÉCHARGER LA BASE ET RESCANNER", Modifier.fillMaxWidth(), color = Neon.Magenta, onClick = onRescanTrackers)
            }
        }

        item {
            SectionTitle("Liste blanche")
            NeonCard(accent = Neon.Green) {
                if (state.trusted.isEmpty()) {
                    Dim("Aucune appli. Ouvre la fiche d'une appli et touche « Marquer de confiance ».")
                }
                state.trusted.keys.sortedBy { k -> state.apps.firstOrNull { it.pkg == k }?.label ?: k }.forEach { pkg ->
                    val label = state.apps.firstOrNull { it.pkg == pkg }?.label ?: "$pkg (désinstallée)"
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = Neon.Text, modifier = Modifier.weight(1f), maxLines = 1)
                        NeonChip("RETIRER", Neon.Amber, onClick = { onUntrust(pkg) })
                    }
                }
            }
        }

        item {
            SectionTitle("Accès Android")
            NeonCard(accent = if (state.hasUsageAccess) Neon.Green else Neon.Amber) {
                Text(
                    if (state.hasUsageAccess) "Données d'utilisation : ACCORDÉ" else "Données d'utilisation : NON ACCORDÉ",
                    color = if (state.hasUsageAccess) Neon.Green else Neon.Amber,
                    fontFamily = FontFamily.Monospace, fontSize = 13.sp
                )
                Dim("Nécessaire pour le réseau par appli, le stockage et la dernière utilisation.")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NeonButton("DONNÉES D'USAGE", Modifier.weight(1f), onClick = { ctx.openUsageAccessSettings() })
                    NeonButton("ACCESSIBILITÉ", Modifier.weight(1f), onClick = { ctx.openAccessibilitySettings() })
                }
            }
        }

        item {
            SectionTitle("Automatisation")
            NeonCard(accent = if (state.notificationsOn) Neon.Green else Neon.Amber) {
                Text(
                    if (state.notificationsOn) "Notifications : ACTIVÉES" else "Notifications : DÉSACTIVÉES",
                    color = if (state.notificationsOn) Neon.Green else Neon.Amber,
                    fontFamily = FontFamily.Monospace, fontSize = 13.sp
                )
                if (!state.notificationsOn) {
                    Dim("Sans notifications, Jarvis ne peut pas te prévenir. Autorise-les pour que l'automatisation serve à quelque chose.")
                    Spacer(Modifier.height(8.dp))
                    NeonButton("AUTORISER LES NOTIFICATIONS", Modifier.fillMaxWidth(), color = Neon.Amber, onClick = onRequestNotif)
                }
                Spacer(Modifier.height(12.dp))
                SwitchRow(
                    "Scan des nouvelles applis",
                    "Toutes les ~15 min, Jarvis repère les applis installées ou mises à jour, les analyse et te prévient si l'une est risquée ou le devient (ex. accessibilité activée).",
                    autoScan
                ) { autoScan = it; onAutoScan(it) }
                SwitchRow(
                    "Rapport hebdomadaire",
                    "Chaque dimanche vers 10 h : indice de sécurité, nouvelles applis, suspectes, réseau et stockage de la semaine.",
                    weekly
                ) { weekly = it; onWeekly(it) }
                SwitchRow(
                    "Rappel d'applis inutilisées",
                    "Te prévient (au plus tous les 14 jours) quand 3 applis ou plus ne servent plus depuis 60 jours. Nécessite l'accès aux données d'utilisation.",
                    unusedReminder
                ) { unusedReminder = it; onUnused(it) }
                Spacer(Modifier.height(10.dp))
                Dim("Android regroupe les tâches de fond pour économiser la batterie : un scan peut arriver avec quelques minutes de retard.")
                Spacer(Modifier.height(10.dp))
                NeonButton("TESTER UNE NOTIFICATION", Modifier.fillMaxWidth(), onClick = onTestNotif)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NeonButton("SCAN MAINTENANT", Modifier.weight(1f), color = Neon.Magenta, onClick = onTestScan)
                    NeonButton("RAPPORT MAINTENANT", Modifier.weight(1f), color = Neon.Magenta, onClick = onTestWeekly)
                }
            }
        }

        item {
            SectionTitle("À venir")
            NeonCard(accent = Neon.Magenta) {
                Dim("V3 : Shizuku pour désactiver le bloatware et vider les caches.")
                Dim("V4 : VPN local pour voir les domaines contactés par appli et bloquer les traqueurs.")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SwitchRow(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = Neon.Text, fontWeight = FontWeight.SemiBold)
            Dim(desc)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Neon.Cyan, checkedThumbColor = Neon.Bg)
        )
    }
}
