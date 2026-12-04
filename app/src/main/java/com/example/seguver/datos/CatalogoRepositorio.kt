package com.example.seguver.datos

import android.graphics.Bitmap
import androidx.room.withTransaction
import com.example.seguver.conciliacion.EquipoEsperado
import com.example.seguver.datos.bd.InventarioEsperadoEntidad
import com.example.seguver.datos.bd.PuntoControlEntidad
import com.example.seguver.datos.bd.SeguVerBD
import com.example.seguver.datos.bd.UbicacionEntidad
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.io.File

/**
 * El catálogo de puntos de control: se arma con los QR escaneados y con «Nueva zona».
 * Cada punto se guarda o actualiza por su código, así conserva su id y las auditorías anteriores siguen apuntando a él.
 */
class CatalogoRepositorio(private val bd: SeguVerBD, private val filesDir: File) {

    private val dao = bd.auditorias()

    /** Todos los puntos guardados, ordenados por código; Room lo vuelve a emitir cuando cambia el catálogo. */
    val puntos: Flow<List<PuntoControl>> = combine(dao.puntos(), dao.inventarios()) { puntos, inventarios ->
        val porPunto = inventarios.groupBy { it.puntoControlId }
        puntos.mapNotNull { p -> armar(p.codigo, p.nombre, p.ubicacion, porPunto[p.id].orEmpty()) }
    }

    suspend fun punto(codigo: String): PuntoControl? = bd.withTransaction {
        val p = dao.punto(codigo) ?: return@withTransaction null
        val ubicacion = dao.nombreUbicacion(p.ubicacionId)
        armar(p.codigo, p.nombre, ubicacion, dao.inventario(p.id))
    }

    /** Guarda el punto y su inventario esperado; devuelve el id del punto en la base. */
    suspend fun guardar(punto: PuntoControl): Long = bd.withTransaction {
        val ubicacionId = dao.idUbicacion(punto.ubicacion)
            ?: dao.insertar(UbicacionEntidad(nombre = punto.ubicacion, fechaCreacion = System.currentTimeMillis()))
        val existente = dao.punto(punto.codigo)
        val puntoId = if (existente == null) {
            dao.insertar(PuntoControlEntidad(ubicacionId = ubicacionId, codigo = punto.codigo, nombre = punto.nombre))
        } else {
            dao.actualizar(existente.copy(ubicacionId = ubicacionId, nombre = punto.nombre))
            existente.id
        }
        val actual = dao.inventario(puntoId).associateBy { it.categoria }
        for (e in punto.equipos) {
            val fila = actual[e.categoria]
            if (fila == null) {
                dao.insertar(InventarioEsperadoEntidad(0, puntoId, e.categoria, e.cantidad, e.requiereSenalizacion))
            } else {
                dao.actualizar(fila.copy(cantidadEsperada = e.cantidad, requiereSenalizacion = e.requiereSenalizacion))
            }
        }
        // Una categoría que el QR nuevo ya no trae no se borra (los hallazgos viejos la referencian): queda en 0.
        val categorias = punto.equipos.map { it.categoria }.toSet()
        for (fila in actual.values) {
            if (fila.categoria !in categorias) dao.actualizar(fila.copy(cantidadEsperada = 0))
        }
        puntoId
    }

    /** Agrega los puntos de la semilla que todavía no están; uno con el mismo código (escaneado o editado) no se toca. */
    suspend fun sembrar(puntos: List<PuntoControl>) = bd.withTransaction {
        for (punto in puntos) {
            if (dao.punto(punto.codigo) == null) guardar(punto)
        }
    }

    /** Escribe la imagen del QR en filesDir/qr/ (la carpeta que comparte el FileProvider) para imprimirla o enviarla. */
    suspend fun guardarQr(codigo: String, imagen: Bitmap): File = withContext(Dispatchers.IO) {
        val archivo = File(filesDir, "qr/qr-$codigo.png")
        archivo.parentFile?.mkdirs()
        archivo.outputStream().use { imagen.compress(Bitmap.CompressFormat.PNG, 100, it) }
        archivo
    }

    /** Cantidad 0 = ya no se espera en el punto. Null si no queda ningún equipo (no se puede inspeccionar). */
    private fun armar(codigo: String, nombre: String, ubicacion: String, inventario: List<InventarioEsperadoEntidad>): PuntoControl? {
        val equipos = inventario.filter { it.cantidadEsperada > 0 }
            .map { EquipoEsperado(it.id, it.categoria, it.cantidadEsperada, it.requiereSenalizacion) }
        if (equipos.isEmpty()) return null
        return PuntoControl(codigo, nombre, equipos, ubicacion)
    }
}
