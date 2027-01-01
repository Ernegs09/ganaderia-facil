package com.ganaderiafacil.app.ui.inventory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ganaderiafacil.app.data.local.entity.AnimalEntity
import com.ganaderiafacil.app.data.local.entity.CorralEntity
import com.ganaderiafacil.app.data.repository.RentalWithAnimal
import com.ganaderiafacil.app.domain.calc.LivestockCalculator
import com.ganaderiafacil.app.domain.model.AnimalStatus
import com.ganaderiafacil.app.domain.model.PricingMode
import com.ganaderiafacil.app.ui.components.AnimalThumbnail
import com.ganaderiafacil.app.ui.components.SafetyConfirmDialog
import com.ganaderiafacil.app.ui.components.formatMoney
import com.ganaderiafacil.app.ui.components.formatSignedMoney
import com.ganaderiafacil.app.ui.theme.GanaderiaColors
import com.ganaderiafacil.app.ui.theme.LocalHandsBusySpecs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen(
    viewModel: InventoryViewModel,
    onBack: () -> Unit
) {
    val specs = LocalHandsBusySpecs.current
    val corrals by viewModel.corrals.collectAsStateWithLifecycle()
    val activeAnimals by viewModel.activeAnimals.collectAsStateWithLifecycle()
    val soldAnimals by viewModel.soldAnimals.collectAsStateWithLifecycle()
    val rentals by viewModel.rentals.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0=En corral, 1=Vendidos, 2=Rentas
    var showCreateCorralDialog by remember { mutableStateOf(false) }
    var corralToRename by remember { mutableStateOf<CorralEntity?>(null) }
    var corralToDelete by remember { mutableStateOf<CorralEntity?>(null) }
    var animalToMove by remember { mutableStateOf<AnimalEntity?>(null) }
    var pendingMoveConfirm by remember { mutableStateOf<Pair<AnimalEntity, CorralEntity?>?>(null) }

    Scaffold(
        containerColor = GanaderiaColors.SurfaceBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = GanaderiaColors.InventorySlate,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Volver",
                            modifier = Modifier.size(30.dp)
                        )
                    }
                },
                title = {
                    Text(
                        text = "Ganado / Información",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // High-contrast 3-tab selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InventoryTabButton(
                    label = "En corral (${activeAnimals.size})",
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.weight(1f)
                )
                InventoryTabButton(
                    label = "Vendidos (${soldAnimals.size})",
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.weight(1f)
                )
                InventoryTabButton(
                    label = "Rentas (${rentals.size})",
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    modifier = Modifier.weight(1f)
                )
            }

            when (selectedTab) {
                0 -> ActiveCorralsTab(
                    todayIso = viewModel.todayIso,
                    corrals = corrals,
                    activeAnimals = activeAnimals,
                    onAddCorral = { showCreateCorralDialog = true },
                    onRenameCorral = { corralToRename = it },
                    onDeleteCorral = { corralToDelete = it },
                    onMoveAnimalClick = { animalToMove = it }
                )

                1 -> SoldHistoryTab(soldAnimals = soldAnimals)

                2 -> RentalsHistoryTab(rentals = rentals)
            }
        }
    }

    // Create Corral Dialog
    if (showCreateCorralDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateCorralDialog = false },
            title = { Text("Agregar corral", style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre del corral") },
                    placeholder = { Text("Ej. Corral 3, Corral chico") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createCorral(name)
                        showCreateCorralDialog = false
                    },
                    enabled = name.isNotBlank()
                ) { Text("Agregar") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateCorralDialog = false }) { Text("Cancelar") }
            }
        )
    }

    // Rename Corral Dialog
    corralToRename?.let { corral ->
        var newName by remember(corral.id) { mutableStateOf(corral.name) }
        AlertDialog(
            onDismissRequest = { corralToRename = null },
            title = { Text("Renombrar corral", style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Nuevo nombre") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.renameCorral(corral.id, newName)
                        corralToRename = null
                    },
                    enabled = newName.isNotBlank()
                ) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { corralToRename = null }) { Text("Cancelar") }
            }
        )
    }

    // Delete Corral Confirmation
    corralToDelete?.let { corral ->
        SafetyConfirmDialog(
            title = "Quitar corral \"${corral.name}\"",
            message = "Si hay animales en este corral, pasarán a \"En tránsito / Sin corral\" sin borrarse. ¿Deseas quitar este bloque?",
            confirmText = "Sí, quitar",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteCorral(corral.id)
                corralToDelete = null
            },
            onDismiss = { corralToDelete = null }
        )
    }

    // Move Animal to Corral Picker
    animalToMove?.let { animal ->
        AlertDialog(
            onDismissRequest = { animalToMove = null },
            title = { Text("Cambiar de corral", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Elige el nuevo destino para ${animal.earTag.ifBlank { animal.sex.label }}:",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    corrals.forEach { target ->
                        Button(
                            onClick = {
                                if (specs.isHandsBusy) {
                                    pendingMoveConfirm = animal to target
                                } else {
                                    viewModel.moveAnimalToCorral(animal.id, target.id)
                                }
                                animalToMove = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GanaderiaColors.PurchaseGreen),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = specs.minButtonHeight)
                        ) {
                            Text(target.name, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            if (specs.isHandsBusy) {
                                pendingMoveConfirm = animal to null
                            } else {
                                viewModel.moveAnimalToCorral(animal.id, null)
                            }
                            animalToMove = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = specs.minButtonHeight)
                    ) {
                        Text("En tránsito / Sin corral", style = MaterialTheme.typography.labelLarge)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { animalToMove = null }) { Text("Cancelar") }
            }
        )
    }

    // Extra safety confirmation for changing corral in Hands-Busy mode
    pendingMoveConfirm?.let { (animal, targetCorral) ->
        val destLabel = targetCorral?.name ?: "En tránsito / Sin corral"
        SafetyConfirmDialog(
            title = "Confirmar cambio de corral",
            message = "¿Mover ${animal.earTag.ifBlank { animal.sex.label }} a \"$destLabel\"?",
            confirmText = "Sí, mover",
            onConfirm = {
                viewModel.moveAnimalToCorral(animal.id, targetCorral?.id)
                pendingMoveConfirm = null
            },
            onDismiss = { pendingMoveConfirm = null }
        )
    }
}

