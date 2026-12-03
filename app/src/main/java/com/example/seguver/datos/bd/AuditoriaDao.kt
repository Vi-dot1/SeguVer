package com.example.seguver.datos.bd

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.seguver.datos.ReglaHallazgo
import com.example.seguver.datos.ResultadoInspeccion
import kotlinx.coroutines.flow.Flow

/** Una inspección con el código y el nombre de su punto, para las listas. */
data class FilaInspeccion(
    val auditoriaId: Long,
    val codigo: String,
    val nombre: String,
    val hora: Long,
    val resultado: ResultadoInspeccion,
    val inspeccionId: Long,
)

data class FilaHallazgo(val inspeccionId: Long, val regla: ReglaHallazgo)

@Dao
interface AuditoriaDao {

    // ---------- Lecturas que observan las pantallas (Flow: se vuelven a emitir cuando cambia la tabla) ----------

    @Query("SELECT * FROM auditoria ORDER BY fecha_inicio DESC")
    fun auditorias(): Flow<List<AuditoriaEntidad>>

    @Query(
        """SELECT i.auditoria_id AS auditoriaId, p.codigo, p.zona_especifica AS nombre,
                  i.cierre_inspeccion AS hora, i.resultado_derivado AS resultado, i.id AS inspeccionId
           FROM inspeccion_punto i JOIN punto_control p ON p.id = i.punto_control_id"""
    )
    fun inspecciones(): Flow<List<FilaInspeccion>>

    @Query("SELECT inspeccion_id AS inspeccionId, regla FROM hallazgo")
    fun hallazgos(): Flow<List<FilaHallazgo>>

    // ---------- Auditoría ----------

    @Insert
    suspend fun insertar(auditoria: AuditoriaEntidad): Long

    @Query("UPDATE auditoria SET estado = 'CERRADA', fecha_fin = :fin WHERE id = :id")
    suspend fun cerrar(id: Long, fin: Long)

    @Query("UPDATE auditoria SET ubicacion_id = :ubicacionId WHERE id = :id AND ubicacion_id IS NULL")
    suspend fun asignarUbicacion(id: Long, ubicacionId: Long)

    // ---------- Catálogo ----------

    @Query("SELECT id FROM ubicacion WHERE nombre = :nombre")
    suspend fun idUbicacion(nombre: String): Long?

    @Insert
    suspend fun insertar(ubicacion: UbicacionEntidad): Long

    @Query("SELECT * FROM punto_control WHERE codigo = :codigo")
    suspend fun punto(codigo: String): PuntoControlEntidad?

    @Insert
    suspend fun insertar(punto: PuntoControlEntidad): Long

    @Update
    suspend fun actualizar(punto: PuntoControlEntidad)

    @Query("SELECT * FROM inventario_esperado WHERE punto_control_id = :puntoId")
    suspend fun inventario(puntoId: Long): List<InventarioEsperadoEntidad>

    @Insert
    suspend fun insertar(inventario: InventarioEsperadoEntidad): Long

    @Update
    suspend fun actualizar(inventario: InventarioEsperadoEntidad)

    // ---------- Inspección ----------

    @Query(
        """SELECT c.ruta_archivo_local FROM captura_evidencia c
           JOIN inspeccion_punto i ON i.id = c.inspeccion_id
           WHERE i.auditoria_id = :auditoriaId AND i.punto_control_id = :puntoId"""
    )
    suspend fun rutasDeInspeccion(auditoriaId: Long, puntoId: Long): List<String>

    /** Por CASCADE también borra sus capturas, detecciones y hallazgos. */
    @Query("DELETE FROM inspeccion_punto WHERE auditoria_id = :auditoriaId AND punto_control_id = :puntoId")
    suspend fun borrarInspeccion(auditoriaId: Long, puntoId: Long)

    @Insert
    suspend fun insertar(inspeccion: InspeccionPuntoEntidad): Long

    @Insert
    suspend fun insertar(captura: CapturaEvidenciaEntidad): Long

    @Insert
    suspend fun insertarDetecciones(detecciones: List<DeteccionModeloEntidad>)

    @Insert
    suspend fun insertarHallazgos(hallazgos: List<HallazgoEntidad>)
}
