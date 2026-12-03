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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** enCurso: la auditoría abierta, si hay. Solo se trabaja una a la vez. cerradas: la más reciente primero. */
data class EstadoInicio(val enCurso: Auditoria? = null, val cerradas: List<Auditoria> = emptyList())

class InicioViewModel(private val repositorio: AuditoriaRepositorio) : ViewModel() {

    val estado: StateFlow<EstadoInicio> = repositorio.auditorias
        .map { lista ->
            EstadoInicio(
                enCurso = lista.find { !it.cerrada },
                cerradas = lista.filter { it.cerrada },
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EstadoInicio())

    /**
     * Entrega el id de la auditoría en curso, creándola si no hay una. Lee la base y no `estado`, porque
     * `estado` puede no haber cargado todavía y se crearía una segunda auditoría en curso.
     */
    fun abrirOCrear(onListo: (Long) -> Unit) {
        viewModelScope.launch {
            // El candado hace que un doble toque espere al primero: el segundo ya encuentra la auditoría creada.
            val id = candado.withLock {
                repositorio.auditorias.first().find { !it.cerrada }?.id ?: repositorio.nueva()
            }
            onListo(id)
        }
    }

    private val candado = Mutex()

    companion object {
        val Factory = viewModelFactory {
            initializer { InicioViewModel((this[APPLICATION_KEY] as SeguVerApp).auditorias) }
        }
    }
}
