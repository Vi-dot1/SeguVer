package com.example.seguver.ui.prueba

import androidx.camera.core.ImageProxy
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.seguver.SeguVerApp
import com.example.seguver.conciliacion.CapturaEvaluada
import com.example.seguver.conciliacion.Conciliacion
import com.example.seguver.conciliacion.EquipoEsperado
import com.example.seguver.datos.Categoria
import com.example.seguver.deteccion.DetectorYolo
import com.example.seguver.ui.camara.analizarCuadro
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class EstadoPrueba(
    val modeloListo: Boolean = false,
    val congelado: Boolean = false,
    val resultado: ResultadoPrueba? = null,
    val error: String? = null,
)

class PruebaViewModel(private val app: SeguVerApp) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoPrueba())
    val estado: StateFlow<EstadoPrueba> = _estado.asStateFlow()

    // null mientras el modelo carga: los cuadros que llegan antes se descartan.
    @Volatile
    private var detector: DetectorYolo? = null

    init {
        viewModelScope.launch {
            try {
                detector = withContext(Dispatchers.Default) { app.detector }
                _estado.update { it.copy(modeloListo = true) }
            } catch (e: Exception) {
                _estado.update { it.copy(error = "No se pudo cargar el modelo: ${e.message}") }
            }
        }
    }

    /**
     * La llama CameraX con cada cuadro, en su propio hilo (no el principal). Como el análisis tarda
     * más que un cuadro, CameraX descarta los que llegan mientras tanto (STRATEGY_KEEP_ONLY_LATEST).
     * `use` cierra la imagen siempre, incluso si algo falla: si no se cierra, la cámara deja de enviar cuadros.
     */
    fun analizar(imagen: ImageProxy) {
        imagen.use {
            val detector = detector ?: return
            if (_estado.value.congelado) return
            try {
                val cuadro = detector.analizarCuadro(imagen)
                // Cada cuadro se concilia solo, como si fuera la única foto del punto.
                val conciliacion = Conciliacion.conciliar(INVENTARIO_PRUEBA, listOf(CapturaEvaluada(1, cuadro.elementos)))
                _estado.update { it.copy(resultado = ResultadoPrueba(cuadro, conciliacion), error = null) }
            } catch (e: Exception) {
                _estado.update { it.copy(error = "Error al analizar: ${e.message}") }
            }
        }
    }

    fun alternarCongelado() {
        _estado.update { it.copy(congelado = !it.congelado) }
    }

    companion object {
        // Inventario de ejemplo hasta que exista el catálogo con QR: un punto con un extintor señalizado y un pulsador.
        // Para probar otro punto, cambiar esta lista.
        val INVENTARIO_PRUEBA = listOf(
            EquipoEsperado(id = 1, categoria = Categoria.EXTINTOR, cantidad = 1, requiereSenalizacion = true),
            EquipoEsperado(id = 2, categoria = Categoria.ALARMA, cantidad = 1, requiereSenalizacion = false),
        )

        val Factory = viewModelFactory {
            initializer { PruebaViewModel(this[APPLICATION_KEY] as SeguVerApp) }
        }
    }
}
