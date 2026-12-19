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

    /** Operación en curso (compartir o unirse) y su último error, para el diálogo. */
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    fun shareList(listId: String) = launchAction { syncManager.shareList(listId).map { } }

    /** Se une a una lista ajena. Si va bien, la abre y llama a [onJoined]. */
    fun joinSharedList(code: String, onJoined: () -> Unit) =
        launchAction(onSuccess = onJoined) { syncManager.joinSharedList(code) }

    /** Sincronización pedida por el usuario con el botón «Sincronizar». */
    fun syncNow() {
        viewModelScope.launch { syncManager.syncNow() }
    }

    fun stopSharing(listId: String) {
        viewModelScope.launch { syncManager.stopSharing(listId) }
    }

    fun clearActionError() {
        _actionError.value = null
    }

    private fun launchAction(onSuccess: () -> Unit = {}, action: suspend () -> Result<Unit>) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val error = action().exceptionOrNull()
            _actionError.value = error?.let { it.message ?: it.toString() }
            _busy.value = false
            if (error == null) onSuccess()
        }
    }

    companion object {
        fun factory(syncManager: SyncManager): ViewModelProvider.Factory = viewModelFactory {
            initializer { SyncViewModel(syncManager) }
        }
    }
}
