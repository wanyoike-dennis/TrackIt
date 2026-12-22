package com.inventsolutions.trackit.ui.screens.profile

import com.inventsolutions.trackit.R
import com.inventsolutions.trackit.ui.components.TrackItIcon
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun BackupRestoreScreen(
    onBack: () -> Unit,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    autoBackupFolder: String?,
    autoBackupEnabled: Boolean,
    autoBackupStatus: String,
    onChooseAutoBackupFolder: () -> Unit,
    onAutoBackupEnabledChanged: (Boolean) -> Unit,
    embedded: Boolean = false
) {
    var showRestoreConfirmation by remember { mutableStateOf(false) }

    Column(
        modifier = (if (embedded) Modifier.fillMaxWidth() else Modifier.fillMaxSize())
            .padding(horizontal = if (embedded) 0.dp else 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!embedded) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    TrackItIcon(R.drawable.ic_lucide_arrow_left, "Back", tint = MaterialTheme.colorScheme.onSurface)
                }
                Column(Modifier.weight(1f)) {
                    Text("Backup & Restore", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Keep your financial data safe", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant) {
            Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("BACKUP STATUS", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                Text(if (autoBackupEnabled) "Automatic backup is on" else "Automatic backup is off",
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(autoBackupStatus, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(if (autoBackupFolder != null) "Destination folder selected" else "No destination folder selected",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TrackItIcon(R.drawable.ic_lucide_download, "Export backup",
                tint = MaterialTheme.colorScheme.primary, size = 24.dp)
            Text("Export backup", modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            Button(onClick = onExportBackup) {
                Text("Export")
            }
        }

        androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TrackItIcon(R.drawable.ic_lucide_upload, "Restore backup",
                tint = MaterialTheme.colorScheme.primary, size = 24.dp)
            Text("Restore backup", modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            OutlinedButton(onClick = { showRestoreConfirmation = true }) {
                Text("Restore")
            }
        }

        androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text("Automatic backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(autoBackupFolder?.let { "Backup folder selected" } ?: "Choose a folder where weekly backups will be saved.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onChooseAutoBackupFolder, modifier = Modifier.fillMaxWidth()) {
                Text(if (autoBackupFolder == null) "Choose backup folder" else "Change backup folder")
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Weekly schedule", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Switch(checked = autoBackupEnabled, onCheckedChange = onAutoBackupEnabledChanged, enabled = autoBackupFolder != null)
            }
            Text("Backups run every 7 days while enabled. Android may delay background runs to save battery.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            "Backup files are not encrypted. Store them securely.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
    }

    if (showRestoreConfirmation) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirmation = false },
            title = { Text("Replace current data?") },
            text = {
                Text(
                    "Restoring replaces all current TrackIt records on this device with the records in the selected backup. Export a backup of your current data first if you may need it."
                )
            },
            confirmButton = {
                Button(onClick = {
                    showRestoreConfirmation = false
                    onRestoreBackup()
                }) { Text("Choose backup") }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirmation = false }) { Text("Cancel") }
            }
        )
    }
}
