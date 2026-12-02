package com.example.seguver.procesamiento

import com.example.seguver.datos.ClaseDeteccion
import com.example.seguver.deteccion.Deteccion
import com.example.seguver.deteccion.Recuadro
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SenalizacionTest {

    private fun det(clase: ClaseDeteccion, r: Recuadro) = Deteccion(clase, 0.9f, r)

    // Gabinete de extintor de 50 x 100 con su borde superior en y = 200.
    private val extintor = det(ClaseDeteccion.EXTINTOR, Recuadro(100.0, 200.0, 150.0, 300.0))

    @Test
    fun senalJustoEncimaYCentradaEsSenalizado() {
        val senal = det(ClaseDeteccion.SENAL_EQUIPO, Recuadro(105.0, 140.0, 145.0, 190.0)) // 10 px arriba
        assertEquals(true, Senalizacion.estaSenalizado(extintor, listOf(extintor, senal)))
    }

    @Test
    fun senalDemasiadoArribaNoCuenta() {
        // 150 px de separación con un equipo de 100 de alto: más de 1 altura.
        val senal = det(ClaseDeteccion.SENAL_EQUIPO, Recuadro(105.0, 0.0, 145.0, 50.0))
        assertEquals(false, Senalizacion.estaSenalizado(extintor, listOf(extintor, senal)))
    }

    @Test
    fun senalCorridaAlCostadoNoCuenta() {
        // Centro de la señal a 100 px del centro del extintor (2 anchos).
        val senal = det(ClaseDeteccion.SENAL_EQUIPO, Recuadro(205.0, 140.0, 245.0, 190.0))
        assertFalse(Senalizacion.estaEncima(senal.recuadro, extintor.recuadro))
    }

    @Test
    fun letreroPegadoArribaDeLaPuertaCuenta() {
        // Caso real de las pruebas del 01-12: el letrero está sobre la puerta misma, dentro de su recuadro,
        // en la franja superior (puerta de 200 de alto, letrero centrado en y = 230, a 30 del borde).
        val puerta = det(ClaseDeteccion.PUERTA_SALIDA, Recuadro(100.0, 200.0, 200.0, 400.0))
        val letrero = det(ClaseDeteccion.LETRERO_SALIDA, Recuadro(130.0, 215.0, 170.0, 245.0))
        assertEquals(true, Senalizacion.estaSenalizado(puerta, listOf(puerta, letrero)))
    }

    @Test
    fun senalALaMitadDelEquipoNoCuenta() {
        // Centro de la señal a la mitad del extintor (y = 250): no está arriba.
        val senal = det(ClaseDeteccion.SENAL_EQUIPO, Recuadro(105.0, 230.0, 145.0, 270.0))
        assertFalse(Senalizacion.estaEncima(senal.recuadro, extintor.recuadro))
    }

    @Test
    fun senalDebajoNoCuenta() {
        val senal = det(ClaseDeteccion.SENAL_EQUIPO, Recuadro(105.0, 310.0, 145.0, 350.0))
        assertFalse(Senalizacion.estaEncima(senal.recuadro, extintor.recuadro))
    }

    @Test
    fun senalPegadaQueTocaElBordeCuenta() {
        // La señal baja un poco sobre el borde del gabinete, pero su centro sigue arriba.
        val senal = det(ClaseDeteccion.SENAL_EQUIPO, Recuadro(105.0, 160.0, 145.0, 210.0))
        assertTrue(Senalizacion.estaEncima(senal.recuadro, extintor.recuadro))
    }

    @Test
    fun puertaUsaElLetreroDeSalidaNoLaSenalDeEquipo() {
        val puerta = det(ClaseDeteccion.PUERTA_SALIDA, Recuadro(100.0, 200.0, 200.0, 400.0))
        val letrero = det(ClaseDeteccion.LETRERO_SALIDA, Recuadro(130.0, 150.0, 170.0, 180.0))
        val senalEquipo = det(ClaseDeteccion.SENAL_EQUIPO, Recuadro(130.0, 150.0, 170.0, 180.0))
        assertEquals(true, Senalizacion.estaSenalizado(puerta, listOf(puerta, letrero)))
        assertEquals(false, Senalizacion.estaSenalizado(puerta, listOf(puerta, senalEquipo)))
    }

    @Test
    fun clasesSinSenalRequeridaDevuelvenNull() {
        val pulsador = det(ClaseDeteccion.PULSADOR, Recuadro(0.0, 0.0, 10.0, 10.0))
        assertNull(Senalizacion.estaSenalizado(pulsador, listOf(pulsador)))
    }
}
