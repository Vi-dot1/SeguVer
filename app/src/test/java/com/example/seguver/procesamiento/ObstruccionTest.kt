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
}
