package com.example.seguver.datos

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.room.withTransaction
import com.example.seguver.conciliacion.EquipoEsperado
import com.example.seguver.conciliacion.ResultadoConciliacion
import com.example.seguver.datos.bd.AuditoriaEntidad
import com.example.seguver.datos.bd.CapturaEvidenciaEntidad
import com.example.seguver.datos.bd.DeteccionModeloEntidad
import com.example.seguver.datos.bd.EstadoAuditoria
import com.example.seguver.datos.bd.HallazgoEntidad
import com.example.seguver.datos.bd.InspeccionPuntoEntidad
import com.example.seguver.datos.bd.MetodoAcceso
import com.example.seguver.datos.bd.SeguVerBD
import com.example.seguver.deteccion.Deteccion
import com.example.seguver.deteccion.Recuadro
import com.example.seguver.procesamiento.ElementoEvaluado
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

/** Una foto del punto. ruta: relativa a filesDir (AGENTS.md §4); ancho y alto de la foto original, para escalar los recuadros. */
data class CapturaGuardada(
    val id: Long,
    val ruta: String,
    val ancho: Int,
    val alto: Int,
    val elementos: List<ElementoEvaluado>,
)

/** Un punto ya inspeccionado, como lo muestran las listas. */
data class InspeccionResumen(
    val codigo: String,
    val nombre: String,
    val hora: Long,
    val resultado: ResultadoInspeccion,
    val reglas: List<ReglaHallazgo>,
)

data class Auditoria(
    val id: Long,
    val inicio: Long,
    val cerrada: Boolean,
    val puntos: List<InspeccionResumen>,
) {
    fun cuantos(resultado: ResultadoInspeccion): Int = puntos.count { it.resultado == resultado }
}

/** Una foto del informe con lo que se detectó en ella. ruta: relativa a filesDir. */
data class FotoInforme(
    val id: Long,
    val ruta: String,
    val ancho: Int,
    val alto: Int,
    val fechaHora: Long,
    val elementos: List<ElementoEvaluado>,
)

/** capturaId: la foto que lo evidencia; null en una ausencia (no hay foto de algo que no está). */
data class HallazgoInforme(val regla: ReglaHallazgo, val capturaId: Long?)

data class PuntoInforme(
    val codigo: String,
    val nombre: String,
    val ubicacion: String,
    val inicio: Long,
    val cierre: Long,
    val resultado: ResultadoInspeccion,
    val hallazgos: List<HallazgoInforme>,
    val fotos: List<FotoInforme>,
    // Lo que debía haber, para saber qué reglas se evaluaron en el punto (resumen por norma del informe).
    val esperados: List<EquipoEsperado>,
)

/** Todo lo que necesita el informe PDF de una auditoría. */
data class DatosInforme(
    val auditoriaId: Long,
    val inicio: Long,
    val fin: Long?,
    val cerrada: Boolean,
    val puntos: List<PuntoInforme>,
)

/**
 * Auditorías y fotos. Las pantallas no conocen Room: ven estas funciones y los modelos de arriba.
 * Orquesta; las decisiones (hallazgos, resultado) ya vienen hechas por la conciliación.
 */
class AuditoriaRepositorio(private val bd: SeguVerBD, private val filesDir: File, private val catalogo: CatalogoRepositorio) {

    private val dao = bd.auditorias()

    /** Arma las auditorías con sus puntos a partir de tres consultas que Room vuelve a emitir cuando algo cambia. */
    val auditorias: Flow<List<Auditoria>> = combine(dao.auditorias(), dao.inspecciones(), dao.hallazgos()) { auds, insps, halls ->
        val reglas = halls.groupBy({ it.inspeccionId }, { it.regla })
        val porAuditoria = insps.groupBy { it.auditoriaId }
        auds.map { a ->
            val puntos = porAuditoria[a.id].orEmpty().map {
                InspeccionResumen(it.codigo, it.nombre, it.hora, it.resultado, reglas[it.inspeccionId].orEmpty())
            }
            Auditoria(a.id, a.fechaInicio, a.estado == EstadoAuditoria.CERRADA, puntos)
        }
    }

    fun auditoria(id: Long): Flow<Auditoria?> = auditorias.map { lista -> lista.find { it.id == id } }

