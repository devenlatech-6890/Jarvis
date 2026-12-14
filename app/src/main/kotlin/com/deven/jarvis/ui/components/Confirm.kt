package com.deven.jarvis.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.deven.jarvis.ui.theme.Neon

/** Action en attente de confirmation. */
data class PendingAction(val pkg: String, val label: String, val kind: Kind, val risky: Boolean, val why: String) {
    enum class Kind(val verb: String) { DISABLE("Désactiver"), UNINSTALL("Désinstaller pour moi") }
}

/**
 * Confirmation avant toute action Shizuku. Pour une action risquée, il faut cocher
 * « je comprends » avant que le bouton ne s'active.
 */
@Composable
fun ConfirmActionDialog(action: PendingAction, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    var understood by remember(action) { mutableStateOf(!action.risky) }
    val color = if (action.risky) Neon.Red else Neon.Amber
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Neon.Panel,
        title = {
            Text("${action.kind.verb} ${action.label} ?", color = color, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
        },
        text = {
            Column {
                Text(
                    if (action.kind == PendingAction.Kind.DISABLE)
                        "L'appli ne pourra plus démarrer ni tourner en fond. Réversible à tout moment depuis Nettoyage → Historique."
                    else
                        "L'appli est retirée pour ton utilisateur, mais reste dans le système : restaurable depuis Nettoyage → Historique, ou par une réinitialisation d'usine.",
                    color = Neon.Text
                )
                if (action.why.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(action.why, color = Neon.Dim)
                }
                if (action.risky) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.clickable { understood = !understood },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = understood,
                            onCheckedChange = { understood = it },
                            colors = CheckboxDefaults.colors(checkedColor = Neon.Red)
                        )
                        Text(
                            "Je comprends que ça peut casser des fonctions du téléphone.",
                            color = Neon.Red,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = understood) {
                Text(action.kind.verb.uppercase(), color = if (understood) color else Neon.Dim, fontFamily = FontFamily.Monospace)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("ANNULER", color = Neon.Cyan, fontFamily = FontFamily.Monospace)
            }
        }
    )
}