@Composable
private fun InventoryTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val specs = LocalHandsBusySpecs.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) GanaderiaColors.InventorySlate else Color.White,
        border = BorderStroke(specs.borderWidth, if (selected) GanaderiaColors.InventorySlate else specs.borderColor),
        modifier = modifier
            .heightIn(min = specs.minButtonHeight)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) Color.White else GanaderiaColors.InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ActiveCorralsTab(
    todayIso: String,
    corrals: List<CorralEntity>,
    activeAnimals: List<AnimalEntity>,
    onAddCorral: () -> Unit,
    onRenameCorral: (CorralEntity) -> Unit,
    onDeleteCorral: (CorralEntity) -> Unit,
    onMoveAnimalClick: (AnimalEntity) -> Unit
) {
    val specs = LocalHandsBusySpecs.current
    val inTransitAnimals = remember(activeAnimals) {
        activeAnimals.filter { it.status == AnimalStatus.IN_TRANSIT || it.corralId == null }
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            OutlinedButton(
                onClick = onAddCorral,
                border = BorderStroke(specs.borderWidth, GanaderiaColors.PurchaseGreen),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = specs.minButtonHeight)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = GanaderiaColors.PurchaseGreen)
                Spacer(Modifier.width(8.dp))
                Text(
                    "+ Agregar nuevo corral",
                    style = MaterialTheme.typography.titleMedium,
                    color = GanaderiaColors.PurchaseGreen
                )
            }
        }

        // In-transit / direct sale block (allows moving unsold animals into a corral)
        if (inTransitAnimals.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = GanaderiaColors.RentalAmberLight,
                    border = BorderStroke(specs.borderWidth, GanaderiaColors.RentalAmber)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "En tránsito / Sin corral (${inTransitAnimals.size})",
                            style = MaterialTheme.typography.titleLarge,
                            color = GanaderiaColors.RentalAmber
                        )
                        inTransitAnimals.forEach { animal ->
                            ActiveAnimalRow(
                                animal = animal,
                                corralLabel = "En tránsito",
                                todayIso = todayIso,
                                moveButtonText = "Pasar a corral",
                                onMoveClick = { onMoveAnimalClick(animal) }
                            )
                        }
                    }
                }
            }
        }

        // Editable corral blocks
        items(corrals, key = { it.id }) { corral ->
            val corralAnimals = activeAnimals.filter { it.corralId == corral.id && it.status == AnimalStatus.IN_CORRAL }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(specs.borderWidth, specs.borderColor)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${corral.name} (${corralAnimals.size})",
                            style = MaterialTheme.typography.titleLarge,
                            color = GanaderiaColors.PurchaseGreen,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onRenameCorral(corral) }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Renombrar corral")
                        }
                        IconButton(onClick = { onDeleteCorral(corral) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Quitar corral", tint = GanaderiaColors.DebtRed)
                        }
                    }

                    if (corralAnimals.isEmpty()) {
                        Text(
                            text = "Sin animales actualmente.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GanaderiaColors.InkSecondary,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    } else {
                        corralAnimals.forEach { animal ->
                            ActiveAnimalRow(
                                animal = animal,
                                corralLabel = corral.name,
                                todayIso = todayIso,
                                moveButtonText = "Cambiar corral",
                                onMoveClick = { onMoveAnimalClick(animal) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveAnimalRow(
    animal: AnimalEntity,
    corralLabel: String,
    todayIso: String,
    moveButtonText: String,
    onMoveClick: () -> Unit
) {
    val specs = LocalHandsBusySpecs.current
    val days = LivestockCalculator.calculateDaysInCorral(animal.purchaseDate, todayIso)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = GanaderiaColors.SurfaceBg,
        border = BorderStroke(1.dp, GanaderiaColors.BorderNormal)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimalThumbnail(
                localPhotoPath = animal.localPhotoPath,
                photoSyncStatus = animal.photoSyncStatus,
                size = if (specs.isHandsBusy) 74.dp else 62.dp
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = buildString {
                        append(animal.sex.label)
                        if (animal.earTag.isNotBlank()) append(" • Arete ${animal.earTag}")
                    },
                    style = MaterialTheme.typography.titleMedium
                )
                if (animal.identifyingMark.isNotBlank()) {
                    Text(
                        text = "Seña: ${animal.identifyingMark}",
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "$corralLabel • $days día(s) en corral",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = GanaderiaColors.SaleBlue
                )
                Text(
                    text = "Costo: ${formatMoney(animal.purchaseCost)}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            OutlinedButton(
                onClick = onMoveClick,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.heightIn(min = specs.chipMinHeight)
            ) {
                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(moveButtonText, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SoldHistoryTab(soldAnimals: List<AnimalEntity>) {
    val specs = LocalHandsBusySpecs.current
    if (soldAnimals.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                "Aún no hay animales vendidos.",
                style = MaterialTheme.typography.titleMedium,
                color = GanaderiaColors.InkSecondary
            )
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(soldAnimals, key = { it.id }) { animal ->
            val saleDate = animal.saleDate ?: animal.purchaseDate
            val days = LivestockCalculator.calculateDaysInCorral(animal.purchaseDate, saleDate)
            val weightDiff = LivestockCalculator.calculateWeightDifference(
                purchasePricingMode = animal.purchasePricingMode,
                purchaseWeightKg = animal.purchaseWeightKg,
                salePricingMode = animal.salePricingMode ?: PricingMode.LUMP_SUM,
                saleWeightKg = animal.saleWeightKg
            )
            val moneyDiff = LivestockCalculator.calculateMoneyDifference(
                purchaseCost = animal.purchaseCost,
                saleTotal = animal.saleTotal ?: 0.0
            )
            val isEventSale = animal.status == AnimalStatus.SOLD_IN_EVENT

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(specs.borderWidth, specs.borderColor)
            ) {
                Column(
                    modifier = Modifier.padding(specs.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AnimalThumbnail(
                            localPhotoPath = animal.localPhotoPath,
                            photoSyncStatus = animal.photoSyncStatus,
                            size = 64.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = buildString {
                                        append(animal.sex.label)
                                        if (animal.earTag.isNotBlank()) append(" • Arete ${animal.earTag}")
                                    },
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            if (isEventSale) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = GanaderiaColors.RentalAmberLight
                                ) {
                                    Text(
                                        text = "Venta en evento",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = GanaderiaColors.RentalAmber,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (animal.identifyingMark.isNotBlank()) {
                                Text("Seña: ${animal.identifyingMark}", style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(
                                text = "Comprador: ${animal.saleBuyer.orEmpty()} • $saleDate",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MetricColumn("Días en corral", "$days días", GanaderiaColors.InkPrimary)
                        MetricColumn("Dif. kilos", weightDiff.formatDisplay(), GanaderiaColors.SaleBlue)
                        MetricColumn(
                            "Dif. dinero",
                            formatSignedMoney(moneyDiff),
                            if (moneyDiff >= 0) GanaderiaColors.ProfitGreen else GanaderiaColors.DebtRed
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RentalsHistoryTab(rentals: List<RentalWithAnimal>) {
    val specs = LocalHandsBusySpecs.current
    if (rentals.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                "Aún no hay rentas registradas.",
                style = MaterialTheme.typography.titleMedium,
                color = GanaderiaColors.InkSecondary
            )
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(rentals, key = { it.rental.id }) { item ->
            val rental = item.rental
            val animal = item.animal
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(specs.borderWidth, specs.borderColor)
            ) {
                Column(
                    modifier = Modifier.padding(specs.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AnimalThumbnail(
                            localPhotoPath = animal?.localPhotoPath,
                            photoSyncStatus = animal?.photoSyncStatus
                                ?: com.ganaderiafacil.app.domain.model.PhotoSyncStatus.NONE,
                            size = 60.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rental.placeName,
                                style = MaterialTheme.typography.titleLarge,
                                color = GanaderiaColors.RentalAmber
                            )
                            Text(
                                text = "${rental.date} • ${animal?.earTag?.ifBlank { animal.sex.label } ?: rental.animalId}",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            if (!animal?.identifyingMark.isNullOrBlank()) {
                                Text("Seña: ${animal?.identifyingMark}", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Precio de renta:", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = formatMoney(rental.rentalPrice),
                            style = MaterialTheme.typography.titleLarge,
                            color = GanaderiaColors.ProfitGreen
                        )
                    }

                    if (rental.soldInEvent) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = GanaderiaColors.DebtRedBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Vendido / quebrado en evento",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = GanaderiaColors.DebtRed
                                )
                                Text(
                                    text = formatMoney(rental.eventSalePrice ?: 0.0),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = GanaderiaColors.DebtRed
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricColumn(label: String, value: String, valueColor: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = GanaderiaColors.InkSecondary)
        Text(value, style = MaterialTheme.typography.titleMedium, color = valueColor, fontWeight = FontWeight.ExtraBold)
    }
}
