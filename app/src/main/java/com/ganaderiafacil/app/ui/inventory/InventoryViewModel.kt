package com.ganaderiafacil.app.ui.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ganaderiafacil.app.data.local.entity.AnimalEntity
import com.ganaderiafacil.app.data.local.entity.CorralEntity
import com.ganaderiafacil.app.data.repository.GanaderiaRepository
import com.ganaderiafacil.app.data.repository.RentalWithAnimal
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class InventoryViewModel(
    private val repository: GanaderiaRepository
) : ViewModel() {

    val todayIso: String = LocalDate.now().toString()

    val corrals: StateFlow<List<CorralEntity>> = repository.corrals.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    val activeAnimals: StateFlow<List<AnimalEntity>> = repository.activeAnimals.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    val soldAnimals: StateFlow<List<AnimalEntity>> = repository.soldAnimals.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    val rentals: StateFlow<List<RentalWithAnimal>> = repository.rentalsWithAnimal.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    fun createCorral(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repository.createCorral(name) }
    }

    fun renameCorral(corralId: String, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch { repository.renameCorral(corralId, newName) }
    }

    fun deleteCorral(corralId: String) {
        viewModelScope.launch { repository.deleteCorral(corralId) }
    }

    fun moveAnimalToCorral(animalId: String, targetCorralId: String?) {
        viewModelScope.launch { repository.moveAnimalToCorral(animalId, targetCorralId) }
    }
}
