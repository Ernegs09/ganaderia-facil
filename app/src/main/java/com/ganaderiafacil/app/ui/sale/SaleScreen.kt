package com.ganaderiafacil.app.ui.sale

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.ganaderiafacil.app.ui.components.AnimalPickerDialog
import com.ganaderiafacil.app.ui.components.AnimalThumbnail
import com.ganaderiafacil.app.ui.components.AutocompleteTextField
import com.ganaderiafacil.app.ui.components.NumericInputField
import com.ganaderiafacil.app.ui.components.PricingModeSelector
import com.ganaderiafacil.app.ui.components.SafetyConfirmDialog
import com.ganaderiafacil.app.ui.components.formatDateHuman
import com.ganaderiafacil.app.ui.components.formatMoney
import com.ganaderiafacil.app.ui.components.formatSignedMoney
import com.ganaderiafacil.app.ui.components.rememberDoubleSubmitGuard
import com.ganaderiafacil.app.ui.theme.GanaderiaColors
import com.ganaderiafacil.app.ui.theme.LocalHandsBusySpecs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaleScreen(
    viewModel: SaleViewModel,
    onBack: () -> Unit
) {
    val specs = LocalHandsBusySpecs.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activeAnimals by viewModel.activeAnimals.collectAsStateWithLifecycle()
    val corrals by viewModel.corrals.collectAsStateWithLifecycle()
    val buyerSuggestions by viewModel.buyerSuggestions.collectAsStateWithLifecycle()
    val guardSubmit = rememberDoubleSubmitGuard()

    var showAnimalPicker by remember { mutableStateOf(false) }
    var pendingRemoveAnimalId by remember { mutableStateOf<String?>(null) }
    var showDebtConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(state.savedSuccess) {
        if (state.savedSuccess) onBack()
    }

    Scaffold(
        containerColor = GanaderiaColors.SurfaceBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = GanaderiaColors.SaleBlue,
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
                            text = if (state.editingOperationId != null) "Corregir venta" else "Nueva Venta",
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
            // 1. Header: Buyer autocomplete + discreet prior balance
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(specs.borderWidth, specs.borderColor)
            ) {
                Column(
                    modifier = Modifier.padding(specs.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AutocompleteTextField(
                        label = "Comprador",
                        value = state.buyerName,
                        onValueChange = viewModel::updateBuyerName,
                        suggestions = buyerSuggestions,
                        placeholder = "Nombre del comprador"
                    )

                    if (state.priorBuyerBalance > 0.0) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = GanaderiaColors.RentalAmberLight
                        ) {
                            Text(
                                text = "Aviso: ${state.buyerName.trim()} te debía previamente ${formatMoney(state.priorBuyerBalance)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = GanaderiaColors.RentalAmber,
                                modifier = Modifier.fillMaxWidth().padding(10.dp)
                            )
                        }
                    }
                }
            }

            // 2. "+ Elegir animal" button
            Button(
                onClick = { showAnimalPicker = true },
                colors = ButtonDefaults.buttonColors(containerColor = GanaderiaColors.SaleBlue),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = specs.minButtonHeight + 4.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "+ Elegir animal",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
            }

            // 3. Selected animals cards
            state.selectedAnimals.forEach { draft ->
                SaleAnimalCard(
                    draft = draft,
                    onToggleSameWeight = { enabled ->
                        viewModel.toggleSamePurchaseWeight(draft.animal.id, enabled)
                    },
                    onUpdate = { transform ->
                        viewModel.updateAnimalDraft(draft.animal.id, transform)
                    },
                    onRemoveRequest = {
                        if (specs.isHandsBusy) {
                            pendingRemoveAnimalId = draft.animal.id
                        } else {
                            viewModel.removeAnimal(draft.animal.id)
                        }
                    }
                )
            }

            // 4. Close summary
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(specs.borderWidth, GanaderiaColors.SaleBlue)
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
                        Text("Total de la venta (${state.selectedAnimals.size})", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = formatMoney(state.lotTotal),
                            style = MaterialTheme.typography.headlineMedium,
                            color = GanaderiaColors.SaleBlue
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NumericInputField(
                            label = "Abono recibido",
                            value = state.paidAmountText,
                            onValueChange = viewModel::updatePaidAmount,
                            prefix = "$",
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = viewModel::collectFullAmount,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(specs.borderWidth, GanaderiaColors.SaleBlue),
                            modifier = Modifier.heightIn(min = specs.minButtonHeight)
                        ) {
                            Text("Todo", fontWeight = FontWeight.Bold)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (state.remainingToCollect > 0) GanaderiaColors.RentalAmberLight else GanaderiaColors.ProfitGreenBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (state.remainingToCollect > 0) "Falta por cobrar" else "Cobrado completo",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (state.remainingToCollect > 0) GanaderiaColors.RentalAmber else GanaderiaColors.ProfitGreen
                            )
                            Text(
                                text = formatMoney(state.remainingToCollect),
                                style = MaterialTheme.typography.headlineMedium,
                                color = if (state.remainingToCollect > 0) GanaderiaColors.RentalAmber else GanaderiaColors.ProfitGreen
                            )
                        }
                    }

                    if (state.priorBuyerBalance > 0.0) {
                        Text(
                            text = "Saldo acumulado previo con ${state.buyerName.trim()}: ${formatMoney(state.priorBuyerBalance)}",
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

            // Save Sale button
            Button(
                onClick = {
                    guardSubmit {
                        val err = viewModel.validate()
                        if (err != null) {
                            viewModel.saveSale()
                        } else if (specs.isHandsBusy && state.remainingToCollect > 0.0) {
                            showDebtConfirm = true
                        } else {
                            viewModel.saveSale()
                        }
                    }
                },
                enabled = !state.isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = GanaderiaColors.SaleBlue),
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
                        text = if (state.editingOperationId != null) "Guardar corrección" else "Guardar venta",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showAnimalPicker) {
        AnimalPickerDialog(
            animals = activeAnimals,
            corrals = corrals,
            excludedIds = state.selectedAnimals.map { it.animal.id }.toSet(),
            title = "Elegir animal para vender",
            onSelect = { animal ->
                viewModel.addSelectedAnimal(animal)
                showAnimalPicker = false
            },
            onDismiss = { showAnimalPicker = false }
        )
    }

    pendingRemoveAnimalId?.let { id ->
        SafetyConfirmDialog(
            title = "Quitar animal",
            message = "¿Seguro que quieres quitar este animal de la venta?",
            confirmText = "Sí, quitar",
            isDestructive = true,
            onConfirm = {
                viewModel.removeAnimal(id)
                pendingRemoveAnimalId = null
            },
            onDismiss = { pendingRemoveAnimalId = null }
        )
    }

    if (showDebtConfirm) {
        SafetyConfirmDialog(
            title = "Guardar venta con saldo por cobrar",
            message = "${state.buyerName.trim()} quedará debiendo ${formatMoney(state.remainingToCollect)}. ¿Confirmas guardar?",
            confirmText = "Sí, guardar",
            onConfirm = {
                showDebtConfirm = false
                viewModel.saveSale()
            },
            onDismiss = { showDebtConfirm = false }
        )
    }
}

