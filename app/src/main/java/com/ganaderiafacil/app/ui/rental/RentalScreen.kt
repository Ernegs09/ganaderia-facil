package com.ganaderiafacil.app.ui.rental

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
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.ganaderiafacil.app.ui.components.AnimalCameraButton
import com.ganaderiafacil.app.ui.components.AnimalPickerDialog
import com.ganaderiafacil.app.ui.components.AnimalThumbnail
import com.ganaderiafacil.app.ui.components.AutocompleteTextField
import com.ganaderiafacil.app.ui.components.NumericInputField
import com.ganaderiafacil.app.ui.components.SafetyConfirmDialog
import com.ganaderiafacil.app.ui.components.SexSelectorRow
import com.ganaderiafacil.app.ui.components.formatDateHuman
import com.ganaderiafacil.app.ui.components.rememberDoubleSubmitGuard
import com.ganaderiafacil.app.ui.theme.GanaderiaColors
import com.ganaderiafacil.app.ui.theme.LocalHandsBusySpecs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RentalScreen(
    viewModel: RentalViewModel,
    onBack: () -> Unit
) {
    val specs = LocalHandsBusySpecs.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activeAnimals by viewModel.activeAnimals.collectAsStateWithLifecycle()
    val corrals by viewModel.corrals.collectAsStateWithLifecycle()
    val placeSuggestions by viewModel.placeSuggestions.collectAsStateWithLifecycle()
    val guardSubmit = rememberDoubleSubmitGuard()

    var showAnimalPicker by remember { mutableStateOf(false) }
    var showEventSaleConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(state.savedSuccess) {
        if (state.savedSuccess) onBack()
    }

    Scaffold(
        containerColor = GanaderiaColors.SurfaceBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = GanaderiaColors.RentalAmber,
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
                            text = if (state.editingRentalId != null) "Corregir renta" else "Nueva Renta",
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
            // 1. Animal selection or Quick-add
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(specs.borderWidth, specs.borderColor)
            ) {
                Column(
                    modifier = Modifier.padding(specs.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Animal para renta", style = MaterialTheme.typography.titleLarge)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showAnimalPicker = true },
                            colors = ButtonDefaults.buttonColors(containerColor = GanaderiaColors.RentalAmber),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = specs.minButtonHeight)
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Elegir animal", style = MaterialTheme.typography.labelLarge)
                        }

                        if (state.editingRentalId == null) {
                            OutlinedButton(
                                onClick = viewModel::enableQuickAddAnimal,
                                border = BorderStroke(specs.borderWidth, GanaderiaColors.RentalAmber),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = specs.minButtonHeight)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = GanaderiaColors.RentalAmber)
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "Alta rápida",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = GanaderiaColors.RentalAmber
                                )
                            }
                        }
                    }

                    state.selectedAnimal?.let { animal ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = GanaderiaColors.RentalAmberLight,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AnimalThumbnail(
                                    localPhotoPath = animal.localPhotoPath,
                                    photoSyncStatus = animal.photoSyncStatus,
                                    size = 64.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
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
                                }
                            }
                        }
                    }

                    if (state.useQuickAddAnimal) {
                        Text(
                            "Datos rápidos del animal",
                            style = MaterialTheme.typography.titleMedium,
                            color = GanaderiaColors.RentalAmber
                        )
                        SexSelectorRow(
                            selected = state.quickAddSex,
                            onSelect = viewModel::updateQuickAddSex
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = state.quickAddEarTag,
                                onValueChange = viewModel::updateQuickAddEarTag,
                                label = { Text("Arete") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = state.quickAddMark,
                                onValueChange = viewModel::updateQuickAddMark,
                                label = { Text("Seña") },
                                singleLine = true,
                                modifier = Modifier.weight(1.2f)
                            )
                        }
                        AnimalCameraButton(
                            localPhotoPath = state.quickAddPhotoPath,
                            onPhotoCaptured = { viewModel.updateQuickAddPhoto(it) },
                            onRemovePhoto = { viewModel.updateQuickAddPhoto(null) }
                        )
                    }
                }
            }

            // 2. Place + Rental Price + Sold in event option
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(specs.borderWidth, specs.borderColor)
            ) {
                Column(
                    modifier = Modifier.padding(specs.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AutocompleteTextField(
                        label = "Lugar de renta",
                        value = state.placeName,
                        onValueChange = viewModel::updatePlaceName,
                        suggestions = placeSuggestions,
                        placeholder = "Ej. Lienzo Charro, Plaza San Juan"
                    )

                    NumericInputField(
                        label = "Precio de renta por animal",
                        value = state.rentalPriceText,
                        onValueChange = viewModel::updateRentalPrice,
                        prefix = "$"
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (state.soldInEvent) GanaderiaColors.DebtRedBg else Color(0xFFF1F5F9),
                        border = BorderStroke(
                            1.5.dp,
                            if (state.soldInEvent) GanaderiaColors.DebtRed else GanaderiaColors.BorderNormal
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Se vendió / se quebró en el evento",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = GanaderiaColors.InkPrimary
                                    )
                                    Text(
                                        text = "Marca el animal como vendido por evento al organizador",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Switch(
                                    checked = state.soldInEvent,
                                    onCheckedChange = viewModel::toggleSoldInEvent
                                )
                            }

                            if (state.soldInEvent) {
                                NumericInputField(
                                    label = "Precio de venta al organizador",
                                    value = state.eventSalePriceText,
                                    onValueChange = viewModel::updateEventSalePrice,
                                    prefix = "$"
                                )
                            }
                        }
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

            Button(
                onClick = {
                    guardSubmit {
                        val err = viewModel.validate()
                        if (err != null) {
                            viewModel.saveRental()
                        } else if (specs.isHandsBusy && state.soldInEvent) {
                            showEventSaleConfirm = true
                        } else {
                            viewModel.saveRental()
                        }
                    }
                },
                enabled = !state.isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = GanaderiaColors.RentalAmber),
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
                        text = if (state.editingRentalId != null) "Guardar corrección" else "Guardar renta",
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
            title = "Elegir animal para rentar",
            onSelect = { animal ->
                viewModel.selectExistingAnimal(animal)
                showAnimalPicker = false
            },
            onDismiss = { showAnimalPicker = false }
        )
    }

    if (showEventSaleConfirm) {
        SafetyConfirmDialog(
            title = "Confirmar venta en evento",
            message = "Este animal se marcará como vendido en evento y saldrá de los corrales actuales. ¿Continuar?",
            confirmText = "Sí, guardar",
            onConfirm = {
                showEventSaleConfirm = false
                viewModel.saveRental()
            },
            onDismiss = { showEventSaleConfirm = false }
        )
    }
}
