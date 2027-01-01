package com.ganaderiafacil.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ganaderiafacil.app.domain.model.DailySummary
import com.ganaderiafacil.app.domain.model.LastEditableRecord
import com.ganaderiafacil.app.domain.model.RecordKind
import com.ganaderiafacil.app.ui.components.formatDateHuman
import com.ganaderiafacil.app.ui.components.formatMoney
import com.ganaderiafacil.app.ui.sync.SyncStatusDialog
import com.ganaderiafacil.app.ui.theme.GanaderiaColors
import com.ganaderiafacil.app.ui.theme.LocalHandsBusySpecs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenPurchase: () -> Unit,
    onOpenSale: () -> Unit,
    onOpenRental: () -> Unit,
    onOpenInventory: () -> Unit,
    onEditLastRecord: (LastEditableRecord) -> Unit
) {
    val specs = LocalHandsBusySpecs.current
    val handsBusy by viewModel.handsBusyMode.collectAsStateWithLifecycle()
    val summary by viewModel.dailySummary.collectAsStateWithLifecycle()
    val syncOverview by viewModel.syncOverview.collectAsStateWithLifecycle()
    val lastRecord by viewModel.lastEditableRecord.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val syncMessage by viewModel.syncMessage.collectAsStateWithLifecycle()
    val syncSecret by viewModel.syncSecret.collectAsStateWithLifecycle()

    var menuExpanded by remember { mutableStateOf(false) }
    var showSyncDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = GanaderiaColors.SurfaceBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.White,
                    titleContentColor = GanaderiaColors.InkPrimary
                ),
                title = {
                    Column {
                        Text(
                            text = "Ganadería Fácil",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = formatDateHuman(summary.dateIso),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                },
                actions = {
                    // Sync status indicator (Green dot = all saved; Amber dot = pending upload)
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (syncOverview.hasPendingWork) GanaderiaColors.RentalAmberLight else GanaderiaColors.ProfitGreenBg,
                        border = BorderStroke(
                            1.5.dp,
                            if (syncOverview.hasPendingWork) GanaderiaColors.SyncAmber else GanaderiaColors.SyncGreen
                        ),
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .clickable { showSyncDialog = true }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (syncOverview.hasPendingWork) GanaderiaColors.SyncAmber else GanaderiaColors.SyncGreen
                                    )
                            )
                            if (syncOverview.pendingPhotoCount > 0) {
                                Spacer(Modifier.width(5.dp))
                                Icon(
                                    imageVector = Icons.Rounded.CameraAlt,
                                    contentDescription = "Fotos pendientes",
                                    tint = GanaderiaColors.SyncAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (syncOverview.hasPendingWork) "Pendiente" else "Guardado",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = GanaderiaColors.InkPrimary
                            )
                        }
                    }

                    // Three-dot menu (⋮)
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Más opciones",
                                tint = GanaderiaColors.InkPrimary,
                                modifier = Modifier.size(30.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            modifier = Modifier.width(290.dp)
                        ) {
                            // 1. Modo manos ocupadas (hidden outside this ⋮ menu)
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                "Modo manos ocupadas",
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                if (handsBusy) "Botones grandes y avisos" else "Vista normal",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Switch(
                                            checked = handsBusy,
                                            onCheckedChange = { viewModel.toggleHandsBusyMode(it) }
                                        )
                                    }
                                },
                                onClick = { viewModel.toggleHandsBusyMode(!handsBusy) }
                            )

                            HorizontalDivider()

                            // 2. Corregir último registro (same ID upsert)
                            val lastLabel = when (lastRecord?.kind) {
                                RecordKind.PURCHASE -> "Última compra (${lastRecord?.recordId})"
                                RecordKind.SALE -> "Última venta (${lastRecord?.recordId})"
                                RecordKind.RENTAL -> "Última renta (${lastRecord?.recordId})"
                                null -> "Aún no hay registros"
                            }
                            DropdownMenuItem(
                                enabled = lastRecord != null,
                                leadingIcon = {
                                    Icon(Icons.Rounded.Edit, contentDescription = null)
                                },
                                text = {
                                    Column {
                                        Text(
                                            "Corregir último registro",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(lastLabel, style = MaterialTheme.typography.bodyMedium)
                                    }
                                },
                                onClick = {
                                    menuExpanded = false
                                    lastRecord?.let { onEditLastRecord(it) }
                                }
                            )

                            HorizontalDivider()

                            // 3. Estado de sincronización y fotos pendientes
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(Icons.Rounded.CloudSync, contentDescription = null)
                                },
                                text = {
                                    Column {
                                        Text(
                                            "Estado de sincronización y fotos",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "Texto: ${syncOverview.pendingTextCount} • Fotos: ${syncOverview.pendingPhotoCount}",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                },
                                onClick = {
                                    menuExpanded = false
                                    showSyncDialog = true
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(specs.sectionSpacing)
        ) {
            // ONLY 4 LARGE HIGH-CONTRAST ACTION BUTTONS
            HomeActionButton(
                title = "Compra",
                subtitle = "Registrar ganado comprado",
                icon = Icons.Rounded.AddShoppingCart,
                containerColor = GanaderiaColors.PurchaseGreen,
                onClick = onOpenPurchase
            )

            HomeActionButton(
                title = "Venta",
                subtitle = "Vender animales de corral o tránsito",
                icon = Icons.Rounded.Sell,
                containerColor = GanaderiaColors.SaleBlue,
                onClick = onOpenSale
            )

            HomeActionButton(
                title = "Renta",
                subtitle = "Renta para evento o venta en evento",
                icon = Icons.Rounded.EventAvailable,
                containerColor = GanaderiaColors.RentalAmber,
                onClick = onOpenRental
            )

            HomeActionButton(
                title = "Ganado / Información",
                subtitle = "Corrales, vendidos y rentas",
                icon = Icons.Rounded.Inventory2,
                containerColor = GanaderiaColors.InventorySlate,
                onClick = onOpenInventory
            )

            Spacer(Modifier.height(2.dp))

            // Daily Closing Card ("Tarjeta de cierre del día")
            DailyClosingCard(summary = summary)
        }
    }

    if (showSyncDialog) {
        SyncStatusDialog(
            overview = syncOverview,
            initialSecret = syncSecret,
            isSyncing = isSyncing,
            statusMessage = syncMessage,
            onSaveConfig = { url, secret -> viewModel.saveSyncConfig(url, secret) },
            onSyncNow = { viewModel.syncNow() },
            onDismiss = {
                viewModel.clearSyncMessage()
                showSyncDialog = false
            }
        )
    }
}

