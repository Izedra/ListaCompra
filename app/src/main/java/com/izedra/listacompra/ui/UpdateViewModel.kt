package com.izedra.listacompra.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.izedra.listacompra.update.AppRelease
import com.izedra.listacompra.update.UpdateChecker
import com.izedra.listacompra.update.UpdateInstaller
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Aviso de nueva versión: null = nada que mostrar. */
data class UpdateUiState(
    val release: AppRelease,
    val downloading: Boolean = false,
    val error: String? = null,
)

/** Resultado de una búsqueda pedida a mano cuando no hay nada que instalar. */
sealed interface UpdateMessage {
    data object UpToDate : UpdateMessage
    data class Failed(val detail: String) : UpdateMessage
}

class UpdateViewModel(
    private val checker: UpdateChecker,
    private val installer: UpdateInstaller,
    val currentVersion: String,
) : ViewModel() {
    private val _state = MutableStateFlow<UpdateUiState?>(null)
    val state: StateFlow<UpdateUiState?> = _state.asStateFlow()

    private val _message = MutableStateFlow<UpdateMessage?>(null)
    val message: StateFlow<UpdateMessage?> = _message.asStateFlow()

    private var checking = false

    /** Versión que el usuario dejó para «Más tarde»: no se vuelve a avisar sola. */
    private var postponed: String? = null

    /**
     * Busca una versión nueva. La automática (al volver a la app) calla si no hay nada
     * o falla la conexión; la manual siempre responde.
     */
    fun check(manual: Boolean = false) {
        if (checking || _state.value != null) return
        checking = true
        viewModelScope.launch {
            val result = runCatching { checker.newerThan(currentVersion) }
            checking = false
            val release = result.getOrNull()
            when {
                release != null && (manual || release.version != postponed) ->
                    _state.value = UpdateUiState(release)
                !manual -> Unit
                result.isFailure -> _message.value = UpdateMessage.Failed(
                    result.exceptionOrNull()?.let { it.message ?: it.toString() }.orEmpty(),
                )
                else -> _message.value = UpdateMessage.UpToDate
            }
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    fun canInstall(): Boolean = installer.canInstall()

    fun permissionIntent() = installer.permissionIntent()

    fun install() {
        val current = _state.value ?: return
        if (current.downloading) return
        viewModelScope.launch {
            _state.value = current.copy(downloading = true, error = null)
            val error = runCatching { installer.install(current.release) }.exceptionOrNull()
            _state.value = current.copy(downloading = false, error = error?.let { it.message ?: it.toString() })
        }
    }

    fun dismiss() {
        postponed = _state.value?.release?.version
        _state.value = null
    }

    companion object {
        fun factory(installer: UpdateInstaller, currentVersion: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { UpdateViewModel(UpdateChecker(), installer, currentVersion) }
            }
    }
}
