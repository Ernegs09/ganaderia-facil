package com.ganaderiafacil.app.ui.rental

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ganaderiafacil.app.data.local.entity.AnimalEntity
import com.ganaderiafacil.app.data.local.entity.CorralEntity
import com.ganaderiafacil.app.data.repository.GanaderiaRepository
import com.ganaderiafacil.app.domain.model.AnimalSex
import com.ganaderiafacil.app.ui.components.parseNumericInput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class RentalUiState(
    val editingRentalId: String? = null,
    val dateIso: String = LocalDate.now().toString(),
    val selectedAnimal: AnimalEntity? = null,
    val useQuickAddAnimal: Boolean = false,
    val quickAddSex: AnimalSex = AnimalSex.MACHO,
    val quickAddEarTag: String = "",
    val quickAddMark: String = "",
    val quickAddPhotoPath: String? = null,
    val placeName: String = "",
    val rentalPriceText: String = "",
    val soldInEvent: Boolean = false,
    val eventSalePriceText: String = "",
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val savedSuccess: Boolean = false
)

class RentalViewModel(
    private val repository: GanaderiaRepository,
    editingRentalId: String?
) : ViewModel() {

    val activeAnimals: StateFlow<List<AnimalEntity>> = repository.activeAnimals.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    val corrals: StateFlow<List<CorralEntity>> = repository.corrals.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    val placeSuggestions: StateFlow<List<String>> = repository.rentalPlaceNames.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    private val _uiState = MutableStateFlow(RentalUiState(editingRentalId = editingRentalId))
    val uiState: StateFlow<RentalUiState> = _uiState.asStateFlow()

    init {
        if (editingRentalId != null) {
            viewModelScope.launch { loadForEdit(editingRentalId) }
        }
    }

    private suspend fun loadForEdit(rentalId: String) {
        val loaded = repository.loadRental(rentalId) ?: return
        val r = loaded.rental
        _uiState.value = RentalUiState(
            editingRentalId = r.id,
            dateIso = r.date,
            selectedAnimal = loaded.animal,
            useQuickAddAnimal = false,
            placeName = r.placeName,
            rentalPriceText = formatCleanNumber(r.rentalPrice),
            soldInEvent = r.soldInEvent,
            eventSalePriceText = r.eventSalePrice?.let { formatCleanNumber(it) } ?: ""
        )
    }

    fun selectExistingAnimal(animal: AnimalEntity) {
        _uiState.update {
            it.copy(
                selectedAnimal = animal,
                useQuickAddAnimal = false,
                errorMessage = null
            )
        }
    }

    fun enableQuickAddAnimal() {
        _uiState.update {
            it.copy(
                selectedAnimal = null,
                useQuickAddAnimal = true,
                errorMessage = null
            )
        }
    }

    fun updateQuickAddSex(sex: AnimalSex) = _uiState.update { it.copy(quickAddSex = sex) }
    fun updateQuickAddEarTag(text: String) = _uiState.update { it.copy(quickAddEarTag = text) }
    fun updateQuickAddMark(text: String) = _uiState.update { it.copy(quickAddMark = text) }
    fun updateQuickAddPhoto(path: String?) = _uiState.update { it.copy(quickAddPhotoPath = path) }
    fun updatePlaceName(text: String) = _uiState.update { it.copy(placeName = text, errorMessage = null) }
    fun updateRentalPrice(text: String) = _uiState.update { it.copy(rentalPriceText = text, errorMessage = null) }
    fun toggleSoldInEvent(sold: Boolean) = _uiState.update { it.copy(soldInEvent = sold, errorMessage = null) }
    fun updateEventSalePrice(text: String) = _uiState.update { it.copy(eventSalePriceText = text, errorMessage = null) }

    fun validate(): String? {
        val s = _uiState.value
        if (s.selectedAnimal == null && !s.useQuickAddAnimal) {
            return "Elige un animal o usa \"Alta rápida\"."
        }
        if (s.placeName.isBlank()) return "Escribe el lugar de renta."
        if ((parseNumericInput(s.rentalPriceText) ?: 0.0) <= 0.0) {
            return "Escribe el precio de renta por animal."
        }
        if (s.soldInEvent && (parseNumericInput(s.eventSalePriceText) ?: 0.0) <= 0.0) {
            return "Escribe el precio de venta al organizador."
        }
        return null
    }

    fun saveRental() {
        val s = _uiState.value
        if (s.isSaving) return
        val err = validate()
        if (err != null) {
            _uiState.update { it.copy(errorMessage = err) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            runCatching {
                repository.saveRental(
                    editingRentalId = s.editingRentalId,
                    dateIso = s.dateIso,
                    selectedAnimalId = s.selectedAnimal?.id,
                    quickAddSex = s.quickAddSex,
                    quickAddEarTag = s.quickAddEarTag,
                    quickAddMark = s.quickAddMark,
                    quickAddPhotoPath = s.quickAddPhotoPath,
                    placeName = s.placeName,
                    rentalPrice = parseNumericInput(s.rentalPriceText) ?: 0.0,
                    soldInEvent = s.soldInEvent,
                    eventSalePrice = if (s.soldInEvent) parseNumericInput(s.eventSalePriceText) else null
                )
            }.onSuccess {
                _uiState.update { it.copy(isSaving = false, savedSuccess = true) }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(isSaving = false, errorMessage = throwable.message ?: "No se pudo guardar la renta.")
                }
            }
        }
    }

    private fun formatCleanNumber(value: Double): String {
        return if (value % 1.0 == 0.0) value.toLong().toString()
        else String.format(java.util.Locale.US, "%.2f", value)
    }
}
