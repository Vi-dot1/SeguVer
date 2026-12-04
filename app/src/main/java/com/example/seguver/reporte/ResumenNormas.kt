package com.example.seguver.reporte

import com.example.seguver.conciliacion.Conciliacion
import com.example.seguver.datos.Categoria
import com.example.seguver.datos.PuntoInforme
import com.example.seguver.datos.ReglaHallazgo

/** Una regla de la norma que falló, y en qué puntos (códigos). */
data class Incumplimiento(val regla: ReglaHallazgo, val codigos: List<String>)

/**
 * Cómo quedó una norma en la auditoría. evaluadaEn: los puntos donde se revisó al menos una de sus reglas.
 * Cumple si en ninguno de esos puntos salió un hallazgo con esa norma.
 */
data class CumplimientoNorma(
    val norma: String,
    val categorias: List<Categoria>,
    val evaluadaEn: List<String>,
    val incumplimientos: List<Incumplimiento>,
) {
    val cumple: Boolean get() = incumplimientos.isEmpty()
    val puntosQueFallan: Int get() = incumplimientos.flatMap { it.codigos }.toSet().size
}

/**
 * Agrupa por norma lo que se evaluó y lo que falló en todos los puntos. Primero las que no se cumplen.
 * Solo cuenta lo que la app revisa (Conciliacion.reglasEvaluadas): una norma que no se evaluó no aparece como cumplida.
 */
fun cumplimientoPorNorma(puntos: List<PuntoInforme>): List<CumplimientoNorma> {
    val evaluadaEn = linkedMapOf<String, MutableSet<String>>()
    val categorias = linkedMapOf<String, MutableSet<Categoria>>()
    val fallas = linkedMapOf<String, LinkedHashMap<ReglaHallazgo, MutableSet<String>>>()
    for (p in puntos) {
        for (regla in p.esperados.flatMap { Conciliacion.reglasEvaluadas(it) }) {
            evaluadaEn.getOrPut(regla.norma) { linkedSetOf() } += p.codigo
            categorias.getOrPut(regla.norma) { linkedSetOf() } += regla.categoria
        }
        for (h in p.hallazgos) {
            // Por si el catálogo cambió después de la inspección: el hallazgo guardado cuenta igual.
            evaluadaEn.getOrPut(h.regla.norma) { linkedSetOf() } += p.codigo
            categorias.getOrPut(h.regla.norma) { linkedSetOf() } += h.regla.categoria
            fallas.getOrPut(h.regla.norma) { linkedMapOf() }.getOrPut(h.regla) { linkedSetOf() } += p.codigo
        }
    }
    return evaluadaEn.map { (norma, codigos) ->
        CumplimientoNorma(
            norma,
            categorias.getValue(norma).sortedBy { it.ordinal },
            codigos.toList(),
            fallas[norma].orEmpty().map { (regla, enPuntos) -> Incumplimiento(regla, enPuntos.toList()) },
        )
    }.sortedBy { it.cumple }
}

/** Lo que la norma pide para los equipos auditados y la app no mide: se deja dicho que requiere revisión a mano. */
fun reglasNoVerificadas(puntos: List<PuntoInforme>): List<ReglaHallazgo> {
    val categorias = puntos.flatMap { p -> p.esperados.map { it.categoria } }.toSet()
    return ReglaHallazgo.entries.filter { it.categoria in categorias && it !in Conciliacion.reglasVerificables(it.categoria) }
}
