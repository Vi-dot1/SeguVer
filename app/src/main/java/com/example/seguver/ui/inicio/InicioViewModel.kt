package com.example.seguver.ui.inicio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.seguver.SeguVerApp
import com.example.seguver.datos.Auditoria
import com.example.seguver.datos.AuditoriaRepositorio
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** enCurso: la auditoría abierta, si hay. Solo se trabaja una a la vez. cerradas: la más reciente primero. */
data class EstadoInicio(val enCurso: Auditoria? = null, val cerradas: List<Auditoria> = emptyList())

class InicioViewModel(private val repositorio: AuditoriaRepositorio) : ViewModel() {

    val estado: StateFlow<EstadoInicio> = repositorio.auditorias
        .map { lista ->
            EstadoInicio(
                enCurso = lista.find { !it.cerrada },
                cerradas = lista.filter { it.cerrada }.sortedByDescending { it.inicio },
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EstadoInicio())

    /** Devuelve el id de la auditoría en curso, creándola si no hay una. */
    fun abrirOCrear(): Long = estado.value.enCurso?.id ?: repositorio.nueva()

    companion object {
        val Factory = viewModelFactory {
            initializer { InicioViewModel((this[APPLICATION_KEY] as SeguVerApp).auditorias) }
        }
    }
}
