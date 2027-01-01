package com.ganaderiafacil.app.ui.purchase

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ganaderiafacil.app.data.local.entity.CorralEntity
import com.ganaderiafacil.app.data.repository.GanaderiaRepository
import com.ganaderiafacil.app.data.repository.PurchaseAnimalInput
import com.ganaderiafacil.app.domain.calc.LivestockCalculator
import com.ganaderiafacil.app.domain.model.AnimalSex
import com.ganaderiafacil.app.domain.model.PricingMode
import com.ganaderiafacil.app.domain.model.PurchaseDestination
import com.ganaderiafacil.app.ui.components.parseNumericInput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

data class PurchaseAnimalDraft(
    val draftKey: String = UUID.randomUUID().toString(),
    val existingAnimalId: String? = null,
    val sex: AnimalSex = AnimalSex.MACHO,
    val pricingMode: PricingMode = PricingMode.BY_WEIGHT,
    val weightText: String = "",
    val pricePerKgText: String = "",
    val lumpSumText: String = "",
    val earTag: String = "",
    val identifyingMark: String = "",
    val localPhotoPath: String? = null
) {
    val computedTotal: Double
        get() = LivestockCalculator.calculateAnimalTotal(
            pricingMode = pricingMode,
            weightKg = parseNumericInput(weightText),
            pricePerKg = parseNumericInput(pricePerKgText),
            lumpSumAmount = parseNumericInput(lumpSumText)
        )
}

data class PurchaseUiState(
    val editingOperationId: String? = null,
    val dateIso: String = LocalDate.now().toString(),
    val sellerName: String = "",
    val destination: PurchaseDestination = PurchaseDestination.CORRAL,
    val selectedCorralId: String? = null,
    val animals: List<PurchaseAnimalDraft> = listOf(PurchaseAnimalDraft()),
    val paidAmountText: String = "",
    val priorSellerBalance: Double = 0.0,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val savedSuccess: Boolean = false
) {
    val lotTotal: Double
        get() = LivestockCalculator.calculateLotTotal(animals.map { it.computedTotal })

    val paidAmount: Double
        get() = parseNumericInput(paidAmountText) ?: 0.0

    val remainingToPay: Double
        get() = LivestockCalculator.calculateRemainingBalance(lotTotal, paidAmount)
}

