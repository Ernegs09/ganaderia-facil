package com.ganaderiafacil.app.ui.sale

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ganaderiafacil.app.data.local.entity.AnimalEntity
import com.ganaderiafacil.app.data.local.entity.CorralEntity
import com.ganaderiafacil.app.data.repository.GanaderiaRepository
import com.ganaderiafacil.app.data.repository.SaleAnimalInput
import com.ganaderiafacil.app.domain.calc.LivestockCalculator
import com.ganaderiafacil.app.domain.model.PricingMode
import com.ganaderiafacil.app.ui.components.parseNumericInput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class SaleAnimalDraft(
    val animal: AnimalEntity,
    val samePurchaseWeightEligible: Boolean,
    val useSamePurchaseWeight: Boolean,
    val pricingMode: PricingMode,
    val weightText: String,
    val pricePerKgText: String = "",
    val lumpSumText: String = ""
) {
    val computedTotal: Double
        get() = LivestockCalculator.calculateAnimalTotal(
            pricingMode = pricingMode,
            weightKg = parseNumericInput(weightText),
            pricePerKg = parseNumericInput(pricePerKgText),
            lumpSumAmount = parseNumericInput(lumpSumText)
        )

    val moneyDifference: Double
        get() = LivestockCalculator.calculateMoneyDifference(animal.purchaseCost, computedTotal)
}

data class SaleUiState(
    val editingOperationId: String? = null,
    val dateIso: String = LocalDate.now().toString(),
    val buyerName: String = "",
    val selectedAnimals: List<SaleAnimalDraft> = emptyList(),
    val paidAmountText: String = "",
    val priorBuyerBalance: Double = 0.0,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val savedSuccess: Boolean = false
) {
    val lotTotal: Double
        get() = LivestockCalculator.calculateLotTotal(selectedAnimals.map { it.computedTotal })

    val paidAmount: Double
        get() = parseNumericInput(paidAmountText) ?: 0.0

    val remainingToCollect: Double
        get() = LivestockCalculator.calculateRemainingBalance(lotTotal, paidAmount)
}

