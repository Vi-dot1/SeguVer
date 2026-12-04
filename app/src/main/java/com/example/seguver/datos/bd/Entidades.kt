package com.example.seguver.datos.bd

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.seguver.datos.Categoria
import com.example.seguver.datos.ClaseDeteccion
import com.example.seguver.datos.ReglaHallazgo
import com.example.seguver.datos.ResultadoInspeccion

// Las 8 tablas del informe (Figura 1). Los enum se guardan por nombre como TEXT (conversión propia de Room),
// nunca por posición: agregar un valor no cambia el significado de lo guardado (AGENTS.md §4).

enum class EstadoAuditoria { EN_CURSO, CERRADA }

/** Cómo se identificó el punto: leyendo su QR o eligiéndolo/escribiendo su código cuando el QR no se puede leer. */
enum class MetodoAcceso { QR, CODIGO }

// ---------- Catálogo: se llena con cada punto inspeccionado (los datos vienen en su QR) ----------

@Entity(tableName = "ubicacion", indices = [Index(value = ["nombre"], unique = true)])
data class UbicacionEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    @ColumnInfo(name = "fecha_creacion") val fechaCreacion: Long,
)

@Entity(
    tableName = "punto_control",
    foreignKeys = [ForeignKey(UbicacionEntidad::class, ["id"], ["ubicacion_id"])],
    indices = [Index(value = ["codigo"], unique = true), Index("ubicacion_id")],
)
data class PuntoControlEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "ubicacion_id") val ubicacionId: Long,
    /** El código impreso en el QR (por ejemplo CE-01). También sirve de código de contingencia si el QR no se lee. */
    val codigo: String,
    @ColumnInfo(name = "zona_especifica") val nombre: String,
)

@Entity(
    tableName = "inventario_esperado",
    foreignKeys = [ForeignKey(PuntoControlEntidad::class, ["id"], ["punto_control_id"])],
    // Un renglón por punto y categoría: «en CE-01 debe haber 1 extintor».
    indices = [Index(value = ["punto_control_id", "categoria"], unique = true)],
)
data class InventarioEsperadoEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "punto_control_id") val puntoControlId: Long,
    val categoria: Categoria,
    @ColumnInfo(name = "cantidad_esperada") val cantidadEsperada: Int,
    @ColumnInfo(name = "requiere_senalizacion") val requiereSenalizacion: Boolean,
)

// ---------- Operación: lo que genera cada auditoría ----------

@Entity(
    tableName = "auditoria",
    foreignKeys = [ForeignKey(UbicacionEntidad::class, ["id"], ["ubicacion_id"])],
    indices = [Index("ubicacion_id")],
)
data class AuditoriaEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** null hasta inspeccionar el primer punto: la ubicación sale de su QR. */
    @ColumnInfo(name = "ubicacion_id") val ubicacionId: Long? = null,
    @ColumnInfo(name = "auditor_nombre") val auditorNombre: String? = null,
    @ColumnInfo(name = "fecha_inicio") val fechaInicio: Long,
    @ColumnInfo(name = "fecha_fin") val fechaFin: Long? = null,
    val estado: EstadoAuditoria = EstadoAuditoria.EN_CURSO,
)

@Entity(
    tableName = "inspeccion_punto",
    foreignKeys = [
        // CASCADE: borrar una inspección (al repetir el punto) borra sus capturas, detecciones y hallazgos.
        ForeignKey(AuditoriaEntidad::class, ["id"], ["auditoria_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(PuntoControlEntidad::class, ["id"], ["punto_control_id"]),
    ],
    // Un punto se inspecciona una vez por auditoría; repetirlo reemplaza la inspección anterior.
    indices = [Index(value = ["auditoria_id", "punto_control_id"], unique = true), Index("punto_control_id")],
)
data class InspeccionPuntoEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "auditoria_id") val auditoriaId: Long,
    @ColumnInfo(name = "punto_control_id") val puntoControlId: Long,
    @ColumnInfo(name = "inicio_inspeccion") val inicio: Long,
    @ColumnInfo(name = "cierre_inspeccion") val cierre: Long,
    @ColumnInfo(name = "metodo_acceso") val metodoAcceso: MetodoAcceso,
    /** Nunca se escribe a mano: sale de los hallazgos (Conciliacion.resultado). */
    @ColumnInfo(name = "resultado_derivado") val resultado: ResultadoInspeccion,
)

@Entity(
    tableName = "captura_evidencia",
    foreignKeys = [ForeignKey(InspeccionPuntoEntidad::class, ["id"], ["inspeccion_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("inspeccion_id")],
)
data class CapturaEvidenciaEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "inspeccion_id") val inspeccionId: Long,
    /** Relativa a filesDir; la foto vive en disco, nunca en la base. */
    @ColumnInfo(name = "ruta_archivo_local") val ruta: String,
    val ancho: Int,
    val alto: Int,
    @ColumnInfo(name = "timestamp_captura") val fechaHora: Long,
)

@Entity(
    tableName = "deteccion_modelo",
    foreignKeys = [ForeignKey(CapturaEvidenciaEntidad::class, ["id"], ["captura_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("captura_id")],
)
data class DeteccionModeloEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "captura_id") val capturaId: Long,
    @ColumnInfo(name = "clase_deteccion") val clase: ClaseDeteccion,
    @ColumnInfo(name = "confianza_score") val confianza: Float,
    // Recuadro en píxeles de la foto (ancho y alto en captura_evidencia).
    @ColumnInfo(name = "bbox_x_min") val x1: Double,
    @ColumnInfo(name = "bbox_y_min") val y1: Double,
    @ColumnInfo(name = "bbox_x_max") val x2: Double,
    @ColumnInfo(name = "bbox_y_max") val y2: Double,
    /** Visibilidad por proporción del recuadro contra la esperada (obstrucción); null si la clase no la usa. */
    @ColumnInfo(name = "desviacion_tl") val visibilidad: Double?,
    // Lo que midió cada validación, para poder explicar cada hallazgo.
    val obstruido: Boolean,
    @ColumnInfo(name = "fraccion_piloto") val fraccionPiloto: Double?,
    @ColumnInfo(name = "piloto_encendido") val pilotoEncendido: Boolean?,
    val senalizado: Boolean?,
)

@Entity(
    tableName = "hallazgo",
    foreignKeys = [
        ForeignKey(InspeccionPuntoEntidad::class, ["id"], ["inspeccion_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(InventarioEsperadoEntidad::class, ["id"], ["inventario_id"]),
        ForeignKey(CapturaEvidenciaEntidad::class, ["id"], ["captura_evidencia_id"], onDelete = ForeignKey.SET_NULL),
    ],
    // Un solo hallazgo por equipo esperado y regla en cada inspección, aunque se tomen varias fotos.
    indices = [
        Index(value = ["inspeccion_id", "inventario_id", "regla"], unique = true),
        Index("inventario_id"),
        Index("captura_evidencia_id"),
    ],
)
data class HallazgoEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "inspeccion_id") val inspeccionId: Long,
    /** El equipo esperado que falla; de él salen la categoría y la cantidad esperada. */
    @ColumnInfo(name = "inventario_id") val inventarioId: Long,
    /** La descripción, la norma y la criticidad salen del enum: no se copian a la base. */
    val regla: ReglaHallazgo,
    /** null si es una ausencia: no hay foto de algo que no está. */
    @ColumnInfo(name = "captura_evidencia_id") val capturaEvidenciaId: Long?,
)
