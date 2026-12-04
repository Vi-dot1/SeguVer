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
import com.example.seguver.PDRTracker.Tracker
import com.example.seguver.SeguVerApp
import com.example.seguver.conciliacion.CapturaEvaluada
import com.example.seguver.conciliacion.Conciliacion
import com.example.seguver.conciliacion.EquipoEsperado
import com.example.seguver.conciliacion.Hallazgo
import com.example.seguver.conciliacion.ResultadoConciliacion
import com.example.seguver.datos.AuditoriaRepositorio
import com.example.seguver.datos.CapturaGuardada
import com.example.seguver.datos.PuntoControl
import com.example.seguver.datos.CatalogoRepositorio
import com.example.seguver.datos.bd.MetodoAcceso
import com.example.seguver.deteccion.DetectorYolo
import com.example.seguver.procesamiento.Alejamiento
import com.example.seguver.procesamiento.alejamiento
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
    // PDR: si el auditor se fue del lugar donde empezó la inspección. Solo es un aviso; no cambia el resultado.
    val alejamiento: Alejamiento = Alejamiento.EN_EL_PUNTO,
    val distanciaM: Float = 0f,
)

class InspeccionViewModel(
    guardado: SavedStateHandle,
    private val app: SeguVerApp,
    private val repositorio: AuditoriaRepositorio,
    private val catalogo: CatalogoRepositorio,
    private val pdr: Tracker,
) : ViewModel() {

    private val auditoriaId: Long = checkNotNull(guardado["auditoriaId"])
    private val codigo: String = checkNotNull(guardado["codigo"])

    // QR si el punto se escaneó, CODIGO si se eligió de la lista del catálogo.
    private val metodo = MetodoAcceso.valueOf(guardado["metodo"] ?: MetodoAcceso.CODIGO.name)
    private lateinit var punto: PuntoControl

    private val inicio = System.currentTimeMillis()

    // null mientras se lee el punto del catálogo; la pantalla muestra «Cargando…».
    private val _estado = MutableStateFlow<EstadoInspeccion?>(null)
    val estado: StateFlow<EstadoInspeccion?> = _estado.asStateFlow()

    private val _errorCarga = MutableStateFlow<String?>(null)
    val errorCarga: StateFlow<String?> = _errorCarga.asStateFlow()

    /** Cambia el estado solo si ya se cargó el punto (antes no hay nada que cambiar). */
    private fun cambiar(cambio: (EstadoInspeccion) -> EstadoInspeccion) = _estado.update { it?.let(cambio) }

    // null mientras el modelo carga: los cuadros que llegan antes se descartan.
    @Volatile
    private var detector: DetectorYolo? = null

    init {
        viewModelScope.launch {
            pdr.status.collect { s ->
                cambiar { it.copy(alejamiento = alejamiento(s.distanceFromCenterMeters, s.altitudeChangeMeters), distanciaM = s.distanceFromCenterMeters) }
            }
        }
        viewModelScope.launch {
            // Primero el punto: sin él no hay estado donde marcar que el modelo está listo.
            val leido = catalogo.punto(codigo)
            if (leido == null) {
                _errorCarga.value = "El punto $codigo no está en el catálogo."
                return@launch
            }
            punto = leido
            _estado.value = EstadoInspeccion(leido)
            try {
                detector = withContext(Dispatchers.Default) { app.detector }
                cambiar { it.copy(modeloListo = true) }
            } catch (e: Exception) {
                cambiar { it.copy(error = "No se pudo cargar el modelo: ${e.message}") }
            }
        }
    }

    /** La llama CameraX con cada cuadro en su hilo. `use` cierra la imagen aunque falle el análisis. */
    fun analizar(imagen: ImageProxy) {
        imagen.use {
            val detector = detector ?: return
            try {
                val cuadro = detector.analizarCuadro(imagen)
                cambiar { it.copy(cuadro = cuadro, error = null) }
            } catch (e: Exception) {
                cambiar { it.copy(error = "Error al analizar: ${e.message}") }
            }
        }
    }

    /** Guarda en disco el último cuadro analizado y recalcula el resultado con todas las fotos. */
    fun capturar() {
        val actual = _estado.value ?: return
        val cuadro = actual.cuadro ?: return
        if (actual.capturando) return
        cambiar { it.copy(capturando = true) }
        viewModelScope.launch {
            try {
                val ruta = repositorio.guardarFoto(auditoriaId, punto.codigo, cuadro.foto)
                cambiar {
                    val captura = CapturaGuardada(it.capturas.size + 1L, ruta, cuadro.foto.width, cuadro.foto.height, cuadro.elementos)
                    conciliado(it.copy(capturas = it.capturas + captura, capturando = false))
                }
            } catch (e: Exception) {
                cambiar { it.copy(capturando = false, error = "No se pudo guardar la foto: ${e.message}") }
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
        cambiar { it.copy(viendoResultado = true) }
        viewModelScope.launch {
            val actual = _estado.value ?: return@launch
            val faltan = actual.capturas.filter { it.id !in actual.miniaturas }
            val nuevas = faltan.mapNotNull { c -> repositorio.miniatura(c.ruta)?.let { c.id to it } }
            cambiar { it.copy(miniaturas = it.miniaturas + nuevas) }
        }
    }

    fun volverACamara() {
        cambiar { it.copy(viendoResultado = false) }
    }

    fun guardar() {
        val estado = _estado.value ?: return
        val conciliacion = estado.conciliacion ?: return
        // Un segundo toque guardaría las mismas fotos como "viejas" y el repositorio las borraría del disco.
        if (estado.guardando || estado.guardado) return
        cambiar { it.copy(guardando = true, errorGuardado = null) }
        viewModelScope.launch {
            try {
                repositorio.guardarPunto(auditoriaId, punto, metodo, inicio, estado.capturas, conciliacion)
                cambiar { it.copy(guardando = false, guardado = true) }
            } catch (e: Exception) {
                cambiar { it.copy(guardando = false, errorGuardado = "No se pudo guardar el punto: ${e.message}") }
            }
        }
    }

    /**
     * Empieza a medir cuánto se aleja el auditor, tomando como origen donde está ahora (frente al punto).
     * La pantalla la llama cuando hay permiso de actividad física; sin él no hay pasos y el aviso no aparece.
     */
    fun iniciarSeguimiento() {
        if (!pdr.isTracking()) pdr.startTracking()
    }

    override fun onCleared() {
        pdr.stopTracking()
        // Salir sin guardar (o tras un error al guardar): nada en la base apunta a estas fotos, así que nadie las borraría.
        // viewModelScope ya está cancelado aquí; se usa el alcance de la app para que el borrado termine.
        val estado = _estado.value ?: return
        if (!estado.guardado && estado.capturas.isNotEmpty()) {
            val rutas = estado.capturas.map { it.ruta }
            app.alcance.launch { repositorio.borrarFotos(rutas) }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as SeguVerApp
                // El Tracker recibe el contexto de la Application (no el de la Activity), que vive más que el ViewModel.
                InspeccionViewModel(createSavedStateHandle(), app, app.auditorias, app.catalogo, Tracker(app))
            }
        }
    }
}
