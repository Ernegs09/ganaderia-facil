package com.ganaderiafacil.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ganaderiafacil.app.data.local.entity.AnimalEntity
import com.ganaderiafacil.app.data.local.entity.CorralEntity
import com.ganaderiafacil.app.domain.model.AnimalStatus
import com.ganaderiafacil.app.ui.theme.GanaderiaColors
import com.ganaderiafacil.app.ui.theme.LocalHandsBusySpecs

private const val FILTER_ALL = "__ALL__"
private const val FILTER_IN_TRANSIT = "__IN_TRANSIT__"

/**
 * Rich animal picker used by Venta and Renta:
 * - Search by ear tag (arete) or identifying mark (seña)
 * - Filter by Corral or "En tránsito / Sin corral"
 * - Visual grid of recent animal photos ("Fotos recientes")
 */
@Composable
fun AnimalPickerDialog(
    animals: List<AnimalEntity>,
    corrals: List<CorralEntity>,
    excludedIds: Set<String> = emptySet(),
    title: String = "Elegir animal",
    onSelect: (AnimalEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val specs = LocalHandsBusySpecs.current
    var query by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(FILTER_ALL) }
    var showPhotoGrid by remember { mutableStateOf(false) }

    val corralMap = remember(corrals) { corrals.associateBy { it.id } }

    val filteredAnimals = remember(animals, excludedIds, query, selectedFilter) {
        val q = query.trim()
        animals.filter { animal ->
            if (animal.id in excludedIds) return@filter false

            val matchesFilter = when (selectedFilter) {
                FILTER_ALL -> true
                FILTER_IN_TRANSIT -> animal.status == AnimalStatus.IN_TRANSIT || animal.corralId == null
                else -> animal.corralId == selectedFilter && animal.status == AnimalStatus.IN_CORRAL
            }
            if (!matchesFilter) return@filter false

            if (q.isEmpty()) return@filter true
            animal.earTag.contains(q, ignoreCase = true) ||
                animal.identifyingMark.contains(q, ignoreCase = true) ||
                animal.sex.label.contains(q, ignoreCase = true) ||
                animal.id.contains(q, ignoreCase = true)
        }
    }

    val photoAnimals = remember(filteredAnimals) {
        filteredAnimals.filter { !it.localPhotoPath.isNullOrBlank() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = GanaderiaColors.SurfaceBg
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Surface(color = GanaderiaColors.SaleBlue, shadowElevation = 4.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cerrar",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.padding(14.dp)) {
                    // Search by arete or seña
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Buscar por arete o seña") },
                        placeholder = { Text("Ej. 402, pinto, cuerno...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(10.dp))

                    // Corral & En tránsito filter chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedFilter == FILTER_ALL,
                            onClick = { selectedFilter = FILTER_ALL },
                            label = { Text("Todos (${animals.count { it.id !in excludedIds }})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GanaderiaColors.InkPrimary,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.heightIn(min = specs.chipMinHeight)
                        )
                        FilterChip(
                            selected = selectedFilter == FILTER_IN_TRANSIT,
                            onClick = { selectedFilter = FILTER_IN_TRANSIT },
                            label = { Text("En tránsito / Sin corral") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GanaderiaColors.RentalAmber,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.heightIn(min = specs.chipMinHeight)
                        )
                        corrals.forEach { corral ->
                            FilterChip(
                                selected = selectedFilter == corral.id,
                                onClick = { selectedFilter = corral.id },
                                label = { Text(corral.name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GanaderiaColors.PurchaseGreen,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.heightIn(min = specs.chipMinHeight)
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Toggle: List vs Recent Photos Grid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (!showPhotoGrid) GanaderiaColors.SaleBlue else Color.White,
                            border = BorderStroke(specs.borderWidth, GanaderiaColors.SaleBlue),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = specs.chipMinHeight)
                                .clickable { showPhotoGrid = false }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.ViewList,
                                    contentDescription = null,
                                    tint = if (!showPhotoGrid) Color.White else GanaderiaColors.SaleBlue
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "Lista (${filteredAnimals.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (!showPhotoGrid) Color.White else GanaderiaColors.SaleBlue
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (showPhotoGrid) GanaderiaColors.SaleBlue else Color.White,
                            border = BorderStroke(specs.borderWidth, GanaderiaColors.SaleBlue),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = specs.chipMinHeight)
                                .clickable { showPhotoGrid = true }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.PhotoLibrary,
                                    contentDescription = null,
                                    tint = if (showPhotoGrid) Color.White else GanaderiaColors.SaleBlue
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "Fotos recientes (${photoAnimals.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (showPhotoGrid) Color.White else GanaderiaColors.SaleBlue
                                )
                            }
                        }
                    }
                }

                // Content
                if (showPhotoGrid) {
                    if (photoAnimals.isEmpty()) {
                        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                "No hay fotos recientes con este filtro.",
                                style = MaterialTheme.typography.titleMedium,
                                color = GanaderiaColors.InkSecondary
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(photoAnimals, key = { it.id }) { animal ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White,
                                    border = BorderStroke(specs.borderWidth, specs.borderColor),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelect(animal) }
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        AnimalThumbnail(
                                            localPhotoPath = animal.localPhotoPath,
                                            photoSyncStatus = animal.photoSyncStatus,
                                            size = 150.dp,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1.1f)
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = if (animal.earTag.isNotBlank()) "Arete: ${animal.earTag}" else animal.sex.label,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (animal.identifyingMark.isNotBlank()) {
                                            Text(
                                                text = animal.identifyingMark,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = corralMap[animal.corralId]?.name ?: "En tránsito",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = GanaderiaColors.SaleBlue,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (filteredAnimals.isEmpty()) {
                        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                "No se encontraron animales disponibles.",
                                style = MaterialTheme.typography.titleMedium,
                                color = GanaderiaColors.InkSecondary
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filteredAnimals, key = { it.id }) { animal ->
                                val locationLabel = corralMap[animal.corralId]?.name ?: "En tránsito / Sin corral"
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White,
                                    border = BorderStroke(specs.borderWidth, specs.borderColor),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelect(animal) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AnimalThumbnail(
                                            localPhotoPath = animal.localPhotoPath,
                                            photoSyncStatus = animal.photoSyncStatus,
                                            size = if (specs.isHandsBusy) 76.dp else 64.dp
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
                                                Text(
                                                    text = "Seña: ${animal.identifyingMark}",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = "$locationLabel • Compra: ${formatMoney(animal.purchaseCost)}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = GanaderiaColors.SaleBlue,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
