package com.example.seguver.ui.escanear

import androidx.camera.core.ImageProxy
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.seguver.SeguVerApp
import com.example.seguver.datos.CatalogoRepositorio
import com.example.seguver.datos.PuntoControl
import com.example.seguver.deteccion.LectorQr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** El QR leído trae otros datos que el mismo punto guardado (por ejemplo, un QR viejo después de editar la zona). */
data class Conflicto(val qr: PuntoControl, val guardado: PuntoControl)

/**
 * Lee el QR del punto con la cámara, lo guarda en el catálogo y avisa a la pantalla para que abra la inspección.
 * También expone los puntos ya guardados, para elegir uno sin escanear.
 */
class EscanearViewModel(private val catalogo: CatalogoRepositorio) : ViewModel() {

    val puntos: StateFlow<List<PuntoControl>> =
        catalogo.puntos.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val lector = LectorQr()

    // El código del punto recién leído: la pantalla navega una vez y llama a navegado().
    private val _leido = MutableStateFlow<String?>(null)
    val leido: StateFlow<String?> = _leido.asStateFlow()

    private val _aviso = MutableStateFlow<String?>(null)
    val aviso: StateFlow<String?> = _aviso.asStateFlow()

    private val _conflicto = MutableStateFlow<Conflicto?>(null)
    val conflicto: StateFlow<Conflicto?> = _conflicto.asStateFlow()

    // Desde que se lee un QR válido se ignoran los cuadros siguientes (traen el mismo QR). Tras abrir la inspección
    // no se vuelve a false: la cámara sigue analizando mientras la pantalla se cierra y abriría el punto otra vez.
    @Volatile
    private var ocupado = false

    /** La llama CameraX con cada cuadro en su hilo. `use` cierra la imagen aunque falle la lectura. */
    fun analizar(imagen: ImageProxy) {
        imagen.use {
            if (ocupado || _leido.value != null) return
            val texto = try {
                lector.leer(imagen.toBitmap())
            } catch (e: Exception) {
                null
            } ?: return
            procesar(texto)
        }
    }

    /** Qué hacer con el texto de un QR. Aparte de analizar() para probarlo sin cámara (EscanearTest). */
    fun procesar(texto: String) {
        if (ocupado || _leido.value != null) return
        val punto = PuntoControl.desdeJson(texto)
        if (punto == null) {
            _aviso.value = "Este QR no lo generó SeguVer, o fue modificado. Solo valen los QR de los puntos de la app."
            return
        }
        ocupado = true
        viewModelScope.launch {
            val guardado = catalogo.punto(punto.codigo)
            if (guardado != null && !guardado.mismosDatos(punto)) {
                // No se pisa el catálogo sin preguntar: la pantalla muestra las dos versiones y el auditor elige.
                _conflicto.value = Conflicto(punto, guardado)
            } else {
                abrir(punto, guardarEnCatalogo = guardado == null)
            }
        }
    }

    /** El auditor eligió el QR: se actualiza el catálogo con lo que trae. */
    fun usarQr() {
        val c = _conflicto.value ?: return
        _conflicto.value = null
        viewModelScope.launch { abrir(c.qr, guardarEnCatalogo = true) }
    }

    /** El auditor eligió lo guardado: se inspecciona con el inventario del catálogo y el QR se ignora. */
    fun usarGuardado() {
        val c = _conflicto.value ?: return
        _conflicto.value = null
        viewModelScope.launch { abrir(c.guardado, guardarEnCatalogo = false) }
    }

    /** Cerró el aviso sin elegir: se puede volver a escanear. */
    fun cancelarConflicto() {
        _conflicto.value = null
        ocupado = false
    }

    private suspend fun abrir(punto: PuntoControl, guardarEnCatalogo: Boolean) {
        try {
            if (guardarEnCatalogo) catalogo.guardar(punto)
            _aviso.value = null
            _leido.value = punto.codigo
        } catch (e: Exception) {
            _aviso.value = "No se pudo guardar el punto: ${e.message}"
            ocupado = false
        }
    }

    fun navegado() {
        _leido.value = null
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { EscanearViewModel((this[APPLICATION_KEY] as SeguVerApp).catalogo) }
        }
    }
}
