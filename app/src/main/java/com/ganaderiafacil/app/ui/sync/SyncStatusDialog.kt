package com.ganaderiafacil.app.ui.sync

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ganaderiafacil.app.domain.model.SyncOverview
import com.ganaderiafacil.app.ui.theme.GanaderiaColors
import com.ganaderiafacil.app.ui.theme.LocalHandsBusySpecs
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun SyncStatusDialog(
    overview: SyncOverview,
    initialSecret: String,
    isSyncing: Boolean,
    statusMessage: String?,
    onSaveConfig: (url: String, secret: String) -> Unit,
    onSyncNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val specs = LocalHandsBusySpecs.current
    var urlInput by remember { mutableStateOf(overview.appsScriptUrl) }
    var secretInput by remember { mutableStateOf(initialSecret) }

    LaunchedEffect(overview.appsScriptUrl, initialSecret) {
        if (urlInput.isBlank() && overview.appsScriptUrl.isNotBlank()) {
            urlInput = overview.appsScriptUrl
        }
        if (secretInput.isBlank() && initialSecret.isNotBlank()) {
            secretInput = initialSecret
        }
    }

    val lastSyncLabel = remember(overview.lastSyncEpochMillis) {
        overview.lastSyncEpochMillis?.let {
            Instant.ofEpochMilli(it)
                .atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
        } ?: "Aún no sincronizado"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(if (overview.hasPendingWork) GanaderiaColors.SyncAmber else GanaderiaColors.SyncGreen)
                )
                Spacer(Modifier.width(10.dp))
                Text("Estado de sincronización", style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Status summary banner
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (overview.hasPendingWork) GanaderiaColors.RentalAmberLight else GanaderiaColors.ProfitGreenBg,
                    border = BorderStroke(1.5.dp, if (overview.hasPendingWork) GanaderiaColors.SyncAmber else GanaderiaColors.SyncGreen)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(
                            text = if (overview.hasPendingWork) {
                                "Hay registros pendientes por subir"
                            } else {
                                "Todo guardado en Google Sheets"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = GanaderiaColors.InkPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "• Registros de texto pendientes (prioridad 1): ${overview.pendingTextCount}",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = null,
                                tint = if (overview.pendingPhotoCount > 0) GanaderiaColors.SyncAmber else GanaderiaColors.SyncGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Fotos pendientes a Drive (prioridad 2): ${overview.pendingPhotoCount}",
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Última sincronización: $lastSyncLabel",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                if (!overview.lastError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = GanaderiaColors.DebtRedBg
                    ) {
                        Text(
                            text = "Último aviso: ${overview.lastError}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GanaderiaColors.DebtRed,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodyLarge,
                        color = GanaderiaColors.SaleBlue,
                        fontWeight = FontWeight.Bold
                    )
                }

                HorizontalDivider()

                Text(
                    text = "Conexión con Google Sheets (Apps Script)",
                    style = MaterialTheme.typography.titleMedium
                )
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("URL de Google Apps Script") },
                    placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = secretInput,
                    onValueChange = { secretInput = it },
                    label = { Text("Clave opcional (API_SECRET)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = { onSaveConfig(urlInput, secretInput) },
                    colors = ButtonDefaults.buttonColors(containerColor = GanaderiaColors.InventorySlate),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = specs.minButtonHeight)
                ) {
                    Icon(Icons.Rounded.CloudDone, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Guardar conexión", style = MaterialTheme.typography.labelLarge)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSyncNow,
                enabled = !isSyncing,
                colors = ButtonDefaults.buttonColors(containerColor = GanaderiaColors.PurchaseGreen),
                modifier = Modifier.heightIn(min = specs.minButtonHeight)
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                } else {
                    Icon(Icons.Rounded.Sync, contentDescription = null)
                }
                Spacer(Modifier.width(6.dp))
                Text("Sincronizar ahora", style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = specs.minButtonHeight)
            ) {
                Text("Cerrar", style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}