    /** Lee la auditoría completa en una transacción, para que el informe no mezcle datos de antes y después de guardar un punto. */
    suspend fun datosInforme(auditoriaId: Long): DatosInforme? = bd.withTransaction {
        val auditoria = dao.auditoria(auditoriaId) ?: return@withTransaction null
        val detecciones = dao.deteccionesDeAuditoria(auditoriaId).groupBy { it.capturaId }
        val capturas = dao.capturasDeAuditoria(auditoriaId).groupBy { it.inspeccionId }
        val hallazgos = dao.hallazgosDeAuditoria(auditoriaId).groupBy { it.inspeccionId }
        val puntos = dao.inspeccionesDeAuditoria(auditoriaId).map { i ->
            PuntoInforme(
                i.codigo, i.nombre, i.ubicacion, i.inicio, i.cierre, i.resultado,
                hallazgos = hallazgos[i.inspeccionId].orEmpty().map { HallazgoInforme(it.regla, it.capturaEvidenciaId) },
                fotos = capturas[i.inspeccionId].orEmpty().map { c ->
                    FotoInforme(c.id, c.ruta, c.ancho, c.alto, c.fechaHora, detecciones[c.id].orEmpty().map { it.aElemento() })
                },
                esperados = catalogo.punto(i.codigo)?.equipos.orEmpty(),
            )
        }
        DatosInforme(auditoria.id, auditoria.fechaInicio, auditoria.fechaFin, auditoria.estado == EstadoAuditoria.CERRADA, puntos)
    }

    suspend fun nueva(): Long = dao.insertar(AuditoriaEntidad(fechaInicio = System.currentTimeMillis()))

    suspend fun cerrar(auditoriaId: Long) = dao.cerrar(auditoriaId, System.currentTimeMillis())

    /**
     * Guarda la inspección de un punto en una sola transacción: si algo falla no queda nada a medias.
     * Repetir un punto reemplaza su inspección anterior (y borra sus fotos del disco).
     */
    suspend fun guardarPunto(
        auditoriaId: Long,
        punto: PuntoControl,
        metodo: MetodoAcceso,
        inicio: Long,
        capturas: List<CapturaGuardada>,
        conciliacion: ResultadoConciliacion,
    ) {
        val fotosViejas = bd.withTransaction {
            // El catálogo se actualiza con lo que trajo el QR, en la misma transacción que la inspección.
            val puntoId = catalogo.guardar(punto)
            dao.asignarUbicacion(auditoriaId, checkNotNull(dao.punto(punto.codigo)).ubicacionId)
            val inventarioPorCategoria = dao.inventario(puntoId).associateBy { it.categoria }

            val viejas = dao.rutasDeInspeccion(auditoriaId, puntoId)
            dao.borrarInspeccion(auditoriaId, puntoId)
            val inspeccionId = dao.insertar(
                InspeccionPuntoEntidad(
                    auditoriaId = auditoriaId, puntoControlId = puntoId, inicio = inicio,
                    cierre = System.currentTimeMillis(), metodoAcceso = metodo, resultado = conciliacion.resultado,
                )
            )
            // La conciliación numera las capturas 1, 2, 3…; en la base cada una recibe su propio id.
            val idCaptura = capturas.associate { c ->
                val id = dao.insertar(CapturaEvidenciaEntidad(0, inspeccionId, c.ruta, c.ancho, c.alto, System.currentTimeMillis()))
                dao.insertarDetecciones(c.elementos.map { it.aEntidad(id) })
                c.id to id
            }
            val categoriaDeEquipo = punto.equipos.associate { it.id to it.categoria }
            dao.insertarHallazgos(conciliacion.hallazgos.map { h ->
                HallazgoEntidad(
                    inspeccionId = inspeccionId,
                    inventarioId = checkNotNull(inventarioPorCategoria[categoriaDeEquipo[h.equipoId]]).id,
                    regla = h.regla,
                    capturaEvidenciaId = h.capturaId?.let { checkNotNull(idCaptura[it]) },
                )
            })
            viejas - capturas.map { it.ruta }.toSet()
        }
        borrarFotos(fotosViejas)
    }

    /** Borra fotos que ya no referencia la base: las reemplazadas al repetir un punto o las de una inspección descartada. */
    suspend fun borrarFotos(rutas: Collection<String>) = withContext(Dispatchers.IO) {
        rutas.forEach { File(filesDir, it).delete() }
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

private fun ElementoEvaluado.aEntidad(capturaId: Long) = DeteccionModeloEntidad(
    capturaId = capturaId,
    clase = deteccion.clase,
    confianza = deteccion.confianza,
    x1 = deteccion.recuadro.x1, y1 = deteccion.recuadro.y1, x2 = deteccion.recuadro.x2, y2 = deteccion.recuadro.y2,
    visibilidad = visibilidad,
    obstruido = obstruido,
    fraccionPiloto = fraccionPiloto,
    pilotoEncendido = pilotoEncendido,
    senalizado = senalizado,
)

private fun DeteccionModeloEntidad.aElemento() = ElementoEvaluado(
    Deteccion(clase, confianza, Recuadro(x1, y1, x2, y2)),
    visibilidad = visibilidad,
    obstruido = obstruido,
    fraccionPiloto = fraccionPiloto,
    pilotoEncendido = pilotoEncendido,
    senalizado = senalizado,
)
