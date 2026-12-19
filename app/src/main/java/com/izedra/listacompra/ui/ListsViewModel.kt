package com.izedra.listacompra.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.izedra.listacompra.data.ListStore
import com.izedra.listacompra.data.ShoppingList
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Una pestaña: la lista y cuántos artículos le quedan por comprar. */
data class ListTab(val list: ShoppingList, val pending: Int)

data class ListsUiState(
    val tabs: List<ListTab> = emptyList(),
    val selectedIndex: Int = 0,
    val isLoading: Boolean = true,
) {
    val selected: ShoppingList? get() = tabs.getOrNull(selectedIndex)?.list
    val ownedCount: Int get() = tabs.count { it.list.owned }
    val canCreate: Boolean get() = ListStore.canCreateOwnList(ownedCount)
}

class ListsViewModel(private val store: ListStore) : ViewModel() {

    val uiState: StateFlow<ListsUiState> =
        combine(store.lists, store.pendingCounts, store.selectedId) { lists, counts, selectedId ->
            val byList = counts.associate { it.listId to it.count }
            ListsUiState(
                tabs = lists.map { ListTab(it, byList[it.id] ?: 0) },
                selectedIndex = lists.indexOfFirst { it.id == selectedId }.coerceAtLeast(0),
                isLoading = false,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ListsUiState())

    fun select(list: ShoppingList) = store.select(list.id)

    /** Crea una lista propia y la abre. Llama a [onResult] con el error, o null si fue bien. */
    fun create(name: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            onResult(store.create(name).exceptionOrNull()?.let { it.message ?: it.toString() })
        }
    }

    fun rename(list: ShoppingList, name: String) {
        viewModelScope.launch { store.rename(list.id, name) }
    }

    /** Borra una lista propia, o sale de una ajena. */
    fun remove(list: ShoppingList) {
        viewModelScope.launch { store.remove(list.id) }
    }

    companion object {
        fun factory(store: ListStore): ViewModelProvider.Factory = viewModelFactory {
            initializer { ListsViewModel(store) }
        }
    }
}