@Composable
private fun HomeActionButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    onClick: () -> Unit
) {
    val specs = LocalHandsBusySpecs.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = if (specs.isHandsBusy) BorderStroke(3.dp, Color.Black) else null,
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = specs.homeButtonHeight)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.18f),
                modifier = Modifier.size(if (specs.isHandsBusy) 64.dp else 54.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(if (specs.isHandsBusy) 38.dp else 32.dp)
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
private fun DailyClosingCard(summary: DailySummary) {
    val specs = LocalHandsBusySpecs.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(specs.borderWidth, specs.borderColor),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(specs.cardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Cierre del día",
                style = MaterialTheme.typography.titleLarge,
                color = GanaderiaColors.InkPrimary
            )
            HorizontalDivider()

            SummaryLine(
                label = "Compraste ${summary.purchasedCount}",
                detail = if (summary.purchasedPendingToPay > 0) {
                    "faltan ${formatMoney(summary.purchasedPendingToPay)}"
                } else {
                    "todo pagado"
                },
                detailColor = if (summary.purchasedPendingToPay > 0) GanaderiaColors.DebtRed else GanaderiaColors.ProfitGreen
            )

            SummaryLine(
                label = "Vendiste ${summary.soldCount}",
                detail = if (summary.soldPendingToCollect > 0) {
                    "te deben ${formatMoney(summary.soldPendingToCollect)}"
                } else {
                    "todo cobrado"
                },
                detailColor = if (summary.soldPendingToCollect > 0) GanaderiaColors.RentalAmber else GanaderiaColors.ProfitGreen
            )

            SummaryLine(
                label = "Rentaste ${summary.rentedCount}",
                detail = if (summary.rentedCount == 1) "1 animal hoy" else "${summary.rentedCount} animales hoy",
                detailColor = GanaderiaColors.InkSecondary
            )
        }
    }
}

@Composable
private fun SummaryLine(
    label: String,
    detail: String,
    detailColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = GanaderiaColors.InkPrimary
        )
        Text(
            text = "($detail)",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = detailColor
        )
    }
}
