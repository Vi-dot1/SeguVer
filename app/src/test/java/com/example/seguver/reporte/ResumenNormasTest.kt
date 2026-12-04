package com.example.seguver.reporte

import com.example.seguver.conciliacion.EquipoEsperado
import com.example.seguver.datos.Categoria
import com.example.seguver.datos.HallazgoInforme
import com.example.seguver.datos.PuntoInforme
import com.example.seguver.datos.ReglaHallazgo
import com.example.seguver.datos.ResultadoInspeccion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResumenNormasTest {

    private fun punto(codigo: String, esperados: List<EquipoEsperado>, vararg hallazgos: ReglaHallazgo) = PuntoInforme(
        codigo, codigo, "Campus", 0, 0, ResultadoInspeccion.CONFORME,
        hallazgos.map { HallazgoInforme(it, null) }, emptyList(), esperados,
    )

    private val extintor = EquipoEsperado(1, Categoria.EXTINTOR, 1, requiereSenalizacion = true)
    private val pulsador = EquipoEsperado(2, Categoria.ALARMA, 1, requiereSenalizacion = false)

    @Test
    fun unaNormaConUnHallazgoNoSeCumpleYDiceEnQuePunto() {
        val resumen = cumplimientoPorNorma(
            listOf(punto("PB-01", listOf(extintor, pulsador), ReglaHallazgo.EXTINTOR_OBSTRUIDO), punto("PB-02", listOf(extintor, pulsador))),
        )
        val extintores = resumen.first { it.norma == ReglaHallazgo.EXTINTOR_OBSTRUIDO.norma }
        assertFalse(extintores.cumple)
        assertEquals(listOf("PB-01", "PB-02"), extintores.evaluadaEn)
        assertEquals(listOf(Incumplimiento(ReglaHallazgo.EXTINTOR_OBSTRUIDO, listOf("PB-01"))), extintores.incumplimientos)
        assertTrue(resumen.first { it.norma == ReglaHallazgo.ALARMA_AUSENTE.norma }.cumple)
        // Las que no se cumplen van primero.
        assertFalse(resumen.first().cumple)
    }

    @Test
    fun unaNormaDeUnEquipoQueNoSeEsperabaNoAparece() {
        val resumen = cumplimientoPorNorma(listOf(punto("PB-02", listOf(pulsador))))
        assertEquals(listOf(ReglaHallazgo.ALARMA_AUSENTE.norma), resumen.map { it.norma })
    }

    @Test
    fun loQueNoSeMideQuedaComoNoVerificado() {
        val noVerificadas = reglasNoVerificadas(listOf(punto("PB-01", listOf(extintor))))
        assertEquals(listOf(ReglaHallazgo.EXTINTOR_ALTURA_FUERA_NORMA), noVerificadas)
    }
}
