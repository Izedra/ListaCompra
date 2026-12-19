package com.izedra.listacompra.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.izedra.listacompra.data.ShoppingItem
import com.izedra.listacompra.data.ShoppingRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ShoppingListUiState(
    val pending: List<ShoppingItem> = emptyList(),
    val purchased: List<ShoppingItem> = emptyList(),
    val isLoading: Boolean = true,
) {
    val isEmpty: Boolean get() = pending.isEmpty() && purchased.isEmpty()
}

/** Artículos de cada lista. Cada pestaña pide el estado de la suya con [uiState]. */
class ShoppingListViewModel(private val repository: ShoppingRepository) : ViewModel() {

    private val states = mutableMapOf<String, StateFlow<ShoppingListUiState>>()

    fun uiState(listId: String): StateFlow<ShoppingListUiState> = states.getOrPut(listId) {
        repository.items(listId)
            .map { items ->
                val (purchased, pending) = items.partition { it.purchased }
                ShoppingListUiState(pending = pending, purchased = purchased, isLoading = false)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = ShoppingListUiState(),
            )
    }

    /** Añade un artículo a una lista. Devuelve false si el nombre está vacío. */
    fun addItem(listId: String, name: String, quantity: Int = 1): Boolean {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return false
        viewModelScope.launch {
            repository.add(ShoppingItem(listId = listId, name = cleanName, quantity = quantity.coerceAtLeast(1)))
        }
        return true
    }

    /** Cambia nombre y cantidad. Devuelve false si el nombre está vacío. */
    fun editItem(item: ShoppingItem, name: String, quantity: Int): Boolean {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return false
        viewModelScope.launch {
            repository.update(item.copy(name = cleanName, quantity = quantity.coerceAtLeast(1)))
        }
        return true
    }

    fun togglePurchased(item: ShoppingItem) {
        viewModelScope.launch { repository.update(item.copy(purchased = !item.purchased)) }
    }

    fun deleteItem(item: ShoppingItem) {
        viewModelScope.launch { repository.delete(item) }
    }

    /** Vuelve a insertar un artículo borrado (para "Deshacer"). */
    fun restoreItem(item: ShoppingItem) {
        viewModelScope.launch { repository.add(item) }
    }

    fun clearPurchased(listId: String) {
        viewModelScope.launch { repository.deletePurchased(listId) }
    }

    companion object {
        fun factory(repository: ShoppingRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer { ShoppingListViewModel(repository) }
        }
    }
}
