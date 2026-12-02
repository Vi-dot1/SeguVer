package com.example.seguver.ui.prueba

import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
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
                val foto = imagen.toBitmap().rotada(imagen.imageInfo.rotationDegrees)
                val inicio = SystemClock.elapsedRealtime()
                val detecciones = detector.detectar(foto)
                val ms = SystemClock.elapsedRealtime() - inicio
                val elementos = evaluar(foto, detecciones)
                // Cada cuadro se concilia solo, como si fuera la única foto del punto.
                val conciliacion = Conciliacion.conciliar(INVENTARIO_PRUEBA, listOf(CapturaEvaluada(1, elementos)))
                val resultado = ResultadoPrueba(foto, elementos, ms, conciliacion)
                _estado.update { it.copy(resultado = resultado, error = null) }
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

/**
 * El sensor entrega el cuadro acostado; se rota para que el modelo lo vea como lo ve el usuario.
 * Sin esto, ancho y alto quedan invertidos y la proporción del gabinete sale mal.
 */
private fun Bitmap.rotada(grados: Int): Bitmap {
    if (grados == 0) return this
    val matriz = Matrix().apply { postRotate(grados.toFloat()) }
    val rotada = Bitmap.createBitmap(this, 0, 0, width, height, matriz, true)
    recycle()
    return rotada
}
