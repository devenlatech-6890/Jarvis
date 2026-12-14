package com.deven.jarvis.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deven.jarvis.UiState
import com.deven.jarvis.data.AppReport
import com.deven.jarvis.data.RiskLevel
import com.deven.jarvis.data.realTrackers
import com.deven.jarvis.ui.components.AppIcon
import com.deven.jarvis.ui.components.Dim
import com.deven.jarvis.ui.components.NeonCard
import com.deven.jarvis.ui.components.NeonChip
import com.deven.jarvis.ui.theme.Neon
import com.deven.jarvis.ui.theme.levelColor

private val FILTERS = listOf("Toutes", "Mes applis", "Système", "À risque", "Traqueurs", "Hors Play Store")

@Composable
fun AppRow(r: AppReport, onClick: () -> Unit) {
    val color = levelColor(r.level)
    NeonCard(accent = color, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(r.app.pkg)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(r.app.label, color = Neon.Text, fontWeight = FontWeight.SemiBold, maxLines = 1)
                val trackers = r.trackers?.realTrackers()?.size
                Dim(
                    buildString {
                        append(r.app.installerLabel)
                        if (trackers != null && trackers > 0) append(" · $trackers traqueur(s)")
                        if (r.vt != null && r.vt.malicious > 0) append(" · VT ${r.vt.malicious}!")
                    }
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${r.score}", color = color, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                NeonChip(r.level.label, color)
            }
        }
    }
}

@Composable
fun AppsScreen(state: UiState, onOpenApp: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(0) }

    val list = remember(state.reports, query, filter) {
        state.reports.filter { r ->
            val a = r.app
            val matchQ = query.isBlank() || a.label.contains(query, true) || a.pkg.contains(query, true)
            val matchF = when (filter) {
                1 -> !a.isSystem
                2 -> a.isSystem && !a.isUpdatedSystem
                3 -> r.level == RiskLevel.SUSPECT || r.level == RiskLevel.DANGER || r.level == RiskLevel.SURVEILLER
                4 -> (r.trackers?.realTrackers()?.isNotEmpty() == true)
                5 -> !a.fromPlayStore && !a.isSystem
                else -> true
            }
            matchQ && matchF
        }.sortedByDescending { it.score }
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Rechercher une appli…", color = Neon.Dim) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = Neon.Cyan) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Neon.Cyan,
                unfocusedBorderColor = Neon.Cyan.copy(alpha = 0.35f),
                focusedTextColor = Neon.Text,
                unfocusedTextColor = Neon.Text,
                cursorColor = Neon.Cyan
            )
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(FILTERS.size) { i ->
                NeonChip(FILTERS[i], if (i == filter) Neon.Cyan else Neon.Dim, filled = i == filter, onClick = { filter = i })
            }
        }
        Spacer(Modifier.height(6.dp))
        Dim("${list.size} application(s)")
        Spacer(Modifier.height(6.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(list, key = { it.app.pkg }) { r -> AppRow(r) { onOpenApp(r.app.pkg) } }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
