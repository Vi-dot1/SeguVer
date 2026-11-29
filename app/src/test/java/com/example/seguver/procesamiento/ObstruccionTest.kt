package com.example.seguver.procesamiento

import com.example.seguver.datos.ClaseDeteccion
import com.example.seguver.deteccion.Deteccion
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

    // --- Regla de obstrucción por obstáculos ---

    private fun det(clase: ClaseDeteccion, r: Recuadro) = Deteccion(clase, 0.9f, r)

    @Test
    fun sinObstaculosNoEstaTapado() {
        assertEquals(0.0, Obstruccion.mayorFraccionCubierta(extintor, emptyList()), 1e-9)
        assertFalse(Obstruccion.estaTapadoPorObstaculo(extintor, emptyList()))
    }

    @Test
    fun ignoraLasClasesQueNoSonObstaculo() {
        // Un letrero encima del extintor no lo obstruye.
        val letrero = det(ClaseDeteccion.SENAL_EXTINTOR, extintor)
        assertFalse(Obstruccion.estaTapadoPorObstaculo(extintor, listOf(letrero)))
    }

    @Test
    fun tomaElObstaculoQueMasTapa() {
        val cajaChica = det(ClaseDeteccion.CAJA, Recuadro(0.0, 90.0, 40.0, 100.0)) // tapa 10 %
        val silla = det(ClaseDeteccion.MOBILIARIO, Recuadro(0.0, 60.0, 40.0, 100.0)) // tapa 40 %
        assertEquals(0.40, Obstruccion.mayorFraccionCubierta(extintor, listOf(cajaChica, silla)), 1e-9)
        assertTrue(Obstruccion.estaTapadoPorObstaculo(extintor, listOf(cajaChica, silla)))
    }

    @Test
    fun pocoTapadoPorObstaculoNoEstaObstruido() {
        val cajaChica = det(ClaseDeteccion.CAJA, Recuadro(0.0, 90.0, 40.0, 100.0)) // tapa 10 %
        assertFalse(Obstruccion.estaTapadoPorObstaculo(extintor, listOf(cajaChica)))
    }

    // --- Los dos métodos juntos ---

    @Test
    fun extintorLibreNoEstaObstruidoEnCaptura() {
        val equipo = det(ClaseDeteccion.EXTINTOR, extintor) // 40 x 100, visibilidad 0.875
        assertFalse(Obstruccion.estaObstruidoEnCaptura(equipo, listOf(equipo)))
    }

    @Test
    fun recuadroRecortadoBastaAunqueNoHayaObstaculos() {
        // Tapado por algo que el modelo no reconoce: 35 x 50, visibilidad 0.50.
        val equipo = det(ClaseDeteccion.EXTINTOR, Recuadro(0.0, 0.0, 35.0, 50.0))
        assertTrue(Obstruccion.estaObstruidoEnCaptura(equipo, listOf(equipo)))
    }

    @Test
    fun obstaculoDelanteBastaAunqueElRecuadroEsteCompleto() {
        val equipo = det(ClaseDeteccion.EXTINTOR, extintor)
        val silla = det(ClaseDeteccion.MOBILIARIO, Recuadro(0.0, 60.0, 40.0, 100.0)) // tapa 40 %
        assertTrue(Obstruccion.estaObstruidoEnCaptura(equipo, listOf(equipo, silla)))
    }

    @Test
    fun claseSinProporcionSoloUsaObstaculos() {
        // Un BIE no tiene proporción esperada: su forma no cuenta, solo los obstáculos.
        val bie = det(ClaseDeteccion.BIE_CERRADO, Recuadro(0.0, 0.0, 35.0, 50.0))
        assertFalse(Obstruccion.estaObstruidoEnCaptura(bie, listOf(bie)))
        val caja = det(ClaseDeteccion.CAJA, Recuadro(0.0, 0.0, 35.0, 50.0)) // tapa 100 %
        assertTrue(Obstruccion.estaObstruidoEnCaptura(bie, listOf(bie, caja)))
    }
}
