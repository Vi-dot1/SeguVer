package com.example.seguver.datos

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.seguver.conciliacion.ResultadoConciliacion
import com.example.seguver.procesamiento.ElementoEvaluado
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicLong

/** Una foto del punto. ruta: relativa a filesDir (AGENTS.md §4); ancho y alto de la foto original, para escalar los recuadros. */
data class CapturaGuardada(
    val id: Long,
    val ruta: String,
    val ancho: Int,
    val alto: Int,
    val elementos: List<ElementoEvaluado>,
)

data class InspeccionPunto(
    val punto: PuntoControl,
    val hora: Long,
    val capturas: List<CapturaGuardada>,
    val conciliacion: ResultadoConciliacion,
)

data class Auditoria(
    val id: Long,
    val inicio: Long,
    val cerrada: Boolean = false,
    val puntos: List<InspeccionPunto> = emptyList(),
) {
    fun cuantos(resultado: ResultadoInspeccion): Int = puntos.count { it.conciliacion.resultado == resultado }
}

/**
 * Auditorías y fotos. Por ahora en memoria: se pierden al cerrar la app. Las pantallas solo usan estas
 * funciones, así que al pasar a Room cambia esta clase y nada más.
 */
class AuditoriaRepositorio(private val filesDir: File) {

    private val _auditorias = MutableStateFlow<List<Auditoria>>(emptyList())
    val auditorias: StateFlow<List<Auditoria>> = _auditorias.asStateFlow()

    private val siguienteId = AtomicLong(1)

    fun auditoria(id: Long): Flow<Auditoria?> = auditorias.map { lista -> lista.find { it.id == id } }

    fun nueva(): Long {
        val id = siguienteId.getAndIncrement()
        _auditorias.update { it + Auditoria(id, System.currentTimeMillis()) }
        return id
    }

    /** Volver a inspeccionar un punto reemplaza su resultado anterior. */
    fun guardarPunto(auditoriaId: Long, inspeccion: InspeccionPunto) = cambiar(auditoriaId) { a ->
        a.copy(puntos = a.puntos.filter { it.punto.codigo != inspeccion.punto.codigo } + inspeccion)
    }

    fun cerrar(auditoriaId: Long) = cambiar(auditoriaId) { it.copy(cerrada = true) }

    private fun cambiar(id: Long, cambio: (Auditoria) -> Auditoria) {
        _auditorias.update { lista -> lista.map { if (it.id == id) cambio(it) else it } }
    }

    /** Escribe la foto en JPEG y devuelve su ruta relativa. */
    suspend fun guardarFoto(auditoriaId: Long, codigo: String, foto: Bitmap): String = withContext(Dispatchers.IO) {
        val ruta = "capturas/auditoria-$auditoriaId/$codigo-${System.currentTimeMillis()}.jpg"
        val archivo = File(filesDir, ruta)
        archivo.parentFile?.mkdirs()
        archivo.outputStream().use { foto.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        ruta
    }

    /** La foto achicada 4 veces: alcanza para una miniatura y ocupa 16 veces menos memoria. */
    suspend fun miniatura(ruta: String): Bitmap? = withContext(Dispatchers.IO) {
        BitmapFactory.decodeFile(File(filesDir, ruta).path, BitmapFactory.Options().apply { inSampleSize = 4 })
    }
}
