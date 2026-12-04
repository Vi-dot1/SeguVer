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
import com.example.seguver.reporte.GeneradorInforme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** archivo: el PDF recién generado, hasta que la pantalla lo abre. */
data class EstadoInforme(val generando: Boolean = false, val archivo: File? = null, val error: String? = null)

/** Lo usan la pantalla de la auditoría y la de elegir punto. El id llega en la ruta ("auditoria/{auditoriaId}"). */
class AuditoriaViewModel(
    guardado: SavedStateHandle,
    private val repositorio: AuditoriaRepositorio,
    private val generador: GeneradorInforme,
) : ViewModel() {

    val auditoriaId: Long = checkNotNull(guardado["auditoriaId"])

    val auditoria: StateFlow<Auditoria?> = repositorio.auditoria(auditoriaId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _informe = MutableStateFlow(EstadoInforme())
    val informe: StateFlow<EstadoInforme> = _informe.asStateFlow()

    fun cerrar() {
        viewModelScope.launch { repositorio.cerrar(auditoriaId) }
    }

    fun generarInforme() {
        if (_informe.value.generando) return
        _informe.value = EstadoInforme(generando = true)
        viewModelScope.launch {
            _informe.value = try {
                val datos = checkNotNull(repositorio.datosInforme(auditoriaId)) { "La auditoría no existe" }
                EstadoInforme(archivo = withContext(Dispatchers.IO) { generador.generar(datos) })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                EstadoInforme(error = "No se pudo generar el informe: ${e.message}")
            }
        }
    }

    fun informeAbierto() {
        _informe.value = EstadoInforme()
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as SeguVerApp
                AuditoriaViewModel(createSavedStateHandle(), app.auditorias, app.informes)
            }
        }
    }
}
