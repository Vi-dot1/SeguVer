package com.example.seguver.ui.auditoria

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.seguver.SeguVerApp
import com.example.seguver.datos.Auditoria
import com.example.seguver.datos.AuditoriaRepositorio
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Lo usan la pantalla de la auditoría y la de elegir punto. El id llega en la ruta ("auditoria/{auditoriaId}"). */
class AuditoriaViewModel(guardado: SavedStateHandle, private val repositorio: AuditoriaRepositorio) : ViewModel() {

    val auditoriaId: Long = checkNotNull(guardado["auditoriaId"])

    val auditoria: StateFlow<Auditoria?> = repositorio.auditoria(auditoriaId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun cerrar() {
        viewModelScope.launch { repositorio.cerrar(auditoriaId) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                AuditoriaViewModel(createSavedStateHandle(), (this[APPLICATION_KEY] as SeguVerApp).auditorias)
            }
        }
    }
}
