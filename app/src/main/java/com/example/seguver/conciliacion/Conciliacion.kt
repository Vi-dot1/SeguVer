package com.example.seguver.conciliacion

import com.example.seguver.datos.Categoria
import com.example.seguver.datos.ReglaHallazgo
import com.example.seguver.datos.ResultadoInspeccion
import com.example.seguver.datos.TipoHallazgo
import com.example.seguver.procesamiento.ElementoEvaluado

/** Una fila de inventario_esperado: en este punto debe haber `cantidad` equipos de `categoria`. */
data class EquipoEsperado(val id: Long, val categoria: Categoria, val cantidad: Int, val requiereSenalizacion: Boolean)

/** Una foto del punto con sus detecciones ya evaluadas. */
data class CapturaEvaluada(val id: Long, val elementos: List<ElementoEvaluado>)

/** capturaId: la foto que lo evidencia; null si es una ausencia (no hay foto de algo que no está). */
data class Hallazgo(val equipoId: Long, val regla: ReglaHallazgo, val capturaId: Long?)

data class ResultadoConciliacion(val hallazgos: List<Hallazgo>, val resultado: ResultadoInspeccion)

/**
 * Inventario esperado contra detectado (docs/base-de-datos.md, «Conciliación»). Recibe todas las capturas
 * de la inspección y recalcula todo desde cero: si una foto posterior encuentra un equipo, su ausencia desaparece.
 */
object Conciliacion {

    fun contar(captura: CapturaEvaluada, categoria: Categoria): Int =
        captura.elementos.count { it.deteccion.clase.categoria == categoria }

    // La foto con más equipos de la categoría; null si no aparece en ninguna.
    // Se toma el máximo y no la suma: tres fotos del mismo extintor son un extintor.
    fun mejorCaptura(capturas: List<CapturaEvaluada>, categoria: Categoria): CapturaEvaluada? =
        capturas.maxByOrNull { contar(it, categoria) }?.takeIf { contar(it, categoria) > 0 }

    // Cuántos se vieron: el de la mejor foto, 0 si no aparece en ninguna.
    fun detectados(capturas: List<CapturaEvaluada>, categoria: Categoria): Int =
        mejorCaptura(capturas, categoria)?.let { contar(it, categoria) } ?: 0

    fun hallazgoDeInventario(esperado: EquipoEsperado, capturas: List<CapturaEvaluada>): Hallazgo? {
        val mejor = mejorCaptura(capturas, esperado.categoria)
            ?: return Hallazgo(esperado.id, ReglaHallazgo.ausente(esperado.categoria), null)
        if (contar(mejor, esperado.categoria) < esperado.cantidad) {
            return Hallazgo(esperado.id, ReglaHallazgo.incompleto(esperado.categoria), mejor.id)
        }
        return null
    }

    // Con `any`, dos extintores obstruidos en la misma foto dan un solo hallazgo: uno por equipo esperado y regla.
    fun hallazgosDeCondicion(esperado: EquipoEsperado, captura: CapturaEvaluada): List<Hallazgo> {
        val elementos = captura.elementos.filter { it.deteccion.clase.categoria == esperado.categoria }
        val reglas = mutableListOf<ReglaHallazgo>()
        if (elementos.any { it.obstruido }) {
            ReglaHallazgo.obstruido(esperado.categoria)?.let { reglas += it }
        }
        if (esperado.requiereSenalizacion && elementos.any { it.senalizado == false }) {
            ReglaHallazgo.sinSenalizacion(esperado.categoria)?.let { reglas += it }
        }
        if (elementos.any { it.pilotoEncendido == false }) {
            reglas += ReglaHallazgo.LUZ_PILOTO_APAGADO
        }
        return reglas.map { Hallazgo(esperado.id, it, captura.id) }
    }

    fun resultado(hallazgos: List<Hallazgo>): ResultadoInspeccion = when {
        hallazgos.isEmpty() -> ResultadoInspeccion.CONFORME
        hallazgos.all { it.regla.tipoHallazgo == TipoHallazgo.INCOMPLETO } -> ResultadoInspeccion.PARCIAL
        else -> ResultadoInspeccion.NO_CONFORME
    }

    fun conciliar(esperados: List<EquipoEsperado>, capturas: List<CapturaEvaluada>): ResultadoConciliacion {
        val hallazgos = esperados.flatMap { esperado ->
            val mejor = mejorCaptura(capturas, esperado.categoria)
            val condicion = if (mejor == null) emptyList() else hallazgosDeCondicion(esperado, mejor)
            listOfNotNull(hallazgoDeInventario(esperado, capturas)) + condicion
        }
        return ResultadoConciliacion(hallazgos, resultado(hallazgos))
    }
}
