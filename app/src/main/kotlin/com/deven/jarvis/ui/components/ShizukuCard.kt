package com.deven.jarvis.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deven.jarvis.data.ShizukuState
import com.deven.jarvis.ui.openShizuku
import com.deven.jarvis.ui.theme.Neon

/** État de Shizuku + ce qu'il faut faire pour l'activer. */
@Composable
fun ShizukuCard(state: ShizukuState, onRequest: () -> Unit) {
    val ctx = LocalContext.current
    val color = when (state) {
        ShizukuState.READY -> Neon.Green
        ShizukuState.NO_PERMISSION -> Neon.Amber
        else -> Neon.Magenta
    }
    NeonCard(accent = color) {
        Text("SHIZUKU : ${state.label.uppercase()}", color = color, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        when (state) {
            ShizukuState.READY -> Dim("Jarvis peut désactiver le bloatware et vider les caches. Shizuku s'arrête à chaque redémarrage du téléphone : relance-le depuis son appli.")
            ShizukuState.NO_PERMISSION -> {
                Dim("Shizuku tourne. Autorise Jarvis à l'utiliser.")
                Spacer(Modifier.height(10.dp))
                NeonButton("AUTORISER JARVIS", Modifier.fillMaxWidth(), color = Neon.Amber, onClick = onRequest)
            }
            ShizukuState.DENIED -> {
                Dim("Tu as refusé l'autorisation. Ouvre Shizuku → Applications autorisées, et active Jarvis.")
                Spacer(Modifier.height(10.dp))
                NeonButton("OUVRIR SHIZUKU", Modifier.fillMaxWidth(), color = Neon.Magenta, onClick = { ctx.openShizuku() })
            }
            ShizukuState.NOT_RUNNING -> {
                Dim("Pour activer : 1) installe Shizuku (Play Store), 2) active les Options pour les développeurs puis le Débogage sans fil, 3) dans Shizuku, « Démarrer via le débogage sans fil » (appairage la première fois). Il faut le relancer après chaque redémarrage.")
                Spacer(Modifier.height(10.dp))
                NeonButton("OUVRIR / INSTALLER SHIZUKU", Modifier.fillMaxWidth(), color = Neon.Magenta, onClick = { ctx.openShizuku() })
            }
        }
    }
}
