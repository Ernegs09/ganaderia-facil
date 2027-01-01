package com.ganaderiafacil.app.ui.purchase

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ganaderiafacil.app.domain.model.PricingMode
import com.ganaderiafacil.app.domain.model.PurchaseDestination
import com.ganaderiafacil.app.ui.components.AnimalCameraButton
import com.ganaderiafacil.app.ui.components.AutocompleteTextField
import com.ganaderiafacil.app.ui.components.NumericInputField
import com.ganaderiafacil.app.ui.components.PricingModeSelector
import com.ganaderiafacil.app.ui.components.SafetyConfirmDialog
import com.ganaderiafacil.app.ui.components.SexSelectorRow
import com.ganaderiafacil.app.ui.components.formatDateHuman
import com.ganaderiafacil.app.ui.components.formatMoney
import com.ganaderiafacil.app.ui.components.rememberDoubleSubmitGuard
import com.ganaderiafacil.app.ui.theme.GanaderiaColors
import com.ganaderiafacil.app.ui.theme.LocalHandsBusySpecs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseScreen(
    viewModel: PurchaseViewModel,
    onBack: () -> Unit
) {
    val specs = LocalHandsBusySpecs.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val corrals by viewModel.corrals.collectAsStateWithLifecycle()
    val sellerSuggestions by viewModel.sellerSuggestions.collectAsStateWithLifecycle()
    val guardSubmit = rememberDoubleSubmitGuard()

    var showNewCorralDialog by remember { mutableStateOf(false) }
    var newCorralName by remember { mutableStateOf("") }
    var pendingDeleteKey by remember { mutableStateOf<String?>(null) }
    var showDebtConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(state.savedSuccess) {
        if (state.savedSuccess) onBack()
    }

    Scaffold(
        containerColor = GanaderiaColors.SurfaceBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = GanaderiaColors.PurchaseGreen,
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
                    Column {
                        Text(
                            text = if (state.editingOperationId != null) "Corregir compra" else "Nueva Compra",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                        Text(
                            text = formatDateHuman(state.dateIso),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(specs.sectionSpacing)
        ) {
            // 1. Operation header: Seller + Destination
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(specs.borderWidth, specs.borderColor)
            ) {
                Column(
                    modifier = Modifier.padding(specs.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AutocompleteTextField(
                        label = "Vendedor",
                        value = state.sellerName,
                        onValueChange = viewModel::updateSellerName,
                        suggestions = sellerSuggestions,
                        placeholder = "Nombre del vendedor"
                    )

                    if (state.priorSellerBalance > 0.0) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = GanaderiaColors.RentalAmberLight
                        ) {
                            Text(
                                text = "Aviso: saldo previo con ${state.sellerName.trim()}: ${formatMoney(state.priorSellerBalance)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = GanaderiaColors.RentalAmber,
                                modifier = Modifier.fillMaxWidth().padding(10.dp)
                            )
                        }
                    }

                    Text("Destino del ganado", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PurchaseDestination.entries.forEach { dest ->
                            val selected = state.destination == dest
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) GanaderiaColors.PurchaseGreen else Color.White,
                                border = BorderStroke(specs.borderWidth, if (selected) GanaderiaColors.PurchaseGreen else specs.borderColor),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = specs.minButtonHeight)
                                    .clickable { viewModel.updateDestination(dest) }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) {
                                    Text(
                                        text = if (dest == PurchaseDestination.CORRAL) "A corral" else "Venta directa\n(Sin corral)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) Color.White else GanaderiaColors.InkPrimary
                                    )
                                }
                            }
                        }
                    }

                    if (state.destination == PurchaseDestination.CORRAL) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            corrals.forEach { corral ->
                                val isSel = state.selectedCorralId == corral.id
                                FilterChip(
                                    selected = isSel,
                                    onClick = { viewModel.selectCorral(corral.id) },
                                    label = { Text(corral.name, style = MaterialTheme.typography.bodyLarge) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = GanaderiaColors.PurchaseGreen,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier.heightIn(min = specs.chipMinHeight)
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    newCorralName = ""
                                    showNewCorralDialog = true
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.heightIn(min = specs.chipMinHeight)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Nuevo corral")
                            }
                        }
                    } else {
                        Text(
                            text = "Los animales quedarán marcados como \"En tránsito\". Si no se venden hoy, podrás pasarlos a un corral después.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GanaderiaColors.RentalAmber,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // 2. Animal Cards
            state.animals.forEachIndexed { index, animal ->
                PurchaseAnimalCard(
                    index = index,
                    animal = animal,
                    canDelete = state.animals.size > 1,
                    onUpdate = { transform -> viewModel.updateAnimal(animal.draftKey, transform) },
                    onDeleteRequest = {
                        if (specs.isHandsBusy) {
                            pendingDeleteKey = animal.draftKey
                        } else {
                            viewModel.removeAnimal(animal.draftKey)
                        }
                    }
                )
            }

            // "+ Agregar otro animal"
            OutlinedButton(
                onClick = viewModel::addAnimal,
                border = BorderStroke(specs.borderWidth, GanaderiaColors.PurchaseGreen),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = specs.minButtonHeight)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = GanaderiaColors.PurchaseGreen)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "+ Agregar otro animal",
                    style = MaterialTheme.typography.titleMedium,
                    color = GanaderiaColors.PurchaseGreen
                )
            }

            // 3. Operation Close & Payment Summary
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(specs.borderWidth, GanaderiaColors.PurchaseGreen)
            ) {
                Column(
                    modifier = Modifier.padding(specs.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Total de la compra (${state.animals.size})", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = formatMoney(state.lotTotal),
                            style = MaterialTheme.typography.headlineMedium,
                            color = GanaderiaColors.PurchaseGreen
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NumericInputField(
                            label = "Abono / Pagado hoy",
                            value = state.paidAmountText,
                            onValueChange = viewModel::updatePaidAmount,
                            prefix = "$",
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = viewModel::payFullAmount,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(specs.borderWidth, GanaderiaColors.PurchaseGreen),
                            modifier = Modifier.heightIn(min = specs.minButtonHeight)
                        ) {
                            Text("Todo", fontWeight = FontWeight.Bold)
                        }
                    }

                    // Prominent "Falta por pagar"
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (state.remainingToPay > 0) GanaderiaColors.DebtRedBg else GanaderiaColors.ProfitGreenBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (state.remainingToPay > 0) "Falta por pagar" else "Pagado completo",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (state.remainingToPay > 0) GanaderiaColors.DebtRed else GanaderiaColors.ProfitGreen
                            )
                            Text(
                                text = formatMoney(state.remainingToPay),
                                style = MaterialTheme.typography.headlineMedium,
                                color = if (state.remainingToPay > 0) GanaderiaColors.DebtRed else GanaderiaColors.ProfitGreen
                            )
                        }
                    }

                    if (state.priorSellerBalance > 0.0) {
                        Text(
                            text = "Saldo acumulado previo con ${state.sellerName.trim()}: ${formatMoney(state.priorSellerBalance)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GanaderiaColors.InkSecondary
                        )
                    }
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                Surface(shape = RoundedCornerShape(12.dp), color = GanaderiaColors.DebtRedBg) {
                    Text(
                        text = state.errorMessage!!,
                        style = MaterialTheme.typography.bodyLarge,
                        color = GanaderiaColors.DebtRed,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth().padding(12.dp)
                    )
                }
            }

            // Save Button (with double-submit lock + debt confirmation in hands-busy mode)
            Button(
                onClick = {
                    guardSubmit {
                        val validationErr = viewModel.validate()
                        if (validationErr != null) {
                            viewModel.savePurchase() // shows error cleanly
                        } else if (specs.isHandsBusy && state.remainingToPay > 0.0) {
                            showDebtConfirm = true
                        } else {
                            viewModel.savePurchase()
                        }
                    }
                },
                enabled = !state.isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = GanaderiaColors.PurchaseGreen),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = specs.minButtonHeight + 8.dp)
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                } else {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (state.editingOperationId != null) "Guardar corrección" else "Guardar compra",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showNewCorralDialog) {
        AlertDialog(
            onDismissRequest = { showNewCorralDialog = false },
            title = { Text("Crear nuevo corral", style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = newCorralName,
                    onValueChange = { newCorralName = it },
                    label = { Text("Nombre del corral") },
                    placeholder = { Text("Ej. Corral 3, Potrero norte") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createAndSelectCorral(newCorralName)
                        showNewCorralDialog = false
                    },
                    enabled = newCorralName.isNotBlank()
                ) {
                    Text("Crear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewCorralDialog = false }) { Text("Cancelar") }
            }
        )
    }

    pendingDeleteKey?.let { keyToDelete ->
        SafetyConfirmDialog(
            title = "Quitar animal",
            message = "¿Seguro que quieres quitar este animal de la compra?",
            confirmText = "Sí, quitar",
            isDestructive = true,
            onConfirm = {
                viewModel.removeAnimal(keyToDelete)
                pendingDeleteKey = null
            },
            onDismiss = { pendingDeleteKey = null }
        )
    }

    if (showDebtConfirm) {
        SafetyConfirmDialog(
            title = "Guardar compra con saldo pendiente",
            message = "Faltan por pagar ${formatMoney(state.remainingToPay)} a ${state.sellerName.trim()}. ¿Confirmas guardar así?",
            confirmText = "Sí, guardar",
            onConfirm = {
                showDebtConfirm = false
                viewModel.savePurchase()
            },
            onDismiss = { showDebtConfirm = false }
        )
    }
}

@Composable
private fun PurchaseAnimalCard(
    index: Int,
    animal: PurchaseAnimalDraft,
    canDelete: Boolean,
    onUpdate: ((PurchaseAnimalDraft) -> PurchaseAnimalDraft) -> Unit,
    onDeleteRequest: () -> Unit
) {
    val specs = LocalHandsBusySpecs.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(specs.borderWidth, specs.borderColor)
    ) {
        Column(
            modifier = Modifier.padding(specs.cardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Animal #${index + 1}",
                    style = MaterialTheme.typography.titleLarge,
                    color = GanaderiaColors.PurchaseGreen
                )
                if (canDelete) {
                    IconButton(onClick = onDeleteRequest) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Quitar animal",
                            tint = GanaderiaColors.DebtRed
                        )
                    }
                }
            }

            SexSelectorRow(
                selected = animal.sex,
                onSelect = { sex -> onUpdate { it.copy(sex = sex) } }
            )

            PricingModeSelector(
                selected = animal.pricingMode,
                onSelect = { mode -> onUpdate { it.copy(pricingMode = mode) } },
                accentColor = GanaderiaColors.PurchaseGreen
            )

            if (animal.pricingMode == PricingMode.BY_WEIGHT) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NumericInputField(
                        label = "Peso",
                        value = animal.weightText,
                        onValueChange = { txt -> onUpdate { it.copy(weightText = txt) } },
                        suffix = "kg",
                        modifier = Modifier.weight(1f)
                    )
                    NumericInputField(
                        label = "Precio/kg",
                        value = animal.pricePerKgText,
                        onValueChange = { txt -> onUpdate { it.copy(pricePerKgText = txt) } },
                        prefix = "$",
                        modifier = Modifier.weight(1f)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = GanaderiaColors.PurchaseGreenLight,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Total (Peso × Precio × 0.93)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = formatMoney(animal.computedTotal),
                            style = MaterialTheme.typography.titleLarge,
                            color = GanaderiaColors.PurchaseGreen
                        )
                    }
                }
            } else {
                NumericInputField(
                    label = "Monto total (a bulto)",
                    value = animal.lumpSumText,
                    onValueChange = { txt -> onUpdate { it.copy(lumpSumText = txt) } },
                    prefix = "$"
                )
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = animal.earTag,
                    onValueChange = { txt -> onUpdate { it.copy(earTag = txt) } },
                    label = { Text("Arete (opcional)") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = animal.identifyingMark,
                    onValueChange = { txt -> onUpdate { it.copy(identifyingMark = txt) } },
                    label = { Text("Seña (opcional)") },
                    placeholder = { Text("Ej. pinto") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1.2f)
                )
            }

            AnimalCameraButton(
                localPhotoPath = animal.localPhotoPath,
                onPhotoCaptured = { path -> onUpdate { it.copy(localPhotoPath = path) } },
                onRemovePhoto = { onUpdate { it.copy(localPhotoPath = null) } }
            )
        }
    }
}
