package com.example.seguver.ui.inspeccion

import android.graphics.Bitmap
import androidx.camera.core.ImageProxy
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.seguver.SeguVerApp
import com.example.seguver.conciliacion.CapturaEvaluada
import com.example.seguver.conciliacion.Conciliacion
import com.example.seguver.conciliacion.EquipoEsperado
import com.example.seguver.conciliacion.Hallazgo
import com.example.seguver.conciliacion.ResultadoConciliacion
import com.example.seguver.datos.AuditoriaRepositorio
import com.example.seguver.datos.CapturaGuardada
import com.example.seguver.datos.PuntoControl
import com.example.seguver.datos.PuntosDemo
import com.example.seguver.datos.bd.MetodoAcceso
import com.example.seguver.deteccion.DetectorYolo
import com.example.seguver.ui.camara.CuadroAnalizado
import com.example.seguver.ui.camara.analizarCuadro
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Un renglón de "esperado contra detectado". capturaId: la foto donde más se vio, para la miniatura. */
data class FilaEquipo(val equipo: EquipoEsperado, val detectados: Int, val capturaId: Long?, val hallazgos: List<Hallazgo>)

/**
 * cuadro: lo último que vio la cámara, solo para dibujar los recuadros en vivo; no cuenta para el resultado.
 * capturas: las fotos tomadas con «Capturar»; el resultado se calcula solo con ellas.
 */
data class EstadoInspeccion(
    val punto: PuntoControl,
    val modeloListo: Boolean = false,
    val cuadro: CuadroAnalizado? = null,
    val capturas: List<CapturaGuardada> = emptyList(),
    val capturando: Boolean = false,
    val conciliacion: ResultadoConciliacion? = null,
    val filas: List<FilaEquipo> = emptyList(),
    val viendoResultado: Boolean = false,
    val miniaturas: Map<Long, Bitmap> = emptyMap(),
    val guardando: Boolean = false,
    val guardado: Boolean = false,
    val error: String? = null,
    // Aparte de `error`: el análisis de cada cuadro limpia `error`, y este mensaje tiene que quedar a la vista.
    val errorGuardado: String? = null,
)

class InspeccionViewModel(
    guardado: SavedStateHandle,
    private val app: SeguVerApp,
    private val repositorio: AuditoriaRepositorio,
) : ViewModel() {

    private val auditoriaId: Long = checkNotNull(guardado["auditoriaId"])
    private val punto: PuntoControl = checkNotNull(PuntosDemo.buscar(checkNotNull(guardado["codigo"])))

    private val inicio = System.currentTimeMillis()

    private val _estado = MutableStateFlow(EstadoInspeccion(punto))
    val estado: StateFlow<EstadoInspeccion> = _estado.asStateFlow()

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

    /** La llama CameraX con cada cuadro en su hilo. `use` cierra la imagen aunque falle el análisis. */
    fun analizar(imagen: ImageProxy) {
        imagen.use {
            val detector = detector ?: return
            try {
                val cuadro = detector.analizarCuadro(imagen)
                _estado.update { it.copy(cuadro = cuadro, error = null) }
            } catch (e: Exception) {
                _estado.update { it.copy(error = "Error al analizar: ${e.message}") }
            }
        }
    }

    /** Guarda en disco el último cuadro analizado y recalcula el resultado con todas las fotos. */
    fun capturar() {
        val cuadro = _estado.value.cuadro ?: return
        if (_estado.value.capturando) return
        _estado.update { it.copy(capturando = true) }
        viewModelScope.launch {
            try {
                val ruta = repositorio.guardarFoto(auditoriaId, punto.codigo, cuadro.foto)
                _estado.update {
                    val captura = CapturaGuardada(it.capturas.size + 1L, ruta, cuadro.foto.width, cuadro.foto.height, cuadro.elementos)
                    conciliado(it.copy(capturas = it.capturas + captura, capturando = false))
                }
            } catch (e: Exception) {
                _estado.update { it.copy(capturando = false, error = "No se pudo guardar la foto: ${e.message}") }
            }
        }
    }

    private fun conciliado(estado: EstadoInspeccion): EstadoInspeccion {
        val evaluadas = estado.capturas.map { CapturaEvaluada(it.id, it.elementos) }
        val conciliacion = Conciliacion.conciliar(punto.equipos, evaluadas)
        val filas = punto.equipos.map { equipo ->
            FilaEquipo(
                equipo = equipo,
                detectados = Conciliacion.detectados(evaluadas, equipo.categoria),
                capturaId = Conciliacion.mejorCaptura(evaluadas, equipo.categoria)?.id,
                hallazgos = conciliacion.hallazgos.filter { it.equipoId == equipo.id },
            )
        }
        return estado.copy(conciliacion = conciliacion, filas = filas)
    }

    /** Pasa al resultado del punto y carga las miniaturas que todavía no estén en memoria. */
    fun verResultado() {
        _estado.update { it.copy(viendoResultado = true) }
        viewModelScope.launch {
            val faltan = _estado.value.capturas.filter { it.id !in _estado.value.miniaturas }
            val nuevas = faltan.mapNotNull { c -> repositorio.miniatura(c.ruta)?.let { c.id to it } }
            _estado.update { it.copy(miniaturas = it.miniaturas + nuevas) }
        }
    }

    fun volverACamara() {
        _estado.update { it.copy(viendoResultado = false) }
    }

    fun guardar() {
        val estado = _estado.value
        val conciliacion = estado.conciliacion ?: return
        // Un segundo toque guardaría las mismas fotos como "viejas" y el repositorio las borraría del disco.
        if (estado.guardando || estado.guardado) return
        _estado.update { it.copy(guardando = true, errorGuardado = null) }
        viewModelScope.launch {
            try {
                // CODIGO: mientras no esté la lectura del QR, el punto se elige de la lista.
                repositorio.guardarPunto(auditoriaId, punto, MetodoAcceso.CODIGO, inicio, estado.capturas, conciliacion)
                _estado.update { it.copy(guardando = false, guardado = true) }
            } catch (e: Exception) {
                _estado.update { it.copy(guardando = false, errorGuardado = "No se pudo guardar el punto: ${e.message}") }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as SeguVerApp
                InspeccionViewModel(createSavedStateHandle(), app, app.auditorias)
            }
        }
    }
}
