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

/**
 * Lee el QR del punto con la cámara, lo guarda en el catálogo y avisa a la pantalla para que abra la inspección.
 * También expone los puntos ya guardados, para elegir uno sin escanear.
 */
/** codigoPorIdQr: qué punto abre cada QR impreso (ver PuntoControl.idDeQr). */
class EscanearViewModel(catalogo: CatalogoRepositorio, private val codigoPorIdQr: Map<Int, String>) : ViewModel() {

    val puntos: StateFlow<List<PuntoControl>> =
        catalogo.puntos.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val lector = LectorQr()

    // El código del punto recién leído: la pantalla navega una vez y llama a navegado().
    private val _leido = MutableStateFlow<String?>(null)
    val leido: StateFlow<String?> = _leido.asStateFlow()

    private val _aviso = MutableStateFlow<String?>(null)
    val aviso: StateFlow<String?> = _aviso.asStateFlow()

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
        val id = PuntoControl.idDeQr(texto)
        val codigo = id?.let { codigoPorIdQr[it] }
        if (codigo == null) {
            _aviso.value = if (id == null) "Este QR no es de un punto de SeguVer." else "El QR $id no corresponde a ningún punto."
            return
        }
        ocupado = true
        _aviso.value = null
        _leido.value = codigo
    }

    fun navegado() {
        _leido.value = null
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as SeguVerApp
                EscanearViewModel(app.catalogo, app.codigoPorIdQr)
            }
        }
    }
}