class SaleViewModel(
    private val repository: GanaderiaRepository,
    editingOperationId: String?
) : ViewModel() {

    val activeAnimals: StateFlow<List<AnimalEntity>> = repository.activeAnimals.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    val corrals: StateFlow<List<CorralEntity>> = repository.corrals.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    val buyerSuggestions: StateFlow<List<String>> = repository.buyerNames.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    private val _uiState = MutableStateFlow(SaleUiState(editingOperationId = editingOperationId))
    val uiState: StateFlow<SaleUiState> = _uiState.asStateFlow()

    init {
        if (editingOperationId != null) {
            viewModelScope.launch { loadForEdit(editingOperationId) }
        }
    }

    private suspend fun loadForEdit(operationId: String) {
        val details = repository.loadSaleDetails(operationId) ?: return
        val op = details.operation
        val drafts = details.items.zip(details.animals).map { (line, animal) ->
            SaleAnimalDraft(
                animal = animal,
                samePurchaseWeightEligible = animal.purchaseWeightKg != null || animal.purchasePricingMode == PricingMode.LUMP_SUM,
                useSamePurchaseWeight = line.usedSameDayWeight,
                pricingMode = line.pricingMode,
                weightText = line.weightKg?.let { formatCleanNumber(it) } ?: "",
                pricePerKgText = line.pricePerKg?.let { formatCleanNumber(it) } ?: "",
                lumpSumText = if (line.pricingMode == PricingMode.LUMP_SUM) formatCleanNumber(line.lineTotal) else ""
            )
        }
        val priorBalance = repository.getPriorBuyerBalance(op.counterpartyName, excludeOperationId = op.id)
        _uiState.value = SaleUiState(
            editingOperationId = op.id,
            dateIso = op.date,
            buyerName = op.counterpartyName,
            selectedAnimals = drafts,
            paidAmountText = if (op.paidAmount > 0) formatCleanNumber(op.paidAmount) else "",
            priorBuyerBalance = priorBalance
        )
    }

    fun updateBuyerName(name: String) {
        _uiState.update { it.copy(buyerName = name, errorMessage = null) }
        viewModelScope.launch {
            val balance = repository.getPriorBuyerBalance(
                buyerName = name,
                excludeOperationId = _uiState.value.editingOperationId
            )
            _uiState.update { it.copy(priorBuyerBalance = balance) }
        }
    }

    fun addSelectedAnimal(animal: AnimalEntity) {
        val state = _uiState.value
        if (state.selectedAnimals.any { it.animal.id == animal.id }) return

        val shouldDefaultSameWeight = LivestockCalculator.shouldDefaultSamePurchaseWeight(
            purchaseDateIso = animal.purchaseDate,
            saleDateIso = state.dateIso,
            animalStatus = animal.status
        )
        val hasPurchaseWeight = animal.purchasePricingMode == PricingMode.BY_WEIGHT && animal.purchaseWeightKg != null
        val useSameDefault = shouldDefaultSameWeight && (hasPurchaseWeight || animal.purchasePricingMode == PricingMode.LUMP_SUM)

        val defaultMode = if (useSameDefault) animal.purchasePricingMode else PricingMode.BY_WEIGHT
        val defaultWeight = if (useSameDefault && hasPurchaseWeight) {
            formatCleanNumber(animal.purchaseWeightKg!!)
        } else {
            ""
        }
        val lastPricePerKg = state.selectedAnimals.lastOrNull()?.pricePerKgText.orEmpty()

        val draft = SaleAnimalDraft(
            animal = animal,
            samePurchaseWeightEligible = hasPurchaseWeight || animal.purchasePricingMode == PricingMode.LUMP_SUM,
            useSamePurchaseWeight = useSameDefault,
            pricingMode = defaultMode,
            weightText = defaultWeight,
            pricePerKgText = if (defaultMode == PricingMode.BY_WEIGHT) lastPricePerKg else "",
            lumpSumText = ""
        )

        _uiState.update {
            it.copy(
                selectedAnimals = it.selectedAnimals + draft,
                errorMessage = null
            )
        }
    }

    fun removeAnimal(animalId: String) {
        _uiState.update { state ->
            state.copy(selectedAnimals = state.selectedAnimals.filterNot { it.animal.id == animalId })
        }
    }

    fun toggleSamePurchaseWeight(animalId: String, enabled: Boolean) {
        _uiState.update { state ->
            state.copy(
                selectedAnimals = state.selectedAnimals.map { draft ->
                    if (draft.animal.id != animalId) {
                        draft
                    } else if (enabled) {
                        draft.copy(
                            useSamePurchaseWeight = true,
                            pricingMode = draft.animal.purchasePricingMode,
                            weightText = draft.animal.purchaseWeightKg?.let { formatCleanNumber(it) } ?: ""
                        )
                    } else {
                        draft.copy(useSamePurchaseWeight = false)
                    }
                },
                errorMessage = null
            )
        }
    }

    fun updateAnimalDraft(animalId: String, transform: (SaleAnimalDraft) -> SaleAnimalDraft) {
        _uiState.update { state ->
            state.copy(
                selectedAnimals = state.selectedAnimals.map {
                    if (it.animal.id == animalId) transform(it) else it
                },
                errorMessage = null
            )
        }
    }

    fun updatePaidAmount(text: String) {
        _uiState.update { it.copy(paidAmountText = text, errorMessage = null) }
    }

    fun collectFullAmount() {
        val total = _uiState.value.lotTotal
        if (total > 0) {
            _uiState.update { it.copy(paidAmountText = formatCleanNumber(total)) }
        }
    }

    fun validate(): String? {
        val state = _uiState.value
        if (state.buyerName.isBlank()) return "Escribe el nombre del comprador."
        if (state.selectedAnimals.isEmpty()) return "Elige al menos un animal para vender."
        state.selectedAnimals.forEachIndexed { idx, draft ->
            val label = draft.animal.earTag.ifBlank { "Animal #${idx + 1}" }
            if (draft.pricingMode == PricingMode.BY_WEIGHT) {
                if ((parseNumericInput(draft.weightText) ?: 0.0) <= 0.0) {
                    return "Falta el peso (kg) de $label."
                }
                if ((parseNumericInput(draft.pricePerKgText) ?: 0.0) <= 0.0) {
                    return "Falta el precio por kilo de $label."
                }
            } else {
                if ((parseNumericInput(draft.lumpSumText) ?: 0.0) <= 0.0) {
                    return "Falta el monto total a bulto de $label."
                }
            }
        }
        return null
    }

    fun saveSale() {
        val state = _uiState.value
        if (state.isSaving) return
        val err = validate()
        if (err != null) {
            _uiState.update { it.copy(errorMessage = err) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            runCatching {
                val inputs = state.selectedAnimals.map { draft ->
                    SaleAnimalInput(
                        animalId = draft.animal.id,
                        usedSameDayWeight = draft.useSamePurchaseWeight,
                        pricingMode = draft.pricingMode,
                        weightKg = parseNumericInput(draft.weightText),
                        pricePerKg = parseNumericInput(draft.pricePerKgText),
                        lumpSumAmount = parseNumericInput(draft.lumpSumText)
                    )
                }
                repository.saveSale(
                    editingOperationId = state.editingOperationId,
                    dateIso = state.dateIso,
                    buyerName = state.buyerName,
                    animalsInput = inputs,
                    paidAmount = state.paidAmount
                )
            }.onSuccess {
                _uiState.update { it.copy(isSaving = false, savedSuccess = true) }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(isSaving = false, errorMessage = throwable.message ?: "No se pudo guardar la venta.")
                }
            }
        }
    }

    private fun formatCleanNumber(value: Double): String {
        return if (value % 1.0 == 0.0) value.toLong().toString()
        else String.format(java.util.Locale.US, "%.2f", value)
    }
}