class PurchaseViewModel(
    private val repository: GanaderiaRepository,
    editingOperationId: String?
) : ViewModel() {

    val corrals: StateFlow<List<CorralEntity>> = repository.corrals.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    val sellerSuggestions: StateFlow<List<String>> = repository.sellerNames.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    private val _uiState = MutableStateFlow(PurchaseUiState(editingOperationId = editingOperationId))
    val uiState: StateFlow<PurchaseUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            if (editingOperationId != null) {
                loadForEdit(editingOperationId)
            } else {
                corrals.collect { list ->
                    if (_uiState.value.selectedCorralId == null && list.isNotEmpty()) {
                        _uiState.update { it.copy(selectedCorralId = list.first().id) }
                    }
                }
            }
        }
    }

    private suspend fun loadForEdit(operationId: String) {
        val details = repository.loadPurchaseDetails(operationId) ?: return
        val op = details.operation
        val drafts = details.items.zip(details.animals).map { (line, animal) ->
            PurchaseAnimalDraft(
                existingAnimalId = animal.id,
                sex = animal.sex,
                pricingMode = line.pricingMode,
                weightText = line.weightKg?.let { formatCleanNumber(it) } ?: "",
                pricePerKgText = line.pricePerKg?.let { formatCleanNumber(it) } ?: "",
                lumpSumText = if (line.pricingMode == PricingMode.LUMP_SUM) formatCleanNumber(line.lineTotal) else "",
                earTag = animal.earTag,
                identifyingMark = animal.identifyingMark,
                localPhotoPath = animal.localPhotoPath
            )
        }.ifEmpty { listOf(PurchaseAnimalDraft()) }

        val priorBalance = repository.getPriorSellerBalance(op.counterpartyName, excludeOperationId = op.id)
        _uiState.value = PurchaseUiState(
            editingOperationId = op.id,
            dateIso = op.date,
            sellerName = op.counterpartyName,
            destination = op.destination ?: PurchaseDestination.CORRAL,
            selectedCorralId = op.corralId,
            animals = drafts,
            paidAmountText = if (op.paidAmount > 0) formatCleanNumber(op.paidAmount) else "",
            priorSellerBalance = priorBalance
        )
    }

    fun updateSellerName(name: String) {
        _uiState.update { it.copy(sellerName = name, errorMessage = null) }
        viewModelScope.launch {
            val balance = repository.getPriorSellerBalance(
                sellerName = name,
                excludeOperationId = _uiState.value.editingOperationId
            )
            _uiState.update { it.copy(priorSellerBalance = balance) }
        }
    }

    fun updateDestination(destination: PurchaseDestination) {
        _uiState.update { state ->
            val corral = if (destination == PurchaseDestination.CORRAL) {
                state.selectedCorralId ?: corrals.value.firstOrNull()?.id
            } else {
                state.selectedCorralId
            }
            state.copy(destination = destination, selectedCorralId = corral, errorMessage = null)
        }
    }

    fun selectCorral(corralId: String) {
        _uiState.update { it.copy(selectedCorralId = corralId, errorMessage = null) }
    }

    fun createAndSelectCorral(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val created = repository.createCorral(name)
            _uiState.update {
                it.copy(
                    destination = PurchaseDestination.CORRAL,
                    selectedCorralId = created.id
                )
            }
        }
    }

    fun addAnimal() {
        _uiState.update { state ->
            val lastPrice = state.animals.lastOrNull()?.pricePerKgText.orEmpty()
            val lastMode = state.animals.lastOrNull()?.pricingMode ?: PricingMode.BY_WEIGHT
            state.copy(
                animals = state.animals + PurchaseAnimalDraft(
                    pricingMode = lastMode,
                    pricePerKgText = lastPrice
                )
            )
        }
    }

    fun removeAnimal(draftKey: String) {
        _uiState.update { state ->
            if (state.animals.size <= 1) state
            else state.copy(animals = state.animals.filterNot { it.draftKey == draftKey })
        }
    }

    fun updateAnimal(draftKey: String, transform: (PurchaseAnimalDraft) -> PurchaseAnimalDraft) {
        _uiState.update { state ->
            state.copy(
                animals = state.animals.map { if (it.draftKey == draftKey) transform(it) else it },
                errorMessage = null
            )
        }
    }

    fun updatePaidAmount(text: String) {
        _uiState.update { it.copy(paidAmountText = text, errorMessage = null) }
    }

    fun payFullAmount() {
        val total = _uiState.value.lotTotal
        if (total > 0) {
            _uiState.update { it.copy(paidAmountText = formatCleanNumber(total)) }
        }
    }

    fun validate(): String? {
        val state = _uiState.value
        if (state.sellerName.isBlank()) return "Escribe el nombre del vendedor."
        if (state.destination == PurchaseDestination.CORRAL && state.selectedCorralId == null) {
            return "Elige o crea un corral."
        }
        state.animals.forEachIndexed { index, animal ->
            val num = index + 1
            if (animal.pricingMode == PricingMode.BY_WEIGHT) {
                if ((parseNumericInput(animal.weightText) ?: 0.0) <= 0.0) {
                    return "Falta el peso (kg) del animal #$num."
                }
                if ((parseNumericInput(animal.pricePerKgText) ?: 0.0) <= 0.0) {
                    return "Falta el precio por kilo del animal #$num."
                }
            } else {
                if ((parseNumericInput(animal.lumpSumText) ?: 0.0) <= 0.0) {
                    return "Falta el monto total a bulto del animal #$num."
                }
            }
        }
        return null
    }

    fun savePurchase() {
        val state = _uiState.value
        if (state.isSaving) return
        val validationError = validate()
        if (validationError != null) {
            _uiState.update { it.copy(errorMessage = validationError) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            runCatching {
                val inputs = state.animals.map { draft ->
                    PurchaseAnimalInput(
                        existingAnimalId = draft.existingAnimalId,
                        sex = draft.sex,
                        pricingMode = draft.pricingMode,
                        weightKg = parseNumericInput(draft.weightText),
                        pricePerKg = parseNumericInput(draft.pricePerKgText),
                        lumpSumAmount = parseNumericInput(draft.lumpSumText),
                        earTag = draft.earTag,
                        identifyingMark = draft.identifyingMark,
                        localPhotoPath = draft.localPhotoPath
                    )
                }
                repository.savePurchase(
                    editingOperationId = state.editingOperationId,
                    dateIso = state.dateIso,
                    sellerName = state.sellerName,
                    destination = state.destination,
                    corralId = state.selectedCorralId,
                    animalsInput = inputs,
                    paidAmount = state.paidAmount
                )
            }.onSuccess {
                _uiState.update { it.copy(isSaving = false, savedSuccess = true) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isSaving = false, errorMessage = err.message ?: "No se pudo guardar la compra.")
                }
            }
        }
    }

    private fun formatCleanNumber(value: Double): String {
        return if (value % 1.0 == 0.0) value.toLong().toString()
        else String.format(java.util.Locale.US, "%.2f", value)
    }
}