@Composable
private fun SaleAnimalCard(
    draft: SaleAnimalDraft,
    onToggleSameWeight: (Boolean) -> Unit,
    onUpdate: ((SaleAnimalDraft) -> SaleAnimalDraft) -> Unit,
    onRemoveRequest: () -> Unit
) {
    val specs = LocalHandsBusySpecs.current
    val animal = draft.animal

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(specs.borderWidth, specs.borderColor)
    ) {
        Column(
            modifier = Modifier.padding(specs.cardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Pre-filled animal info
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimalThumbnail(
                    localPhotoPath = animal.localPhotoPath,
                    photoSyncStatus = animal.photoSyncStatus,
                    size = if (specs.isHandsBusy) 78.dp else 64.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = buildString {
                            append(animal.sex.label)
                            if (animal.earTag.isNotBlank()) append(" • Arete ${animal.earTag}")
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (animal.identifyingMark.isNotBlank()) {
                        Text("Seña: ${animal.identifyingMark}", style = MaterialTheme.typography.bodyLarge)
                    }
                    Text(
                        text = "Compra: ${animal.purchaseDate} • Costo: ${formatMoney(animal.purchaseCost)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = GanaderiaColors.InkSecondary
                    )
                }
                IconButton(onClick = onRemoveRequest) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Quitar", tint = GanaderiaColors.DebtRed)
                }
            }

            // Same purchase weight switch (default ON if bought today or En tránsito)
            if (draft.samePurchaseWeightEligible) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (draft.useSamePurchaseWeight) GanaderiaColors.SaleBlueLight else Color(0xFFF1F5F9),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Mismo peso de compra",
                                style = MaterialTheme.typography.titleMedium,
                                color = GanaderiaColors.InkPrimary
                            )
                            Text(
                                text = if (animal.purchasePricingMode == PricingMode.BY_WEIGHT && animal.purchaseWeightKg != null) {
                                    "Reutiliza ${animal.purchaseWeightKg} kg (desactiva si se volvió a pesar)"
                                } else {
                                    "Reutiliza modo a bulto de compra"
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = draft.useSamePurchaseWeight,
                            onCheckedChange = onToggleSameWeight
                        )
                    }
                }
            }

            if (!draft.useSamePurchaseWeight) {
                PricingModeSelector(
                    selected = draft.pricingMode,
                    onSelect = { mode -> onUpdate { it.copy(pricingMode = mode) } },
                    accentColor = GanaderiaColors.SaleBlue
                )
            }

            if (draft.pricingMode == PricingMode.BY_WEIGHT) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NumericInputField(
                        label = "Peso",
                        value = draft.weightText,
                        onValueChange = { txt -> onUpdate { it.copy(weightText = txt) } },
                        suffix = "kg",
                        enabled = !draft.useSamePurchaseWeight,
                        modifier = Modifier.weight(1f)
                    )
                    NumericInputField(
                        label = "Precio/kg",
                        value = draft.pricePerKgText,
                        onValueChange = { txt -> onUpdate { it.copy(pricePerKgText = txt) } },
                        prefix = "$",
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                NumericInputField(
                    label = "Monto total (a bulto)",
                    value = draft.lumpSumText,
                    onValueChange = { txt -> onUpdate { it.copy(lumpSumText = txt) } },
                    prefix = "$"
                )
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (draft.pricingMode == PricingMode.BY_WEIGHT) "Total venta (×0.93)" else "Total venta (a bulto)",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Diferencia: ${formatSignedMoney(draft.moneyDifference)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (draft.moneyDifference >= 0) GanaderiaColors.ProfitGreen else GanaderiaColors.DebtRed
                    )
                }
                Text(
                    text = formatMoney(draft.computedTotal),
                    style = MaterialTheme.typography.titleLarge,
                    color = GanaderiaColors.SaleBlue
                )
            }
        }
    }
}
