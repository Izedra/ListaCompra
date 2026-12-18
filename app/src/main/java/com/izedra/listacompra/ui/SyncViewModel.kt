package com.izedra.listacompra.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.izedra.listacompra.sync.SyncManager
import com.izedra.listacompra.sync.SyncState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SyncViewModel(private val syncManager: SyncManager) : ViewModel() {
    val state: StateFlow<SyncState> = syncManager.state

    /** Operación en curso (crear o unirse) y su último error, para el diálogo. */
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    fun createSharedList() = launchAction { syncManager.createSharedList().map { } }

    fun joinSharedList(code: String) = launchAction { syncManager.joinSharedList(code) }

    /** Sincronización pedida por el usuario con el botón «Sincronizar». */
    fun syncNow() {
        viewModelScope.launch { syncManager.syncNow() }
    }

    fun leaveSharedList() {
        viewModelScope.launch { syncManager.leaveSharedList() }
    }

    fun clearActionError() {
        _actionError.value = null
    }

    private fun launchAction(action: suspend () -> Result<Unit>) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            _actionError.value = action().exceptionOrNull()?.let { it.message ?: it.toString() }
            _busy.value = false
        }
    }

    companion object {
        fun factory(syncManager: SyncManager): ViewModelProvider.Factory = viewModelFactory {
            initializer { SyncViewModel(syncManager) }
        }
    }
}
