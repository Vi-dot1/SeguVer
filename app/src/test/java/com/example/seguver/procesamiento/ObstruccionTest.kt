package com.example.seguver.procesamiento

import com.example.seguver.datos.ClaseDeteccion
import com.example.seguver.deteccion.Recuadro
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObstruccionTest {
    // Extintor de ejemplo: 35 de ancho por 100 de alto.
    private val esperada = 0.35

    @Test
    fun equipoCompletoNoEstaObstruido() {
        assertFalse(Obstruccion.estaObstruido(Recuadro(0.0, 0.0, 35.0, 100.0), esperada))
    }

    @Test
    fun tapadoMitadInferiorEstaObstruido() {
        // Solo se ve la mitad de arriba: 35 x 50, proporción 0.70, visibilidad 0.50.
        assertTrue(Obstruccion.estaObstruido(Recuadro(0.0, 0.0, 35.0, 50.0), esperada))
    }

    @Test
    fun tapadoMitadLateralEstaObstruido() {
        // Solo se ve la mitad izquierda: 17.5 x 100, proporción 0.175, visibilidad 0.50.
        assertTrue(Obstruccion.estaObstruido(Recuadro(0.0, 0.0, 17.5, 100.0), esperada))
    }

    @Test
    fun pocoTapadoNoEstaObstruido() {
        // Se ve el 80 % del alto: 35 x 80, proporción 0.4375, visibilidad 0.80.
        assertFalse(Obstruccion.estaObstruido(Recuadro(0.0, 0.0, 35.0, 80.0), esperada))
    }

    @Test
    fun tlEsNegativaSiFaltaAltoYPositivaSiFaltaAncho() {
        assertEquals(-1.0, Obstruccion.desviacionTl(obtenida = 0.70, esperada = 0.35), 1e-9)
        assertEquals(0.5, Obstruccion.desviacionTl(obtenida = 0.175, esperada = 0.35), 1e-9)
    }

    @Test
    fun soloElExtintorTieneProporcionEsperada() {
        assertEquals(Umbrales.PROP_ESPERADA_EXTINTOR, Obstruccion.propEsperada(ClaseDeteccion.EXTINTOR))
        assertNull(Obstruccion.propEsperada(ClaseDeteccion.CAJA))
    }

    // --- Intersección de áreas ---

    private val extintor = Recuadro(0.0, 0.0, 40.0, 100.0) // área 4000

    @Test
    fun sinTocarseInterseccionEsCero() {
        assertEquals(0.0, Obstruccion.interseccion(extintor, Recuadro(100.0, 0.0, 140.0, 100.0)), 1e-9)
    }

    @Test
    fun mismoRecuadroIouEsUno() {
        assertEquals(1.0, Obstruccion.iou(extintor, extintor), 1e-9)
    }

    @Test
    fun cajaParcialDaIouYFraccionDistintos() {
        // Comparten 20 x 40 = 800. Unión = 4000 + 3600 - 800 = 6800.
        val caja = Recuadro(20.0, 60.0, 80.0, 120.0)
        assertEquals(800.0, Obstruccion.interseccion(extintor, caja), 1e-9)
        assertEquals(800.0 / 6800.0, Obstruccion.iou(extintor, caja), 1e-9)
        assertEquals(0.20, Obstruccion.fraccionCubierta(extintor, caja), 1e-9)
    }

    @Test
    fun cajaGrandeTapaTodoAunqueIouSeaBajo() {
        // Por esto la regla usa fraccionCubierta y no IoU.
        val cajaGrande = Recuadro(-100.0, -100.0, 200.0, 300.0)
        assertEquals(1.0, Obstruccion.fraccionCubierta(extintor, cajaGrande), 1e-9)
        assertTrue(Obstruccion.iou(extintor, cajaGrande) < 0.1)
    }
}
