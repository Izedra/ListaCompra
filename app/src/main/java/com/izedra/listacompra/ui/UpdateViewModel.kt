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

class UpdateViewModel(
    private val checker: UpdateChecker,
    private val installer: UpdateInstaller,
    private val currentVersion: String,
) : ViewModel() {
    private val _state = MutableStateFlow<UpdateUiState?>(null)
    val state: StateFlow<UpdateUiState?> = _state.asStateFlow()

    private var checking = false

    /**
     * Busca una versión nueva cada vez que se vuelve a la app (también tras «Más tarde»);
     * sin conexión simplemente no avisa.
     */
    fun check() {
        if (checking || _state.value != null) return
        checking = true
        viewModelScope.launch {
            val release = runCatching { checker.newerThan(currentVersion) }.getOrNull()
            checking = false
            if (release != null) _state.value = UpdateUiState(release)
        }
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
        _state.value = null
    }

    companion object {
        fun factory(installer: UpdateInstaller, currentVersion: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { UpdateViewModel(UpdateChecker(), installer, currentVersion) }
            }
    }
}
