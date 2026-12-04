package com.example.seguver.ui.zona

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.seguver.SeguVerApp
import com.example.seguver.conciliacion.EquipoEsperado
import com.example.seguver.datos.CatalogoRepositorio
import com.example.seguver.datos.Categoria
import com.example.seguver.datos.PuntoControl
import com.example.seguver.deteccion.generarQr
import com.example.seguver.reporte.hojaQr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Solo el extintor y la salida tienen regla de señalización (ReglaHallazgo.sinSenalizacion). */
val CATEGORIAS_CON_LETRERO = setOf(Categoria.EXTINTOR, Categoria.SALIDA)

/** El formulario de la zona y, una vez guardada, su QR (qr y archivo ≠ null). */
data class EstadoZona(
    val codigo: String = "",
    val nombre: String = "",
    val ubicacion: String = "",
    val cantidades: Map<Categoria, Int> = emptyMap(),
    val conLetrero: Set<Categoria> = CATEGORIAS_CON_LETRERO,
    val guardando: Boolean = false,
    val error: String? = null,
    val punto: PuntoControl? = null,
    val qr: Bitmap? = null,
    val archivo: File? = null,
)

class NuevaZonaViewModel(private val catalogo: CatalogoRepositorio) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoZona())
    val estado: StateFlow<EstadoZona> = _estado.asStateFlow()

    // Se guarda tal cual se escribe: cambiar el texto mientras el teclado escribe hace que se pierdan letras.
    // Las mayúsculas y los espacios se arreglan al guardar.
    fun cambiarCodigo(texto: String) = _estado.update { it.copy(codigo = texto, error = null) }

    fun cambiarNombre(texto: String) = _estado.update { it.copy(nombre = texto, error = null) }

    fun cambiarUbicacion(texto: String) = _estado.update { it.copy(ubicacion = texto, error = null) }

    fun cambiarCantidad(categoria: Categoria, cambio: Int) = _estado.update {
        val nueva = ((it.cantidades[categoria] ?: 0) + cambio).coerceIn(0, MAXIMO_POR_CATEGORIA)
        it.copy(cantidades = it.cantidades + (categoria to nueva), error = null)
    }

    fun alternarLetrero(categoria: Categoria) = _estado.update {
        it.copy(conLetrero = if (categoria in it.conLetrero) it.conLetrero - categoria else it.conLetrero + categoria)
    }

    /** Valida el formulario, guarda el punto en el catálogo y genera su QR. Si el código ya existe, lo actualiza. */
    fun guardar() {
        val e = _estado.value
        if (e.guardando) return
        val codigo = e.codigo.trim().uppercase()
        val error = when {
            !PuntoControl.codigoValido(codigo) -> "El código lleva de 1 a 20 letras, números o guiones (por ejemplo PB-03)."
            e.nombre.isBlank() -> "Falta el nombre de la zona."
            e.cantidades.values.none { it > 0 } -> "Indica al menos un equipo que debe haber en la zona."
            else -> null
        }
        if (error != null) {
            _estado.update { it.copy(error = error) }
            return
        }
        val equipos = Categoria.entries.filter { (e.cantidades[it] ?: 0) > 0 }.mapIndexed { i, c ->
            EquipoEsperado(i + 1L, c, e.cantidades.getValue(c), requiereSenalizacion = c in CATEGORIAS_CON_LETRERO && c in e.conLetrero)
        }
        val punto = PuntoControl(codigo, e.nombre.trim(), equipos, e.ubicacion.trim().ifEmpty { PuntoControl.UBICACION_POR_DEFECTO })
        _estado.update { it.copy(guardando = true) }
        viewModelScope.launch {
            try {
                catalogo.guardar(punto)
                val hoja = withContext(Dispatchers.Default) { hojaQr(generarQr(punto.aJson()), punto) }
                val archivo = catalogo.guardarQr(punto.codigo, hoja)
                _estado.update { it.copy(guardando = false, punto = punto, qr = hoja, archivo = archivo) }
            } catch (ex: Exception) {
                _estado.update { it.copy(guardando = false, error = "No se pudo guardar la zona: ${ex.message}") }
            }
        }
    }

    companion object {
        private const val MAXIMO_POR_CATEGORIA = 20

        val Factory = viewModelFactory {
            initializer { NuevaZonaViewModel((this[APPLICATION_KEY] as SeguVerApp).catalogo) }
        }
    }
}
